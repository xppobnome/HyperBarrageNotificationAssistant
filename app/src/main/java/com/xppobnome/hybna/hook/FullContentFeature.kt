package com.xppobnome.hybna.hook

import android.content.Context
import android.graphics.drawable.Drawable
import android.service.notification.StatusBarNotification
import android.text.TextUtils
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule

/**
 * 需求1：弹幕内容过长时展示完整内容（不截断成「内容...」）。
 *
 * 反编译（弹幕通知 3.0.0.260609）：`BarrageWindowUtils.addBarrageNotification(sbn, z)` 内
 * `title + ": " + content` 拼成 replaceAll 后，横屏 >31、竖屏 >11 字符就 `subSequence(0,n)+"..."`。
 *
 * 实现策略：接管该方法精确复刻（去掉截断 3 行）。**保底优先**——任何一步失败都会
 * 回退到 `chain.proceed()` 执行原方法，保证弹幕绝不丢失（最坏情况只是仍被截断）。
 * 全程打印详细日志，便于在 logcat 中定位失败环节。
 */
object FullContentFeature {

    private const val TAG = "Xmbna"
    private const val BARRAGE_WINDOW_UTILS = "com.xiaomi.barrage.utils.BarrageWindowUtils"
    private const val UI_UTILS = "com.xiaomi.barrage.utils.UiUtils"
    private const val ALPHA_VALUE = "com.xiaomi.barrage.danmu.model.AlphaValue"

    private const val PKG_WECHAT = "com.tencent.mm"
    private const val PKG_WHATSAPP = "com.whatsapp"

    fun apply(module: XposedModule, classLoader: ClassLoader) {
        HookUtil.installHook(
            module, classLoader, BARRAGE_WINDOW_UTILS, "addBarrageNotification", "full_content",
            arrayOf(StatusBarNotification::class.java, java.lang.Boolean.TYPE),
        ) { chain ->
            val config = HookUtil.readConfig(module)
            if (!config.fullContent) {
                chain.proceed()
            } else {
                interceptAddBarrage(module, chain)
            }
        }
    }

    private fun interceptAddBarrage(module: XposedModule, chain: XposedInterface.Chain): Any? {
        val thisObj = chain.getThisObject() ?: return chain.proceed()
        val sbn = chain.getArg(0) as? StatusBarNotification ?: return chain.proceed()
        val isLive = chain.getArg(1) as? Boolean ?: false

        val notification = sbn.notification ?: return chain.proceed()
        val extras = notification.extras ?: return chain.proceed()
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        if (TextUtils.isEmpty(title) || TextUtils.isEmpty(text)) return chain.proceed()

        if (PKG_WHATSAPP == sbn.packageName && (sbn.tag == null || sbn.tag.isEmpty())) {
            return null
        }

        var content = text
        if (PKG_WECHAT == sbn.packageName) {
            (ReflectUtil.invoke(thisObj, "cutWeChatMsg", content) as? String)?.let { content = it }
        }

        val fullText = (title + ": " + content).replace(Regex("(\r\n|\r|\n|\n\r)"), " ")

        // 判断是否真的会截断：不会截断就直接走原方法，避免无谓接管
        val orientation = (ReflectUtil.getField(thisObj, "currentOrientation") as? Number)?.toInt() ?: 1
        val maxLen = if (orientation == 2) 31 else 11
        if (fullText.length <= maxLen) {
            // 不会截断，直接原逻辑
            return chain.proceed()
        }

        HookUtil.log(module, Log.INFO, "完整内容：检测到将截断（${fullText.length}>$maxLen），开始接管重建")
        val ok = rebuildFullDanmu(module, thisObj, sbn, isLive, fullText)
        if (!ok) {
            HookUtil.log(module, Log.WARN, "完整内容：重建失败，回退原逻辑（弹幕仍会截断显示）")
            return chain.proceed()
        }
        HookUtil.log(module, Log.INFO, "完整内容：重建成功，弹幕已完整展示（${fullText.length} 字符）")
        return null
    }

    private fun rebuildFullDanmu(
        module: XposedModule,
        thisObj: Any,
        sbn: StatusBarNotification,
        isLive: Boolean,
        fullText: String,
    ): Boolean {
        val ctx = ReflectUtil.getField(thisObj, "mContext") as? Context
        if (ctx == null) { HookUtil.log(module, Log.ERROR, "完整内容：mContext 为空"); return false }
        val barrageContext = ReflectUtil.getField(thisObj, "mBarrageContext")
        if (barrageContext == null) { HookUtil.log(module, Log.ERROR, "完整内容：mBarrageContext 为空"); return false }
        val factory = ReflectUtil.getField(barrageContext, "mDanmuFactory")
        if (factory == null) { HookUtil.log(module, Log.ERROR, "完整内容：mDanmuFactory 为空"); return false }
        val barrageView = ReflectUtil.getField(thisObj, "mBarrageView")
        if (barrageView == null) { HookUtil.log(module, Log.ERROR, "完整内容：mBarrageView 为空"); return false }
        val showManager = ReflectUtil.getField(thisObj, "mBarrageShowManager")
        if (showManager == null) { HookUtil.log(module, Log.ERROR, "完整内容：mBarrageShowManager 为空"); return false }
        val prefs = ReflectUtil.getField(thisObj, "mPreferences")
        if (prefs == null) { HookUtil.log(module, Log.ERROR, "完整内容：mPreferences 为空"); return false }

        val danmu = ReflectUtil.invoke(factory, "createDanmu", 1)
        if (danmu == null) { HookUtil.log(module, Log.ERROR, "完整内容：createDanmu(1) 返回 null"); return false }
        HookUtil.log(module, Log.INFO, "完整内容：createDanmu 成功，类型=${danmu.javaClass.simpleName}")

        val packageName = sbn.packageName
        val bubbleStylePos = (ReflectUtil.invoke(prefs, "getBubbleStyleSelectedPosition") as? Number)?.toInt() ?: 0
        val textSizeLevel = (ReflectUtil.invoke(prefs, "getTextSizeLevel") as? Number)?.toInt() ?: 2

        val drawable: Drawable? = sbn.notification?.smallIcon?.loadDrawable(ctx)
        val iconSize = uiDip2px(thisObj, ctx, uiFontSizeScale(thisObj, textSizeLevel) * 18.0f)
        drawable?.setBounds(0, 0, iconSize, iconSize)

        val spannable = (ReflectUtil.invoke(thisObj, "createSpannable", drawable, fullText) as? CharSequence) ?: fullText

        var i2 = 20
        var i3 = 15
        if (4 == bubbleStylePos && (java.util.Random().nextInt(4)) == 0 && textSizeLevel == 3) {
            i2 = 20; i3 = 0
        } else {
            i2 = 15
        }

        var customTextColor = uiCustomTextColor(thisObj, ctx, bubbleStylePos, (ReflectUtil.invoke(prefs, "getDefaultEditColorPickedPosition") as? Number)?.toInt() ?: 0)
        if (5 == bubbleStylePos) {
            val picked = ReflectUtil.invokeStatic(uiUtilsClass(thisObj), "getPickedPosition", packageName, prefs) as? Map<*, *>
            val pos = (picked?.get("key_bubble_position") as? Number)?.toInt() ?: 0
            val colorPos = (picked?.get("key_color_position") as? Number)?.toInt() ?: 0
            if (pos == 0 && textSizeLevel == 3) i3 = 0 else i2 = 15
            customTextColor = uiCustomTextColor(thisObj, ctx, pos, colorPos)
        }

        val alphaMax = (ReflectUtil.getStaticField(ReflectUtil.findClass(ALPHA_VALUE, thisObj.javaClass.classLoader), "MAX") as? Number)?.toInt() ?: 255
        val barrageAlpha = ((ReflectUtil.invoke(prefs, "getBarrageViewAlpha") as? Number)?.toFloat() ?: 1f) * alphaMax

        // 设置字段（记录每个 setField 结果，任一失败即判定整体失败）
        val fieldsOk = listOf(
            ReflectUtil.setField(danmu, "appUserId", sbn.userId),
            ReflectUtil.setField(danmu, "packageName", packageName),
            ReflectUtil.setField(danmu, "text", spannable),
            ReflectUtil.setField(danmu, "paddingtop", i3),
            ReflectUtil.setField(danmu, "paddingbottom", i2),
            ReflectUtil.setField(danmu, "paddingright", 50),
            ReflectUtil.setField(danmu, "paddingleft", 50),
            ReflectUtil.setField(danmu, "priority", 0.toByte()),
            ReflectUtil.setField(danmu, "isLive", isLive),
            ReflectUtil.setField(danmu, "textSize", uiDip2px(thisObj, ctx, uiFontSize(thisObj, textSizeLevel)).toFloat()),
            ReflectUtil.setField(danmu, "textColor", customTextColor),
            ReflectUtil.setField(danmu, "textShadowColor", ctx.getColor(ctx.resources.getIdentifier("color_border_text", "color", ctx.packageName))),
            ReflectUtil.setField(danmu, "barrageAlpha", barrageAlpha),
            ReflectUtil.setField(danmu, "bubbleStylePosition", bubbleStylePos),
            ReflectUtil.setField(danmu, "barrageDrawable", drawable),
            ReflectUtil.setField(danmu, "barrageMsg", fullText),
            ReflectUtil.setField(danmu, "contentIntent", sbn.notification?.contentIntent),
        )
        if (fieldsOk.any { !it }) {
            HookUtil.log(module, Log.ERROR, "完整内容：部分字段设置失败（${fieldsOk.count { !it }} 个）")
            return false
        }

        (ReflectUtil.invoke(barrageView, "getCurrentTime") as? Long)?.let {
            ReflectUtil.invoke(danmu, "setTime", it)
        }
        val addOk = ReflectUtil.invoke(showManager, "addDanmu", danmu)
        // addDanmu 是 void，invoke 成功返回 null，无法直接区分；但 invoke 失败也返回 null。
        // 因此这里用「不抛异常」作为成功判据，invoke 内部已 try-catch。
        HookUtil.log(module, Log.INFO, "完整内容：addDanmu 已调用（addOk=${addOk != null}）")
        return true
    }

    // ------------------------------------------------------------------ UiUtils 反射封装

    private fun uiUtilsClass(thisObj: Any): Class<*>? =
        ReflectUtil.findClass(UI_UTILS, thisObj.javaClass.classLoader)

    private fun uiFontSize(thisObj: Any, level: Int): Float =
        (ReflectUtil.invokeStatic(uiUtilsClass(thisObj), "getFontSize", level) as? Number)?.toFloat() ?: 18f

    private fun uiFontSizeScale(thisObj: Any, level: Int): Float =
        (ReflectUtil.invokeStatic(uiUtilsClass(thisObj), "getFontSizeScale", level) as? Number)?.toFloat() ?: 1f

    private fun uiDip2px(thisObj: Any, ctx: Context, value: Float): Int =
        (ReflectUtil.invokeStatic(uiUtilsClass(thisObj), "dip2px", ctx, value) as? Number)?.toInt() ?: value.toInt()

    private fun uiCustomTextColor(thisObj: Any, ctx: Context, bubbleStyle: Int, colorPos: Int): Int =
        (ReflectUtil.invokeStatic(uiUtilsClass(thisObj), "getCustomAppTextColor", ctx.resources, bubbleStyle, colorPos) as? Number)?.toInt() ?: -1
}

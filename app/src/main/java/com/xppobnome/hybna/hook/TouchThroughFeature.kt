package com.xppobnome.hybna.hook

import android.util.Log
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Method

/**
 * 功能5：按应用列表实现弹幕点击穿透。
 *
 * 反编译（弹幕通知 3.0.0.260609）：
 * `BarrageWindowUtils$ComputeInternalInsetsHandler.invoke(obj, method, objArr)` 在
 * `onComputeInternalInsets` 时，若有可见弹幕就把窗口 flags 设为 264（去掉 FLAG_NOT_TOUCHABLE，
 * 即「可触摸」）；无弹幕时设为 280（含 FLAG_NOT_TOUCHABLE）。
 *
 * 「点击穿透」= 让窗口始终保持不可触摸，触摸直接穿透到下层应用。
 * 用户选中的应用 -> 跳过 flags 切换，保持穿透；其余应用走原逻辑（可点击弹幕）。
 *
 * 当前前台应用包名取自 `BarrageWindowUtils.getCurrentScenePackage()`。
 */
object TouchThroughFeature {

    private const val INSETS_HANDLER =
        "com.xiaomi.barrage.utils.BarrageWindowUtils\$ComputeInternalInsetsHandler"

    /**
     * 这个方法在弹幕绘制时会被逐帧调用，不能每次都打日志（会把 logcat 刷爆，
     * 其他关键日志全被淹没）。只在「命中的前台应用发生变化」时记一条。
     */
    @Volatile
    private var lastLoggedPkg: String? = null

    fun apply(module: XposedModule, classLoader: ClassLoader) {
        HookUtil.installHook(
            module, classLoader, INSETS_HANDLER, "invoke", "touch_through",
            arrayOf(Any::class.java, Method::class.java, Array<Any>::class.java),
        ) { chain ->
            val config = HookUtil.readConfig(module)
            if (!config.touchThroughEnabled) {
                return@installHook chain.proceed()
            }
            val pkg = currentScenePackage(chain.getThisObject())
            if (config.shouldTouchThrough(pkg)) {
                if (pkg != lastLoggedPkg) {
                    lastLoggedPkg = pkg
                    HookUtil.log(module, Log.INFO, "点击穿透：$pkg 命中穿透名单，弹幕不响应触摸")
                }
                null
            } else {
                if (lastLoggedPkg != null && pkg != lastLoggedPkg) {
                    lastLoggedPkg = null
                }
                chain.proceed()
            }
        }
    }

    /** ComputeInternalInsetsHandler 是非静态内部类，this$0 指向外层 BarrageWindowUtils */
    private fun currentScenePackage(handlerThis: Any?): String? {
        val outer = ReflectUtil.getField(handlerThis, "this\$0") ?: return null
        return (ReflectUtil.invoke(outer, "getCurrentScenePackage") as? String)
            ?: (ReflectUtil.getField(outer, "currentScenePackage") as? String)
    }
}

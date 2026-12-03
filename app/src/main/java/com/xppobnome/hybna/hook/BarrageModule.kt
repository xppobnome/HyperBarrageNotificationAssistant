package com.xppobnome.hybna.hook

import android.util.Log
import com.xppobnome.hybna.BuildInfo
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * libxposed API 102 模块入口。
 *
 * 按目标进程分发 Feature：
 * - com.xiaomi.barrage（弹幕通知）：完整内容展示 / 点击穿透
 * - com.android.systemui（系统界面）：弹幕与普通通知横幅同显
 *
 * 作用域由 META-INF/xposed/scope.list 声明（staticScope=false，用户可在 LSPosed 里自由勾选）。
 *
 * 注意：日志统一走 [HookUtil.log]，它同时输出到 LSPosed 日志与 logcat(tag=Xmbna)。
 * 不要用 XposedModule.log —— 那只进 LSPosed，抓 logcat 时看不到，排查时容易误判「模块没加载」。
 */
class BarrageModule : XposedModule() {

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        val pkg = param.packageName
        HookUtil.log(this, Log.INFO, "模块 ${BuildInfo.LOG_TAG_LINE} 注入进程: $pkg")

        when (pkg) {
            PKG_BARRAGE -> {
                FullContentFeature.apply(this, param.classLoader)
                TouchThroughFeature.apply(this, param.classLoader)
            }

            PKG_SYSTEMUI -> {
                DualDisplayFeature.apply(this, param.classLoader)
            }

            PKG_SECURITY_CENTER, PKG_SECURITY_CENTER_REMOTE -> {
                HookUtil.log(this, Log.INFO, "安全服务进程，无核心功能: $pkg")
            }
        }
    }

    companion object {
        const val PKG_BARRAGE = "com.xiaomi.barrage"
        const val PKG_SYSTEMUI = "com.android.systemui"
        const val PKG_SECURITY_CENTER = "com.miui.securitycenter"
        const val PKG_SECURITY_CENTER_REMOTE = "com.miui.securitycenter.remote"
    }
}

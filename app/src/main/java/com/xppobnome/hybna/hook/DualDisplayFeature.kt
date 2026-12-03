package com.xppobnome.hybna.hook

import android.util.Log
import io.github.libxposed.api.XposedModule

/**
 * 功能4：弹幕通知与普通通知（heads-up 横幅）同时展示。
 *
 * 反编译（SystemUI 17.03.260226，`com.android.systemui`）确认：
 * 真正的 heads-up 抑制点在 **SystemUI** 里，而不是安全服务：
 * `com.miui.systemui.notification.interruption.MiuiBarrageController.isShowBarrageInGameScene()`
 * （**无参** boolean 方法）：
 * ```
 * public final boolean isShowBarrageInGameScene() {
 *     return mIsGameMode && mBarrageSwitch && mBarragePermissionEnabled;
 * }
 * ```
 * 返回 true 表示「处于弹幕游戏场景」→ SystemUI 会抑制该通知的普通 heads-up 横幅
 * （日志：`No float notification for barrage in game scene`）。
 *
 * 本功能 Hook 该方法恒返回 false，使 SystemUI 认为「不在弹幕场景」，
 * 从而正常显示普通通知横幅，实现弹幕与通知同显。
 *
 * 注意：作用域必须包含 `com.android.systemui`。
 */
object DualDisplayFeature {

    private const val BARRAGE_CONTROLLER = "com.miui.systemui.notification.interruption.MiuiBarrageController"

    fun apply(module: XposedModule, classLoader: ClassLoader) {
        // 无参方法 isShowBarrageInGameScene()
        HookUtil.installHook(
            module, classLoader, BARRAGE_CONTROLLER, "isShowBarrageInGameScene", "dual_display",
            emptyArray(),
        ) { chain ->
            val config = HookUtil.readConfig(module)
            if (!config.dualDisplay) {
                chain.proceed()
            } else {
                HookUtil.log(module, Log.INFO, "弹幕+通知同显：SystemUI 判定为非弹幕场景，放行普通横幅")
                false
            }
        }
    }
}

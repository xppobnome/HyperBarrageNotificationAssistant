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
 * 返回 true 表示「处于弹幕游戏场景」→ SystemUI 会抑制该通知的普通 heads-up 横幅。
 *
 * 全量反编译确认该方法在整个 SystemUI 里只有 2 个调用者：
 * - `MiuiBubbleManager.shouldHeadUp`
 * - `VisualInterruptionDecisionProviderImplInjector.shouldPeek`
 * 两处都只用来决定「是否抑制普通通知横幅」，**不直接控制音量/静音**。
 *
 * ⚠️ 关键设计（避免副作用）：
 * 1. 只有用户「开启同显」时才注入 Hook。关闭同显时 SystemUI 零干预，
 *    杜绝影响游戏空间「静音启动」等与本功能无关的系统流程。
 * 2. 拦截器先执行原方法，仅在「确实处于弹幕游戏场景」时才可能改变结果。
 * 3. 配置在注入时读取一次并缓存，拦截器内不做跨进程 IPC、不刷屏日志。
 *
 * 注意：修改开关后需重启「系统界面」进程生效（与使用步骤一致）。
 */
object DualDisplayFeature {

    private const val BARRAGE_CONTROLLER = "com.miui.systemui.notification.interruption.MiuiBarrageController"

    fun apply(module: XposedModule, classLoader: ClassLoader) {
        val dualDisplayEnabled = HookUtil.readConfig(module).dualDisplay

        // 未开启同显：完全不 Hook SystemUI，避免任何潜在副作用
        if (!dualDisplayEnabled) {
            HookUtil.log(module, Log.INFO, "弹幕+通知同显未开启，跳过 SystemUI Hook（不干预系统界面）")
            return
        }

        HookUtil.log(module, Log.INFO, "弹幕+通知同显已开启，注入 SystemUI Hook")

        HookUtil.installHook(
            module, classLoader, BARRAGE_CONTROLLER, "isShowBarrageInGameScene", "dual_display",
            emptyArray(),
        ) { chain ->
            // 先执行原方法拿真实结果；非弹幕游戏场景下原值即 false，直接透传
            val original = chain.proceed() as? Boolean ?: false
            if (!original) {
                false
            } else {
                // 仅在「确实处于弹幕游戏场景」时放行普通横幅
                if (lastLoggedOn != true) {
                    HookUtil.log(module, Log.INFO, "弹幕+通知同显：放行普通横幅")
                    lastLoggedOn = true
                }
                false
            }
        }
    }

    /** 仅在首次放行时打一条日志，避免每条通知都刷日志造成 I/O 开销 */
    @Volatile
    private var lastLoggedOn: Boolean? = null
}

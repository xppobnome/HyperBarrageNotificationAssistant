package com.xppobnome.hybna

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * 桌面图标显示/隐藏管理。
 *
 * 实现原理：
 * Manifest 中只有 [ALIAS_LAUNCHER] 一个组件带 MAIN/LAUNCHER，桌面的图标与文字
 * 全部来自它。调用 [PackageManager.setComponentEnabledSetting] 禁用它，桌面入口
 * 就彻底消失（图标和文字都不再显示），而不是像"透明图标"那样被 MIUI 渲染成白块。
 *
 * 恢复入口：
 * 真实 MainActivity 保留 MAIN + de.robv.android.xposed.category.MODULE_SETTINGS，
 * LSPosed 的 AppHelper.getSettingsIntent 会据此解析出设置入口，
 * 因此隐藏后仍可从「LSPosed → 模块 → 澎湃弹幕通知助手 → 模块设置」进入本页恢复。
 *
 * 注意：这是「本地 UI 偏好」，与 Hook 功能无关，因此存本地 SharedPreferences，
 * 不写 RemotePreferences（避免污染 Hook 侧配置）。
 */
object IconVisibility {

    private const val PREFS_NAME = "ui_prefs"
    private const val KEY_HIDDEN = "hide_app_icon"

    private const val ALIAS_LAUNCHER = "com.xppobnome.hybna.ui.MainActivityAlias"

    /** 当前是否为「隐藏图标」状态 */
    fun isHidden(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_HIDDEN, false)

    /**
     * 切换图标显示状态。
     * @return 切换后的状态（true = 已隐藏）
     */
    fun setHidden(context: Context, hidden: Boolean): Boolean {
        // 先持久化状态，避免切换组件后进程被杀导致状态丢失
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HIDDEN, hidden)
            .apply()

        // 隐藏 = 禁用桌面入口别名；显示 = 恢复启用
        setAlias(context, ALIAS_LAUNCHER, enabled = !hidden)
        return hidden
    }

    /** 应用启动时按持久化状态校准一次，防止进程被杀/升级后组件状态错乱 */
    fun sync(context: Context) {
        setAlias(context, ALIAS_LAUNCHER, enabled = !isHidden(context))
    }

    private fun setAlias(
        context: Context,
        alias: String,
        enabled: Boolean,
    ) {
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, alias),
            state,
            PackageManager.DONT_KILL_APP,
        )
    }
}

package com.xppobnome.hybna

import android.content.SharedPreferences

/**
 * 功能配置定义与序列化。
 *
 * 纯 Kotlin（只依赖 SharedPreferences），UI 层与 Hook 层共用，不触发 Xposed 类链接错误。
 *
 * 存储通道：libxposed RemotePreferences（GROUP="xmbna"）
 * - 应用侧（模块 UI）：XposedService.getRemotePreferences 可写（commit 同步）
 * - Hook 侧（目标进程）：XposedModule.getRemotePreferences 只读
 *
 * 三个功能：
 * 1. fullContent   —— 完整内容展示
 * 2. dualDisplay   —— 弹幕与通知横幅同显
 * 3. touchThrough  —— 点击穿透（选中应用的弹幕不拦截触摸）
 */
object FeatureConfig {

    const val GROUP = "xmbna"

    // ------------------------------------------------------------------ key

    const val KEY_FULL_CONTENT = "full_content"

    /**
     * 同显开关使用新 key：旧版本测试过程中可能已写入 true，
     * 换 key 保证升级后首次打开时是「未勾选」的默认状态（旧值不再读取）。
     */
    const val KEY_DUAL_DISPLAY = "dual_display_v2"

    const val KEY_TOUCH_ENABLED = "touch_enabled"
    const val KEY_TOUCH_APPS = "touch_apps"

    // ------------------------------------------------------------------ 配置模型

    data class Config(
        /** 功能1：完整内容展示 */
        val fullContent: Boolean = false,
        /** 功能2：弹幕与通知横幅同显 */
        val dualDisplay: Boolean = false,
        /** 功能3：点击穿透 */
        val touchThroughEnabled: Boolean = false,
        val touchThroughApps: Set<String> = emptySet(),
    ) {
        /** 该应用的弹幕是否点击穿透 */
        fun shouldTouchThrough(pkg: String?): Boolean =
            touchThroughEnabled && !pkg.isNullOrEmpty() && pkg in touchThroughApps
    }

    // ------------------------------------------------------------------ 读写

    fun read(prefs: SharedPreferences): Config = Config(
        fullContent = bool(prefs, KEY_FULL_CONTENT),
        dualDisplay = bool(prefs, KEY_DUAL_DISPLAY),
        touchThroughEnabled = bool(prefs, KEY_TOUCH_ENABLED),
        touchThroughApps = parseSet(str(prefs, KEY_TOUCH_APPS)),
    )

    /** 写回配置（应用侧调用），跨进程须 commit() */
    fun write(prefs: SharedPreferences, config: Config): Boolean = try {
        prefs.edit()
            .putBoolean(KEY_FULL_CONTENT, config.fullContent)
            .putBoolean(KEY_DUAL_DISPLAY, config.dualDisplay)
            .putBoolean(KEY_TOUCH_ENABLED, config.touchThroughEnabled)
            .putString(KEY_TOUCH_APPS, config.touchThroughApps.joinToString(","))
            .commit()
    } catch (_: Throwable) {
        false
    }

    // ------------------------------------------------------------------ 工具

    private fun bool(p: SharedPreferences, k: String) = runCatching { p.getBoolean(k, false) }.getOrDefault(false)
    private fun str(p: SharedPreferences, k: String) = runCatching { p.getString(k, "") }.getOrNull()

    private fun parseSet(raw: String?): Set<String> =
        raw?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?: emptySet()
}

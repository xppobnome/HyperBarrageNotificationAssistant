package com.xppobnome.hybna

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

/**
 * 已安装应用信息（供「自定义弹幕应用 / 点击穿透应用」选择用）。
 * 纯 Kotlin + 少量 android 类型，UI 层安全引用。
 */
data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
) {
    companion object {
        /**
         * 加载已安装应用列表，优先「有启动器入口的应用」（更符合用户认知），
         * 若拿不到则回退到全部已安装应用。按应用名排序，排除模块自身。
         */
        fun loadInstalledApps(context: Context): List<AppInfo> {
            val pm = context.packageManager
            val launcherPkgs = runCatching {
                val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
                pm.queryIntentActivities(intent, 0)
                    .asSequence()
                    .mapNotNull { it.activityInfo?.packageName }
                    .distinct()
                    .toList()
            }.getOrDefault(emptyList())

            val pkgs = launcherPkgs.ifEmpty {
                runCatching {
                    pm.getInstalledApplications(0).map { it.packageName }
                }.getOrDefault(emptyList())
            }

            return pkgs.asSequence()
                .distinct()
                .filter { it != Constants.SELF_PACKAGE }
                .mapNotNull { pkg -> buildAppInfo(pm, pkg) }
                .sortedBy { it.label }
                .toList()
        }

        private fun buildAppInfo(pm: PackageManager, pkg: String): AppInfo? = runCatching {
            val appInfo: ApplicationInfo = pm.getApplicationInfo(pkg, 0)
            AppInfo(
                packageName = pkg,
                label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg),
                icon = runCatching { pm.getApplicationIcon(appInfo) }.getOrNull(),
            )
        }.getOrNull()
    }
}

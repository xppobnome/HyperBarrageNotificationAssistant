package com.xppobnome.hybna

/**
 * 全局常量，独立于 Hook 类，供 UI 与 Hook 双方安全引用。
 */
object Constants {
    /** 小米「弹幕通知」包名 */
    const val TARGET_PACKAGE = "com.xiaomi.barrage"

    /** 小米「安全服务」（游戏空间 / 通知 heads-up 决策所在进程） */
    const val SECURITY_CENTER_PACKAGE = "com.miui.securitycenter"

    /** 模块自身包名 */
    const val SELF_PACKAGE = "com.xppobnome.hybna"
}

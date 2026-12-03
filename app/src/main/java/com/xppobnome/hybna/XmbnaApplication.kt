package com.xppobnome.hybna

import android.app.Application

/**
 * 模块应用入口。
 *
 * 启动时初始化 [FrameworkBridge]，尽早连接 LSPosed 框架 service，
 * 以便 UI 展示激活状态与框架版本。
 */
class XmbnaApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // 按持久化状态校准桌面入口，防止进程被杀或升级后组件状态与开关不一致
        runCatching { IconVisibility.sync(this) }
        FrameworkBridge.start()
    }
}

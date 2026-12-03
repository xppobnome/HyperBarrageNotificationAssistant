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
        FrameworkBridge.start()
    }
}

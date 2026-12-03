package com.xppobnome.hybna.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xppobnome.hybna.Constants
import com.xppobnome.hybna.FeatureConfig
import com.xppobnome.hybna.FrameworkBridge
import com.xppobnome.hybna.IconVisibility
import com.xppobnome.hybna.ui.screen.HomeScreen
import com.xppobnome.hybna.ui.theme.AppTheme

/** 模块主界面宿主，负责采集状态与配置读写，UI 全部在 HomeScreen */
class MainActivity : ComponentActivity() {

    private var connected by mutableStateOf(false)
    private var config by mutableStateOf(FrameworkBridge.readConfig())
    private var scope by mutableStateOf(emptyList<String>())
    private var hideIcon by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 读取本地偏好：图标隐藏状态
        hideIcon = IconVisibility.isHidden(this)

        // 响应式监听框架连接状态（绑定/断开都会触发 UI 刷新）
        FrameworkBridge.addListener(::onConnectedChanged)

        setContent {
            AppTheme {
                HomeScreen(
                    xposedActive = connected,
                    targetVersion = getTargetVersion(),
                    frameworkLabel = FrameworkBridge.frameworkLabel,
                    config = config,
                    scope = scope,
                    hideIcon = hideIcon,
                    onConfigChange = ::onConfigChange,
                    onHideIconChange = ::onHideIconChange,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 从应用选择页返回后刷新配置
        config = FrameworkBridge.readConfig()
        scope = FrameworkBridge.scope
    }

    private fun onConnectedChanged(now: Boolean) {
        connected = now
        // 连接成功后刷新一次配置（service 绑定是异步的，此时 RemotePreferences 才可用）
        if (now) {
            config = FrameworkBridge.readConfig()
            scope = FrameworkBridge.scope
        }
    }

    private fun onConfigChange(new: FeatureConfig.Config) {
        config = new
        FrameworkBridge.writeConfig(new)
    }

    private fun onHideIconChange(hide: Boolean) {
        hideIcon = IconVisibility.setHidden(this, hide)
    }

    override fun onDestroy() {
        super.onDestroy()
        FrameworkBridge.removeListener(::onConnectedChanged)
    }

    /** 读取「弹幕通知」已安装版本 */
    private fun getTargetVersion(): String? = runCatching {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(Constants.TARGET_PACKAGE, 0)?.versionName
    }.getOrNull()
}

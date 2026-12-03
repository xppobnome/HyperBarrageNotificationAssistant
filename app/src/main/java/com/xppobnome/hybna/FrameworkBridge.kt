package com.xppobnome.hybna

import android.content.SharedPreferences
import android.util.Log
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 应用侧连接 LSPosed 框架的桥梁。
 *
 * 原理（仿 MeiWindow 的 RemoteBridge）：
 * 通过 libxposed 的 [XposedServiceHelper] 注册服务监听，当 LSPosed 框架的
 * service 绑定成功时，就能拿到 frameworkName / frameworkVersion 等框架信息，
 * 从而判断「模块是否已激活」并展示框架版本（如 "LSPosed 2.2.2"）。
 *
 * 这远比「在 ClassLoader 里探测 Xposed 类」可靠 —— LSPosed 2.x 的桥接类
 * 挂在独立 ClassLoader 上，应用侧根本探测不到；而 service 通道是官方正向 API。
 */
object FrameworkBridge {

    private const val TAG = "Xmbna"

    /** 框架名称（如 "LSPosed"） */
    @Volatile
    var frameworkName: String? = null
        private set

    /** 框架版本（如 "2.2.2"） */
    @Volatile
    var frameworkVersion: String? = null
        private set

    /** 是否已连接到框架（即模块已被 LSPosed 启用） */
    @Volatile
    var connected: Boolean = false
        private set

    /** 当前 LSPosed 作用域（已勾选的应用包名列表），用于 UI 提示是否正确勾选 */
    @Volatile
    var scope: List<String> = emptyList()
        private set

    /** 供 UI 展示的框架标签，如 "LSPosed 2.2.2" */
    val frameworkLabel: String?
        get() {
            val name = frameworkName ?: return null
            val version = frameworkVersion
            return if (version.isNullOrEmpty()) name else "$name $version"
        }

    private val started = AtomicBoolean(false)

    private val listeners = CopyOnWriteArrayList<(Boolean) -> Unit>()

    /** 远端配置存储（连接框架后可用，通过 RemotePreferences 与 Hook 侧共享） */
    @Volatile
    private var remotePrefs: SharedPreferences? = null

    /** 注册连接状态监听，注册时立即回调一次当前状态 */
    fun addListener(listener: (Boolean) -> Unit) {
        listeners += listener
        listener(connected)
    }

    fun removeListener(listener: (Boolean) -> Unit) {
        listeners -= listener
    }

    private fun notifyConnected(now: Boolean) {
        listeners.forEach { runCatching { it(now) } }
    }

    /**
     * 读取功能配置（未连接框架时返回默认值，即全部关闭）。
     * 注意：读取的是 Hook 侧也能读到的 RemotePreferences，两边 key 一致。
     */
    fun readConfig(): FeatureConfig.Config {
        val prefs = remotePrefs ?: return FeatureConfig.Config()
        return FeatureConfig.read(prefs)
    }

    /**
     * 写入功能配置到 RemotePreferences，Hook 侧实时生效。
     * 返回是否写入成功（未连接框架时返回 false）。
     */
    fun writeConfig(config: FeatureConfig.Config): Boolean {
        val prefs = remotePrefs ?: return false
        return try {
            FeatureConfig.write(prefs, config)
        } catch (t: Throwable) {
            Log.w(TAG, "写入配置失败", t)
            false
        }
    }

    /**
     * 启动框架连接。应在 Application 初始化时调用一次。
     */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                handleBind(service)
            }

            override fun onServiceDied(service: XposedService) {
                frameworkName = null
                frameworkVersion = null
                connected = false
                remotePrefs = null
                notifyConnected(false)
            }
        })
    }

    private fun handleBind(service: XposedService) {
        try {
            // API 版本过低说明不是我们需要的 libxposed service
            if (service.apiVersion < XposedService.API_102) return

            frameworkName = service.frameworkName
            frameworkVersion = service.frameworkVersion
            connected = true
            remotePrefs = service.getRemotePreferences(FeatureConfig.GROUP)
            scope = runCatching { service.scope ?: emptyList() }.getOrDefault(emptyList())
            Log.i(TAG, "LSPosed 已连接：${frameworkLabel}，作用域=$scope")
            notifyConnected(true)
        } catch (t: Throwable) {
            Log.w(TAG, "连接 LSPosed 框架失败", t)
        }
    }
}

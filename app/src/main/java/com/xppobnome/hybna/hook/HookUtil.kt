package com.xppobnome.hybna.hook

import android.util.Log
import com.xppobnome.hybna.FeatureConfig
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule

/**
 * Hook 公共工具：跨进程读取配置 + 统一安装链式拦截器。
 */
object HookUtil {

    private const val TAG = "Xmbna"

    /**
     * 从框架的 RemotePreferences 读取功能配置。
     * 失败（框架不支持 remote 能力等）时返回默认配置。
     */
    fun readConfig(module: XposedModule): FeatureConfig.Config = try {
        FeatureConfig.read(module.getRemotePreferences(FeatureConfig.GROUP))
    } catch (_: Throwable) {
        FeatureConfig.Config()
    }

    /**
     * 通用 Hook 封装：反射定位方法 -> 安装链式拦截器。
     * 拦截器直接返回 [block] 的结果、不调用 chain.proceed() 时即「跳过原方法体」；
     * 也可以由 [block] 自行决定调用 chain.proceed()。
     * 找不到类/方法时仅告警并跳过，不抛异常（对目标应用版本升级保持鲁棒）。
     */
    fun installHook(
        module: XposedModule,
        classLoader: ClassLoader,
        className: String,
        methodName: String,
        hookId: String,
        paramTypes: Array<Class<*>>,
        block: (XposedInterface.Chain) -> Any?,
    ) {
        val clazz = ReflectUtil.findClass(className, classLoader)
            ?: return log(module, Log.WARN, "未找到类 $className，跳过 Hook[$hookId]")
        val method = ReflectUtil.findMethod(clazz, methodName, *paramTypes)
            ?: return log(module, Log.WARN, "未找到方法 ${clazz.simpleName}.$methodName，跳过 Hook[$hookId]")

        runCatching {
            module.hook(method)
                .setId(hookId)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain -> block(chain) }
            log(module, Log.INFO, "已注入 ${clazz.simpleName}.$methodName [$hookId]")
        }.onFailure {
            log(module, Log.ERROR, "注入 ${clazz.simpleName}.$methodName 失败：${it.message}")
        }
    }

    fun log(module: XposedModule, priority: Int, msg: String) {
        // 1) 输出到 LSPosed 日志（框架侧）
        try {
            module.log(priority, TAG, msg)
        } catch (_: Throwable) {
        }
        // 2) 同时输出到 Android logcat（方便在 Android Studio 中过滤 tag=Xmbna 查看）
        try {
            when (priority) {
                Log.VERBOSE -> android.util.Log.v(TAG, msg)
                Log.DEBUG -> android.util.Log.d(TAG, msg)
                Log.INFO -> android.util.Log.i(TAG, msg)
                Log.WARN -> android.util.Log.w(TAG, msg)
                Log.ERROR -> android.util.Log.e(TAG, msg)
                else -> android.util.Log.i(TAG, msg)
            }
        } catch (_: Throwable) {
        }
    }
}

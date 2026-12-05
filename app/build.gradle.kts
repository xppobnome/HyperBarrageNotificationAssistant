plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.xppobnome.hybna"
    // Miuix 要求 compileSdk >= 37.2
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.xppobnome.hybna"
        minSdk = 33
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"

        // 目标设备为 ARM 架构，排除模拟器 ABI
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    androidResources {
        // 只保留中文(简体)与英文资源，Miuix/Compose 自带 100+ 语言，裁剪掉可显著减小体积
        localeFilters += listOf("zh-rCN", "en")
    }

    buildTypes {
        debug {
            // debug 保持不优化，便于 Xposed 日志调试
            optimization {
                enable = false
            }
        }
        release {
            // AGP 9：enable=true 同时开启 R8 代码压缩、混淆与资源压缩。
            // 这是体积从 20MB 降至正常范围的关键（原先显式关闭导致 22MB DEX 全量打入）。
            // 自定义 keep 规则放在 src/main/keepRules/*.keep，AGP 9 自动收集
            optimization {
                enable = true
            }
            // 使用 debug 签名，方便本地直接安装验证
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
        }
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            // 注意：绝不能排除 META-INF/xposed/**！
            // 那里放着 java_init.list / module.prop / scope.list，是 LSPosed 发现模块入口的唯一凭据。
            // 只排除依赖里常见的签名文件与 Kotlin 调试探针，避免重复/冲突。
            excludes += setOf(
                "META-INF/*.version",
                "META-INF/*.kotlin_module",
                "META-INF/proguard/**",
                "META-INF/com/android/build/gradle/**",
                "DebugProbesKt.bin",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // HyperOS 风格 Compose 组件库
    implementation(libs.miuix.ui)

    // Compose Activity 宿主
    implementation(libs.androidx.activity.compose)

    // libxposed API 102：模块侧 Hook 核心，仅编译期，运行时由 LSPosed 提供
    compileOnly(libs.libxposed.api)

    // libxposed service：应用侧连接 LSPosed 框架，检测激活状态与获取框架版本
    implementation(libs.libxposed.service)
}

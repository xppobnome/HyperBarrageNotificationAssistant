# 澎湃弹幕通知助手 (HyperBarrageNotificationAssistant)

一个基于 [libxposed API 102](https://github.com/libxposed/api) 的 LSPosed / Xposed 模块，用于增强小米 / 澎湃 OS（HyperOS）的「弹幕通知」体验。

> ⚠️ 本模块仅供个人设备在合法授权范围内学习、研究使用。请遵守所在地区的法律法规与应用服务条款。

---

## 功能特性

| 功能 | 说明 | 作用域 |
| --- | --- | --- |
| **弹幕点击穿透** | 为选中的应用开启后，其弹幕不拦截触摸事件，点击直接穿透到下层应用；选择页中已选应用自动置顶 | `com.xiaomi.barrage` |
| **完整内容展示** | 弹幕内容过长时展示完整文字，不再截断为「内容...」 | `com.xiaomi.barrage` |
| **弹幕与通知横幅同显** | 弹幕与普通通知横幅同时展示，互不抑制（默认关闭） | `com.android.systemui` |

所有功能均为独立开关，可按需启用。

### 配置同步

模块设置通过 libxposed `RemotePreferences` 在应用 UI 与目标进程间跨进程同步：

- 应用侧（模块自身）写入配置，使用 `commit()` 保证落盘；
- Hook 侧（弹幕通知 / 系统界面进程）只读配置。

---

## 下载

从 GitHub Releases 获取最新 APK：

> **[前往 GitHub Releases 下载最新版](https://github.com/xppobnome/HyperBarrageNotificationAssistant/releases/latest)**

当前发布版本：`v1.0.1` · 仅 `arm64-v8a` · 约 2.4 MB

Release 页面包含以下文件：

| 文件 | 说明 |
| --- | --- |
| `HyperBarrageNotificationAssistant-v1.0.1-arm64.apk` | 安装包 |
| `SHA256SUMS.txt` | APK 的 SHA-256 校验和 |

如需自行构建，见下方「构建方法」。

---

## 环境要求

- Android 13+（API 33）
- Root 权限 + LSPosed（或兼容 libxposed API 102 的框架，如 LSPosed v2.2.0+）
- 小米 / 澎湃 OS，且已安装「弹幕通知」3.0.0（包名 `com.xiaomi.barrage`）
- 仅提供 `arm64-v8a` 构建

---

## 安装与使用

1. 下载 Release 中的 APK 并安装。
2. 打开 LSPosed，启用本模块，并勾选以下作用域：
   - `com.xiaomi.barrage`（弹幕通知）
   - `com.android.systemui`（系统界面，仅「弹幕与通知横幅同显」需要）
3. **将需要使用弹幕的应用添加到手机管家的「游戏空间」**，否则弹幕通知本身不会触发（这是系统前置条件，与本模块无关）。
4. 打开模块 App，按需开启功能并管理点击穿透应用。
5. 修改配置后，强制停止「弹幕通知」与「系统界面」再重新打开，以确保 Hook 读取到最新配置。

> 模块首页会显示注入状态与作用域勾选状态，可用于快速排查问题。

---

## 构建方法

### 1. 准备环境

- Android Studio（Ladybug 或更高版本）
- JDK 17+（Gradle 工具链会自动解析）
- Android SDK：
  - `compileSdk 37`（含 minorApiLevel 2，Miuix 要求）
  - `build-tools 36.1.0` 及以上
  - `platform-tools` 与 `cmdline-tools`
- `local.properties` 中正确设置 `sdk.dir=/你的/Android/Sdk` 路径（此文件不会提交到仓库）

### 2. 命令行构建

```bash
# Windows
./gradlew.bat assembleRelease

# macOS / Linux
./gradlew assembleRelease
```

产物路径：

```
app/build/outputs/apk/release/app-release.apk
```

### 3. 在 Android Studio 中构建

打开项目根目录，等待 Gradle 同步完成后，选择 `Build > Generate Signed Bundle / APK`（或直接运行 `app` 模块的 `assembleRelease` 任务）。

> `release` 构建当前使用的是 Android 默认的 debug 签名（便于本地安装验证）。如需正式发布，请在 `app/build.gradle.kts` 中配置自己的 `signingConfig`，并**务必不要将 keystore、密码等签名材料提交到版本库**。

### 4. 构建优化说明

- 开启 R8 代码压缩、混淆与资源压缩（体积从 20+ MB 降至约 2.4 MB）；
- 仅保留 `zh-rCN` 与 `en` 语言资源；
- 仅打包 `arm64-v8a` ABI；
- Xposed 入口类与 Hook 类通过 `app/src/main/keepRules/rules.keep` 保留，避免 R8 移除导致模块失效——**修改包名/类名时务必同步更新该文件**。

---

## 日志与调试

模块日志同时输出到：

- **LSPosed 管理器日志**（Xposed 框架日志）
- **Android logcat**，标签为 `Xmbna`，可在 Android Studio 的 Logcat 中过滤查看：

```bash
adb logcat -s Xmbna
```

日志中包含模块版本（`v1.0.1`）、注入点、配置命中情况等信息，便于确认目标进程加载的是否为最新代码。

---

## 项目结构

```
.
├── app/
│   ├── src/main/
│   │   ├── java/com/xppobnome/hybna/
│   │   │   ├── hook/          # Hook 实现（libxposed API 102）
│   │   │   │   ├── BarrageModule.kt      # 模块入口
│   │   │   │   ├── FullContentFeature.kt # 完整内容展示
│   │   │   │   ├── DualDisplayFeature.kt # 弹幕与横幅同显
│   │   │   │   └── TouchThroughFeature.kt# 点击穿透
│   │   │   ├── ui/            # Miuix + Compose 界面
│   │   │   ├── FeatureConfig.kt          # 配置模型
│   │   │   └── BuildInfo.kt              # 版本标识
│   │   ├── resources/META-INF/xposed/    # java_init.list / module.prop / scope.list
│   │   └── keepRules/rules.keep          # R8 保留规则（关键）
│   └── build.gradle.kts
├── tools/                     # 分析目标 APK 用的辅助脚本
├── gradle/
└── settings.gradle.kts
```

---

## 许可协议

本项目采用 [Apache License 2.0](LICENSE) 开源。

---

## 声明

本模块通过 Hook 系统应用实现功能增强，可能随小米 / 澎湃 OS 版本更新而失效。作者不对使用本模块造成的任何设备问题或数据损失负责。请仅在自己拥有的设备上使用。

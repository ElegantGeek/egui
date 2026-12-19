# EGUI — Elegant Geek UI

EGUI 是以 [Miuix](https://github.com/compose-miuix-ui/miuix)（Apache-2.0）为基线的**独立硬分叉**项目。
本仓库为独立 git 仓库（不再跟踪 upstream），保留 Miuix 库源码（包名 `top.yukonga.miuix.*` 不变，遵守 Apache-2.0 版权与许可声明），
并在其上叠加 EGUI 自己的应用与扩展层。

## 模块结构

| 模块 | 说明 |
| --- | --- |
| `miuix-core` / `miuix-ui` / `miuix-preference` / `miuix-material` / `miuix-blur` / `miuix-glass` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-nav` / `miuix-window` | Miuix 源码（硬分叉基线，基本保持原样；内部包名 `top.yukonga.miuix.*`） |
| `build-logic` | Gradle 约定插件（版本：AGP 9.5.3 / Kotlin 2.5.0 / Compose 1.13 / compileSdk·targetSdk 37 / minSdk 26 / JDK 21 toolchain） |
| `egui-app` | 主 App（源 Miuix example:android）。`applicationId = namespace = com.elegantgeek.egui.app`，应用名 **EGUI**，版本 0.1.0 (1)，原全部组件 demo 保留，并新增「EGUI」分页 |
| `egui-app:shared` | 主 App 的共享 UI 源码（源 example:shared，仅保留 Android 目标） |
| `egui-native` | Elegant Geek UI 原生 View 框架（`com.elegantgeek.egui`，类前缀 `Eg*`，纯 Kotlin + 原生 View），完整保留源码、单元测试、docs 与 NOTICE |
| `egui-ext` | EGUI 自有 Compose + Miuix 扩展（`com.elegantgeek.egui.ext`）：设计 token 映射、EgTheme 三档主题接入 Miuix、Miuix 化组件、星芒玻璃球 Compose 重画、原生 View 的 AndroidView 封装 |
| `docs/` | 上游文档（参考用；`docs/demo`、`docs/iconGen` 等非 Android 模块已移除） |

已移除用不到的桌面 / Web / macOS / iOS 示例模块与 baselineprofile 模块。

## EGUI 扩展分页

主 App 底部第 6 个分页「EGUI」展示 `egui-ext` 的 Miuix 化组件（设置行 / 开关行 / 分组卡 / 按钮 / 星芒玻璃球）与通过 `AndroidView` 嵌入的 `egui-native` 原生组件（`EgStarGlassButton`、`EgRow`、`EgToggleRow`、`EgGhostButton`）。

- **已 Miuix 化（egui-ext）**：设计 token 映射（单一强调色 `#12A45C` / `#3AD67F`、圆角 28·24·16、尺寸、时长、字号），`EguiTheme(mode)` 三档主题接入 Miuix `ThemeController`/`Colors`/`TextStyles`，`EgSectionCard`/`EgGroupCard`/`EgSettingRow`/`EgSwitchRow`/`EgActionBar`/`EgInfoCard`/`EgStarGlassButton`（Compose Canvas 重画）等。
- **保留原生（egui-native）**：`EgStarGlassButton`、`EgRow`、`EgToggleRow`、`EgGhostButton` 通过 `AndroidView` 嵌入 Compose；`EgGlassPanel`、`EgLiquidGlass`、`EgCardDeck`、`EgDock`、`EgSwipeRow`、`EgSplitGroup`、`EgMorphView`、`EgShell`、`EgPage` 等复杂自绘 / 手势动画组件保持原生实现。

## 构建

```bash
export JAVA_HOME=/home/user/egui-build/jdk21
export GRADLE_USER_HOME=/home/user/egui-build/gradle-home
export ANDROID_HOME=/home/user/android-sdk
./gradlew :egui-app:assembleRelease --no-daemon --console=plain
```

`local.properties` 中配置 `sdk.dir` 与签名（`KEYSTORE_PATH`/`KEYSTORE_PASS`/`KEY_ALIAS`/`KEY_PASSWORD`，keystore 别名 `egui`）。
签名密钥与构建缓存放在仓库外 `/home/user/egui-build/`，不入库。

## 许可证与来源

- 根 `LICENSE`：Apache License 2.0（Miuix 上游及本分叉）；各源文件保留原版权/SPDX 头。
- `egui-native/NOTICE.md` 与 `egui-native/docs/`：Elegant Geek UI 来源说明与设计文档。
- 关于页「License / Third Party Licenses」保留第三方开源许可声明。

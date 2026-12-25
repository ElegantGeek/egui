# EGUI SDK @@EGUI_VERSION@@ — 本地 Maven 仓库说明

本压缩包是一份**自包含的本地 Maven 仓库**：同时包含精简后的 EGUI SDK 与它依赖的 Miuix 0.9.5 产物。解压到任意目录、在宿主工程声明这一个仓库并依赖 `com.elegantgeek.egui:egui:@@EGUI_VERSION@@`，即可解析全部依赖（无需再把 EGUI 源码中的 Miuix 模块逐个发布到 mavenLocal）。

```kotlin
repositories {
    maven { url = uri("/path/to/EGUI-@@EGUI_VERSION@@-maven") }
    google()
    mavenCentral()
}

dependencies {
    implementation("com.elegantgeek.egui:egui:@@EGUI_VERSION@@")
}
```

> 只需声明根坐标 `com.elegantgeek.egui:egui:@@EGUI_VERSION@@`；KMP 的 Gradle 模块元数据会通过 `available-at` 自动把 Android 消费方解析到 `com.elegantgeek.egui:egui-android:@@EGUI_VERSION@@`。

## 1. 包内坐标

### EGUI SDK

- 根模块：`com.elegantgeek.egui:egui:@@EGUI_VERSION@@`（`.pom` / `.module` / `-sources.jar`）。
- Android 目标模块：`com.elegantgeek.egui:egui-android:@@EGUI_VERSION@@`（`.aar` / `.pom` / `.module` / `-sources.jar`）。
- 包名 / namespace：`com.elegantgeek.egui.ext`；公共 API 前缀 `Eg*`。

### 随包附带、精简后的 Miuix @@MIUIX_VERSION@@（`top.yukonga.miuix.kmp`）

Android 消费方所需的 7 个必要模块，每个都包含根模块元数据（`.pom` / `.module`）与 `-android` 产物（`.aar` / `.pom` / `.module` / `-sources.jar`）：

| 模块 | 说明 |
| --- | --- |
| `top.yukonga.miuix.kmp:miuix-core:@@MIUIX_VERSION@@` | 基础工具 / 圆角与布局能力 |
| `top.yukonga.miuix.kmp:miuix-material:@@MIUIX_VERSION@@` | 玻璃材质、描边、阴影（`GlassMaterials` 等） |
| `top.yukonga.miuix.kmp:miuix-squircle:@@MIUIX_VERSION@@` | 连续圆角 |
| `top.yukonga.miuix.kmp:miuix-icons-symbol:@@MIUIX_VERSION@@` | 符号图标 |
| `top.yukonga.miuix.kmp:miuix-ui:@@MIUIX_VERSION@@` | 基础 UI 组件与 Miuix 主题（`MiuixTheme` / `ThemeController`） |
| `top.yukonga.miuix.kmp:miuix-blur:@@MIUIX_VERSION@@` | 背景模糊与 `Backdrop` |
| `top.yukonga.miuix.kmp:miuix-glass:@@MIUIX_VERSION@@` | 液态玻璃组件与材质 |

这些 Miuix 产物来自 EGUI 仓库的精简基线：已删除上游导航变体（`NavigationBar` / `NavigationRail` / `GlassNavigationBar` / `GlassNavigationRail` 等及其测试），统一由 `:egui` 的 `EgNavigationBar` 提供唯一导航栏；包内 Miuix 源码仍保持 `top.yukonga.miuix.*` / `Miuix*` 原命名，未改包名或类名。

## 2. 依赖解析

`egui-android:@@EGUI_VERSION@@` 的 POM 声明：

- `top.yukonga.miuix.kmp:miuix-ui-android:@@MIUIX_VERSION@@`（compile）
- `top.yukonga.miuix.kmp:miuix-blur-android:@@MIUIX_VERSION@@`（runtime）
- `top.yukonga.miuix.kmp:miuix-glass-android:@@MIUIX_VERSION@@`（runtime）
- `org.jetbrains.compose.foundation:foundation-android:1.13.0`（runtime）
- `org.jetbrains.kotlin:kotlin-stdlib:2.5.0`

`miuix-*-android` 之间的传递依赖（`miuix-core-android`、`miuix-squircle-android`、`miuix-material-android`、`miuix-icons-symbol-android` 等）全部在包内 `0.9.5` 目录中，因此宿主只需一个本地仓库即可解析。

其余第三方依赖（AndroidX、Jetpack Compose、Material Color Utilities、NavigationEvent 等）由宿主的 `google()` / `mavenCentral()` 解析。

## 3. 0.8.0 SDK 要点（破坏性调整）

- **仓库只保留 SDK**：Demo / 示例 App / Demo APK 已彻底移除，不再随 SDK 或 Release 发布；`egui-native`（View 层 UI SDK）作为独立模块保留。
- **命名边界**：Miuix 原组件保持 `top.yukonga.miuix.*` / `Miuix*` / `miuix-*`；EGUI 新增/精简后的对外组件统一在 `:egui` 模块，包名 `com.elegantgeek.egui.ext`、公共 API `Eg*`。
- **固定主题色（新增）**：`EgTheme` / `rememberEgThemeController` / `EgThemeColor` / `EgColorMode` / `egThemeColorAt(index)`。默认绿色 `#36D167`，共 7 套预设（Green / Blue / Purple / Yellow / Orange / Pink / Teal）；始终以显式 `keyColor` 种子派生配色，不再读取系统壁纸动态取色（`platformDynamicColors` 路径不可达）。
- **唯一导航栏**：`EgNavigationBar(items, selectedIndex, onSelect, modifier, backdrop)` + `EgNavItem`，底部悬浮玻璃导航，参数白名单固定为 5 个；任何宽度都不切换到 rail / 侧栏。
- **纯 UI 面板**：`EgEglcPanel` 与 `EgEgmPanel` 的状态、回调与文案全部由宿主注入，不包含任何 IO / 网络 / 进程调用。
- **牌堆**：`EgPopupDeck` / `EgPopupDeckHost` / `EgPopupDeckState` 等既有组件保留。
- **精简方案包**：仓库内 `simplify/EGUI-SIMPLIFY-@@EGUI_VERSION@@.zip`（应用脚本 `apply_egui_simplification.py` + `manifest.json` + `overlay/` + README）可一键把全部精简/改动应用到干净的上游 Miuix 0.9.5 快照；详见仓库 `simplify/README.md`。

## 4. 版本与重新发布（维护者）

EGUI 版本来自 `build-logic/src/main/kotlin/BuildConfig.kt` 的 `EGUI_SDK_VERSION`；Miuix 基线版本来自 `LIBRARY_VERSION`（当前 `@@MIUIX_VERSION@@`）。

```bash
# 1) 发布 7 个精简 Miuix 模块 + :egui 到本地仓库（各模块 build/repository/local 与 root build/repository/local）
./gradlew -Prelease \
  :miuix-core:publishAllPublicationsToLocalRepository \
  :miuix-squircle:publishAllPublicationsToLocalRepository \
  :miuix-material:publishAllPublicationsToLocalRepository \
  :miuix-icons-symbol:publishAllPublicationsToLocalRepository \
  :miuix-ui:publishAllPublicationsToLocalRepository \
  :miuix-blur:publishAllPublicationsToLocalRepository \
  :miuix-glass:publishAllPublicationsToLocalRepository \
  :egui:publishAllPublicationsToLocalRepository \
  --no-daemon --console=plain

# 2) 合并打包为 EGUI-<ver>-maven.zip（同时含 com/elegantgeek/egui 与 top/yukonga/miuix/kmp 的 0.9.5 Android 必要产物）
python3 tools/package_egui_maven.py
```

输出默认位于 `/home/user/egui-build/dist/EGUI-@@EGUI_VERSION@@-maven.zip`（可用 `--out <path>` 指定）。本包含有 `.md5` / `.sha1` / `.sha256` / `.sha512` 校验文件，便于宿主校验。

POM 元数据为 EGUI（Apache-2.0，https://github.com/ElegantGeek/egui）；随包 Miuix 产物的许可证为 Apache-2.0（https://github.com/compose-miuix-ui/miuix）。
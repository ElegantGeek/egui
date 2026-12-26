# EGUI — Elegant Geek UI

> Miuix 的固定上游硬分叉分支：在 Miuix 基线上做精简 + 增加 EGUI 自有能力——`EgPopupDeck` 牌堆、唯一底部悬浮玻璃导航栏 `EgNavigationBar`、两个纯 UI 面板（`EgEglcPanel` / `EgEgmPanel`）与固定主题色（`EgTheme`，默认绿 `#36D167`、7 套预设，无系统壁纸动态取色）。

EGUI 是 [Miuix](https://github.com/compose-miuix-ui/miuix)（Apache-2.0）的硬分叉，上游基线为 Miuix `0.9.5`（`v0.9.5-rc06`，commit `5c732e1`）。Miuix 源码保留原包名 `top.yukonga.miuix.*` 与许可声明；EGUI 新增 / 精简后的对外组件统一在 `:egui` 模块，包名 `com.elegantgeek.egui.ext`、公共 API 前缀 `Eg*`。

**0.8.0 是破坏性调整**：仓库只保留 SDK（Miuix 基线 + `:egui` + `egui-native`），Demo / 示例 app / Demo APK / Demo 构建配置与 i18n 工具已彻底移除（Demo 另行独立项目维护）；相对上游 Miuix 0.9.5 的全部精简 / 改动打包为一键可复用的精简方案包 `simplify/EGUI-SIMPLIFY-0.8.0.zip`；本地 Maven 包 `EGUI-0.8.0-maven.zip` 同时打包精简后的 `top.yukonga.miuix.kmp:*:0.9.5` 必要模块与 `com.elegantgeek.egui:egui:0.8.0`，接入方解压一个 Maven 仓库并声明单坐标即可解析全部依赖。本版本**不生成、不发布 APK**。

## 功能

- **单模块 EGUI SDK**：模块 `:egui`，artifact `com.elegantgeek.egui:egui:0.8.0`，包名 `com.elegantgeek.egui.ext`，公共 API 前缀 `Eg*`；组件按需 import，不拆分 egui-core / egui-popupdeck 等多模块。
- **固定主题色（0.8.0 迁入 `:egui`）**：`EgTheme` / `rememberEgThemeController` / `EgThemeColor` / `EgColorMode` / `egThemeColorAt(index)`。默认绿色 `#36D167`，共 7 套预设（Green / Blue / Purple / Yellow / Orange / Pink / Teal）；始终以显式 `keyColor` 种子派生配色，不再读取系统壁纸动态取色（`platformDynamicColors` 路径不可达）；亮 / 暗 / 跟随系统仍由 `MiuixTheme` 派生。
- **弹出式卡片牌堆（`EgPopupDeck`）**：多张叠放、弹入 / 沉底 / 浮回、顶部横条上拉等比放大铺满为完整全屏页（无横条、无收起按钮，返回键退出放大）、点空白直接收起、再次「新加」重新唤出、上滑关闭、横滑切卡（含历史恢复）。牌堆显示期间与底部悬浮导航栏同层。
- **唯一导航栏（`EgNavigationBar`）**：底部悬浮玻璃导航栏，参数白名单只有 `items` / `selectedIndex` / `onSelect` / `modifier` / `backdrop`，无样式 / 形状 / 高度 / 颜色 / 对齐 / 显示模式旋钮；选中色与指示器色固定跟随 `MiuixTheme.colorScheme.primary`；任何宽度都是同一条底部悬浮栏（最大宽度 480dp 居中 + 16dp 水平边距 + 系统栏 insets 适配），不切换侧栏 / 导轨。
- **纯 UI 面板**：`EgEglcPanel`（日志查看面板 UI）与 `EgEgmPanel`（EGM 状态面板 UI）。状态、回调与全部文案（`texts`）由宿主注入；组件不含日志 SDK、文件读写、网络、服务端 / 客户端、端口监听或工具调用实现。
- **`egui-native`（View 层 UI SDK）**：Elegant Geek UI 原生 View 框架（`com.elegantgeek.egui`，`Eg*`），保留源码、单元测试与文档；与 Compose `:egui` 独立，不被其依赖。
- **精简方案包**：`simplify/` 内含可读 overlay、manifest、一键应用脚本 `apply_egui_simplification.py` 与压缩包 `EGUI-SIMPLIFY-0.8.0.zip`，可把全部精简 / 改动应用到干净的上游 Miuix 0.9.5 快照，并由 `tools/check_egui_simplification.py` 与仓库互相校验。

## 模块与目录

- 技术栈：Kotlin 2.5.0 · Compose Multiplatform 1.13 · Miuix 0.9.5 · AGP 9.5.3 · JDK 21 · Android minSdk 26 / compileSdk·targetSdk 37。

| 模块 / 目录 | 说明 |
| --- | --- |
| `egui` | **唯一 EGUI SDK**（KMP library，Android 目标；`group = com.elegantgeek.egui`，artifact `egui`，版本 `0.8.0`；包名 / namespace `com.elegantgeek.egui.ext`）。包含牌堆 `EgPopupDeckHost` / `EgPopupDeckState` / `EgPopupCard` / `EgCardRow` / `LocalEgPopupDeck` / `rememberEgPopupDeckState` 及手势原语；导航栏 `EgNavigationBar` / `EgNavItem`；固定主题色 `EgTheme` / `rememberEgThemeController` / `EgThemeColor` / `EgColorMode` / `egThemeColorAt`；面板 `EgEglcPanel` / `EgEglcPanelState` / `EgEglcPanelStats` / `EgEglcLogEntry` / `EgEglcLogLevel` / `EgEglcPanelTexts` 与 `EgEgmPanel` / `EgEgmPanelState` / `EgEgmTool` / `EgEgmPanelTexts`；另有 `EgDeckTouchRouter`、`EgExpandGesture`、`EgPopupExpandScale`、`EgTokens`、`EgPopupDeckDebug` |
| `egui-native` | Elegant Geek UI 原生 View 框架（`com.elegantgeek.egui`，类前缀 `Eg*`，纯 Kotlin + 原生 View），保留源码、单元测试、docs 与 NOTICE；不属于 Compose SDK，不参与 Compose SDK Maven 打包 |
| `miuix-core` / `miuix-ui` / `miuix-preference` / `miuix-material` / `miuix-blur` / `miuix-glass` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-nav` / `miuix-window` | Miuix 源码（硬分叉基线，保持 `top.yukonga.miuix.*` / `Miuix*` 原命名；导航变体等按精简方案删减）。`:egui` 实际引用 `miuix-ui`（api）、`miuix-blur`、`miuix-glass`（implementation），Maven 包附带其 Android 传递闭包 7 个模块 |
| `build-logic` | Gradle 约定插件（AGP 9.5.3 / Kotlin 2.5.0 / Compose 1.13 / compileSdk·targetSdk 37 / minSdk 26 / JDK 21 toolchain）；`module.egui-publication` 为 EGUI SDK 专用发布约定；`BuildConfig.EGUI_SDK_VERSION = 0.8.0`、`LIBRARY_VERSION = 0.9.5` |
| `simplify/` | **上游精简方案包**：`README.md`、`manifest.json`（95 overlay / 20 deletions，基线 Miuix 0.9.5）、`apply_egui_simplification.py`、`overlay/**`、`EGUI-SIMPLIFY-0.8.0.zip` |
| `tools/` | `check_egui_simplification.py`（A–H 组：导航变体清零 / 唯一公开 API 与模块边界 / 参数锁定 / 固定主题色 / 纯 UI 面板 / 无 Demo 残留 / 精简包与仓库互相校验 / 文档 Skill 一致性）；`build_egui_simplify.py`（从上游快照重建 `simplify/` 与 zip）；`package_egui_maven.py`（打包自包含 Maven 仓库 zip）；`SDK-MAVEN-README.md`（zip 内说明模板） |
| `docs/` | 上游文档（参考用）；`docs/EGUI-SKILL.md` 为面向接入方 AI 的 EGUI SDK 0.8.0 使用手册（文档版本 `V1.5.1`） |

仓库不再包含任何 Demo / 示例 app 模块、Demo APK、i18n 工具或 APK 发布配置；`settings.gradle.kts` 仅 include 10 个 `miuix-*` + `:egui` + `:egui-native`。

## 接入与使用

### 1. 本地 Maven 仓库（推荐，自包含单坐标）

`EGUI-0.8.0-maven.zip` 同时包含 `com/elegantgeek/egui/**`（`egui` 根模块 + `egui-android`）与精简后的 `top/yukonga/miuix/kmp/*:0.9.5` 必要模块（Android 产物：`miuix-core`、`miuix-material`、`miuix-squircle`、`miuix-icons-symbol`、`miuix-ui`、`miuix-blur`、`miuix-glass`）：

```kotlin
// 解压 EGUI-0.8.0-maven.zip 到 /path/to/EGUI-0.8.0-maven
repositories {
    maven { url = uri("/path/to/EGUI-0.8.0-maven") }
    google()
    mavenCentral()
}

dependencies {
    implementation("com.elegantgeek.egui:egui:0.8.0")
}
```

- **单坐标消费**：KMP 根 `com.elegantgeek.egui:egui:0.8.0` 经 `.module` 的 `available-at` 自动解析到 `com.elegantgeek.egui:egui-android:0.8.0`；`egui-android` 的传递依赖 `top.yukonga.miuix.kmp:miuix-ui-android:0.9.5`、`miuix-blur-android:0.9.5`、`miuix-glass-android:0.9.5` 及其 `miuix-core` / `miuix-squircle` / `miuix-material` / `miuix-icons-symbol` 全部已在同一个本地仓库内，**无需 mavenLocal、无需手工发布 Miuix**。
- 第三方依赖（Compose foundation 1.13.0、AndroidX、Material Color Utilities、NavigationEvent 等）由宿主 `google()` / `mavenCentral()` 解析。
- 包内另附 `README-SDK.md` 说明坐标、传递依赖与重新发布方式。

### 2. 源码仓库发布 / 重新打包

```bash
# 发布 7 个精简 Miuix 模块 + :egui 到本地仓库（各模块 build/repository/local 与 root build/repository/local）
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

# 合并打包为 /home/user/egui-build/dist/EGUI-0.8.0-maven.zip（Miuix + EGUI 单一本地仓库）
python3 tools/package_egui_maven.py
```

`build-logic/src/main/kotlin/module.egui-publication.gradle.kts` 提供 `maven-publish`（无 signing、无云端凭据要求），POM 元数据为 EGUI（Apache-2.0、`https://github.com/ElegantGeek/egui`），不复用 Miuix 的 group / url / 签名配置。

### 3. Agent Skill / 接入开发文档

- [docs/EGUI-SKILL.md](docs/EGUI-SKILL.md)（`V1.5.1`）：接入方 AI 的 EGUI SDK 0.8.0 使用手册——Gradle 依赖（单坐标自包含仓库）、`EgTheme` 固定主题色、`EgPopupDeck` 接线、`EgNavigationBar` 唯一导航栏、`EgEglcPanel` / `EgEgmPanel` 纯 UI 面板、手势硬参数、常见坑与验收；可直接作为 Agent Skill `egui` 使用（仓库 `docs/EGUI-SKILL.md`、`.user_skills/egui/SKILL.md` 与本地开发文档三份逐字节一致）。

## 固定主题色（`EgTheme`）

```kotlin
import com.elegantgeek.egui.ext.EgColorMode
import com.elegantgeek.egui.ext.EgTheme
import com.elegantgeek.egui.ext.EgThemeColor
import com.elegantgeek.egui.ext.egThemeColorAt

@Composable
fun AppRoot(themeColorIndex: Int = 0, content: @Composable () -> Unit) {
    // EgThemeColor.All 顺序固定：Green / Blue / Purple / Yellow / Orange / Pink / Teal
    val color = egThemeColorAt(themeColorIndex) // 越界回退默认绿色 #36D167
    EgTheme(
        colorMode = EgColorMode.System,          // System / Light / Dark
        themeColor = EgThemeColor.All.first { it.color == color },
        content = content,
    )
}
```

- 7 套预设：Green `#36D167`（默认）、Blue `#3482FF`、Purple `#7C4DFF`、Yellow `#FFB21D`、Orange `#FF5722`、Pink `#E91E63`、Teal `#00BCD4`。
- 只需 `MiuixTheme` 时不传 `keyColor = null`；`EgTheme` / `rememberEgThemeController` 始终把 `themeColor.color` 作为显式 `keyColor` 传给 `ThemeController`，不走平台动态取色。
- 宿主已有 `MiuixTheme` 时可单独用 `rememberEgThemeController(colorMode, themeColor, isDark)` 传入 `MiuixTheme(controller = ...)`。

## 唯一导航栏 `EgNavigationBar`

- 签名：`EgNavigationBar(items: List<EgNavItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, backdrop: Backdrop? = null)`；条目模型 `EgNavItem(icon: ImageVector, label: String, contentDescription: String? = null)`。
- 参数白名单只允许上述 5 个；选中色 / 指示器固定 `MiuixTheme.colorScheme.primary`；任何宽度都保持底部悬浮栏（内部最大宽度 480dp 居中 + 16dp 水平边距 + 系统栏 insets 适配）。
- `backdrop` 是 miuix-blur `Backdrop?` 玻璃采样源：宿主用 `rememberLayerBackdrop` 记录页面层并加到内容上后传入；传 `null`（或运行时不支持着色器）回退 `surfaceContainer` 实底外观（用于牌堆同层这类无法采样的浮层）。
- 牌堆同层副本由宿主按固定规则渲染：牌堆浮层态（`egPopupDeck.isShowing && !egPopupDeck.isExpansionActive`）在 `EgPopupDeckHost` 之后挂同一条 `EgNavigationBar(backdrop = null)`；展开全屏期间隐藏，回到牌堆恢复。这是宿主规则，不是 SDK 设置项。

```kotlin
val items = remember {
    listOf(
        EgNavItem(icon = MiuixIcons.Symbol.HomeScreen.toImageVector(), label = "Home"),
        EgNavItem(icon = MiuixIcons.Symbol.AppSettings.toImageVector(), label = "Settings"),
    )
}
EgNavigationBar(
    items = items,
    selectedIndex = selectedPage,
    onSelect = { selectedPage = it },
    backdrop = backdrop, // rememberLayerBackdrop()；不传则实底回退
)
```

## 弹出式卡片牌堆 `EgPopupDeck`

Compose + Miuix 实现，核心公共 API：

- `rememberEgPopupDeckState()` / `LocalEgPopupDeck` / `EgPopupDeckHost(state, modifier, backdrop)`。
- `EgPopupDeckState`：`push(title, subtitle, rows: List<EgCardRow>, badge, cancelText, confirmText, onCancel, onConfirm): EgPopupCard`、`dismissTop()`、`dismissCard(id)`、`clear()`、`clearImmediately()`、`hide()`、`expandTop()`、`collapseExpanded()`、`handleBack()`、`goNext()`、`goPrevious()`；状态 `cards / count / isShowing / topCard / closedCount / forwardCount / canGoNext / canGoPrevious / expandedCard / isExpanded / isExpansionActive / hidden / expanded / canHandleBack`。
- `EgCardRow(title, subtitle, status, dotColor, statusColor)`；`EgPopupCard` 只能由 `push` 创建；`onCancel` / `onConfirm` 只写业务，宿主随后自动 `dismissCard(card.id)`。
- 行为要点：点击空白调 `hide()` 直接收起回宿主页（保留数据与顺序，再次 `push` 重新展开）；顶部横条上拉全程等比缩放预览 → 铺满后 260ms 渐显页面内容（旧文字先淡出，两阶段不重叠）；展开态返回键先收起回牌堆，再关顶卡；横滑切卡带提交事务账本（`EgEdgeCommitLedger`）、速度投影与恢复卡覆盖滑入；上滑关闭当前卡；调试用 `EgPopupDeckDebug`（默认静默）。
- 完整手势阈值、姿态函数与调用细节见 `docs/EGUI-SKILL.md`。

## 纯 UI 面板：`EgEglcPanel` / `EgEgmPanel`

- **`EgEglcPanel`**：`state: EgEglcPanelState`（`stats` / `entries` / `query` / `levelFilter` / `isLoading` / `isBusy` / `error` / `statusMessage` / `showClearConfirm`，纯派生 `visibleEntries`）、`texts: EgEglcPanelTexts`（26 字段，含 `levelLabels`）、回调 `onQueryChange / onLevelFilterChange / onRefresh / onExport / onClearRequest / onClearDismiss / onClearConfirm`。UI：统计卡、搜索 + 级别筛选、刷新 / 导出 / 清空（带确认弹窗）、状态 / 错误条、日志列表、加载 / 空态 / 无匹配态，宽屏 ≥600dp 两列。
- **`EgEgmPanel`**：`state: EgEgmPanelState`（`running / host / port / adbCommand / connectionHint / tools: List<EgEgmTool> / isLoading / isBusy / error / statusMessage / lastRefreshed`）、`texts: EgEgmPanelTexts`（16 字段）、回调 `onStart / onStop / onRefresh`。UI：运行状态卡 + 启停 / 刷新、监听地址 / 端口、ADB 转发命令与连接提示、工具列表（只读徽标 / 空态 / 加载态 / 错误条），宽屏并排。
- **纯 UI 边界**：两个面板都不含任何真实日志 SDK、文件读写、采集 / 查询 / 导出 / 清空、服务端 / 客户端、端口监听、工具调用、网络或启停实现；数据与动作全部由宿主经参数 / 回调接入，文案由宿主按当前语言全量注入（SDK 无内置文案 / i18n）。

## 精简方案包（`simplify/`）

`simplify/` 保留可读源文件与压缩包，可一键应用到干净的上游 Miuix 0.9.5 快照：

| 路径 | 说明 |
| --- | --- |
| `simplify/EGUI-SIMPLIFY-0.8.0.zip` | 可直接分发的一键压缩包（`README.md` + `manifest.json` + `apply_egui_simplification.py` + `overlay/**`，98 条目） |
| `simplify/apply_egui_simplification.py` | 独立一键脚本（Python 3 标准库），支持 `--dry-run` / `--verify` / `--force` / `--no-verify`，幂等可重复运行 |
| `simplify/manifest.json` | 基线信息（Miuix `0.9.5` / `v0.9.5-rc06`）、95 个 overlay 文件的 `sha256` / `baselineSha256`、20 个删除项 |
| `simplify/overlay/**` | 所有新增 / 修改文件的完整可读副本（Miuix 精简结果 + `:egui` + `:egui-native` + 根构建配置） |
| `simplify/README.md` | 上游基线、精简内容清单、一键应用用法、上游同步 SOP 与仓库互相校验说明 |

用法：

```bash
# 干净上游快照（如 git clone --branch v0.9.5-rc06 https://github.com/compose-miuix-ui/miuix.git）
python3 simplify/apply_egui_simplification.py /path/to/clean-miuix-0.9.5 --dry-run   # 预演
python3 simplify/apply_egui_simplification.py /path/to/clean-miuix-0.9.5              # 应用并自动校验
python3 simplify/apply_egui_simplification.py /path/to/clean-miuix-0.9.5 --verify     # 仅校验
python3 simplify/apply_egui_simplification.py /path/to/clean-miuix-0.9.5              # 幂等复跑：write=0 / delete=0，仍 PASS

# 从仓库 + 上游快照重建精简包（overlay / manifest / zip）
python3 tools/build_egui_simplify.py --upstream /path/to/clean-miuix-0.9.5
```

实测结果：在干净上游 `v0.9.5-rc06` 副本上首次应用 `write=95, delete=20, conflicts=0` 并 PASS；复跑 `write=0, delete=0, unchanged=115` 并 PASS；应用后的快照可直接通过 `:egui:assemble` 与 `:egui:testAndroidHostTest`。仓库侧运行 `python3 tools/check_egui_simplification.py` 会校验 `simplify/overlay/**` 与仓库对应文件逐字节一致、删除清单在仓库中不存在、zip 完整。

精简内容摘要（详见 `simplify/README.md`）：删除上游全部非 EGUI 导航变体及其测试（基础 / 悬浮导航、导轨、玻璃导航栏 / 导轨、指示器与 Rail 交互等），保留唯一 `EgNavigationBar` 与必要基础设施（`NavigationBarInsets`、`NavigationDragTarget.kt` 等）；`miuix-squircle` 平铺重构；`miuix-ui` / `miuix-preference` / `miuix-blur` / `miuix-glass` / `miuix-window` 的 fork 修复随包携带；`:egui` 以 `EgTheme` 锁定固定主题色（默认绿 `#36D167` + 7 套预设、显式 `keyColor`、无平台动态取色）；根构建配置改为只包含 Miuix 模块 + `:egui` + `:egui-native`。

## 校验与构建

```bash
export JAVA_HOME=/home/user/egui-build/jdk21
export GRADLE_USER_HOME=/home/user/egui-build/gradle-home
export ANDROID_HOME=/home/user/android-sdk
export ANDROID_SDK_ROOT=/home/user/android-sdk

# 1) 仓库 / 精简包 / 文档静态检查（A–H 组）
python3 tools/check_egui_simplification.py

# 2) 构建 SDK + 相关 miuix 模块 + 单测
./gradlew :egui:assemble :egui:testAndroidHostTest :egui-native:testDebugUnitTest \
  :miuix-core:assemble :miuix-ui:assemble :miuix-material:assemble :miuix-squircle:assemble \
  :miuix-icons-symbol:assemble :miuix-blur:assemble :miuix-glass:assemble \
  :miuix-ui:testAndroidHostTest :miuix-glass:testAndroidHostTest :miuix-icons-symbol:testAndroidHostTest \
  --no-daemon --console=plain

# 3) 本地 Maven 双打包（EGUI + Miuix 0.9.5 单一仓库）
python3 tools/package_egui_maven.py
```

`build-logic/src/main/kotlin/BuildConfig.kt` 中 `EGUI_SDK_VERSION = "0.8.0"`、`LIBRARY_VERSION = "0.9.5"`、`MIN_SDK = 26`、`COMPILE_SDK / TARGET_SDK = 37`。

## 破坏性变更（0.7.x → 0.8.0）

- **仓库只保留 SDK**：Demo / 示例 app / Demo APK / Demo 构建配置 / i18n 工具 / Demo 发布配置全部移除；`settings.gradle.kts` 不再 include Demo 模块；仓库不再有可启动 app 壳与 APK 发布流程。`egui-native` 独立保留。
- **固定主题色迁入 SDK**：原 Demo 内的固定主题色实现（7 套预设 + 默认绿 `#36D167`）迁入 `:egui`，对外统一为 `EgTheme` / `rememberEgThemeController` / `EgThemeColor` / `EgColorMode` / `egThemeColorAt`；宿主不再需要手写 `ThemeController` 预设代码。
- **Maven 包自包含**：`EGUI-0.8.0-maven.zip` 同时打包精简后的 `top.yukonga.miuix.kmp:*:0.9.5` 7 个必要模块（根元数据 + `-android` AAR）与 `com.elegantgeek.egui:egui:0.8.0`；接入方不再需要手工把 Miuix 模块发布到 mavenLocal。
- **新增精简方案包**：`simplify/EGUI-SIMPLIFY-0.8.0.zip` 与 `apply_egui_simplification.py` 一键复用全部相对上游 Miuix 0.9.5 的精简 / 改动；`tools/check_egui_simplification.py` 升级为与精简包互相校验。
- **`BuildConfig` 清理**：移除 Demo 专用的 `APPLICATION_NAME` / `APPLICATION_VERSION_NAME` / `APPLICATION_ID` / `APPLICATION_SHARED_ID` 与版本信息生成任务。
- **不再发布 APK**：本版本 Release 只提供 SDK 的 Maven zip、源码 zip、changelog、SHA256 校验单与精简方案 zip；Demo 后续由独立项目维护。

## 版本与发布

- 当前版本：`0.8.0`（`com.elegantgeek.egui:egui:0.8.0`；Miuix 基线 `0.9.5`；文档版本 `V1.5.1`）。
- Release 资产：`EGUI-0.8.0-maven.zip`（自包含本地 Maven 仓库：EGUI SDK + 精简 Miuix 0.9.5 必要模块）、`EGUI-0.8.0-src.zip`（源码包）、`EGUI-CHANGELOG-v0.8.0.md`、`EGUI-SHA256SUMS-v0.8.0.txt`、`EGUI-SIMPLIFY-0.8.0.zip`（精简方案包）；**不含 APK**。
- 仓库：<https://github.com/ElegantGeek/egui>，Release：<https://github.com/ElegantGeek/egui/releases/tag/v0.8.0>，最新 Release：<https://github.com/ElegantGeek/egui/releases/latest>。

## 许可证与来源

- 根 `LICENSE`：Apache License 2.0（Miuix 上游及本分叉）；各源文件保留原版权 / SPDX 头。
- `egui-native/NOTICE.md` 与 `egui-native/docs/`：Elegant Geek UI 来源说明与设计文档。
- 随包 Miuix 产物与源码来自 <https://github.com/compose-miuix-ui/miuix>（Apache-2.0），保留原 `top.yukonga.miuix.*` 命名与许可声明。
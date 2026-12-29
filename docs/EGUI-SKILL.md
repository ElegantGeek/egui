---
name: egui
description: "V1.23.1 · 在 Android / Compose Multiplatform 工程接入并使用 EGUI 插件层 SDK 0.24.1（com.elegantgeek.egui:egui:0.24.1）的 Eg* 组件：完整上游 Miuix 0.9.5 基线 + EGUI 插件层（只做加法、不改 Miuix 源码）；Gradle 依赖、EgTheme 主题色（7 预设 + System 跟随系统 + 亮暗/日夜/跟随系统）、默认液态玻璃底部导航栏 EgNavigationBar、Tab 转场 EgTabContent、EgPopupDeck 牌堆、EgEglcPanel / EgEgmPanel 纯 UI 面板、EgLanguage 中英文切换与配套 egui CLI（doctor/audit/scaffold/api）。触发词：EGUI、EGUI SDK、接入 EGUI、EgPopupDeck、EgNavigationBar、EgTabContent、EgNavItem、EgEglcPanel、EgEgmPanel、EgTheme、EgThemeColor、弹出卡片牌堆、EGLC 面板、EGM 面板、egui CLI。仅当涉及 EGUI SDK 的接入、使用、排障、验收或版本同步时使用；不用于改 SDK / Miuix 源码或发版打包（走 egr）、EGLC 日志（eglc）、EGM MCP（egm）。"
metadata:
  version: "1.23.1"
  category: "workflow"
  tags: "egui, sdk, android, compose, miuix, popupdeck, navigation, theme, cli"
  owner: "ElegantGeek"
---

# EGUI — 接入与使用 EGUI 插件层 SDK

职责边界：`:egui` 是建立在**完整上游 Miuix 0.9.5（同仓库 1:1 原样保存）**上的加法插件层；上游源码不改、公开 `Eg*` 组件与 CLI 是唯一接入面；仅 Android。宿主用 `egui` CLI 做机械校验，本文件做判断与接线规则。

## 速查键

- `V` = SDK 版本基线 `0.24.1`（坐标 `com.elegantgeek.egui:egui:0.24.1`，Release 资产 `EGUI-0.24.1-maven.zip`）；宿主版本不符先以 Release 实物与 `README.md` 为准，不凭 prompt 猜。
- `R` = 当前仓库根（含 `egui/`、`docs/EGUI-SKILL.md`、`tools/check_egui_architecture.py`、`tools/egui_cli.py`）。
- `A` = 环境：Kotlin 2.5.0 · Compose Multiplatform 1.13 · Miuix 0.9.5 · AGP 9.5.3 · JDK 21 · compileSdk/targetSdk 37 · minSdk 24；`miuix-blur` 要求 minSdk 33，宿主 minSdk < 33 必须 `tools:overrideLibrary="top.yukonga.miuix.kmp.blur"`，组合 EGK(≥26) 有效 minSdk 26。
- `H` = 宿主工程：模块、包名、主题入口、根 Composable、返回键接线、已有导航/页面。

## 配套 CLI（`egui`，在 PATH，源码 `R/tools/egui_cli.py`）

先跑 CLI 再读手册细节；退出码 0 通过（可有 WARN）、1 FAIL、2 用法/文件错误：

- `egui version`：打印当前 SDK / Skill 版本与仓库路径。
- `egui doctor`：核对 SDK/Skill 版本、架构检查、四份 Skill 副本一致性。
- `egui audit <宿主工程目录> [--json]`：扫描宿主依赖版本、`EgNavigationBar` 参数白名单、单底栏、`bottomBar`、`layerBackdrop`、`EgTabContent` 禁止包 Scaffold/底栏、`EgPopupDeckHost`、旧 API/ADB 字段残留；FAIL 必须修完。
- `egui scaffold <输出目录> --package <包名> [--force]`：生成标准 `EguiHostScaffold.kt` 宿主骨架（主题、单 Scaffold/底栏、layerBackdrop、EgTabContent、EgPopupDeckHost、返回键与「新加卡片」示例）。
- `egui api`：概览 `:egui` 公开声明（不替代源码核对）。

## 流程

1. **确认版本**：先 `egui version` / `egui doctor`，确认宿主依赖 `com.elegantgeek.egui:egui:0.24.1` 与 Skill 基线一致；不一致按 `R` 实物同步。出口：版本对齐。
2. **取现状**：读 `H` 的 Gradle / 主题入口 / 根 Composable / 页面与返回键；跑 `egui audit <H>`。出口：审计结果与缺口清单齐。
3. **加依赖**：解压 `EGUI-0.24.1-maven.zip` 到宿主本地目录，`repositories` 加 `maven { url = uri("<EGUI-0.24.1-maven>") }`，模块加 `implementation("com.elegantgeek.egui:egui:0.24.1")`；不要单独声明 Miuix（`MiuixIcons.Symbol.*` 需显式加 `miuix-icons-symbol:0.9.5` 编译期依赖）；minSdk < 33 加 `overrideLibrary`。出口：Gradle 配置通过。
4. **主题与语言**：根主题用 `EgTheme(colorMode = EgColorMode.System, themeColor = EgThemeColor.Default, language = EgLanguage.Chinese)`；亮暗 `EgThemeColor` 见下，7 套预设在 `EgThemeColor.All`，跟随系统主题色用 `EgThemeColor.System`（`WithSystem = All + System`，内部 `keyColor = null` 走 Miuix 平台动态取色，不支持的设备回退 Monet 调色板）；`EgColorMode.System / Light / Dark` 切换跟随系统 / 日间 / 夜间，状态变化即时生效；`EgTheme` 不自动改系统栏图标，宿主 `SideEffect` 按当前亮暗设置 `isAppearanceLightStatusBars / isAppearanceLightNavigationBars`；已有 `MiuixTheme` 时用 `rememberEgThemeController(colorMode, themeColor, isDark)`。默认绿 `#36D167`。出口：主题与状态栏图标接线完成。
5. **根级牌堆接线**：根级只建一次 `val deck = rememberEgPopupDeckState()`；`CompositionLocalProvider(LocalEgPopupDeck provides deck)`；根 `Box` 依次放页面、`EgPopupDeckHost(state = deck)` 最后铺满整屏、`BackHandler(enabled = deck.canHandleBack) { deck.handleBack() }`。**所有弹窗只走 `EgPopupDeck`，禁止使用 `GlassDialog` / `AlertDialog` 等其他弹窗**；牌堆打开时整屏只有牌堆一个层级。出口：根级接线与返回键生效。
6. **导航栏（上游薄封装）**：全应用只放一条 `Scaffold(bottomBar = { EgNavigationBar(items = navItems, selectedIndex = page, onSelect = { page = it }, backdrop = backdrop) })`；`EgNavigationBar` 直接映射 `EgNavItem → GlassNavigationItem` 调用上游 `GlassNavigationBar`（玻璃、指示器、拖拽、按压、insets、无障碍全部保持上游默认，不复制/不覆盖），EGUI 仅额外 `widthIn(max = 480.dp)` 居中 + 16dp 水平边距；参数白名单只有 `items / selectedIndex / onSelect / modifier / backdrop`，不得传样式/高度/颜色参数。`backdrop`：`isRuntimeShaderSupported()` 时用 `rememberLayerBackdrop()`，否则 `null` 走 `surfaceContainer` 实底；`Modifier.layerBackdrop(backdrop)` 只挂 `Scaffold` content 内层 Box，**不得包住 `bottomBar` / `EgNavigationBar` / `EgPopupDeckHost`**，验收 `adb logcat -d | grep -c "Skipping backdrop self-sampling"` 为 0。不得在牌堆层 / `EgPopupDeckHost` 之后渲染任何 `EgNavigationBar` 副本（禁止同层导航栏副本规则）。出口：单底栏、真实模糊。
7. **Tab 内容转场**：底部导航索引变化时页面主体必须用 `EgTabContent(selectedIndex = selectedTab) { tab -> when (tab) { 0 -> PageA(); 1 -> PageB(); else -> PageC() } }` 包裹，**禁止裸 `when (selectedTab)` 直切**；`EgTabContent` 只包 `Scaffold` content 内页面主体，**禁止包 Scaffold / EgNavigationBar**，底栏固定不参与转场。0.24.1 实现：`visited` + `key(pageIndex)` 常驻页面缓存（切回不销毁重建、保留状态）；转场只在 `graphicsLayer` 求值（`translationX` / `scaleX` / `scaleY`；`egTabEnterTranslationX` / `egTabExitTranslationX` / `egTabEnterScaleAt` / `egTabExitScaleAt`，`TransformOrigin.Center`），300ms `CubicBezierEasing(0.2,0,0,1)`，新页整页宽滑入 0.98→1、旧页反向 1/4 屏宽视差 1→0.96；外层与每页双层 `MiuixTheme.colorScheme.background` 不透明底 + `zIndex`，非活跃/转场页 `hideFromAccessibility` 移出屏外；无淡变、无黑闪、无重影、无布局型转场。需要进入刷新用页面内 `LaunchedEffect`。出口：切页走缓存 + graphicsLayer 转场且底栏固定。
8. **弹卡与状态机**：宿主页面只放一个「新加卡片」按钮调 `deck.push(title, subtitle, rows = listOf(EgCardRow(...)), badge, cancelText, confirmText, onCancel, onConfirm)`；**禁止宿主加关闭最上 / 全部关闭等按钮**。关闭 API `dismissTop()` / `dismissCard(id)` / `clear()` / `clearImmediately()` 均已 `internal` 收口，宿主不得调用；关闭由顶卡左上角 macOS 红色 × 交通灯 / 底部 Cancel·Confirm / 返回键执行。`hide()` / `expandTop()` / `collapseExpanded()` / `handleBack()` / `goNext()` / `goPrevious()` 公开；关闭永久移出、绝不恢复；活跃牌堆循环队列（右滑顶卡沉底、左滑底卡升顶，单张双向 boundary）；全部销毁后整副牌堆重置 `nextId=1`。卡片竖版比例 `PopupCardAspectRatio = 0.70f`（外层 `aspectRatio(...)`；`Card(insideMargin = PaddingValues(16.dp))` 保证卡片内容留白），正文 `verticalScroll` 滚动，标题与底部按钮固定；**上滑只滚卡内正文**，无整卡上滑 / 滑动排队 / 上滑关闭。出口：弹卡、切卡、关闭、返回、空白收起都走通。
9. **牌堆视觉与动效**：顶部左侧 1:1 macOS 交通灯（`PopupWindowBarHeight = 42.dp`、`PopupTrafficLightSize = 16.dp`、`PopupTrafficLightHitSize = 28.dp`，红 `#FF5F57` × 关闭 / 黄 `#FEBC2E` − 最小化隐藏 / 绿 `#28C840` + 放大，背景/预览卡置灰 `#C8C8CC`）。放大：`folmeSpring(ExpandSpringDamping = 0.74f, response 0.36)`，`ExpandFrameComplete = 0.92f` 外框纯 `surfaceContainer` 等比铺满锁定满屏，`openCardAlpha` 0.05→0.17 淡出卡内容、`openPageAlpha` 0.92→1.0 淡入全屏页，过冲 1–2% 回落 Q 弹（旧 `contentBlendAlpha` 仅作兼容保留，Host 不再使用）；收起：`CollapseSpringDamping = 0.92f / response 0.58f`，`CollapseShrinkStart = 0.72f` 前外框保持满屏，`collapsePageAlpha` 0.90→0.72 淡出页面后再缩回，`collapseCardAlpha` 0.14→0.04 仅近原卡大小淡入卡内容；关闭卡片 `POPUP_EXIT_MS = 240` 缩至下一张卡 depth1 姿态（0.935 / +5dp / 24dp）淡出融入下一张卡；左滑覆盖式拉回（顶卡冻结，`LayerEdgePreview = 140f`、`historySpringEase`、`historyX` 滑入覆盖）；展开层全屏内容 `drawWithContent + clipPath` 裁剪。出口：三色按钮、放大/收起/关闭、左滑拉回观感正确。
10. **纯 UI 面板**：`EgEglcPanel(state, texts = null, ...)`（22 字段 `EgEglcPanelTexts`）与 `EgEgmPanel(state, texts = null, onStart, onStop, onRefresh)`；`texts == null` 默认按 `LocalEgLanguage` 取 `EgStrings` 内置中英文，也可传自定义。`EgEgmPanelState` 14 字段：`running / host / port / tools / isLoading / isBusy / error / statusMessage / lastRefreshed` 等，**不含任何 ADB 转发相关字段 / 展示**；两面板纯 UI 无 IO/网络/进程，数据状态宿主注入、动作回调上抛。出口：面板纯展示接线完成。
11. **内置中英文**：`EgLanguage.Chinese / English`、`LocalEgLanguage`、`EgLanguageProvider(language)`、`EgStrings`（cancel/confirm、eglcPanelTexts / egmPanelTexts）；`EgTheme(language = ...)` 可直接设语言；卡片 `cancelText / confirmText` 留空自动用内置中英文。出口：中英文切换即时生效。
12. **验收与发布**：跑 `egui audit <H>`（必须 PASS 无 FAIL）、`egui doctor`（仓库侧）、`python3 tools/check_egui_architecture.py`、`egs-lint`、`./gradlew :egui:assemble :egui:testAndroidHostTest --no-daemon --console=plain`；UI 核对：底栏真实玻璃模糊、单层、Tab 转场无淡变/黑闪/重影、牌堆卡关闭/放大/左滑/三色按钮、主题 7+跟随系统/日夜切换、中英文切换；`egui` CLI 不能替代真机验收。改 SDK 发版走 `egr` / GitHub Release 4 资产并同步四份 Skill + 飞书。出口：验收清单全过或列明未测项。

## 公共 API 速查

| 符号 | 签名 / 要点 |
| --- | --- |
| `EgEdgeTargetKind` | `enum class EgEdgeTargetKind`：`NONE / STACK_PREVIOUS / HISTORY_RESTORE`，公开边缘手势目标类型 |
| `EgThemeColor` | `enum class EgThemeColor(val color: Color)`：`Green(0xFF36D167)`（`Default`）/ `Blue` / `Purple` / `Yellow` / `Orange` / `Pink` / `Teal` 7 固定预设 + `System(Color.Unspecified)` 跟随系统主题色；`All` 7 预设、`WithSystem = All + System` |
| `EgColorMode` | `System / Light / Dark`：跟随系统 / 日间 / 夜间，分别映射 `MonetSystem / MonetLight / MonetDark` |
| `EgTheme` | `@Composable fun EgTheme(colorMode = System, themeColor = Default, isDark = null, textStyles = MiuixTheme.textStyles, language = null, content)`；`rememberEgThemeController(...)` 返回 controller |
| `EgNavigationBar` | 5 参数 `items: List<EgNavItem>, selectedIndex: Int, onSelect: (Int)->Unit, modifier: Modifier = Modifier, backdrop: Backdrop? = null`；上游 `GlassNavigationBar` 薄封装，仅最大宽度 480dp + 16dp 边距 |
| `EgNavItem` | `@Immutable data class EgNavItem(icon: ImageVector, label: String, contentDescription: String? = null)` |
| `EgTabContent` | `@Composable fun EgTabContent(selectedIndex: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit)`；常驻缓存 + `graphicsLayer` 转场（300ms / 0.98→1 / 1→0.96 / 旧页 1/4 屏宽视差）+ 稳定 `semantics { hideFromAccessibility() }` 隐藏（每页 wrapper 结构恒定，`.focusProperties { canFocus = semanticsActive }`） |
| `EgPopupDeckState` | `push(...)` 唯一创建入口；公开 `hide / expandTop / collapseExpanded / handleBack / goNext / goPrevious / canGoPrevious / canGoNext / canHandleBack`；`dismissTop()` / `dismissCard(id)` / `clear()` / `clearImmediately()` 为 `internal`；`onEvent` 审计回调 |
| `EgPopupDeckHost` | `@Composable fun EgPopupDeckHost(state, modifier = Modifier, backdrop = null)`；根级最后铺满整屏，禁止在其后叠导航栏 |
| `EgCardRow` | `EgCardRow(title, subtitle, status, dotColor, statusColor)`，作为 `push(rows = listOf(...))` 的内容行 |
| `EgEglcPanel` | `EgEglcPanel(state: EgEglcPanelState, texts: EgEglcPanelTexts? = null, onQueryChange, onLevelFilterChange, onRefresh, onExport, onClearRequest, modifier)` 纯 UI 日志面板；日志列表用有界高度 `LazyColumn`（`EgEglcLogListMaxHeight = 420.dp`、`heightIn(max)`、稳定 `key = { it.id }`、`derivedStateOf` 过滤缓存）懒加载，禁止普通 `Column` 全量渲染 |
| `EgEgmPanel` | `EgEgmPanel(state: EgEgmPanelState, texts: EgEgmPanelTexts? = null, onStart, onStop, onRefresh)` 纯 UI 状态面板；`EgEgmPanelTexts` 14 字段；`EgEgmPanelState` 无 ADB 字段 |
| `EgLanguage` / `EgStrings` | `EgLanguage.Chinese / English`、`LocalEgLanguage`、`EgLanguageProvider`；`EgStrings.cancel/confirm/eglcPanelTexts/egmPanelTexts` 内置中英文 |

## 常量与默认值

| 项 | 值 |
| --- | --- |
| 牌堆尺寸/圆角 | `PopupCardAspectRatio = 0.70f`（宽/高卡牌比例）、`PopupCorner = 28.dp`、`PopupButtonHeight = 50.dp` |
| macOS 交通灯 | `PopupWindowBarHeight = 42.dp`、`PopupTrafficLightSize = 16.dp`、`PopupTrafficLightHitSize = 28.dp`；红 `#FF5F57` / 黄 `#FEBC2E` / 绿 `#28C840`；置灰 `#C8C8CC` |
| 牌堆展开/收起 | `ExpandSpringDamping = 0.74f` / response 0.36；`CollapseSpringDamping = 0.92f` / response 0.58；`ExpandFrameComplete = 0.92f`；`CollapseShrinkStart = 0.72f`；`openCardAlpha` 0.05→0.17；`openPageAlpha` 0.92→1.0；`collapsePageAlpha` 0.90→0.72；`collapseCardAlpha` 0.14→0.04 |
| 牌堆进出/切卡 | `POPUP_ENTER_MS = 320`、`POPUP_EXIT_MS = 240`（关闭缩至 depth1 0.935 / +5dp / 24dp 淡出）；左滑 `LayerEdgePreview = 140f`、`historySpringEase`、`historyX` 覆盖拉回；关闭永久移出，单张 boundary |
| Tab 转场 | `EgTabTransitionDurationMs = 300`、`EgTabExitParallaxFraction = 0.25f`、`EgTabExitScale = 0.96f`、`EgTabEnterStartScale = 0.98f`；`graphicsLayer` + `hideFromAccessibility` |
| 主题 | 默认绿 `#36D167`；7 预设 + `EgThemeColor.System` 跟随系统主题色；`EgColorMode.System/Light/Dark` 日夜切换 |
| 面板 | `EgEglcPanelTexts` 22 字段 / `EgEgmPanelTexts` 14 字段；`EgEglcPanel` 日志列表有界高度 `LazyColumn` 懒加载（`EgEglcLogListMaxHeight = 420.dp`、`key = { it.id }`）；`EgEgmPanel` 不展示 ADB 转发；纯 UI 无 IO |

## 常见坑（当前版本）

| 现象 | 根因 | 处理 |
| --- | --- | --- |
| 切 Tab 卡顿 / 长帧 / 密集点击闪退 | 旧版 `EgTabContent` 用 `AnimatedContent` 销毁重建整页 + 双页布局型转场触发无障碍事件风暴 | 0.22.0 起常驻页面缓存 + `graphicsLayer` 转场 + `hideFromAccessibility`；升级 0.24.1 并跑 `egui audit` |
| 底栏玻璃缺失、透字、被裁剪 | `layerBackdrop` 包住 `bottomBar`/`EgNavigationBar` 或牌堆层；`backdrop` 传 null | `layerBackdrop` 只挂 scaffold content 内层 Box；`isRuntimeShaderSupported()` 为 true 用 `rememberLayerBackdrop()` |
| 出现两份底栏 / 底栏跟着切页平移 | 把 `Scaffold`/`EgNavigationBar` 包进 `EgTabContent`，或每页各自带底栏 | 单 `Scaffold(bottomBar)`，底栏固定不参与转场，`EgTabContent` 只包页面主体 |
| 牌堆打开时底栏仍叠在下面 | 在 `EgPopupDeckHost` 之后再渲染 `EgNavigationBar` 同层副本 | 全应用单条 `Scaffold(bottomBar)`，`EgPopupDeckHost` 置根 Box 最后铺满整屏，牌堆打开时整屏只有牌堆 |
| 宿主页面出现「关闭最上 / 全部关闭」 | 旧版关闭 API 公开或宿主自加按钮 | 宿主只留一个「新加卡片」按钮调 `push`；`dismissTop()` 等 internal 不可调用，关闭由红色 × / Cancel / 返回键完成 |
| 上滑关闭卡片 / 整卡上滑 / 卡内不能滚 | 旧版上滑队列 / 上滑关闭 | 已删除整卡上滑，上滑只滚卡内正文（`verticalScroll`），卡比例 0.70，标题/按钮固定；无 `EgQueueSwipe` |
| 左侧拉回动画像推出去 / 闪跳 | 旧版左滑跟卡推走或居中上移 | 顶卡冻结，底部活跃卡从屏外覆盖拉回（`LayerEdgePreview=140f`、`historySpringEase`、`historyX`），右滑才推走 |
| 放大闪屏 / 巨大裁切字 / 收起跳变 | 旧版卡内容随外框一直放大且全屏页提前叠入 / 收起切卡内容过早 | 0.20.2 起 `openCardAlpha` 先淡卡内容、外框按 `ExpandFrameComplete=0.92` 纯表面铺满锁满屏、`openPageAlpha` 再淡页面；收起 `CollapseShrinkStart=0.72` 保持满屏→`collapsePageAlpha` 淡页面→缩回→`collapseCardAlpha` 淡卡内容 |
| 面板出现 ADB 转发 / 字段缺失 | 旧版 `EgEgmPanel` 曾含 ADB 转发字段 | 0.21.0 起已移除 `adbCommand` / `connectionHint` / `adbSectionTitle` / `adbEmptyText`，`EgEgmPanelTexts` 14 字段 |
| 主题只有固定绿 / 不能跟随系统 / 无日夜切换 | 旧版只暴露固定预设 | `EgThemeColor.All` 7 色 + `EgThemeColor.System` 跟随系统主题色；`EgColorMode.System/Light/Dark` 日夜/跟随系统切换；`EgTheme` 参数变化即时重组 |
| 宿主 minSdk < 33 构建失败 | `miuix-blur` AAR minSdk 33 | Manifest 加 `<uses-sdk tools:overrideLibrary="top.yukonga.miuix.kmp.blur" />` |
| 想用 Miuix 原生导航 / 怀疑上游被改 | 上游 0.9.5 完整保留，仅既有 `miuix-ui/build.gradle.kts` 移除 baselineprofile 适配 | 原生 `NavigationBar` / `GlassNavigationBar` 可直接用；`EgNavigationBar` 本身就是上游 `GlassNavigationBar` 薄封装，禁止复制改写上游内部 |

## 验收命令（在仓库根）

```bash
egui version
egui doctor
python3 tools/check_egui_architecture.py
egs-lint <SKILL.md 路径>
./gradlew :egui:assemble :egui:testAndroidHostTest --no-daemon --console=plain
egui audit <宿主工程目录>
```

宿主页面模板：

```kotlin
@Composable
fun HostScreen() {
    val deck = rememberEgPopupDeckState()
    EgTheme(colorMode = EgColorMode.System, themeColor = EgThemeColor.Default, language = EgLanguage.Chinese) {
        CompositionLocalProvider(LocalEgPopupDeck provides deck) {
            val backdrop = if (isRuntimeShaderSupported()) rememberLayerBackdrop() else null
            var page by remember { mutableIntStateOf(0) }
            Scaffold(
                bottomBar = {
                    EgNavigationBar(navItems, selectedIndex = page, onSelect = { page = it }, backdrop = backdrop)
                },
            ) { inner ->
                Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
                    EgTabContent(selectedIndex = page) { tab ->
                        when (tab) { 0 -> PageA(inner); 1 -> PageB(inner); else -> PageC(inner) }
                    }
                }
            }
            EgPopupDeckHost(state = deck)
            BackHandler(enabled = deck.canHandleBack) { deck.handleBack() }
        }
    }
}
```

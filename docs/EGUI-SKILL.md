---
name: egui
description: "V1.21.0 · 在 Android / Compose Multiplatform 工程接入并使用 EGUI 插件层 SDK 0.22.0（com.elegantgeek.egui:egui:0.22.0）的 Eg* 组件：完整上游 Miuix 0.9.5 基线 + EGUI 插件层（只做加法、不改 Miuix 源码）；Gradle 依赖（自包含 Maven 仓库单坐标）、EgTheme 固定绿色主题（#36D167，7 套预设）、默认液态玻璃底部悬浮导航栏 EgNavigationBar、Tab 页面转场 EgTabContent、EgPopupDeck 牌堆、EgEglcPanel / EgEgmPanel 纯 UI 面板接入与排障、宿主页面装配与版式基线（只放一个「新加卡片」按钮，关闭 API 收口为 internal；内置 EgLanguage 中英文切换与默认中英文文案；所有弹窗只走 EgPopupDeck）。触发词：EGUI、EGUI SDK、接入 EGUI、EgPopupDeck、EgNavigationBar、EgTabContent、EgNavItem、EgEglcPanel、EgEgmPanel、EgTheme、EgThemeColor、弹出卡片牌堆、EGLC 面板、EGM 面板。仅当涉及 EGUI SDK 的接入、使用、排障或版本同步时使用；不用于改 SDK / Miuix 源码或发版打包（走 egr）、EGLC 日志（eglc）、EGM MCP（egm）。"
metadata:
  version: "1.21.0"
  category: "workflow"
  tags: "egui, sdk, android, compose, miuix, popupdeck, navigation, panel, theme"
  owner: "ElegantGeek"
---

# EGUI — 接入与使用 EGUI 插件层 SDK

职责边界：这是 EGUI 插件层 SDK 的接入与使用手册。EGUI 固定以**完整上游 Miuix 0.9.5** 为基线（同仓库原封不动保存，只做加法，不改 Miuix 源码/组件/测试），在同一仓库里以独立的 `:egui` 模块提供插件式上层组件：`EgPopupDeck` 牌堆、固定主题色 `EgTheme`（默认绿色 `#36D167`，7 套预设，不走系统壁纸动态取色）、默认液态玻璃底部悬浮导航栏 `EgNavigationBar`、Tab 页面转场 `EgTabContent`、纯 UI 面板 `EgEglcPanel` / `EgEgmPanel`，以及原有 `Eg*` 手势与展开原语（`com.elegantgeek.egui.ext`，`com.elegantgeek.egui:egui:0.22.0`）。按 SDK 实际公共 API 在宿主工程完成依赖、主题色、接线、弹卡、导航栏、面板、文案与排障；仅 Android 目标。SDK 里有什么就对接什么，API 或行为异常以 SDK 源码与实物为准。

## 键

- `H` = 宿主工程根；未给先问或读上下文，缺省用占位，不猜。
- `R` = EGUI 源码仓库根（`https://github.com/ElegantGeek/egui`，本地 clone 则用本地路径）；查 EGUI SDK 读 `R/README.md`、`R/docs/EGUI-SKILL.md` 与 `R/egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/`；查上游 Miuix 源码读同仓库 `R/miuix-*/`（与上游 0.9.5 逐文件一致）。
- `V` = SDK 版本，基线 `0.22.0`；宿主 / prompt / `R` 出现其他版本号或冲突 → 以 `R` 的 `README.md` 与 Release 实物为准，先同步本 skill 再执行，不按 prompt 直接改坐标。
- `A` = 「宿主页面装配」契约：捕获层边界 / 内容全高 + `innerPadding` 用法 / `Card insideMargin` / 系统栏图标 / minSdk `overrideLibrary` + `backdrop` 门控。

## 事实快照（EGUI 插件层 SDK 0.22.0）

- 架构：同一仓库 = **完整上游 Miuix 0.9.5 基线**（10 个 `miuix-*` 模块，`top.yukonga.miuix.*` / `Miuix*` / `miuix-*` 原命名、原功能，含上游 `NavigationBar` / `NavigationRail` / `GlassNavigationBar` / `GlassNavigationRail` 等全部组件与测试；上游完整性校验见 `R/tools/miuix-upstream-0.9.5.sha256`） + 独立 **EGUI 插件层** `:egui`（`com.elegantgeek.egui.*` / `Eg*`，只做加法，不改不删 Miuix）。仓库只含这 10 个 `miuix-*` 与 `:egui`，无其它模块 / Demo / APK；公开顶层类型与函数统一 Eg 前缀（含 `EgEdgeTargetKind`）。
- 坐标：`com.elegantgeek.egui:egui:0.22.0`（KMP 根；Gradle 经 `.module` 的 `available-at` 解析到 `egui-android:0.22.0`，含 `-sources.jar`）。
- 获取与仓库形态：GitHub Release <https://github.com/ElegantGeek/egui/releases/tag/v0.22.0> 或 `EGUI-0.22.0-maven.zip`。**该 zip 是自包含本地 Maven 仓库**：同时包含 `com/elegantgeek/egui/**`（`egui` + `egui-android`）与**完整上游 Miuix 0.9.5** 的 7 个必要模块（`miuix-core` / `miuix-material` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-ui` / `miuix-blur` / `miuix-glass` 的根元数据 + `-android` AAR，未经任何删改）。解压一个目录、宿主只配该本地仓库 + 声明单坐标即可解析全部依赖，**不需要 mavenLocal，不需要手工发布 Miuix**。源码仓重新打包 / 发布走 egr（见 `R/README.md`）。
- 传递依赖：`top.yukonga.miuix.kmp:miuix-ui:0.9.5`（api）、`miuix-blur:0.9.5`（api，暴露 `Backdrop` 等公开类型）、`miuix-glass:0.9.5`（api，完整上游玻璃组件可直接使用）、`org.jetbrains.compose.foundation:foundation:1.13.0`、`kotlin-stdlib:2.5.0`；经 `miuix-ui-android` / `miuix-blur-android` / `miuix-glass-android` 传递出 `miuix-core-android` / `miuix-squircle-android` / `miuix-material-android` / `miuix-icons-symbol-android`。这些 `0.9.5` 坐标全部在 0.22.0 的 maven zip 内；宿主 `dependencies` 只声明 EGUI 坐标、不改 Miuix 版本；宿主自己代码用 `MiuixIcons.Symbol.*` 时仍需显式加 `implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5")`（编译期，原因见坑表）。
- 仓库形态：只交付 SDK；EGUI 插件层只在 `:egui` 做加法，不向 `miuix-*` 写入任何代码或改上游公开 API。
- 环境：Kotlin 2.5.0 · Compose Multiplatform 1.13 · Miuix 0.9.5 · AGP 9.5.3 · JDK 21 · compileSdk·targetSdk 37；SDK `minSdk 24`，`miuix-blur` AAR 声明 minSdk 33 → 宿主 minSdk < 33 按 `A`；与 EGK 4.0.0（要求 ≥ 26）组合时有效基线 = minSdk 26 + overrideLibrary；仅 Android。
- 主题色：EGUI 固定预设色，默认绿 `#36D167`；7 套预设：Green `#36D167` / Blue `#3482FF` / Purple `#7C4DFF` / Yellow `#FFB21D` / Orange `#FF5722` / Pink `#E91E63` / Teal `#00BCD4`。始终显式 `keyColor = themeColor.color`，不读系统壁纸动态取色（`platformDynamicColors` 不可达）；插件式覆盖内部调用 `MiuixTheme(controller = ...)`，不改 Miuix 源码；API 见速查表。
- 默认导航栏：`EgNavigationBar(items, selectedIndex, onSelect, modifier, backdrop)` + `EgNavItem`，是上游 Miuix `GlassNavigationBar` 的**薄封装**（直接调用 `GlassNavigationBar(items = GlassNavigationItem(...))`，玻璃材质、指示器、拖拽、按压反馈、insets、无障碍全部走上游默认，不复制上游实现、不覆盖颜色 / 材质 / 形状）；EGUI 只额外做最大宽度 480dp 居中 + 16dp 水平边距；`backdrop` 传 `rememberLayerBackdrop` 采样页面层呈玻璃、`null` 走上游 `surfaceContainer` 实底回退；上游 Miuix 原生导航组件完整保留、互不冲突，宿主默认用 `EgNavigationBar`。导航栏 `selectedIndex` 变化时，页面主体必须用 `EgTabContent(selectedIndex = selectedTab) { when (it) { … } }` 包裹（EGUI 默认 Tab 转场 0.22.0：常驻页面缓存 + `graphicsLayer` 整页平移 + 旧页 1/4 屏宽反向视差 + 缩放退后，300ms `CubicBezierEasing(0.2,0,0,1)`，双层 `MiuixTheme.colorScheme.background` 不透明底 + `zIndex` + `clearAndSetSemantics` 语义隔离，无淡变、无黑闪、无重影、无布局型转场），禁止裸 `when (selectedTab)` 直接瞬切页面；`EgNavigationBar` 固定在 `Scaffold(bottomBar = …)`，不参与转场。
- 内置中英文：`EgLanguage.Chinese / English` + `LocalEgLanguage` + `EgLanguageProvider(language)`；`EgTheme(language = ...)` 可直接提供语言（默认跟随外层/中文）；`EgStrings` 提供 `cancel/confirm` 与 `eglcPanelTexts/egmPanelTexts` 中英文内置文案；面板 `texts` 可省略（默认按 LocalEgLanguage 取内置文案），可传自定义覆盖。
- 固定主题色（SDK 内置）：`EgTheme` 默认绿色 `#36D167`、7 套预设，不走系统壁纸取色；Skill 只要求宿主接入 `EgTheme`，不重复展开内部配色细节。
- 弹窗唯一规范：所有弹窗 / 对话框 UI 默认且必须走 `EgPopupDeck` 排队；SDK 自身只提供这一种弹窗组件，`GlassDialog / AlertDialog / BasicAlertDialog / 系统 Dialog` 均禁止；`EgEglcPanel` 清空确认不再内置弹窗，改为 `onClearRequest` 回调由宿主 `push` 排队卡。
- macOS 交通灯控制按钮（0.22.0）：**顶部小横条已彻底删除**（无视觉横条、无 44dp 触控留白、无 `PopupHandle*` token、无 `EgDeckTouchZone.HANDLE` / `EgDeckGeometry.handle`）。`EgPopupCardSurface` 顶部 `PopupWindowBarHeight = 42.dp` 窗口栏左侧 1:1 复刻 macOS 交通灯：`EgPopupTrafficLights` + `EgTrafficLightButton`（Canvas 自绘）水平排列三个 16dp 圆点——红 `#FF5F57` ×（关闭卡片）、黄 `#FEBC2E` −（最小化）、绿 `#28C840` +（放大）；圆点 `PopupTrafficLightSize = 16.dp`、触控盒子 `PopupTrafficLightHitSize = 28.dp`、左内边距 12dp、圆心间距 28dp，0.7dp 半透明描边，深色半透明符号常显（圆头 1.3dp）。活动顶卡彩色可点；背景堆叠卡 / 左滑拉回预览卡置灰 `#C8C8CC` 不可点（macOS 非活动窗口语义）。行为：红 × = `card.onCancel()` + `dismissCard(card.id)` 永久关闭；黄 − = 终结待提交横滑、重置展开/渐显动画后 `state.hide()` 隐藏整副牌堆并保留数据；绿 + = 终结待提交横滑后 `state.expandTop()`：从顶卡姿态 `p=0` 走 Miuix `folmeSpring(ExpandSpringDamping = 0.74f, ExpandSpringResponse = 0.36f)` 弹性等比放大到满屏 `p=1`（轻微过冲 + 全屏内容 ~1–2% 回落 Q 弹）；显隐走方向性透明度（不再双内容互补叠影）：展开 `openCardAlpha`（0.05→0.17）先淡出缩放态卡内容，外框按 `ExpandFrameComplete = 0.92f` 以纯 `surfaceContainer` 表面等比放大铺满宿主并锁定满屏（无巨大裁切文字；弹簧过冲 / 回摆只驱动全屏内容 ~1–2% 放大回落 Q 弹，不露边闪屏），随后 `openPageAlpha`（0.92→1.0）淡入正常字号页面；打开首帧先写 `releaseStart=0` 再挂载展开层保证严格从牌堆顶卡姿态起步；收起 `CollapseShrinkStart = 0.72f`：`p >= 0.72` 外框保持满屏，`collapsePageAlpha`（0.90→0.72）先把页面淡成纯表面，随后外框缩回原卡，`collapseCardAlpha`（0.14→0.04）仅在外框接近原卡大小时淡入卡内容，无巨大裁切字、无末帧跳变；`reveal` 并行启动 260ms 只作交互门槛；`contentDescription` 按 `LocalEgLanguage` 为「关闭卡片 / Close card」「最小化 / Minimize」「放大 / Expand」。
- 上滑 = 滚动卡片正文（0.22.0）：**彻底删除整卡上滑 / 滑动排队 / 上滑关闭**（`EgQueueSwipe` 与 Router 的 `onQueue*` / `queueThresholdPx` / `queueCommitted` 已全部删除）；卡身纵向滑动永不认领、永不消费，全部放行给卡片内部 `verticalScroll` 滚动 rows，上滑绝不移动整卡、绝不切换队列、绝不关闭卡片。牌堆卡片为竖版卡牌比例：`EgTokens.PopupCardAspectRatio = 0.70f`（宽/高，扑克牌比例），外层 `.fillMaxWidth(0.94f).widthIn(max = 420.dp).aspectRatio(EgTokens.PopupCardAspectRatio)`，`Card` 用 `fillMaxHeight()`；正文行 `Column` 为 `weight(1f) + verticalScroll(rememberScrollState(), enabled = interactive)`，标题固定在卡顶、Cancel / Confirm 固定在卡底；rows 多时在卡片内上下滚动。
- 命名边界：Miuix 原组件保持 `top.yukonga.miuix.*` / `Miuix*` / `miuix-*` 原名；EGUI 新增 / 包装后的对外组件统一在 `:egui` 的 `com.elegantgeek.egui.ext`，公开 API 前缀 `Eg*`。

## 流程（接入线）

1. **确认目标**：用 `V` 的 EGUI 插件层 SDK 接入 / 使用 / 排障 → 第 2 步；改 SDK 源码或发版打包 → 转 egr。出口：场景确认。
2. **取现状**：读 `H` 的 `settings.gradle.kts` / 根 `build.gradle.kts` / 目标模块 `build.gradle.kts`、主题入口（`MiuixTheme` 所在处）、Activity / 根 Composable、已有返回键接线；确认 SDK 来源（0.22.0 maven zip 解压路径、本地仓库或源码模块），缺的只问一次。出口：仓库路径、模块、主题入口、根 Composable、返回键方案齐。
3. **加依赖**：解压 `EGUI-0.22.0-maven.zip` 到本地目录；宿主 `repositories` 加 `maven { url = uri("<EGUI-0.22.0-maven 解压目录>") }`（`google()` / `mavenCentral()` 照旧；**无需 mavenLocal**）；目标模块加 `implementation("com.elegantgeek.egui:egui:0.22.0")`，不单独声明 Miuix（`MiuixIcons.Symbol.*` 按模板补 `miuix-icons-symbol:0.9.5`）；核对能解析 `top.yukonga.miuix.kmp:*:0.9.5`、foundation 1.13.0、kotlin-stdlib 2.5.0；minSdk / Manifest 按 `A`；出口：宿主 Gradle 构建通过（含 `processDebugMainManifest`）。
4. **固定主题色与前置主题**：宿主根主题优先直接用 `EgTheme(colorMode = EgColorMode.System, themeColor = EgThemeColor.Default, content = …)`（默认绿 `#36D167`；7 套预设用 `EgThemeColor.All` / `egThemeColorAt(index)`，跟随系统主题色用 `EgThemeColor.System`，夜间/日间/跟随系统用 `EgColorMode.System / Light / Dark`）；已有 `MiuixTheme` 或需要自定义 `textStyles` 时用 `MiuixTheme(controller = rememberEgThemeController(colorMode, themeColor, isDark), textStyles = …, content = …)`。不要用 `ThemeController(keyColor = null)` 或平台动态取色。含 `EgPopupDeckHost` / `EgNavigationBar` / 面板组件的子树必须在 `MiuixTheme` 之下（组件颜色 / 文字层级读 `MiuixTheme.colorScheme` / `textStyles`，无独立兜底）；edge-to-edge 与系统栏由宿主 Activity 自行处理，SDK 不调（见 `A`）。出口：固定主题色与主题层级就位。
5. **接线牌堆**：根级 `rememberEgPopupDeckState()` 建一次 → `CompositionLocalProvider(LocalEgPopupDeck provides deck)` → 原有内容之后的覆盖 `Box` 挂 `EgPopupDeckHost(state = deck, modifier = …, backdrop = null|LayerBackdrop)`（铺满父容器，无文案参数）→ 宿主自接返回键：`enabled / isBackEnabled = deck.canHandleBack`、`onBack / onBackCompleted = deck.handleBack()`（`BackHandler` / `NavigationBackHandler` 按宿主体系）。出口：空牌堆可编译启动。
6. **弹卡与操作**：页面 `LocalEgPopupDeck.current`（可空）→ 只通过 `push(title, subtitle, rows = listOf(EgCardRow(title, subtitle, status, dotColor, statusColor)), badge, cancelText, confirmText, onCancel, onConfirm)` 创建卡片并打开排队窗口；宿主侧只用 `push` 创建入口 + 卡片手势（左右循环切卡、卡身纵向滑动只滚动正文 rows；**没有上滑横条展开、没有上滑关闭、没有整卡上滑切换队列**；关闭由顶卡左上角 macOS 红色 × 交通灯 / 底部 Cancel·Confirm / 返回键执行，黄 − 最小化 `state.hide()` 隐藏整副牌堆、绿 + 放大 `state.expandTop()` 铺满整屏）+ 返回键 `handleBack()`（及点空白自动 `hide()`）；`dismissTop()` / `dismissCard(id)` / `clear()` / `clearImmediately()` 已收为 `internal`，宿主不得调用；`hide()` / `expandTop()` / `collapseExpanded()` / `handleBack()` / `goNext()` / `goPrevious()` 为公开方法（循环牌堆：活跃卡 >1 时右滑顶卡沉底露出下一张、左滑底卡升顶；仅 1 张时均 boundary；关闭永久移出，`_closed` 不参与循环/恢复；全部关闭销毁后整副牌堆重置，`nextId=1`，再次 `push` 从 1 重新编号）；审计接 `deck.onEvent = { action, phase, message, fields -> … }`。`onCancel` / `onConfirm` 只写业务，宿主随后自动关闭卡片，回调里不要再调关闭 API。出口：弹卡、按钮、左上角三色交通灯（关闭 / 最小化 / 放大）、卡片内正文滚动、横滑切卡、返回键、点空白收起都走通。
7. **新加与收起**：宿主正常页**只放一个「新加卡片」按钮**，点击 `push(...)` 新增一张卡并弹出排队窗口；**禁止再放「关闭最上 / 全部关闭」等任何关闭按钮**（SDK 不渲染，宿主也不要补；关闭交给卡片左上角 macOS 红色 × 交通灯 / 底部 Cancel·Confirm / 返回键）；点击空白由 Host 自动 `hide()` 直接收起回正常界面（不保留独立隐藏界面，不渲染顶部控制按钮）；收起后再次点「新加卡片」继续 `push(...)`，原牌堆连同新卡重新召唤出来，数据与顺序保留；全部卡销毁后整副重置，新牌堆编号从 1 开始（`nextId=1`）。出口：新增、点空白收起、再次新加唤出都走通。
8. **接线默认导航栏**：`Scaffold(bottomBar = { EgNavigationBar(items, selectedIndex, onSelect, backdrop = backdrop) })`，`EgNavigationBar` 固定在转场外；`backdrop` / `layerBackdrop` / `innerPadding` / `Card` 版式按 `A`；宽屏不另加侧栏 / 导轨，保持同一条底部悬浮栏（上游 Miuix 原生导航组件完整保留、互不冲突）。**牌堆层级**：全应用只有 `Scaffold(bottomBar)` 这一条 `EgNavigationBar`（与宿主页面同一层级）；不得在牌堆层 / `EgPopupDeckHost` 之后渲染任何 `EgNavigationBar` 副本；`EgPopupDeckHost` 放在根 `Box` 最后并铺满整屏，牌堆打开时整屏只有牌堆一个层级（遮罩 + 卡牌盖住底栏，导航栏不可见、不可点），牌堆收起 / 最小化后原页面与底栏自然恢复。出口：导航栏固定、跟随选中态切换并可点击切页；牌堆打开时底栏不出现。
9. **Tab 内容转场**：底部 `EgNavigationBar` 的 `selectedIndex` 变化时，页面主体必须用 `EgTabContent(selectedIndex = selectedTab) { tab -> when (tab) { 0 -> PageA(); 1 -> PageB(); else -> PageC() } }` 包裹，**且只包 `Scaffold` content 内的页面主体**（底栏固定在 `bottomBar`，不参与转场；禁止把 `Scaffold` / `EgNavigationBar` 包进 `EgTabContent`，也不得让每个 Tab 页各自带 `Scaffold(bottomBar = …)`）；0.22.0 内部为**常驻页面缓存 + `graphicsLayer` 转场**：已访问页存入 `visited`（`mutableStateListOf`）并用 `key(pageIndex)` 保持组合缓存，切回不销毁重建；转场只用 `graphicsLayer` 的 `translationX` / `scaleX` / `scaleY`（`TransformOrigin.Center`）：新页 `egTabEnterTranslationX(dir,width,p)` 整屏宽从方向侧滑入 + `egTabEnterScaleAt(p)` 0.98 → 1，旧页 `egTabExitTranslationX(dir,width,p)` 反向 1/4 屏宽视差 + `egTabExitScaleAt(p)` 1 → 0.96，300ms `tween` + `CubicBezierEasing(0.2f, 0f, 0f, 1f)`；外层与每页双层 `MiuixTheme.colorScheme.background` 不透明底、新页 `zIndex 1`；非活跃 / 转场页 `clearAndSetSemantics {}` + 移出屏外，避免无障碍事件风暴与整页 measure/place；**禁止**裸 `when (selectedTab)` 直接切换页面内容。出口：切 Tab 走 EgTabContent 缓存+graphicsLayer 转场、底栏固定且无裸 when 瞬切。
10. **接入纯 UI 面板**：按宿主自有数据源构造 `EgEglcPanelState` / `EgEgmPanelState`；`texts` 可省略（默认按 `LocalEgLanguage` 取 `EgStrings` 内置中英文文案），需要定制时再传 `EgEglcPanelTexts` / `EgEgmPanelTexts`；面板不内置任何弹窗，清空确认等一律由宿主 `onClearRequest` 调 `push(...)` 走排队。组件本身不读文件、不联网、不起服务。出口：面板渲染状态、文案与回调接通。
11. **调试与自定义原语**：`EgPopupDeckDebug` 默认完全静默，查问题才设 `listener = { … }` 或 `enabled = true`（挂了 listener 走 listener；未挂 listener 且 `enabled = true` 才 `println`）；backdrop 自采样跳过只有 Miuix 的 `println`（关键字见验收，release 未必可见）；只有不用 Host、自绘牌堆 / 手势时才直接消费 `EgDeckTouchRouter` / `EgEdgeGesture` / `EgEdgeDrawPose` / `EgPopupExpandScale` / `EgTokens`（阈值见下表）。出口：调试路径或自绘接线明确。
12. **验收**：构建通过（含 Manifest 合并）；`adb logcat -d | grep -c "Skipping backdrop self-sampling"` 必须为 0（非 0 = 导航栏在 `layerBackdrop` 捕获层内）；截图按 `A` 验收行核对；按「手势硬参数」核对展开 / 关闭 / 切卡 / 隐藏行为，返回键逐层收起（展开 → 顶卡 → 无卡交还系统）；`EgTheme` 支持 7 套固定主题色 + 跟随系统主题色 `EgThemeColor.System`，亮 / 暗 / 跟随系统 `EgColorMode.System/Light/Dark` 切换即时生效，默认绿 `#36D167`；Miuix 上游组件仍可正常使用、未被 EGUI 改动；真机未测写「未实测」。出口：验收清单过或列明未测项。
13. **交付**：报改动文件、SDK 与 Maven 仓库配置、接线位置、已跑命令与结果、未实测项。出口：用户可复跑。

## 维护（`V` 变更时）

1. 读 `R/README.md`、`R/egui/src/.../ext/`、`R/tools/miuix-upstream-0.9.5.sha256` 与 Release 资产名，核对坐标、版本矩阵、传递依赖、公共符号（含 `EgTheme`）、手势阈值是否变化。出口：核对完 → 第 2 步。
2. 按 egs `EDIT` 只改相关处、不删实测结论；升 frontmatter 的 `V` 与 `metadata.version`；改后同步 `R/docs/EGUI-SKILL.md`、`.user_skills/egui/SKILL.md`、两份本地 `EGUI-Skill-开发文档.md` 与飞书权威文档（逐字节一致）；改 Miuix 上游同步 / 发版 / 打包走 egr，且 Miuix 只做整份上游同步，不在 `miuix-*` 内做 EGUI 改动。出口：skill 与 SDK 一致。

## 模板

Gradle 接入（0.22.0 maven zip 自包含 EGUI + 完整上游 Miuix 0.9.5 必要模块）：
```kotlin
// settings.gradle.kts 或根 build.gradle.kts（解压 EGUI-0.22.0-maven.zip 后的目录）
repositories {
    maven { url = uri("/path/to/EGUI-0.22.0-maven") }
    google()
    mavenCentral()
}

dependencies {
    implementation("com.elegantgeek.egui:egui:0.22.0")
    // 用 MiuixIcons.Symbol.* 时必加：miuix-ui-android 的 androidApiElements-published 不含它（只在 runtime elements）
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5")
}
```

固定主题色（`EgTheme`，默认绿 `#36D167`；7 套预设，不读取系统壁纸）：
```kotlin
import com.elegantgeek.egui.ext.EgColorMode
import com.elegantgeek.egui.ext.EgTheme
import com.elegantgeek.egui.ext.EgThemeColor
import com.elegantgeek.egui.ext.egThemeColorAt

@Composable
fun EguiTheme(colorIndex: Int = 0, darkTheme: Boolean? = null, content: @Composable () -> Unit) {
    val color = egThemeColorAt(colorIndex) // 越界回退默认绿 #36D167
    EgTheme(
        colorMode = EgColorMode.System,     // System / Light / Dark
        themeColor = EgThemeColor.All.first { it.color == color },
        isDark = darkTheme,
        content = content,
    )
}

// 已有 MiuixTheme / 自定义 textStyles：直接拿 controller
@Composable
fun EguiThemeWithStyles(textStyles: TextStyles, content: @Composable () -> Unit) {
    MiuixTheme(
        controller = rememberEgThemeController(
            colorMode = EgColorMode.System,
            themeColor = EgThemeColor.Default,
        ),
        textStyles = textStyles,
        content = content,
    )
}
```

根级接线（宿主已有 `MiuixTheme` 或使用 `EgTheme` 时只需补 ①–⑤）：
```kotlin
import com.elegantgeek.egui.ext.*

@Composable
fun AppRoot() {
    val deck = rememberEgPopupDeckState()                           // ① 根级只建一次
    EgTheme {                                                        // 或宿主已有 MiuixTheme 外层
        CompositionLocalProvider(LocalEgPopupDeck provides deck) {   // ② 供页面 LocalEgPopupDeck.current 取
            Box(Modifier.fillMaxSize()) {
                HostPages()                                          // ③ 宿主已有页面
                EgPopupDeckHost(                                     // ④ 覆盖层宿主，铺满整屏盖住底部导航栏；禁止在其后再叠导航栏副本；点空白自动 hide 回本页
                    state = deck,
                    // backdrop = null,  // null = 实底回退；传 Miuix LayerBackdrop 则走玻璃采样
                )
                BackHandler(enabled = deck.canHandleBack) { deck.handleBack() } // ⑤ SDK 不接管系统返回
            }
        }
    }
}
```

### 宿主页面装配（版式基线）

```kotlin
// 1) AndroidManifest.xml（<manifest xmlns:tools="http://schemas.android.com/tools">）：宿主 minSdk < 33 必加，否则 miuix-blur AAR(minSdk 33) 合并失败
<uses-sdk tools:overrideLibrary="top.yukonga.miuix.kmp.blur" />

// 2) Activity.onCreate()：enableEdgeToEdge()
// 3) 页面骨架：EgTheme 的亮暗不会自动改系统栏图标，用 SideEffect 同步
@Composable
fun HostScreen(colorMode: EgColorMode = EgColorMode.System) {
    val dark = when (colorMode) {
        EgColorMode.Light -> false
        EgColorMode.Dark -> true
        EgColorMode.System -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    EgTheme(colorMode = colorMode) {
        // isRuntimeShaderSupported：top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
        // < 33 无着色器 → null，走 surfaceContainer 实底；不能无条件 rememberLayerBackdrop()
        val backdrop = if (isRuntimeShaderSupported()) rememberLayerBackdrop() else null
        var page by remember { mutableIntStateOf(0) }
        val navItems = remember {
            listOf(
                EgNavItem(icon = MiuixIcons.Symbol.HomeScreen.toImageVector(), label = tr("Home")),
                EgNavItem(icon = MiuixIcons.Symbol.AppSettings.toImageVector(), label = tr("Settings")),
            )
        }
        Scaffold(
            bottomBar = {
                // 底栏固定在转场外，也留在 layerBackdrop 捕获层之外
                EgNavigationBar(items = navItems, selectedIndex = page, onSelect = { page = it }, backdrop = backdrop)
            },
        ) { inner ->
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
            ) {
                // EgTabContent 只包页面主体：禁止包 Scaffold / EgNavigationBar，禁止每页各自带底栏
                EgTabContent(selectedIndex = page) { tab ->
                    when (tab) {
                        0 -> HomePage(inner)
                        1 -> SettingsPage(inner)
                        else -> OtherPage(inner)
                    }
                }
            }
        }
    }
}

// 页面主体（放在 EgTabContent 的每个分支里）：全高滚动，innerPadding 只进 contentPadding
@Composable
private fun HomePage(inner: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(), // 视口全高：内容从胶囊下穿过，玻璃才有内容可采样
        contentPadding = inner,            // innerPadding 只进 contentPadding：首项避开状态栏、末项可滚出胶囊
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp),
                insideMargin = PaddingValues(16.dp), // Miuix 0.9.5 CardDefaults.InsideMargin = 0.dp，不传文字贴 squircle 圆角
            ) {
                // 行内容
            }
        }
    }
}
```

| 契约 | 规则 |
| --- | --- |
| backdrop 捕获层 | `Modifier.layerBackdrop(backdrop)` 只挂 `Scaffold` content lambda 的内层 Box；`bottomBar` / `EgNavigationBar` / `EgPopupDeckHost` 必须在捕获层外 |
| 底栏固定 | `EgNavigationBar` 只放 `Scaffold(bottomBar = …)`，位于 `EgTabContent` 转场之外、不参与切页动画；`EgTabContent` 只包 `Scaffold` content 内的页面主体，禁止包住 `Scaffold` / `EgNavigationBar` / 整页，也禁止每个 Tab 页各自声明底栏 |
| Card 内边距 | Miuix 0.9.5 `CardDefaults.InsideMargin = PaddingValues(0.dp)`；`Card(insideMargin = PaddingValues(16.dp))` 或内容外层加 padding，文字不得贴圆角 |
| 悬浮栏避让 | Miuix `Scaffold` 把 `bottomBar` 叠在 content 上层、不缩 content；`innerPadding` 只作滚动内容 `contentPadding`（`LazyColumn(contentPadding = inner)`）或滚到底部留白（非滚动 `Column.verticalScroll`：顶部 `padding(top = inner.calculateTopPadding())` + 内容末尾 `Spacer(inner.calculateBottomPadding())`）→ 内容全高从胶囊下穿过、末项可滚出胶囊；**不要**把 `Modifier.padding(innerPadding)` 加在内容根 / 列表 modifier（视口被裁在胶囊顶边 = 占位底栏硬切边，非真悬浮） |
| 系统栏图标 | `enableEdgeToEdge()` 后 `SideEffect` 按当前亮暗设 `WindowInsetsController.isAppearanceLightStatusBars / isAppearanceLightNavigationBars`；`EgTheme` 不自动同步 |
| 验收截图 | 胶囊区域呈模糊（内容穿过时模糊、非清晰文字叠字）、滚到底最后一项完整露出、卡片文字不贴圆角、状态栏图标可见 |

面板 texts 注入（双语自备，字段无默认文案）：
```kotlin
val texts = EgEglcPanelTexts(
    statsTitle = tr("Statistics", "统计"),
    // ... 其余 25 个字段同理，全部由宿主按当前语言提供；levelLabels 为 Map<EgEglcLogLevel, String>
)
EgEglcPanel(
    state = panelState,
    texts = texts,
    onQueryChange = { query = it },
    onLevelFilterChange = { levelFilter = it },
    onRefresh = { /* 宿主刷新数据源 */ },
    onExport = { /* 宿主导出 */ },
    onClearRequest = { showClearConfirm = true },
    onClearDismiss = { showClearConfirm = false },
    onClearConfirm = { /* 宿主清空 */ },
)
```

## 公共 API 速查（`com.elegantgeek.egui.ext`）

### 固定主题色

| 符号 | 签名 / 要点 |
| `EgLanguage` / `LocalEgLanguage` | `enum class EgLanguage(val code: String) { Chinese("zh"), English("en") }`；`val LocalEgLanguage = staticCompositionLocalOf { EgLanguage.Chinese }`；`@Composable fun EgLanguageProvider(language: EgLanguage, content: @Composable () -> Unit)` 切换内置语言；`EgTheme(language = ...)` 也可直接提供 |
| `EgStrings` | 内置中英文文案对象：`cancel(language)` / `confirm(language)`（弹窗空按钮默认值自动取用）、`eglcPanelTexts(language)`（22 字段，含 6 级 `levelLabels`）、`egmPanelTexts(language)`（16 字段）；业务标题/正文仍由宿主提供 |
| --- | --- |
| `EgThemeColor` | `enum class EgThemeColor(val color: Color)`：7 套固定预设 `Green(0xFF36D167)`（`Default`）/ `Blue(0xFF3482FF)` / `Purple(0xFF7C4DFF)` / `Yellow(0xFFFFB21D)` / `Orange(0xFFFF5722)` / `Pink(0xFFE91E63)` / `Teal(0xFF00BCD4)` + `System(Color.Unspecified)` 跟随系统主题色；`companion object { val Default = Green; val All = 7 个固定预设; val WithSystem = All + System }` |
| `EgColorMode` | `enum class EgColorMode { System, Light, Dark }`；`System` 跟随系统（或显式 `isDark`），映射到 `MonetSystem`，`Light` / `Dark` 映射到 `MonetLight` / `MonetDark` |
| `egThemeColorAt(index: Int): Color` | 按下标取固定主题色（顺序同 `EgThemeColor.All`）；越界回退默认绿色 `#36D167` |
| `rememberEgThemeController` | `@Composable fun rememberEgThemeController(colorMode: EgColorMode = EgColorMode.System, themeColor: EgThemeColor = EgThemeColor.Default, isDark: Boolean? = null): ThemeController`；固定预设传 `keyColor = themeColor.color` + `ThemeColorSpec.Spec2021` + `ThemePaletteStyle.TonalSpot`；`EgThemeColor.System` 传 `keyColor = null` 走 Miuix 平台动态取色（跟随系统主题色，Android 12+ Monet）；`EgColorMode.System/Light/Dark` 切换跟随系统 / 日间 / 夜间 |
| `EgTheme` | `@Composable fun EgTheme(colorMode: EgColorMode = EgColorMode.System, themeColor: EgThemeColor = EgThemeColor.Default, isDark: Boolean? = null, textStyles: TextStyles = MiuixTheme.textStyles, content: @Composable () -> Unit)`；等价 `MiuixTheme(controller = rememberEgThemeController(...), textStyles, content)` |

### 牌堆

| 符号 | 签名 / 要点 |
| --- | --- |
| `rememberEgPopupDeckState()` | `@Composable fun rememberEgPopupDeckState(): EgPopupDeckState = remember { EgPopupDeckState() }` |
| `LocalEgPopupDeck` | `val LocalEgPopupDeck = staticCompositionLocalOf<EgPopupDeckState?> { null }`（默认 null，宿主自行 provide） |
| `EgPopupDeckHost` | `@Composable fun EgPopupDeckHost(state: EgPopupDeckState, modifier: Modifier = Modifier, backdrop: LayerBackdrop? = null)`；内部 `fillMaxSize()` + `AnimatedVisibility(state.isShowing)`；无工具条 / 无隐藏提示；点空白调 `state.hide()` 整体收起 |
| `EgPopupDeckState.push` | `push(title: String, subtitle: String? = null, rows: List<EgCardRow> = emptyList(), badge: String? = null, cancelText: String = "", confirmText: String = "", onCancel: () -> Unit = {}, onConfirm: () -> Unit = {}): EgPopupCard`；会取消 hidden / expanded |
| 状态读取 | `cards` `count` `isShowing` `topCard` `closedCount` `forwardCount` `canGoNext` `canGoPrevious` `closedCards` `forwardCards` `nextPreviewCard` `previousPreviewCard` `expandedCard` `isExpanded` `isExpansionActive`（完整窗口展开层是否正在显示 / 过渡：程序化 `expandTop` 后、展开态保持、收起回牌堆动画全程 true，彻底回到牌堆才 false） `hidden` `expanded` `canHandleBack`（隐藏态 false）；`cards` / `closedCards` / `forwardCards` 返回只读列表快照，外部改动不影响内部 |
| 状态方法（宿主常规使用） | 公开：`hide()` `expandTop()` `collapseExpanded()` `handleBack(): Boolean` `goNext(): EgPopupNavResult` `goPrevious(): EgPopupNavResult` `checkInvariants()` `attachExpandBridge(EgExpandBridge?)` `endExpansion()`；`hide()` 保留数据，后续 `push()` 自动重新展开；`_forward` 仅兼容保留且恒为空；`_closed` 仅作只读关闭记录；关闭（左上角 macOS 红色 × 交通灯 / 卡片内 Cancel·Confirm / 返回键 / 展开态关闭）永久移出；黄 − 交通灯调 `hide()` 最小化整副牌堆（保留数据），绿 + 交通灯调 `expandTop()` 放大铺满整屏，**上滑只滚卡片正文、不动整卡、不关闭、不切队列**；`canGoPrevious` / `canGoNext` 只看 `_cards.size > 1`；右滑顶卡沉底循环露下一张，左滑把最底部活跃卡升顶（反向回退）；展开态关闭经桥先连续收回到卡片位再退场；`expandTop()` 仅程序化展开（横条上滑展开已移除） |
| 自绘宿主低层接线 / 诊断辅助（常规宿主不直接调用，Host 内部已接线） | `finishLeaving(id: Long, token: Long)`：退场动画结束后由宿主计时器调用，记录仍在且 token 代次匹配、卡片未恢复 active 时才从退场旁路移除，旧代次计时器晚到直接忽略；`releaseEdgeTarget(dir: Int)`：横滑认领时把候选目标从退场旁路摘下并复位视觉状态，避免预览与退场副本叠影；`isLeaving(id: Long): Boolean`：该卡当前是否处于退场旁路；`leavingTokenFor(id: Long): Long?`：该卡退场记录的代次 token，不在退场旁路时返回 null；`leavingCards: List<EgPopupCard>`：正在播放退场动画的卡片（关闭中的卡），供宿主继续绘制 |
| 关闭内部方法（`internal`） | `dismissTop()` `dismissCard(id: Long)` `clear()` `clearImmediately()` 仅供 SDK 内 Host / 卡片 Cancel·Confirm / 返回键 / 展开桥使用，**宿主不可调用、不要放进宿主页面按钮**；最后一张活跃卡关闭或 `clear()` / `clearImmediately()` 后整副重置：`nextId=1`、`_closed` 清空（`closedCount=0` / `closedCards=[]`）、`_forward` 清空；`push()` 空牌堆时清掉残留 `_leaving` 并递增离开 token，避免新 id=1 与旧退场记录冲突、旧计时器误删新卡；只关部分卡时编号继续递增 |
| 状态钩子 | `var onEvent: ((action: String, phase: String, message: String, fields: Map<String, Any?>) -> Unit)?`（异常被吞，不影响状态机；事件 `deck.card.push/dismiss/clear`、`deck.hide`、`deck.expand/collapse`、`deck.switch`） |
| `EgPopupCard` | `internal constructor`；字段 `id title subtitle rows badge cancelText confirmText onCancel onConfirm` + 只读 `isRestored/isSettledDirect/isParkedOffscreen`；**只能由 `push` 创建** |
| `EgCardRow` | `data class EgCardRow(title: String, subtitle: String? = null, status: String? = null, dotColor: Color? = null, statusColor: Color? = null)`；正文只有数据行，不能塞 Composable |
| `EgPopupNavResult` | `BOUNDARY` / `MOVED` / `RESTORED` |
| `EgDeckTouchRouter` | 宿主级触摸纯状态机；方法 `classify/down/move/up/cancel`、`isClaimed`；回调 `onBlankTap`、`onEdgeClaim/onEdgeDrag/onEdgeRelease`、`edgeCanNavigate`；`EgDeckTouchConfig(touchSlopPx, edgeThresholdPx = 0f, edgeFlingVelocityPx = 900f)`；无 `HANDLE` 区（小横条已删除）；卡身 `BODY`（含顶部 macOS 交通灯按钮区）down 不消费，确保按钮可点；**卡身纵向拖动（上 / 下 / 回拖）永不认领、永不消费**，事件全部放行给卡内 `verticalScroll`；仅 `|dx| >= |dy| && |dx| > touchSlopPx` 横向主轴才认领横滑切卡；配套类型 `EgDeckMode` / `EgDeckTouchZone`（`TOOLBAR` / `BODY` / `BLANK` / 预留 `EDGE_LEFT` / `EDGE_RIGHT`）/ `EgDeckRect` / `EgDeckGeometry` / `EgDeckTouchConfig` / `EgDeckTouchDecision` / `EgEdgeRelease` / `EgDeckRelease`（`blankToggle` / `edge`）；**已无 `HANDLE` / `handle` / `onQueue*` / `queueThresholdPx` / `queueCommitted` / `EgQueueSwipe`**；Host 内部已接，宿主勿重复接线 |
| `EgEdgeGesture` | `OverscrollDp = 34f`、`FlingVelocityPx = 900f`、`thresholdPx(minDp, widthPx, widthFraction)`、`commit(canNavigate, traveledPx, thresholdPx, velocityPx = 0f, dir = 0, flingVelocityPx = 900f): Boolean`、`overscrollPx(traveledPx, maxPx, damping = 0.16f)`、`projectedVelocity(velocityXPx, dir)`、`commitTravel(hostWidth)`；提交弹簧参数 `CommitSpringDampingRatio = 0.88f`、`CommitSpringStiffness = 700f`、`CommitVisibilityThresholdPx = 0.5f`、`CommitMaxVelocityFactor = 3f`，`commitInitialVelocity(projectedVelocity, hostWidth)` = 投影初速度夹在 `0..commitTravel × 3`（px/s） |
| `EgExpandBridge` | 展开层与状态机同步交接桥：`onExpandRequested(cardId: Long)`（`expanded` false→true 前回调）、`onCollapseRequested(): Boolean`（`expanded` true→false 前回调，返回 true 表示已接管）、`onExpandedDismissRequested(cardId: Long): Boolean`（展开卡被关闭：先收回到卡片位，到位后再 `dismissCard`）、`onExpansionAborted()`（`clear/clearImmediately` 立刻卸载）。`EgPopupDeckHost` 已自动 `attachExpandBridge`，自绘宿主可 `state.attachExpandBridge(自己的桥)` 并配合 `EgExpandLayerController` |
| `EgExpandLayerController` | 展开层挂载连续性纯状态机：快照状态 `mounted`、`collapsing`、`pendingDismissId`；方法 `onDragStart()`（自绘宿主可选，Host 0.13.0 在提交展开时才由 `onExpanded()` 挂载）、`onExpanded(): Boolean`、`onCollapse(): Boolean`、`onDismissExpanded(cardId): Boolean`、`onCollapseFinished(): Long?`、`abort()`；不变量：mounted 只在收起到位 / 强制中止时变 false，收起请求本身绝不卸载 |
| `EgEdgeCommitLedger` | 边缘切卡「待提交事务」账本：`pendingDirection`（+1 右滑 / -1 左滑 / 0 无）、`hasPending`、`begin(dir): Int`（返回本次 token）、`settle(token, dir): Int`（token 仍有效且方向一致时清空并返回切卡方向，只生效一次，否则 0）、`finalizePending(): Int`（新操作前提前落账：返回 pending 方向并作废旧 token，无则 0）、`cancel()`。Host 内部已接；只有自绘横滑时才需要自己按同一协议接线 |
| `EgEdgeDrawPose` | 层级 `LayerTop=100 / LayerLeaving=120 / LayerEdgePreview=140f`（预览浮层高于 Leaving / Top）+ `layerDepth(depth)`；深度基线 `depthScale/Y/Rotation/Dim/Shadow/StaggerX(depth)`；顶卡 `topOffsetX/topOffsetY/backgroundOffsetX/backgroundParallaxX/topScale/topRotation/topY/progress`；`topFollowFactor(targetKind)`：`HISTORY_RESTORE` → 0f（顶卡冻结），其余 → 1f；`backgroundParallaxX` 对 `HISTORY_RESTORE` 返回 0（顶卡与后台卡都不动）。`STACK_PREVIOUS`（dir>0 右滑）：当前顶卡跟手推出去（横移 / 旋转 / 缩放 / 下沉），栈内上张原地抬升，目标卡 `targetScale/Y/Rotation/Dim/Shadow/X/Alpha/TintAlpha` + `liftEase`（smoothstep 无过冲）。`HISTORY_RESTORE`（dir<0 左滑）：底部活跃卡从屏幕右侧屏外拉回来覆盖在静止顶卡之上，**当前顶卡原地完全不动**（不跟手左移、不旋转、不缩放、不下沉）；目标卡从栈层剔除，改在 `LayerEdgePreview=140` 预览浮层（`EgPopupCardSurface`，居中）绘制；顶卡 graphicsLayer 走 `isHistoryEdge` 冻结分支（translation 0 / rotation 0 / scale 1 / y 0）；提交 `goNext` 后目标卡无缝接管为顶卡、旧顶卡沉到 depth1；取消时预览卡滑回屏外、顶卡保持不动。覆盖拉回函数（缓动 `historySpringEase(p)` back-out 弹簧 c1=1.22，0→0、1→1、p≈0.65 峰值≈1.046，轻微过冲 Q 弹；左滑拉回提交弹簧 `HistoryCommitDampingRatio = 0.92f` / `HistoryCommitStiffness = 300f` / `HistoryCommitMaxVelocityFactor = 1.2f`（比右滑通用 700 更慢更柔，减轻回弹抖动过快））：常量 `HistoryRestoreStartScale = 0.92f`、`HistoryRotationDeg = 2.2f`、`HistoryRestoreLiftRatio = 0.018f`；`historyX(p, dir, hostWidth, cardWidth) = -dir · exitDist · (1 − ease)`，`exitDist = W − m = (W+C)/2`（`m=(W−C)/2`），`dir=-1` 时 p=0 = +exitDist（整卡在右侧屏外）、p=1 = 0（居中与顶卡重合）、中途轻微过冲越过中心，dir=+1 镜像；`historyScale(p) = 0.92 + 0.08 · ease`（0.92→1，峰值≈1.005 轻微过冲）；`historyY(p, hostH) = hostH · 0.018 · (1 − ease)`（从略低抬升回 0，轻微负向过冲）；`historyRotation(p, dir) = -dir · 2.2 · (1 − ease)`（dir=-1 起 +2.2°，回正并轻微反向过冲）；`historyAlpha(p) = (p<=0 ? 0 : 1)`；`commitTravel`、`easeOut/liftEase`；`EgEdgeTargetKind = NONE / STACK_PREVIOUS / HISTORY_RESTORE` |
| `EgPopupExpandScale` | 仅服务程序化展开 / 收起：`AdaptiveInteractiveThreshold = 0.97f`、`PageRevealDurationMs = 260`、`PageRevealInteractiveThreshold = 0.90f`；等比展开 `pose(progress, cardX, cardY, cardW, cardH, hostW, hostH, cornerPx, startLiftPx = 0f, startScale = 1f)` 中 `scale = 1 + (coverScale - 1) × p + (startScale - 1) × (1 - p)`，`coverScale = max(hostW/cardW, hostH/cardH)`，`scaleX` 与 `scaleY` 恒相等；圆角 `CornerShrinkStart = 0.82f`、`CornerRoundnessBoost = 0.30f`、`cornerRoundness` 1→1.30、`cornerShrink` 二次收到 0，`p=1` 圆角 0 精确铺满；全屏内容在展开层由 `drawWithContent + Path + clipPath` 按 `pose` 裁剪；**方向性透明度**（展开 `openCardAlpha` 0.05→0.17 淡出缩放态卡内容、`openPageAlpha` 0.92→1.0 淡入全屏页面；收起 `CollapseShrinkStart = 0.72f` 前外框保持满屏，`collapsePageAlpha` 0.90→0.72 淡出页面后外框缩回，`collapseCardAlpha` 0.14→0.04 仅近原卡大小时淡入卡内容；`contentBlendAlpha` 仅作兼容保留，Host 不再使用）；**Miuix `folmeSpring` 弹簧**：`ExpandSpringDamping = 0.74f` / `ExpandSpringResponse = 0.36f`（放大轻微过冲 Q 弹）、`CollapseSpringDamping = 0.92f` / `CollapseSpringResponse = 0.58f`（收起柔和）；展开期全屏内容过冲 p>1 时叠加最多 5% 的轻放大回落；保留 `FadeStart = 0.02f` / `ScaledFadeEnd = 0.16f` / `ExpandPageFadeStart = 0.02f` / `ExpandPageFadeEnd = 0.42f` / `expandPageAlpha` / `scaledContentAlpha` / `CollapseRevealStart = 0.55f` / `collapseReveal` / `pageContentAlpha` 等兼容纯函数，Host 当前渲染改用 `openCardAlpha / openPageAlpha / collapsePageAlpha / collapseCardAlpha`；`pageContentTranslateY/pageContentScale/layoutSpec` |
| `EgTokens` | `PopupCorner = 28.dp`、`PopupButtonHeight = 50.dp`、`PopupWindowBarHeight = 42.dp`（顶部 macOS 窗口栏）、`PopupTrafficLightSize = 16.dp`、`PopupTrafficLightHitSize = 28.dp`、`PopupCardAspectRatio = 0.70f`（宽/高，竖版卡牌）、`POPUP_ENTER_MS = 320`、`POPUP_EXIT_MS = 240`（关闭卡片：缩小融入下一张 depth1 卡姿态 0.935 / +5dp / 24dp 并淡出，FastOutSlowIn 240ms，与离场计时 / Host 退场同长）；不再有 `POPUP_EXPAND_MS` / `PopupHandle*` / `PopupCloseButtonSize` |
| `EgPopupDeckDebug` | `enabled = false`、`listener: ((String) -> Unit)?`、`eventCount`、`lastEvent`、`emit(tag, detail = "")`、`reset()` |

### 默认底部悬浮玻璃导航栏

| 符号 | 签名 / 要点 |
| --- | --- |
| `EgNavigationBar` | `@Composable fun EgNavigationBar(items: List<EgNavItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, backdrop: Backdrop? = null)`；上游 `GlassNavigationBar` 的薄封装：把 `EgNavItem` 映射为 `GlassNavigationItem(icon, label, contentDescription)` 后直接调用上游 `GlassNavigationBar`，不覆盖材质 / 颜色 / 形状 / 高度 / 显隐 / trailingAction，不复制上游指标或拖拽实现；EGUI 仅做 `widthIn(max = 480.dp)` 居中 + 16dp 水平边距；参数白名单为这五个；上游 Miuix 原生导航组件仍完整保留、互不冲突 |
| `EgNavItem` | `@Immutable data class EgNavItem(icon: ImageVector, label: String, contentDescription: String? = null)`；最小条目模型，无 badge 等附加字段 |
| `EgTabContent` | `@Composable fun EgTabContent(selectedIndex: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit)`（`com.elegantgeek.egui.ext`，`EgTabContent.kt`）；0.22.0 结构：外层 `Box(modifier.fillMaxSize().background(MiuixTheme.colorScheme.background))`，内部以 `visited`（`mutableStateListOf` 常驻页面缓存）遍历已访问页并用 `key(pageIndex)` 保持组合 / 状态不销毁；每页为不透明 `Box(fillMaxSize().background(MiuixTheme.colorScheme.background).zIndex(if (index == host.current) 1f else 0f))`，转场全部在 `graphicsLayer` 内求值（`TransformOrigin.Center`）：新页 `translationX = egTabEnterTranslationX(dir, width, p)`（整页全宽 `+dir × width × (1-p)`，从方向侧滑入）、`scale = egTabEnterScaleAt(p)`（0.98 → 1）；旧页 `translationX = egTabExitTranslationX(dir, width, p)`（`-dir × width × 0.25 × p`，反向 1/4 屏宽视差）、`scale = egTabExitScaleAt(p)`（1 → 0.96）；300ms `Animatable(tween(EgTabTransitionDurationMs, CubicBezierEasing(0.2f, 0f, 0f, 1f)))`；非活跃缓存页移出屏外（`translationX = ±width`、`alpha = 0f`）且与转场页统一 `clearAndSetSemantics {}` 语义隔离；纯函数 `egTabSlideDirection(initial, target)`、`egTabEnterOffsetPx(dir, widthPx)`、`egTabExitOffsetPx(dir, widthPx)`、`egTabEnterTranslationX(dir, widthPx, progress)`、`egTabExitTranslationX(dir, widthPx, progress)`、`egTabEnterScaleAt(progress)`、`egTabExitScaleAt(progress)`；常量 `EgTabTransitionDurationMs = 300`（280–320）、`EgTabExitParallaxFraction = 0.25f`、`EgTabExitScale = 0.96f`、`EgTabEnterStartScale = 0.98f`；无布局型 slide/scale 转场、无淡变，双层不透明底 → 无黑闪 / 无重影 / 不重建页面 / 不触发无障碍事件风暴；宿主标准接法：`EgTabContent(selectedIndex = selectedTab) { tab -> when (tab) { 0 -> PageA(); 1 -> PageB(); else -> PageC() } }`，禁止裸 `when (selectedTab)` 直接切页面 |
| `backdrop` 语义 | miuix-blur `Backdrop?` 玻璃采样源：`rememberLayerBackdrop()` 经 `Modifier.layerBackdrop` 按 `A` 接入后传入即液态玻璃；`null`（或运行时不支持着色器）回退 `surfaceContainer` 实底 |
| 牌堆层级（单导航栏） | 全应用只有 `Scaffold(bottomBar)` 一条 `EgNavigationBar`，与宿主页面同层；**禁止在牌堆层 / `EgPopupDeckHost` 之后渲染任何导航栏副本**；`EgPopupDeckHost` 位于根 `Box` 最后并铺满整屏，牌堆打开时整屏只有牌堆一个层级（遮罩 + 卡牌盖住底栏，导航栏不可见、不可点），收起 / 最小化后自然恢复原页面底栏 |

### 纯 UI 面板

| 符号 | 签名 / 要点 |
| --- | --- |
| `EgEglcPanel` | `@Composable fun EgEglcPanel(state: EgEglcPanelState, texts: EgEglcPanelTexts? = null, onQueryChange: (String) -> Unit, onLevelFilterChange: (EgEglcLogLevel?) -> Unit, onRefresh: () -> Unit, onExport: () -> Unit, onClearRequest: () -> Unit, modifier: Modifier = Modifier)`；`texts == null` 默认按 `LocalEgLanguage` 取 `EgStrings.eglcPanelTexts`；UI：统计卡、搜索 + 级别筛选、刷新 / 导出 / 清空（`isBusy` 禁用）、状态 / 错误条、日志列表、加载 / 空态 / 无匹配态，宽屏 ≥600dp 两列；**组件内不渲染任何弹窗**，清空确认由 `onClearRequest` 上抛宿主 `push` 排队卡 |
| `EgEglcPanelState` | `stats: EgEglcPanelStats?`、`entries: List<EgEglcLogEntry>`、`query: String = ""`、`levelFilter: EgEglcLogLevel? = null`、`isLoading = false`、`isBusy = false`、`error: String? = null`、`statusMessage: String? = null`；纯派生 `visibleEntries`（query trim + 忽略大小写匹配 message / source / details、级别筛选）；已移除 `showClearConfirm` |
| `EgEglcLogEntry` / `EgEglcLogLevel` | `EgEglcLogEntry(id: String, time: String, level: EgEglcLogLevel, source: String? = null, message: String, details: String? = null)`；级别枚举 `Trace / Debug / Info / Warn / Error / Fatal` |
| `EgEglcPanelStats` | `records / bytes / segments / dropped / queued / failedWrites / oldest / newest: String`，均为调用方已格式化好的展示文本，组件不做单位 / 时间换算 |
| `EgEglcPanelTexts` | 22 个字段，含 `levelLabels: Map<EgEglcLogLevel, String>`；无默认必填限制，不传用 `EgStrings` 内置中英文，可传自定义覆盖 |
| `EgEgmPanel` | `@Composable fun EgEgmPanel(state: EgEgmPanelState, texts: EgEgmPanelTexts? = null, onStart: () -> Unit, onStop: () -> Unit, onRefresh: () -> Unit, modifier: Modifier = Modifier)`；`texts == null` 默认按 `LocalEgLanguage` 取 `EgStrings.egmPanelTexts`；UI：运行状态卡 + 启停 / 刷新、监听地址 / 端口、工具列表（只读徽标 / 空态 / 加载态 / 错误条），宽屏并排 |
| `EgEgmPanelState` | `running = false`、`host: String = ""`、`port: Int? = null`、`tools: List<EgEgmTool> = emptyList()`、`isLoading = false`、`isBusy = false`、`error: String? = null`、`statusMessage: String? = null`、`lastRefreshed: String? = null` |
| `EgEgmTool` / `EgEgmPanelTexts` | `EgEgmTool(name: String, description: String, readOnly: Boolean = true)`；`EgEgmPanelTexts` 14 字段，不传用 `EgStrings` 内置中英文，可自定义覆盖 |
| 面板边界 | 两组件不含真实日志 SDK、文件读写、采集 / 查询 / 导出 / 清空实现，也不含服务端 / 客户端、端口监听、工具调用、网络或启停实现，也不内置任何弹窗；数据 / 状态经参数传入、动作经回调上抛、文案默认走内置中英文或经 `texts` 覆盖 |

## 手势硬参数

| 手势 | 阈值 / 行为 |
| --- | --- |
| 顶部 macOS 交通灯控制按钮 | 顶部小横条已删除；顶卡顶部左侧窗口栏（高 42dp、左内边距 12dp）水平排列红 `#FF5F57` × / 黄 `#FEBC2E` − / 绿 `#28C840` + 三色 16dp 圆点（触控盒 28dp、圆心距 28dp、0.7dp 描边、深色半透明符号常显，圆头 1.3dp），1:1 复刻 macOS；活动顶卡彩色可点，背景卡 / 预览卡统一置灰 `#C8C8CC` 不可点；红 × = `onCancel()` + `dismissCard(id)` 永久关闭，黄 − = 终结横滑 + 重置展开/渐显 + `state.hide()` 隐藏整副牌堆（保留数据），绿 + = 终结横滑 + `state.expandTop()`：`folmeSpring(ExpandSpringDamping = 0.74f, ExpandSpringResponse = 0.36f)` 弹性等比放大到满屏 + 外框按 `ExpandFrameComplete = 0.92f` 纯 `surfaceContainer` 表面等比放大铺满并锁定满屏（无巨大裁切字）+ `openPageAlpha` 0.92→1.0 淡入页面（无叠影）+ 过冲轻放大回落 Q 弹；收起 `CollapseShrinkStart = 0.72f` 保持满屏 → `collapsePageAlpha` 0.90→0.72 淡出页面 → 外框缩回 → `collapseCardAlpha` 0.14→0.04 淡入卡内容；260ms reveal 并行只作交互门槛；`contentDescription` 按 `LocalEgLanguage` 为「关闭卡片 / Close card」「最小化 / Minimize」「放大 / Expand」；卡片 `BODY` down 不消费，按钮位于 BODY 顶部可直接点击，不触发空白 toggle |
| 展开形变 | 程序化展开等比放大：`scale = 1 + (coverScale − 1)·p + (startScale − 1)·(1 − p)`，`scaleX` 与 `scaleY` 恒相等；`pose()` 仍支持可选起始抬升 / 缩放参数（Host 不再从横条拖动展开）；圆角 `cornerRoundness` 1→1.30、`p>0.82` 后 `cornerShrink` 单调收到 0；全屏内容按 `pose` 圆角矩形 `clipPath` 裁剪 |
| 边缘拉回 | 左滑（dir<0，`HISTORY_RESTORE`）：底部活跃卡从右侧屏外拉回来覆盖在静止顶卡之上，当前顶卡原地完全不动（不跟手左移 / 旋转 / 缩放 / 下沉）；覆盖拉回走 `historySpringEase` back-out 弹簧（p≈0.65 峰值≈1.046，轻微过冲 Q 弹）；提交后预览卡无缝接管为顶卡、旧顶卡沉 depth1，取消滑回屏外、顶卡保持不动。右滑（dir>0，`STACK_PREVIOUS`）：当前顶卡跟手推出去（横移 / 旋转 / 缩放 / 下沉），栈内上张原地抬升；「全程顶卡不动」仅指左滑，右滑顶卡跟手推出 |
| 卡身纵向滑动（卡片内滚动） | **彻底删除整卡上滑 / 滑动排队 / 上滑关闭**：`BODY` 纵向拖动永不认领、永不消费，全部放行给卡内正文 `verticalScroll`；手指上滑只滚动卡片里的 rows，整张卡不位移、不缩放、不切换队列、不关闭；标题 / 横条固定在卡顶，Cancel / Confirm 固定在卡底；卡片竖版比例 `PopupCardAspectRatio = 0.70f`（手机宽约 330dp → 高约 470dp），内容超出时可滚动；仅横向主轴越 touchSlop 才认领横滑切卡 |
| 卡身横滑切卡 | 越 touchSlop 后 `|dx| ≥ |dy|` 横向优先；阈值 `max(88dp, 屏宽 × 0.18)` 或同向速度 ≥ 900px/s；无目标边界按 34dp 阻尼回弹；无边缘热区；提交弹簧 `dampingRatio = 0.88 / stiffness = 700 / visibilityThreshold = 0.5px`，初速度 clamp 到 `0..3×屏宽/秒`，约 0.25~0.35s 视觉到位即切状态；提交尾段被新手势打断时先落账再开始新手势（`EgEdgeCommitLedger`），不会丢切卡或瞬间跳回；提交后循环切卡：右滑顶卡沉底露出上一张活跃卡、左滑最底部活跃卡覆盖拉回升顶（Q 弹弹簧），仅 1 张活跃卡时两向均 boundary，已关闭卡永不进入循环 |
| 点空白 | 调 `hide()` 直接收起整副回宿主正常界面（保留数据与顺序，`isShowing=false`、返回键不消费）；不渲染隐藏界面 / 顶部工具条；再次点「新加」`push()` 时重新展开 |
| 返回键 | `handleBack()`：展开态先 `collapseExpanded()` 再关顶卡；无卡返回 false 交还系统 |
| 展开动画 | 横条已移除，展开由左上角绿色 + 交通灯 / `expandTop()` 触发：`onExpandRequested` 从顶卡姿态 `p=0` 走 Miuix `folmeSpring(damping = ExpandSpringDamping = 0.74f, response = ExpandSpringResponse = 0.36f, visibilityThreshold = 0.001f)` 等比放大到 `p=1`（轻微过冲，全屏内容最多 +5% 轻放大回落 Q 弹；宿主重建时已展开则 `releaseStart=1` 直接就位满屏）；缩放态卡内容由 `openCardAlpha(p)`（0.05→0.17）早早淡出，外框凭 `ExpandFrameComplete = 0.92f` 纯表面等比放大铺满并锁定满屏（无巨大裁切字），随后 `openPageAlpha(p)`（0.92→1.0）淡入正常字号页面（无双层叠影）；`reveal` 260ms 与放大并行启动，仅用于交互门槛；缩放层含与顶卡同构的 42dp 交通灯窗口栏（置灰不可点），`p=0` 逐像素对齐；`collapseExpanded()` / 返回键隐藏后走 `folmeSpring(damping = CollapseSpringDamping = 0.92f, response = CollapseSpringResponse = 0.58f)` 反向回 `p=0`：`p >= CollapseShrinkStart = 0.72f` 外框保持满屏，`collapsePageAlpha`（0.90→0.72）先把页面淡成纯表面，随后外框缩回原卡，`collapseCardAlpha`（0.14→0.04）仅近原卡大小时淡入卡内容，无巨大裁切字、无末帧跳变，落到卡片位后卸载；展开层 `drawWithContent + Path + clipPath` 按 `pose` 裁剪全屏内容 |
| 展开交互 | 绿色 + 交通灯调用 `state.expandTop()`（原横条上拉展开入口的替代）复用程序化展开层；`expanded && !collapsing && 进度 ≥ 0.97 && reveal ≥ 0.90` 才启用展开层正文滚动与按钮；**牌堆态卡片正文同样可上下滚动**（`verticalScroll(enabled = interactive)`，牌堆态 interactive = true）；展开 / 收起过渡期展开层保持挂载并拦截全部指针事件，调度器在 `mounted || releasing` 时按 EXPANDED PASSIVE，不穿透误触下方卡片 |
| 多指 / 中断 | 第二指按下或取消 → 当前拖动回弹，不认领动作 |

## 坑（现象 → 根因 → 修法）

| 现象 | 根因 | 修法 |
| --- | --- | --- |
| 升级 0.22.0 后仍看到顶部小横条 / 右上角玻璃关闭按钮 / 整卡上滑切换或上滑关闭 | 0.18.0 及更早还有小横条、右上角 `GlassIconButton` 关闭按钮与整卡上滑队列；0.22.0 按用户定义删除小横条并换成顶部左侧 1:1 macOS 交通灯 | `EgDeckTouchZone.HANDLE` / `EgDeckGeometry.handle` / `PopupHandle*` / `PopupCloseButtonSize` / `GlassIconButton` 已删除；顶部按钮区属于 `BODY` 且 down 不消费，靠子级 `clickable` 触发红 × / 黄 − / 绿 +；卡身纵向事件不认领、不消费，放行给 `verticalScroll`；自绘接线只用 `EgDeckTouchConfig(touchSlopPx, edgeThresholdPx)` + `onEdgeClaim/onEdgeDrag/onEdgeRelease` |
| 左上角交通灯按钮点不动 / 点击穿透到空白收起 | 按钮画在卡片 `BODY` 顶部且 Host 在 Initial pass 抢先消费 down / 移动 | `BODY` down 返回 `consumeDown=false, allowBlankToggle=false`，纵向移动不认领、不消费；交通灯是 `EgPopupCardSurface` 顶部窗口栏内的独立 `clickable` 子节点，只有顶卡且非退场时 `enabled=true`，点击分别走 `onClose` / `onMinimize` / `onExpand`；背景卡与预览卡置灰不可点 |
| 放大生硬 / 收起中段空白黑屏、文字被裁切错位 / 关闭卡片很突兀 | 旧版展开用固定 420ms 曲线无弹性；缩放态内容 0.16 就淡出、全屏内容到 0.42 才淡入、收起时缩放内容到 0.16 才淡回，中段空白且全屏文字被缩进小卡片裁切；卡片关闭 180ms 原地淡出 | 0.22.0：放大/收起沿用 Miuix `folmeSpring`（0.74/0.36 轻微过冲 Q 弹、0.86/0.30 柔和收回）；方向性透明度：展开 `openCardAlpha`（0.05→0.17 淡出卡内容）→ 外框 `ExpandFrameComplete=0.92f` 纯表面铺满 → `openPageAlpha`（0.92→1.0 淡入页面）；收起 `CollapseShrinkStart=0.72f` 保持满屏 → `collapsePageAlpha`（0.90→0.72 淡出页面）→ 外框缩回 → `collapseCardAlpha`（0.14→0.04 淡入卡内容），彻底消除裁切大字 / 叠影 / 末帧跳变；关闭卡片 240ms `FastOutSlowIn` 缩至下一张卡 depth1 姿态（0.935 / +5dp / 24dp）并淡出；打开首帧 `releaseStart=0` + 外框 `ExpandFrameComplete=0.92f` 锁满屏不闪；收起 `collapsePageAlpha` 0.90→0.62 先淡出页面、`collapseCardAlpha` 0.64→0.34 再淡入卡内容（无叠影） |
| 卡身上滑还是把卡片关掉 / 整卡跟着动 / 无法滚动内容 | 旧 0.13.x 卡身上滑是关闭手势；0.17.0 又把上滑做成整卡跟手排队切换 | 0.22.0 彻底移除整卡上滑：Router 对 `BODY` 纵向拖动不认领、不消费，全部放行给卡内 `verticalScroll`；`EgQueueSwipe` / `onQueue*` / `queueThresholdPx` 全部删除；卡片加长到 `PopupCardAspectRatio = 0.70f` 并提供可滚动正文区域；关闭只由左上角 macOS 红色 × 交通灯 / Cancel·Confirm / 返回键执行 |
| 依赖解析失败：找不到 `top.yukonga.miuix.kmp:*:0.9.5` | 用了 0.7.x 及更早的 maven zip（只含 `com/elegantgeek/egui/**`）；或只配了 Maven Central（只有 `0.9.5-rc06`） | 改用 0.22.0 的自包含 `EGUI-0.22.0-maven.zip`（内含完整上游 Miuix 0.9.5 的 7 个必要模块 Android 产物），只配该本地仓库并声明 `com.elegantgeek.egui:egui:0.22.0`；不再需要 mavenLocal |
| 编译过但颜色 / 字体异常或 Host 崩 | 不在 `MiuixTheme` / `EgTheme` 下 | 把 Host / 导航栏 / 面板子树包进 `EgTheme { }` 或 `MiuixTheme { }` |
| 主题色跟随壁纸变化 / 出现默认动态取色 | 绕过 `EgTheme` 用了 `ThemeController(keyColor = null)` 或平台动态色 | 用 `EgTheme(colorMode, themeColor)` 或 `rememberEgThemeController(...)`；`themeColor` 取 `EgThemeColor` 7 套预设（默认 `Green #36D167`），不传 null |
| 升级后找不到原来的固定主题色辅助类 | 旧辅助类来自 0.7.x Demo；0.8.0 起已迁入 `:egui` 并按 `Eg*` 命名 | 改用 `EgTheme` / `EgThemeColor` / `EgColorMode` / `egThemeColorAt` / `rememberEgThemeController`，不要自行复制旧 Demo 文件 |
| 返回键没反应 / 直接退出页面 | SDK 不注册系统返回 | 宿主用 `BackHandler` / `NavigationBackHandler` 接 `canHandleBack` 与 `handleBack()` |
| `LocalEgPopupDeck.current` 为 null 或点了没反应 | Local 默认 null；页面各建了一份 state | 根级 `rememberEgPopupDeckState()` 一次并 `LocalEgPopupDeck provides deck`；页面 `?.` 安全调用 |
| Confirm 后卡片闪或不关 | 回调里又调用 `dismissCard` | `onCancel/onConfirm` 只做业务，Host 已自动 `dismissCard(card.id)` |
| 不能给卡片塞自定义内容 | `EgPopupCard` internal 构造，卡面由 `title/subtitle/badge/rows/cancelText/confirmText` 决定 | 改 `rows: List<EgCardRow>` 数据；要新卡面先改 SDK 并同步本 skill |
| 牌堆态正文滚不动、按钮点不到 | 0.17.0 及更早牌堆态禁用正文滚动；0.18.0 起已改为可滚动 | 确认使用的是 0.22.0；`EgPopupCardContent` 正文 `weight(1f) + verticalScroll(enabled = interactive)`、外层 `aspectRatio(0.70f)` 固定卡高；rows 超出卡高后可在卡内上下滚动，底部按钮固定不随内容移动；顶部窗口栏 42dp 固定放交通灯 |
| 点空白后以为丢数据 | `hide()` 只是收起回宿主页，不销毁数据 | `hide()` 保留历史与顺序；再次「新加」`push()` 自动重新展开；`clear()` 才清 |
| 展开态找不到收起按钮 | 设计如此（返回键收起） | 用系统返回或 `deck.collapseExpanded()` |
| 左滑提交顿挫 / 同一手势反向拖卡住 / 恢复卡沉底跳变 | 速度未投影到语义方向；反向未重新认领；`settledDirect` 永久生效 / 退场半透明淡回 | Host 用 `projectedVelocity(velocityX, dir)` 喂弹簧；Router 同手势反向越过 slop 会 `onEdgeClaim` 切换方向与目标；松手首帧读 `dragPx` 防闪回；`direct` 仅在 `isTop` 时生效、保留深度动画状态，恢复卡 alpha 立即置 1 |
| 牌堆打开时底部导航栏还叠在卡片下方 / 展开页里出现双导航或压在按钮上 | 宿主要么在 `EgPopupDeckHost` 之后再渲染一条 `EgNavigationBar(backdrop = null)` 同层副本，要么把 `EgPopupDeckHost` 放在 `Scaffold` content 内没盖住 `bottomBar` | 删除所有牌堆层导航副本；`EgNavigationBar` 只保留 `Scaffold(bottomBar)` 一条，`EgPopupDeckHost` 放在根 `Box` 最后并 `fillMaxSize` 铺满整屏覆盖底栏 → 牌堆打开时整屏只有牌堆一个层级，收起 / 最小化后导航栏自然恢复 |
| 每次滑动提交瞬间闪一下 / 叠影闪一下（新顶卡一帧缩卡） | 新顶卡深度姿态由动画驱动，`settledDirect` 的 `tween(0)` 也要下一帧才生效，切换那一帧仍读旧 depth1 值 | `direct`（`card.settledDirect && !exiting && isTop`）当帧直接取顶卡精确姿态绘制，不等动画收口；旧顶卡沉底仍走原 spring 连续下沉，普通 push / 关闭浮回动画不受影响 |
| 多卡（≥3 张）横滑时背景卡闪烁 / 叠影 / 整叠抖一下；取消时瞬间弹出旧深度卡 | 更早实现把所有更深层背景卡整卡 `alpha = 0`，commit 后 depth ±1，动画还停在旧 depth，隐藏条件瞬间变 false | 背景卡恒可见；姿态 = 离散 depth 连续弹簧值 + `backgroundParallaxX(..., progress)` 随 p 衰减到 0（p=1 视差 0 → 与提交后新 depth 弹簧起点同值；取消随 settle 连续退回；`STACK_PREVIOUS` 后台卡带视差，`HISTORY_RESTORE` 视差返回 0、后台卡不动） |
| 边缘扶正 / 恢复过的卡后来经普通路径回到顶卡时直接吸附跳帧；空栈关闭最后一张后重新 push，右缘左滑复活幽灵卡 | `settledDirect` 永久粘滞；`dismissCard` 空栈时只清 `cards` 不清 `_forward` | `settledDirect` 仅顶卡有效的一次性标记；新卡压顶 / 恢复卡盖住 / 普通关闭浮回 / 退场都清；`_forward` 恒空且不再参与切卡；`checkInvariants()` 校验「`forward` 恒空」「`settledDirect` 至多一张且只在顶卡」 |
| 已关闭卡片被右滑拉回；全部关闭只剩 1 张活跃卡时，右滑会恢复之前关闭的卡 | 旧实现 `_closed` 参与导航：`canGoPrevious` 检查 `_closed`，`goPrevious` / `previousPreviewCard` / `releaseEdgeTarget(+1)` 优先取 `_closed` | 关闭即永久移出：`canGoPrevious` / `canGoNext` 只看 `_cards.size > 1`；活跃牌堆循环队列（右滑/上滑顶卡沉底、左滑底卡升顶），`goPrevious` / `goNext` / `previousPreviewCard` / `nextPreviewCard` / `releaseEdgeTarget` 只操作 `_cards`；`_closed` 仅作 `closedCount` / `closedCards` 只读诊断记录；`EgPopupNavResult.RESTORED` 仅兼容保留不再返回 |
| 宿主页面出现「关闭最上 / 全部关闭」按钮 | 0.10.x 及更早公开了关闭 API，宿主自行加了按钮 | 0.11.0 起关闭 API 收为 `internal`；宿主页面只留一个「新加卡片」按钮调 `push(...)`；0.22.0 起关闭卡片由顶卡左上角 macOS 红色 × 交通灯 / 底部 Cancel·Confirm / 返回键执行，黄 − 最小化隐藏、绿 + 放大铺满，禁止宿主另加关闭按钮 |
| 全部关闭后重新创建，卡片 id 仍是 3 / 4 | 旧 `nextId` 只增不减 | 0.11.0 起全关或 `clear` / `clearImmediately` 后整副重置 `nextId=1`、清空 `_closed` / `_forward`；`push()` 空牌堆时清残留 `_leaving` 并递增离开 token；新卡从 1 重新编号且不受旧退场计时器影响 |
| 左滑顶卡仍跟手左移 / 两卡并排分屏（旧版错误，已作废） | 0.11.0 屏外横移 + 顶卡反移 → 两卡并排分屏；0.11.2 顶卡仍跟手左移的抬升方案被判定为「左滑也是推出去」，两版均作废 | 0.12.0 起 `HISTORY_RESTORE` 顶卡冻结（`topFollowFactor=0f`，translation 0 / rotation 0 / scale 1 / y 0），底部活跃卡从屏外覆盖拉回，走 `historySpringEase` Q 弹；仅左滑冻结，右滑顶卡跟手推出去 |
| 左滑拉回卡片僵硬线性、没有 Q 弹；恢复卡沉底跳变 | 旧 `HISTORY_RESTORE` 顶卡静止、预览卡纯线性平移；0.11.0–0.11.1 镜像跟手 + 弹簧但仍做屏外横移预览层 | 0.12.0 覆盖拉回全套走 `historySpringEase`（c1=1.22 起调柔；0.13.1 起左滑提交弹簧放慢到 `HistoryCommitStiffness = 300f / DampingRatio = 0.92f / max vel 1.2×屏宽`，拉回弹节奏更慢更稳；`historyX/historyScale/historyY/historyRotation/historyAlpha`），无叠影 / 闪帧；提交后预览卡无缝接管为顶卡、旧顶卡沉 depth1 |
| 左滑拉回弹那一下抖动过快 / 频率太高 | 左滑提交复用右滑较硬的 `CommitSpringStiffness = 700`、初速度上限 3×屏宽，加上 back-out c1=1.35 叠加快节奏 | 0.13.1 起 `HISTORY_RESTORE` 单独用 `HistoryCommitDampingRatio = 0.92f` / `HistoryCommitStiffness = 300f` / `HistoryCommitMaxVelocityFactor = 1.2f`，`historySpringEase` c1 收到 1.22（峰值≈1.046）；取消回位刚度 220；右滑仍用 700 / 0.88 |
| 宿主自己弹了 GlassDialog / AlertDialog / 系统 Dialog，和排队视觉不统一 | 绕开 SDK 直接调用其它弹窗组件 | 所有弹窗 / 对话框 UI 必须走 `EgPopupDeck`：`LocalEgPopupDeck.current?.push(...)`；**禁止** `GlassDialog` / `AlertDialog` / `BasicAlertDialog` / 系统 `Dialog`；SDK 自身已无其它弹窗组件 |
| 中英文切换要宿主手写全部面板文案 | 0.13.x 面板 `texts` 必填且无默认语言 | 0.14.0 起 `EgTheme(language = EgLanguage.Chinese/English)` 或 `EgLanguageProvider` 切换 `LocalEgLanguage`；面板 `texts` 省略即自动用 `EgStrings` 内置中英文；弹窗 `cancelText/confirmText` 留空自动取内置「取消/确认」 |
| 升级 0.14.0 后找不到旧 Demo 的中文/英文切换开关 | SDK 只提供语言状态与文案 API，不提供完整 Demo 页面开关 | 宿主用 `var language by remember { mutableStateOf(EgLanguage.Chinese) }`，包 `EgTheme(language = language)`；页面按钮切换即可，业务标题/正文由宿主按语言传入 |
| 查不到调试日志 | `EgPopupDeckDebug` 默认静默 | 临时设 `listener = { log(it) }` 或 `enabled = true`，查完还原 |
| `EgNavigationBar` 没有模糊、底下列表文字清晰透出叠在导航栏上 | `Modifier.layerBackdrop(backdrop)` 挂在包住 `Scaffold` / 导航栏的外层 Box，导航栏自己在捕获层内，Miuix `LayerBackdrop.shouldSkipSampling` 跳过采样并只 `println("Miuix: Skipping backdrop self-sampling...")`；EGUI 的 `fallback` 只认 `backdrop == null \|\| !isRuntimeShaderSupported()`，不感知自采样跳过 | 把 `Modifier.layerBackdrop(backdrop)` 移到 `Scaffold` content lambda 内的内容 Box；`bottomBar` 与 `EgPopupDeckHost` 留在捕获层外；验收跑 `adb logcat -d \| grep -c "Skipping backdrop self-sampling"` 必须为 0 |
| 编译报 `Unresolved reference 'symbol'` / `'HomeScreen'`（`MiuixIcons.Symbol.*`） | `miuix-ui-android-0.9.5.module` 的 `androidApiElements-published` 不含 `miuix-icons-symbol`（只在 `androidRuntimeElements-published`），编译 classpath 缺失 | 显式加 `implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5")`；其余 Miuix 模块仍不单独引入 |
| `processDebugMainManifest` 报 `uses-sdk:minSdkVersion ... cannot be smaller than version 33`；或用了 blur 的低版本机崩 | `miuix-blur-android-0.9.5.aar` 声明 `minSdkVersion 33`（构建期 AAR 合并约束）；SDK 自身 minSdk 24 不代表宿主可直接合并 | Manifest 加 `<uses-sdk tools:overrideLibrary="top.yukonga.miuix.kmp.blur" />`；运行时 `if (isRuntimeShaderSupported()) rememberLayerBackdrop() else null`，`null` 走 `surfaceContainer` 实底；与 EGK 4.0.0 组合基线 minSdk 26 + overrideLibrary |
| 卡片文字贴 squircle 圆角 / 状态栏图标看不见 | Miuix 0.9.5 `CardDefaults.InsideMargin = PaddingValues(0.dp)`；`EgTheme` 不同步系统栏图标 | `Card(insideMargin = PaddingValues(16.dp))`（或内容加 padding）；`SideEffect` 按当前亮暗设 `isAppearanceLightStatusBars / isAppearanceLightNavigationBars`（见「宿主页面装配」） |
| 胶囊顶边出现硬裁切线、卡片只露一条 / 像粘在导航栏上，不是真悬浮 | 把 `Modifier.padding(innerPadding)` 加在内容根 / `LazyColumn` modifier，视口被裁在胶囊顶边、胶囊后没有内容可采样（Scaffold 实际把 `bottomBar` 叠在 content 上层，不缩 content）；若再叠加 `backdrop` 被写死 `null`（API ≥ 33 本应走玻璃）、实底 `surfaceContainer` 与 Card 默认背景同色、卡片比胶囊宽，粘连观感被放大 | 内容全高铺满，`innerPadding` 只进滚动 `contentPadding` / 尾部留白（见「宿主页面装配」）；`backdrop` 按 `isRuntimeShaderSupported()` 门控，不写死 `null`；旧设备实底回退时底部内容留白拉开层次 |
| 想用 Miuix 原生导航组件 / 从旧版迁移找不到 | 0.8.0 曾误做减法；0.9.0 起恢复完整上游 Miuix，导航组件与测试原样保留 | 想用原生组件直接 `import top.yukonga.miuix.kmp.basic.NavigationBar` 等；想用 EGUI 默认导航用 `EgNavigationBar`；两者互不冲突 |
| 升级 0.10.0 后找不到旧的边缘目标枚举 | 0.10.0 公开顶层类型统一 Eg 前缀，该枚举已改名 | 改用 `EgEdgeTargetKind`（`NONE` / `STACK_PREVIOUS` / `HISTORY_RESTORE` 不变） |
| 从 0.7.x 升级后找不到 Demo 里的面板演示入口 | 0.8.0 起已移除 Demo / 示例 App，仓库只交付 SDK | 宿主自行用 SDK 公共组件搭建页面；面板直接用 `EgEglcPanel` / `EgEgmPanel` + 自有数据源与 `texts` |
| 面板编译报错 / 字段缺失或升级 0.14.0 后 `showClearConfirm` / `onClearDismiss` / `onClearConfirm` / `clearDialog*` 找不到 | 0.14.0 起面板 `texts` 可省略默认走 `EgStrings` 内置中英文；清空确认弹窗移出 SDK，统一走排队 | 不传 `texts` 即用内置中英文，需定制再传 `EgEglcPanelTexts`（22 字段）/ `EgEgmPanelTexts`（14 字段）；清空按钮只接 `onClearRequest`，由宿主 `push` 一张排队卡，确认/取消回调里执行清空 |
| 面板里接了文件读写 / 网络 / 起服务 | 越出纯 UI 边界：组件只渲染与上抛回调 | 数据源、查询 / 导出 / 清空、启停与连接全部在宿主实现，面板只吃 state、吐回调 |
| 宽屏想切换侧栏 / 导轨 | `EgNavigationBar` 固定为底部悬浮形态 | 保持 `EgNavigationBar` 底部悬浮；若确实需要侧栏可另用完整保留的 Miuix 原生导航组件，或页面分栏另走宿主布局 |
| 升级后残留旧日志 / 本地服务相关 import | 0.7.0 已删除 Demo 内真实日志 / 本地服务宿主功能与原生库 | 移除旧 import 与初始化 / 生命周期上报；需要日志查看或状态面板 UI 时改用 `EgEglcPanel` / `EgEgmPanel` |
| 切页时底部导航栏跟着页面平移、出现两份（旧页/新页底栏重叠，切完才合回一条） | 宿主把 `Scaffold` / `EgNavigationBar` 包进 `EgTabContent`，或每个 Tab 页各自带 `Scaffold(bottomBar = …)`，底栏成了转场内容 | `EgNavigationBar` 固定在 `Scaffold(bottomBar = …)`、不参与转场；`EgTabContent` 只包 content 内的页面主体（见宿主页面装配模板） |
| 切 Tab 转场中间帧整页发黑 / 亮度闪 + 旧页文字叠影 | 0.12.0 的 `EgTabContent` 交叉淡变：旧页淡出 + 新页延迟淡入 + 缩放，过渡帧底色不完整 | 0.12.2 改整页平移 + 旧页 1/4 屏宽反向视差 + 缩放退后（新页 `slideInHorizontally` + `scaleIn`，旧页 `slideOutHorizontally` + `scaleOut`，双层 `MiuixTheme.colorScheme.background` 不透明底 + `zIndex`），全程不透明、无淡入淡出路径 |
| 0.12.1 EgTabContent 仅 20dp 微滑 + 旧页静止（`ExitTransition.None`）肉眼像闪一下 / 瞬切，无过渡感 | 0.12.1 为不透明覆盖式轻微滑入，位移仅 20dp、旧页静止不动，过渡幅度不足、看不出切页 | 0.12.2 改整页平移 + 旧页视差 + 缩放退后：新页整页宽度从方向侧滑入并 0.98 → 1，旧页反方向 1/4 屏宽视差平移并 1 → 0.96，300ms `CubicBezierEasing(0.2,0,0,1)` |

| 切 Tab 卡顿 / 点设置长帧近 1 秒 / 快速连点 native 闪退（0.21.0 及更早） | `EgTabContent` 用 `AnimatedContent(contentKey = index)` 每切页销毁重建整页，300ms 内新旧两页同时驻留布局 / 语义树 + 布局型 slide/scale 每帧重新布局，无障碍服务开启时 Compose 逐语义节点发 `TYPE_WINDOW_CONTENT_CHANGED` 造成 Binder 事件风暴 | 0.22.0 改常驻页面缓存（`visited` + `key`）+ 纯 `graphicsLayer` 平移/缩放转场 + 转场/非活跃页 `clearAndSetSemantics {}` 与移出屏外；`EgNavigationBar` 改上游 `GlassNavigationBar` 薄封装，不再复制上游实现 |
## 红线

- 上游 Miuix 完整原样：接入时不改、不删、不改名 Miuix 源码 / 组件 / 公开 API，EGUI 只在 `:egui` 做加法；要改 Miuix 或 EGUI 源码 / 上游同步 / 发版打包，转 egr。
- 只用公共 API：不构造 `EgPopupCard`、不碰 internal / private 状态、用了 Host 就别再包一层 `EgDeckTouchRouter`；不编造默认文案、不把 i18n 塞进 SDK。
- EGUI 接入只按 SDK 实际公共 API 与源码行为对接；SDK 里有什么就对接什么，SDK 有问题就修 SDK 并同步本 skill，不在接入层自造能力。
- 主题色固定走 `EgTheme` / `rememberEgThemeController` 的 7 套预设、默认绿 `#36D167`，不提供 Default / 系统壁纸取色；所有组件颜色仍从 `MiuixTheme.colorScheme` 读取，不绕过主题硬编码颜色；只通过 `MiuixTheme(controller = ...)` 插件式覆盖，不改 Miuix 源码。
- 默认导航栏用 `EgNavigationBar`，只传 `items / selectedIndex / onSelect / modifier / backdrop`；不加样式 / 颜色 / 高度 / 对齐 / 显隐参数；Miuix 原生导航组件完整保留，不用即可、不要删改；`layerBackdrop`、`innerPadding`、`backdrop` 门控按 `A`。**牌堆打开时整屏只有牌堆一个层级**：全应用仅 `Scaffold(bottomBar)` 一条导航栏，禁止在牌堆层再加导航栏副本；`EgPopupDeckHost` 置于根 `Box` 最后铺满整屏。Tab 页面主体必须用 `EgTabContent(selectedIndex) { when (it) { … } }` 包裹（EGUI 默认 Tab 整页平移 + 旧页视差 + 缩放退后转场，全程不透明、无淡变），禁止裸 `when (selectedTab)` 直接瞬切页面；`EgNavigationBar` 固定在 `Scaffold(bottomBar)`、不参与转场，禁止把 `Scaffold` / 底栏或每页独立底栏包进 `EgTabContent`。
- **弹窗唯一红线**：所有弹窗 / 对话框 UI 默认且必须走 `EgPopupDeck` 排队（`push(...)`），禁止 `GlassDialog` / `AlertDialog` / `BasicAlertDialog` / 系统 `Dialog` 或任何其它弹窗组件；`EgEglcPanel` 清空确认也走宿主 `push`。
- 内置中英文走 SDK：语言用 `EgLanguage` / `EgLanguageProvider` / `EgTheme(language)`，默认按钮与面板文案用 `EgStrings`；业务内容文案仍由宿主按语言提供。
- 面板是纯 UI：不在组件内读文件、联网、起服务、渲染弹窗或调原生；文案默认内置中英文，可经 `texts` 覆盖。
- 0.22.0 的 SDK 依赖从自包含 `EGUI-0.22.0-maven.zip` 单仓库解析；不单独引入 Miuix、不改 Miuix 坐标版本（宿主自己代码用 `MiuixIcons.Symbol.*` 时仍需显式加 `miuix-icons-symbol:0.9.5` 编译期依赖）；仓库不含 Demo / APK；宿主 minSdk < 33 按 `A`。
- 版本、坐标、依赖、发布资产以 `R` 的 `README.md` / `BuildConfig` 与 Release 实物为准；未实测写「未实测」，不编造。
- 不写死机器路径（用 `<…>` 占位）；改宿主已有主题、导航、依赖版本前先说清影响，破坏性操作先问。
- 测试本 skill 自身（试构建、试跑）开子代理，只带结论回主上下文。

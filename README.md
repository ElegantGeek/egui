# EGUI — Elegant Geek UI

> **完整上游 Miuix + 独立 EGUI 插件层**：同一仓库内原封不动保存完整上游 Miuix 0.9.5 基线（只做加法，不改 Miuix 源码/组件/测试），旁边独立列出基于 Miuix 的插件包 `:egui`（`com.elegantgeek.egui:egui:0.25.1`，`Eg*` 命名）。EGUI 默认提供绿色主题（`#36D167`，7 套固定预设 + `EgThemeColor.System` 跟随系统主题色，`EgColorMode.System/Light/Dark` 夜间/日间/跟随系统切换）、上游薄封装液态玻璃底部悬浮导航栏 `EgNavigationBar`、`EgTabContent` 底部 Tab 内容转场、`EgPopupDeck` 牌堆与纯 UI 面板 `EgEglcPanel` / `EgEgmPanel`。

当前版本：**0.25.1** / Skill **V1.24.1**。

## 架构口径

- **Miuix 只做加法**：仓库内 10 个 `miuix-*` 模块（`miuix-core` / `miuix-ui` / `miuix-preference` / `miuix-material` / `miuix-blur` / `miuix-glass` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-nav` / `miuix-window`）完整对应上游 Miuix `0.9.5`（`v0.9.5-rc06`，commit `5c732e1181e5`）。源码、测试、资源、公开 API 与上游逐字节一致（唯一 `miuix-ui/build.gradle.kts` 移除 baselineprofile 适配）；上游自带 `NavigationBar` / `NavigationRail` / `GlassNavigationBar` / `GlassNavigationRail`、squircle 实现与测试全部原样保留。
- **EGUI 插件层独立**：`:egui` 只依赖 / 封装 Miuix（`miuix-ui` / `miuix-blur` / `miuix-glass`），不改 Miuix 源码；对外组件统一在 `:egui` 模块、包名 `com.elegantgeek.egui.ext`、公开顶层类型 / 函数 `Eg*` 前缀。
- **宿主默认行为**：默认主题绿 `#36D167`，7 套固定预设 + `EgThemeColor.System` 跟随系统主题色 + `EgColorMode.System/Light/Dark` 日夜/跟随系统切换；默认底部导航用 `EgNavigationBar`（直接调用上游 `GlassNavigationBar` 的薄封装），Miuix 原生导航组件完整保留、互不冲突。
- **仓库只交付 SDK**：无 Demo / 示例 App / APK；仅 10 个 `miuix-*` 模块 + `:egui` 插件层 + 文档 / CLI 工具。

## egui CLI

配套命令 `egui`（源码 `tools/egui_cli.py`，可执行并加入 PATH）：

```bash
egui version                              # 当前 SDK / Skill 版本
egui doctor                               # 版本 + 架构检查 + Skill 副本一致性
egui audit <宿主工程目录> [--json]        # 审计宿主 EGUI 接线（导航栏/转场/牌堆/旧 API）
egui scaffold <输出目录> --package <包名>  # 生成标准 EguiHostScaffold.kt 宿主骨架
egui api                                  # 公开 API 声明概览
egui api --check                          # 与公开 API 快照比对
egui api --update                         # 显式更新公开 API 快照
```

退出码：0 通过（可有 WARN）、1 FAIL、2 用法/文件错误。机械接线检查走 CLI，判断与边界规则见 `docs/EGUI-SKILL.md`。

## 仓库结构

| 路径 | 说明 |
| --- | --- |
| `miuix-*`（10 模块） | **完整上游 Miuix 0.9.5 基线**（`top.yukonga.miuix.*`），仅 `miuix-ui/build.gradle.kts` 移除 baselineprofile 适配 |
| `egui/` | **EGUI 插件层 SDK**：`com.elegantgeek.egui:egui:0.25.1`（KMP 根 + `egui-android`），namespace `com.elegantgeek.egui.ext`，公开 API `Eg*` |
| `docs/EGUI-SKILL.md` | 接入 / 使用 Skill 源文档（**V1.24.1**，与 `.user_skills/egui/SKILL.md`、两份本地副本、飞书权威文档逐字节一致） |
| `tools/check_egui_architecture.py` | 架构检查（A–H 组：上游 Miuix 完整性 / 模块与 Eg 命名边界 / 导航栏 / 主题 / 牌堆与面板 / 仓库纯度 / 版本与打包 / 文档一致） |
| `tools/egui_cli.py` | 配套 `egui` CLI（audit 检查代码前剥离注释与字符串，避免误报） |
| `tools/egui-public-api.txt` | `:egui` 公开 API 声明快照，`egui api --check` 校验 |
| `.github/workflows/` | GitHub Actions：`ci.yml`（架构/API 检查 + Android/Compose UI 测试）与 `release.yml`（手动触发、按 tag 发版） |
| `tools/package_egui_maven.py` | 打包 `EGUI-0.25.1-maven.zip`（EGUI + 7 个上游 Miuix 必要模块） |
| `tools/SDK-MAVEN-README.md` | Maven zip 内接入说明模板 |
| `AGENTS.md` | 仓库开发规则（上游 1:1、只做 `:egui` 加法、无 Demo/APK） |

## 上游同步与一致性校验

- 上游：<https://github.com/compose-miuix-ui/miuix> `0.9.5`（tag `v0.9.5-rc06`，commit `5c732e1181e5d7d1d19b36fcd1c93fdc6cc5014e`）。
- `tools/miuix-upstream-0.9.5.sha256` 记录 10 个 `miuix-*` 模块 1052 个文件的 SHA-256；`python3 tools/check_egui_architecture.py` 逐文件校验，除 `miuix-ui/build.gradle.kts` 适配外任何改动 / 缺失 / 多余文件都会 FAIL。
- 上游更新流程：整份同步 `miuix-*` → 仅重做 `miuix-ui/build.gradle.kts` baselineprofile 适配 → 重新生成 SHA-256 清单 → 对齐 `BuildConfig.LIBRARY_VERSION` → 构建 + 单测 + 架构检查全过。

## 接入 EGUI（自包含 Maven，单坐标）

`EGUI-0.25.1-maven.zip` 是自包含本地 Maven 仓库，包含 `com.elegantgeek.egui:egui:0.25.1` / `egui-android:0.25.1` 以及**完整上游 Miuix 0.9.5 的 7 个必要模块**（`miuix-core` / `miuix-material` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-ui` / `miuix-blur` / `miuix-glass`）。

```kotlin
// settings.gradle.kts 或根 build.gradle.kts
repositories {
    maven { url = uri("/path/to/EGUI-0.25.1-maven") }
    google()
    mavenCentral()
}

dependencies {
    implementation("com.elegantgeek.egui:egui:0.25.1")
    // 用 MiuixIcons.Symbol.* 时必加（编译期）
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5")
}
```

环境：Kotlin 2.5.0 · Compose Multiplatform 1.13 · Miuix 0.9.5 · AGP 9.5.3 · JDK 21 · compileSdk/targetSdk 37 · 仅 Android。`miuix-blur` minSdk 33，宿主 minSdk < 33 必须加 `<uses-sdk tools:overrideLibrary="top.yukonga.miuix.kmp.blur" />`，且只在 `isRuntimeShaderSupported()` 时创建 `LayerBackdrop`。

### 主题与语言

```kotlin
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    EgTheme(
        colorMode = EgColorMode.System,       // System / Light / Dark（跟随系统 / 日间 / 夜间）
        themeColor = EgThemeColor.Default,    // 7 固定预设或 EgThemeColor.System 跟随系统主题色
        language = EgLanguage.Chinese,        // Chinese / English
        content = content,
    )
}
```

- `EgThemeColor`：7 套固定预设 `Green #36D167`（`Default`）/ `Blue #3482FF` / `Purple #7C4DFF` / `Yellow #FFB21D` / `Orange #FF5722` / `Pink #E91E63` / `Teal #00BCD4`；`All` 7 套，`WithSystem = All + System`；`EgThemeColor.System` 走 Miuix 平台动态取色（`keyColor = null`，`MonetSystem/Light/Dark` + `Spec2021` + `TonalSpot`）；`egThemeColorAt(index)` 越界回退默认绿；`rememberEgThemeController(...)` 或 `EgTheme(...)` 插件式覆盖 `MiuixTheme`。
- `EgLanguage` / `LocalEgLanguage` / `EgLanguageProvider` / `EgStrings` 内置中英文；卡片 `cancelText` / `confirmText` 留空自动本地化。

### 默认底部悬浮导航栏 `EgNavigationBar`

`EgNavigationBar` 是**真悬浮 overlay**：必须放在根级全屏 `Box` 中、全屏内容层之后，并用 `Modifier.align(Alignment.BottomCenter)` 贴底；**禁止放进 `Scaffold(bottomBar = ...)`**（`bottomBar` 是占位布局槽，会把内容压到导航栏上方，导航栏变成槽位里的胶囊且玻璃采样不到背后内容）。

```kotlin
val items = remember {
    listOf(
        EgNavItem(icon = MiuixIcons.Symbol.HomeScreen.toImageVector(), label = "首页"),
        EgNavItem(icon = MiuixIcons.Symbol.AppSettings.toImageVector(), label = "设置"),
    )
}
val backdrop = if (isRuntimeShaderSupported()) rememberLayerBackdrop() else null
Box(Modifier.fillMaxSize()) {
    // 全屏内容层：页面可滚动到导航栏背后，layerBackdrop 只挂这里
    Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
        EgTabContent(selectedIndex = page) { tab ->
            when (tab) { 0 -> PageA(); 1 -> PageB(); else -> PageC() }
        }
    }
    // 真悬浮：overlay 贴底，后于内容、先于牌堆；禁止放 Scaffold bottomBar
    EgNavigationBar(
        items = items,
        selectedIndex = page,
        onSelect = { page = it },
        modifier = Modifier.align(Alignment.BottomCenter),
        backdrop = backdrop,
    )
    EgPopupDeckHost(state = deck)
}
```

- 参数白名单固定 `items / selectedIndex / onSelect / modifier / backdrop`。
- **上游 `GlassNavigationBar` 薄封装**：映射 `GlassNavigationItem(icon, label, contentDescription)` 后直接调用上游 `GlassNavigationBar`，不覆盖材质 / 颜色 / 形状 / 高度 / 显隐 / trailingAction；EGUI 仅额外做最大宽度 480dp 居中 + 16dp 水平边距。
- **底部只留一份余量**：页面内容全屏铺到导航栏背后，滚动 `contentPadding.bottom = NavClearance(88.dp) + WindowInsets.navigationBars`（顶部/左右按 systemBars 处理）；若宿主仍用 `Scaffold`（如放 TopAppBar），不得设置 `bottomBar`，也不要把 `padding(inner)` 施加到全屏内容根或再叠加一份底部留白。
- `backdrop = null` 走上游 `surfaceContainer` 实底回退；`layerBackdrop` 只挂全屏内容层，**不得包住 `EgNavigationBar` / `EgPopupDeckHost`**，验收 `adb logcat -d | grep -c "Skipping backdrop self-sampling"` 为 0；真机同时核对内容可从导航栏下方滚过、玻璃模糊可见、无双重底部留白。
- Miuix 0.9.5 `CardDefaults.InsideMargin = PaddingValues(0.dp)`，`Card` 必须显式 `insideMargin = PaddingValues(16.dp)`（或内容加 padding）。

### Tab 转场 `EgTabContent`

- `EgTabContent(selectedIndex, modifier, content)`：常驻页面缓存（`visited` + `key(pageIndex)`）+ `graphicsLayer` 转场（`scaleX` / `scaleY` / `translationX`，`TransformOrigin.Center`），300ms `CubicBezierEasing(0.2,0,0,1)`；新页整屏宽滑入 0.98→1，旧页反向 1/4 屏宽视差 1→0.96；外层与每页双层 `MiuixTheme.colorScheme.background` 不透明底、`zIndex`，无淡变、无黑闪、无重影。
- 语义 wrapper 结构恒定，切页只切换稳定属性：`.semantics { if (!semanticsActive) hideFromAccessibility() }` + `.focusProperties { canFocus = semanticsActive }`，不再切换 `clearAndSetSemantics`，避免无障碍子树事件风暴与 `SIGABRT`。
- 只包页面主体，禁止包 Scaffold / `EgNavigationBar`，禁止裸 `when(selectedTab)`。

### 牌堆 `EgPopupDeck`

- `rememberEgPopupDeckState()` / `LocalEgPopupDeck` / `EgPopupDeckHost`；宿主页面只留一个「新加卡片」按钮调 `push(...)`；关闭 API `dismissTop()` / `dismissCard(id)` / `clear()` / `clearImmediately()` 为 `internal`；关闭永久移出、绝不恢复；活跃牌堆循环队列，右滑切卡 + 左滑 `LayerEdgePreview` 覆盖拉回（`historySpringEase` / `historyX`），单张双向 boundary；全部销毁后 `nextId=1` 重新编号。
- 卡片竖版 `PopupCardAspectRatio = 0.70f`（`aspectRatio`）、`Card(insideMargin = ...)`、正文 `verticalScroll`，标题与底部按钮固定；上滑只滚正文，无整卡上滑 / 滑动排队 / 上滑关闭；边缘目标枚举 `EgEdgeTargetKind`。
- 顶部左侧 1:1 macOS 交通灯：`PopupWindowBarHeight = 42.dp`、`PopupTrafficLightSize = 16.dp`、`PopupTrafficLightHitSize = 28.dp`，红 `#FF5F57` 关闭卡片 / 黄 `#FEBC2E` 最小化隐藏 / 绿 `#28C840` 放大；放大 `ExpandSpringDamping = 0.74f` + `ExpandFrameComplete = 0.92f` + `openCardAlpha` / `openPageAlpha` 方向性透明度，收起 `CollapseSpringDamping = 0.92f` + `CollapseShrinkStart = 0.72f` + `collapsePageAlpha` / `collapseCardAlpha`；过冲 1–2% 回落 Q 弹；旧 `contentBlendAlpha` 仅兼容保留；全屏内容 `drawWithContent + clipPath` 裁剪。
- 关闭卡片 `POPUP_EXIT_MS = 240` 缩至下一张卡 depth1 姿态（0.935 / +5dp / 24dp）淡出；牌堆打开时整屏只有牌堆一个层级，禁止在其后叠加导航栏副本；导航栏为根级 Box overlay（`Alignment.BottomCenter`，禁止 `Scaffold(bottomBar)`）。

### 纯 UI 面板

- `EgEglcPanel(state, texts = null, onQueryChange, onLevelFilterChange, onRefresh, onExport, onClearRequest)`：日志列表为有界高度 `LazyColumn` 懒加载（`EgEglcLogListMaxHeight = 420.dp`、`heightIn(max)`、稳定 `key = { it.id }`、`derivedStateOf` 过滤缓存）；`EgEglcPanelTexts` 22 字段。
- `EgEgmPanel(state, texts = null, onStart, onStop, onRefresh)`：`EgEgmPanelTexts` 14 字段，`EgEgmPanelState` 无 ADB 转发字段；两面板纯 UI 无 IO / 网络 / 进程，所有弹窗只走 `EgPopupDeck`（无 `GlassDialog` / `AlertDialog`）。

## 构建、检查与本地打包

```bash
export JAVA_HOME=/home/user/egui-build/jdk21
export GRADLE_USER_HOME=/home/user/egui-build/gradle-home
export ANDROID_HOME=/home/user/android-sdk
export PATH=$HOME/.cargo/bin:$JAVA_HOME/bin:$PATH

python3 tools/check_egui_architecture.py
./gradlew :egui:assemble :egui:testAndroidHostTest --no-daemon --console=plain
./gradlew -Prelease :egui:publishAllPublicationsToLocalRepository --no-daemon --console=plain
python3 tools/package_egui_maven.py
```

- 测试：`./gradlew :egui:desktopTest --no-daemon --console=plain` 运行真实 Compose UI 测试（`EgTabContent`、`EgEglcPanel`、`EgPopupDeck` 等，`desktop` target 仅用于测试且不发布）。
- 架构检查脚本：`tools/check_egui_architecture.py`
- 公开 API 快照：`egui api --check`（改动公开 API 后显式 `egui api --update`）
- Maven zip 默认输出：`EGUI-0.25.1-maven.zip`（位于 `/home/user/egui-build/dist/`）

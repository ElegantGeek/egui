# EGUI — Elegant Geek UI

> **完整上游 Miuix + 独立 EGUI 插件层**：同一仓库内原封不动保存完整上游 Miuix 0.9.5 基线（只做加法，不改 Miuix 源码/组件/测试），旁边独立列出基于 Miuix 的插件包 `:egui`（`com.elegantgeek.egui:egui:0.24.2`，`Eg*` 命名）。EGUI 默认提供绿色主题（`#36D167`，7 套固定预设 + `EgThemeColor.System` 跟随系统主题色，`EgColorMode.System/Light/Dark` 夜间/日间/跟随系统切换）、液态玻璃底部悬浮导航栏 `EgNavigationBar`、`EgTabContent` 底部 Tab 内容转场（整页平移 + 旧页 1/4 视差 + 缩放退后，约 300ms，不透明无淡变、无黑闪、无重影）、`EgPopupDeck` 牌堆与纯 UI 面板 `EgEglcPanel` / `EgEgmPanel`。

当前版本：**0.24.2**（新增配套 **`egui` CLI**：`version / doctor / audit / scaffold / api`，固定接线检查与宿主骨架交给程序化命令；**egui Skill 精简为 V1.23.2**，从 79KB 压到 19KB，保留当前版本规则、API 速查、常见坑与 CLI 用法，历史版本长文不再占 Skill 体积；沿用 0.22.0 的 `EgTabContent` 常驻页面缓存 + `graphicsLayer` 转场 + 稳定 `semantics { hideFromAccessibility() }` 属性隐藏（不增删语义树节点）、`EgNavigationBar` 上游 `GlassNavigationBar` 薄封装；`EgPopupDeck` 0.20.2 动效与 macOS 交通灯（`PopupWindowBarHeight = 42.dp` / `PopupTrafficLightSize = 16.dp` / `PopupTrafficLightHitSize = 28.dp`；`POPUP_EXIT_MS = 240` 融入下一张卡；收起 `CollapseSpringDamping = 0.92f`）；0.21.0 主题色 `EgThemeColor.System` 跟随系统主题色 + 7 套固定预设 + `EgColorMode.System/Light/Dark` 日夜切换、`EgEgmPanel` 无 ADB 转发（14 字段）；接入 Skill 文档 **V1.23.2**）。

## 架构口径

- **Miuix 只做加法**：仓库内 10 个 `miuix-*` 模块（`miuix-core` / `miuix-ui` / `miuix-preference` / `miuix-material` / `miuix-blur` / `miuix-glass` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-nav` / `miuix-window`）完整对应上游 Miuix `0.9.5`（`v0.9.5-rc06`，commit `5c732e1181e5`）。源码、测试、资源、组件公开 API 与上游逐文件一致；上游自带的 `NavigationBar` / `NavigationRail` / `GlassNavigationBar` / `GlassNavigationRail`、squircle 实现与测试全部原样保留。上游更新时整份同步下来，防止上游消失后丢失。
- **EGUI 插件层独立**：`:egui` 只依赖 / 封装 Miuix（`api(projects.miuixUi)` / `miuixBlur` / `miuixGlass`），不修改 Miuix 源码；EGUI 对外组件统一在 `:egui` 模块、包名 `com.elegantgeek.egui.*`、公开顶层类型 / 函数 `Eg*` 前缀（`rememberEg*`、`egThemeColorAt`、`LocalEgPopupDeck` 等带 Eg 的已允许）。Miuix 原组件保持 `top.yukonga.miuix.*` / `Miuix*` / `miuix-*` 原命名。
- **宿主引入 EGUI 后优先遵从 EGUI 默认行为**：默认主题色绿色 `#36D167`（`EgTheme` / `rememberEgThemeController`，7 套固定预设 + `EgThemeColor.System` 跟随系统主题色，`EgColorMode.System/Light/Dark` 日夜切换）；默认底部悬浮液态玻璃导航栏用 `EgNavigationBar`（基于 Miuix 玻璃材质 `glassPanel` / `GlassMaterials` / `GlassMotion` 拼造）；Miuix 原生导航组件不用即可，保留原样不冲突。
- **仓库只交付 SDK**：无 Demo / 示例 App / APK；Demo 由用户另开独立项目维护。仓库只包含 10 个 `miuix-*` 模块 + `:egui` 插件层，无其它模块 / 历史 View 模块。

## egui CLI

配套命令 `egui`（源码 `tools/egui_cli.py`，可执行并加入 PATH）：

```bash
egui version                              # 当前 SDK / Skill 版本
egui doctor                               # 版本 + 架构检查 + Skill 副本一致性
egui audit <宿主工程目录> [--json]        # 审计宿主 EGUI 接线（导航栏/转场/牌堆/旧 API）
egui scaffold <输出目录> --package <包名>  # 生成标准 EguiHostScaffold.kt 宿主骨架
egui api                                  # 公开 API 声明概览
```

退出码：0 通过（可有 WARN）、1 FAIL、2 用法/文件错误。机械接线检查走 CLI，判断与边界规则见 `docs/EGUI-SKILL.md`。

## 仓库结构

| 路径 | 说明 |
| --- | --- |
| `miuix-core` / `miuix-ui` / `miuix-preference` / `miuix-material` / `miuix-blur` / `miuix-glass` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-nav` / `miuix-window` | **完整上游 Miuix 0.9.5 基线**（`top.yukonga.miuix.*`）。除 `miuix-ui/build.gradle.kts` 为仓库构建做最小适配（移除 baselineprofile 模块依赖）外，全部文件与上游逐字节一致 |
| `egui/` | **EGUI 插件层 SDK**：`com.elegantgeek.egui:egui:0.24.2`（KMP 根 + `egui-android`），namespace `com.elegantgeek.egui.ext`，公开 API `Eg*`（含 `EgEdgeTargetKind`） |
| `docs/EGUI-SKILL.md` | 接入 / 使用 Skill 源文档（**V1.23.2**，与 `.user_skills/egui/SKILL.md`、两份本地副本、飞书权威文档一致） |
| `tools/check_egui_architecture.py` | **0.24.2 架构检查**（A–H 组：上游 Miuix 清单完整性 / 模块与 Eg 命名边界 / 默认导航栏 / 主题色与日夜切换 / 牌堆与纯 UI 面板 / 仓库纯度 / 版本与 Maven 打包 / 文档一致） |
| `tools/miuix-upstream-0.9.5.sha256` | 上游 Miuix 0.9.5 的 10 个模块全部 1052 个文件的 SHA-256 清单，用于验证 Miuix 未被 EGUI 改动 |
| `tools/package_egui_maven.py` | 把 `EGUI-0.24.2-maven.zip` 打成自包含本地 Maven 仓库（EGUI + 7 个完整上游 Miuix 必要模块） |
| `tools/SDK-MAVEN-README.md` | Maven zip 内的接入说明模板 |
| `AGENTS.md` | 本仓库开发规则（完整上游 Miuix 不改、EGUI 只做 `:egui` 加法、无 Demo/APK、校验与发布走 egr） |

`settings.gradle.kts` 仅 include 10 个 `miuix-*` 模块 + `:egui`，不含任何 Demo / example / docs demo / baselineprofile / 历史 View 模块。

## 上游同步与一致性校验

- 上游基线：<https://github.com/compose-miuix-ui/miuix> `0.9.5`（tag `v0.9.5-rc06`，commit `5c732e1181e5d7d1d19b36fcd1c93fdc6cc5014e`）。
- 仓库内 `tools/miuix-upstream-0.9.5.sha256` 记录上游 10 个 `miuix-*` 模块全部 **1052 个文件**的 SHA-256。
- `python3 tools/check_egui_architecture.py` A 组逐文件校验：除允许的构建适配 `miuix-ui/build.gradle.kts`（仅移除 baselineprofile 插件 / 任务 / 依赖，源码、测试、资源、公开 API 原样）外，任何 Miuix 文件的改动、缺失或多余文件都会 FAIL；同时显式核对 `NavigationBar` / `NavigationRail` / `GlassNavigationBar` / `GlassNavigationRail` 及其测试完整存在。
- 上游更新流程：整份同步上游 `miuix-*` 到仓库（保持相同相对路径）→ 仅重做 `miuix-ui/build.gradle.kts` 的 baselineprofile 适配（如上游该段有变化）→ 用上游仓库重新生成 `tools/miuix-upstream-<版本>.sha256` → `BuildConfig.LIBRARY_VERSION` 对齐上游 → 构建 + 单测 + 架构检查全过。

## 接入 EGUI（自包含 Maven，单坐标）

`EGUI-0.24.2-maven.zip` 是一份自包含本地 Maven 仓库，同时包含：

- `com.elegantgeek.egui:egui:0.24.2` / `egui-android:0.24.2`（pom / module / aar / sources / 校验和）；
- **完整上游 Miuix 0.9.5** 的 7 个必要模块（Maven 坐标 `top.yukonga.miuix.kmp:*:0.9.5`：`miuix-core` / `miuix-material` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-ui` / `miuix-blur` / `miuix-glass`，各含 root 元数据 + `-android` AAR，未对 Miuix 做任何删改）；
- `README-SDK.md` 接入说明。

接入方解压一个目录、在宿主声明这个本地仓库 + 单坐标即可解析全部依赖（**无需 mavenLocal，无需手工发布 Miuix**）：

```kotlin
// settings.gradle.kts 或根 build.gradle.kts（解压 EGUI-0.24.2-maven.zip 后的目录）
repositories {
    maven { url = uri("/path/to/EGUI-0.24.2-maven") }
    google()
    mavenCentral()
}

dependencies {
    implementation("com.elegantgeek.egui:egui:0.24.2")
    // 用 MiuixIcons.Symbol.* 时必加：miuix-ui-android 的 androidApiElements-published 不含 miuix-icons-symbol
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5")
}
```

环境：Kotlin 2.5.0 · Compose Multiplatform 1.13 · Miuix 0.9.5 · AGP 9.5.3 · JDK 21 · SDK 自身 minSdk 24 / compileSdk·targetSdk 37，仅 Android 目标。`miuix-blur-android-0.9.5.aar` 声明 `minSdkVersion 33`：宿主 minSdk < 33 必须在 Manifest 加 `<uses-sdk tools:overrideLibrary="top.yukonga.miuix.kmp.blur" />`，且只在 `isRuntimeShaderSupported()` 时创建 `LayerBackdrop`（否则宿主 minSdk ≥ 33）；与 EGK 4.0.0（要求 ≥ 26）组合时有效基线 = minSdk 26 + overrideLibrary。

### 主题色（默认绿 `#36D167`，支持跟随系统主题色与日夜切换）

```kotlin
import com.elegantgeek.egui.ext.EgColorMode
import com.elegantgeek.egui.ext.EgTheme
import com.elegantgeek.egui.ext.EgThemeColor

@Composable
fun EguiTheme(colorIndex: Int = 0, content: @Composable () -> Unit) {
    val color = EgThemeColor.All.getOrNull(colorIndex) ?: EgThemeColor.Default // 默认 Green #36D167
    EgTheme(
        colorMode = EgColorMode.System, // System / Light / Dark
        themeColor = color,
        content = content,
    )
}
```

- `EgThemeColor`：7 套固定预设 `Green #36D167`（`Default`）/ `Blue #3482FF` / `Purple #7C4DFF` / `Yellow #FFB21D` / `Orange #FF5722` / `Pink #E91E63` / `Teal #00BCD4`；`All` 为这 7 套，`WithSystem = All + System`；`EgThemeColor.System` 跟随系统主题色（`keyColor = null` 走 Miuix 平台动态取色）；`EgColorMode.System / Light / Dark` 切换跟随系统 / 日间 / 夜间。
- `EgColorMode { System, Light, Dark }`；`egThemeColorAt(index)` 越界回退默认绿；`rememberEgThemeController(colorMode, themeColor, isDark)` 与 `EgTheme(...)` 始终传显式 `keyColor = themeColor.color`（`MonetSystem` / `MonetLight` / `MonetDark` + `Spec2021` + `TonalSpot`），**不走系统壁纸动态取色**。
- 这是插件式覆盖：内部通过 `MiuixTheme(controller = ...)` 生效，不改 Miuix 源码。

### 默认底部悬浮玻璃导航栏 `EgNavigationBar`

```kotlin
val items = remember {
    listOf(
        EgNavItem(icon = MiuixIcons.Symbol.HomeScreen.toImageVector(), label = "首页"),
        EgNavItem(icon = MiuixIcons.Symbol.AppSettings.toImageVector(), label = "设置"),
    )
}
// 宿主 minSdk < 33：isRuntimeShaderSupported() 为 false 时给 null，走实底回退
val backdrop = if (isRuntimeShaderSupported()) rememberLayerBackdrop() else null
Scaffold(
    bottomBar = {
        // 导航栏留在捕获层之外
        EgNavigationBar(items = items, selectedIndex = selectedIndex, onSelect = { selectedIndex = it }, backdrop = backdrop)
    },
) { inner ->
    // layerBackdrop 只挂在 content 内层 Box：包住 bottomBar / 导航栏自身会被 Miuix 判自采样跳过，模糊失效
    Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
        // 内容全高从胶囊下穿过；innerPadding 只进滚动 contentPadding（或尾部留白），不缩视口
        Content(contentPadding = inner)
    }
}
```

- 参数固定为 `items` / `selectedIndex` / `onSelect` / `modifier` / `backdrop` 五个。
- 实现是**上游 Miuix `GlassNavigationBar` 的薄封装**：把 `EgNavItem` 映射为 `GlassNavigationItem(icon, label, contentDescription)` 后直接调用上游 `GlassNavigationBar`，视觉、材质、指示器、拖拽、按压、无障碍与底部 insets 全部保持上游 0.9.5 原样，不覆盖任何上游参数；EGUI 仅额外做最大宽度 480dp 居中 + 16dp 水平边距适配。
- `backdrop = null`（或运行时不支持着色器）自动退回 `surfaceContainer` 实底外观，适合牌堆同层等无法采样的浮层。
- **捕获层边界**：`Modifier.layerBackdrop(backdrop)` 只能挂在 `Scaffold` content lambda 内层，不得包住 `bottomBar` / `EgNavigationBar` / `EgPopupDeckHost`；否则 Miuix `LayerBackdrop` 只 `println("Miuix: Skipping backdrop self-sampling...")` 并跳过采样，导航栏没有模糊、底下文字直接透出。验收跑 `adb logcat -d | grep -c "Skipping backdrop self-sampling"` 必须为 0。
- **版式基线**：Miuix 0.9.5 `CardDefaults.InsideMargin = PaddingValues(0.dp)`，`Card` 必须显式 `insideMargin = PaddingValues(16.dp)`（或内容加 padding）；`Scaffold` 的 `bottomBar` 叠在内容上层不缩 content，`innerPadding` 只作滚动 `contentPadding = inner`（或非滚动页尾部 `Spacer`），不要把 `Modifier.padding(innerPadding)` 加在内容根 / 列表 modifier（否则内容视口被裁在胶囊顶边，不是真悬浮）；`EgTheme` 不自动同步系统栏图标，宿主在 `SideEffect` 里按当前亮暗设 `WindowInsetsController.isAppearanceLightStatusBars / isAppearanceLightNavigationBars`（完整骨架见 `docs/EGUI-SKILL.md`「宿主页面装配」）。
- 想用 Miuix 原生导航组件（`NavigationBar` / `NavigationRail` / `GlassNavigationBar` / `GlassNavigationRail`）也完全可用——它们完整保留在上游基线里，与 `EgNavigationBar` 互不冲突。

### 其它 EGUI 组件

- **`EgPopupDeck` 牌堆**：`rememberEgPopupDeckState()` / `LocalEgPopupDeck` / `EgPopupDeckHost` / `EgPopupCard` / `EgCardRow` / 手势与展开层控制器等，按 Miuix 组件与风格拼造的 EGUI 自有组件；边缘目标枚举统一命名为 `EgEdgeTargetKind`。
- **`EgEglcPanel` / `EgEgmPanel` 纯 UI 面板**：状态、文案、动作全由宿主注入（`state` / `texts` / 回调），不含文件读写、网络、进程或服务端实现。
- 完整 API 速查、手势硬参数与排障见 `docs/EGUI-SKILL.md`（V1.21.0）。

## 构建、检查与本地打包

```bash
export JAVA_HOME=/home/user/egui-build/jdk21
export GRADLE_USER_HOME=/home/user/egui-build/gradle-home
export ANDROID_HOME=/home/user/android-sdk
export ANDROID_SDK_ROOT=/home/user/android-sdk
export PATH=$HOME/.cargo/bin:$JAVA_HOME/bin:$PATH
export JAVA_TOOL_OPTIONS="-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"

# 架构静态检查（A–H 组，含上游 Miuix 1052 文件逐字节校验、Eg 命名与仓库纯度）
python3 tools/check_egui_architecture.py

# 构建 + 单测（:egui + 10 个上游 Miuix 模块）
./gradlew :egui:assemble :egui:testAndroidHostTest \
  :miuix-core:assemble :miuix-ui:assemble :miuix-preference:assemble :miuix-material:assemble \
  :miuix-blur:assemble :miuix-glass:assemble :miuix-squircle:assemble :miuix-icons-symbol:assemble \
  :miuix-nav:assemble :miuix-window:assemble \
  :miuix-ui:testAndroidHostTest :miuix-glass:testAndroidHostTest :miuix-blur:testAndroidHostTest \
  :miuix-squircle:testAndroidHostTest :miuix-icons-symbol:testAndroidHostTest \
  :miuix-nav:testAndroidHostTest \
  --no-daemon --console=plain

# 发布到各模块本地仓库 + 合并为自包含 Maven zip
./gradlew -Prelease \
  :miuix-core:publishAllPublicationsToLocalRepository \
  :miuix-squircle:publishAllPublicationsToLocalRepository \
  :miuix-material:publishAllPublicationsToLocalRepository \
  :miuix-icons-symbol:publishAllPublicationsToLocalRepository \
  :miuix-ui:publishAllPublicationsToLocalRepository \
  :miuix-blur:publishAllPublicationsToLocalRepository \
  :miuix-glass:publishAllPublicationsToLocalRepository \
  :egui:publishAllPublicationsToLocalRepository --no-daemon --console=plain
python3 tools/package_egui_maven.py
```

- 架构检查脚本为 `tools/check_egui_architecture.py`（已由旧命名重命名），覆盖上游完整性、模块边界、`Eg*` 公开命名、固定主题、默认导航、牌堆与面板、仓库纯度、版本与 Maven 打包、文档一致。
- Maven zip 默认输出 `/home/user/egui-build/dist/EGUI-0.22.0-maven.zip`。

## 0.24.0（Skill V1.22.0：新增 egui CLI；Skill 精简）

- **新增 `egui` CLI**（`tools/egui_cli.py`，已装到 PATH `egui`）：`egui version`、`egui doctor`（SDK/Skill 版本 + 架构检查 + Skill 副本一致性）、`egui audit <project> [--json]`（宿主依赖版本 / `EgNavigationBar` 参数白名单 / `bottomBar` / `layerBackdrop` / `EgTabContent` 禁包 Scaffold·底栏 / `EgPopupDeckHost` / 旧 API 与 ADB 字段残留检查）、`egui scaffold <out> --package <pkg>`（标准宿主骨架生成）、`egui api`（公开 API 概览）。
- **Skill 精简**：`docs/EGUI-SKILL.md` 从约 79KB/381 行压到约 19KB/130 行；规则、当前 API 速查、常量、常见坑和 CLI 用法保留；历史版本长文归 README/CHANGELOG。
- **版本**：SDK `0.24.0` / Skill `V1.22.0`；README、SDK-MAVEN-README、check 脚本、BuildConfig、RELEASE 同步。

## 0.22.0（Skill V1.21.0：EgTabContent 常驻缓存 + graphicsLayer 转场 + 语义隔离；EgNavigationBar 改上游薄封装）

- **问题**：0.21.0 的 `EgTabContent` 用 `AnimatedContent(contentKey = index)` 每次切页销毁重建整页，300ms 内新旧两页同时驻留布局 / 语义树，布局型 slide/scale 每帧重新布局；宿主开启无障碍服务时产生 249 次 `TYPE_WINDOW_CONTENT_CHANGED` 错误、单次点设置最差帧 998ms / 1093ms，快速连点 3 次触发 Binder 事务失败 → native `SIGABRT`。
- **`EgTabContent` 重写**：`EgTabHostState` 持 `visited: SnapshotStateList<Int>` 常驻缓存已访问页面（`key(pageIndex)` 保留组合与状态）；`LaunchedEffect(selectedIndex)` 启动 300ms `Animatable(tween(CubicBezierEasing(0.2,0,0,1)))`；页面变换全部在 `graphicsLayer` 内按 `progress / from / current` 求值（`egTabEnterTranslationX`、`egTabExitTranslationX`、`egTabEnterScaleAt`、`egTabExitScaleAt`、`TransformOrigin.Center`），不再使用布局型转场；转场中与非活跃缓存页 `clearAndSetSemantics {}` + `focusProperties { canFocus = false }` + 移出屏外（`translationX = ±width`、`alpha = 0f`），杜绝无障碍逐节点广播与命中穿透；`selectedIndex` 快速连点只重启单条转场，始终最多两页参与动画。
- **`EgNavigationBar` 改薄封装**：删除复制改写的 622 行（自定 `Animatable` / `.layout` 指示器 / `pointerInput` 拖拽 / `EgNavBarIndicator` / 自定材质 tint、主题色覆盖、去掉 visible / trailingAction），改为映射 `GlassNavigationItem` 后直接调用上游 `GlassNavigationBar`，只保留 `widthIn(max = 480.dp)` + 16dp 水平边距包装；上游 Miuix 源码继续 1:1 原样（仅既有 `miuix-ui/build.gradle.kts` baselineprofile 适配）。
- **单测 / 检查**：`EgTabContentTest` 改为验证常驻缓存 / `graphicsLayer` / `clearAndSetSemantics` / 新纯函数 / 禁用布局型转场；`tools/check_egui_architecture.py` 升 0.22.0 / V1.21.0 并新增薄封装与反复制断言。

## 0.21.0（Skill V1.20.0：EgEgmPanel 移除 ADB 转发区块）

- **`EgEgmPanelState`**：删除 `adbCommand: String = ""`、`connectionHint: String? = null`。
- **`EgEgmPanelTexts` / `EgStrings.egmPanelTexts`**：删除 `adbSectionTitle`、`adbEmptyText` 中英文字段（16 → 14 字段）。
- **`EgEgmPanel` UI**：`AddressCard` 不再渲染「ADB 转发」标题、转发命令占位文本与连接提示；仅保留主机 / 端口两行与工具列表等原有区块。
- **主题**：`EgThemeColor` 新增 `System(Color.Unspecified)` 与 `WithSystem = All + System`；`rememberEgThemeController` 对 `System` 传 `keyColor = null` 走 Miuix 平台动态取色（跟随系统主题色，Android 12+ Monet），固定 7 色仍显式 `keyColor`；`EgColorMode.System / Light / Dark` 支持夜间 / 日间 / 跟随系统切换。
- **文档**：`docs/EGUI-SKILL.md`、`README.md`、`tools/SDK-MAVEN-README.md`、`tools/check_egui_architecture.py`、`BuildConfig.kt`、`RELEASE.md` 同步升 0.21.0 / V1.20.0。

## 0.20.2（Skill V1.19.2：展开/收起方向性透明度重做，消除裁切大字与叠影）

- **展开**：`openCardAlpha`（0.05→0.17）先淡出缩放态卡内容，外框以纯 `surfaceContainer` 卡表面等比放大（不再出现巨型裁切文字）；`ExpandFrameComplete = 0.92f` 铺满宿主并锁定满屏；`openPageAlpha`（0.92→1.0）随后淡入正常字号全屏页面，与卡内容零重叠、无闪屏、无叠影；弹簧过冲仍由全屏内容 1–2% 放大回落提供 Q 弹。
- **收起**：`CollapseShrinkStart = 0.72f`，`p >= 0.72` 期间外框保持满屏；`collapsePageAlpha`（0.90→0.72）先把页面淡成纯表面，随后外框从满屏等比缩回原卡；`collapseCardAlpha`（0.14→0.04）仅在外框接近原卡大小时淡入卡内容，避免 0.20.1 收起时巨大裁切文字滞留与末帧跳回卡片。
- **版本与文档**：SDK `0.20.2` / Skill `V1.19.2`；`README.md`、`docs/EGUI-SKILL.md`、`tools/SDK-MAVEN-README.md`、`tools/check_egui_architecture.py`、`BuildConfig.kt`、`RELEASE.md` 同步；`EgPopupExpandScaleTest` 覆盖 `openCardAlpha / openPageAlpha` 与收起区间。

## 0.20.1（Skill V1.19.1：修复打开首帧/回摆闪屏；收起方向性淡化；关闭卡片缩入下一张卡）

- **打开首帧不闪**：`onExpandRequested` 先写 `expandHolder.releaseStart / releasing / releaseStarted` 再调用 `expandSession.onExpanded()` 挂载展开层，首帧绘制进度严格 `p=0`；`EgPopupExpandScale.ExpandFrameComplete = 0.92f`，展开层外框按 `(progress / 0.92f).coerceIn(0f, 1f)` 取姿态，弹簧到 0.92 即已铺满宿主并锁定满屏，后续过冲 / 回摆只由全屏内容 `overshoot` 放大回落表现 Q 弹，不再让外框缩回露边闪屏。
- **收起方向性淡化**：`EgPopupExpandScale` 新增 `collapsePageAlpha`（0.90→0.62 smoothstep，全屏页面先淡出到 0）与 `collapseCardAlpha`（0.64→0.34 smoothstep，缩放态卡内容再淡入到 1），收起时不再用互补融合同时显示两套排版，避免文字叠影 / 空白；`EgPopupExpandLayer` 新增 `collapsing` 参数切换收起曲线。
- **关闭卡片缩入下一张卡**：`exitProgress` 240ms 驱动 `exitScale → 0.935`、`exitTranslationX → +5dp`、`exitTranslationY → 24dp` 并淡出，正好对齐下一张卡 depth1 姿态（scale 0.935 / x +5dp / y 24dp），关闭时视觉上融入并露出下一张卡。
- **版本与文档**：SDK `0.20.1` / Skill `V1.19.1`；`README.md`、`docs/EGUI-SKILL.md`、`tools/SDK-MAVEN-README.md`、`tools/check_egui_architecture.py`、`BuildConfig.kt`、`RELEASE.md` 同步；`EgPopupExpandScaleTest` 增加 `collapsePageAlpha / collapseCardAlpha / ExpandFrameComplete` 断言。

## 0.20.0（Skill V1.19.0：单导航栏与牌堆层级修正；Miuix 弹簧放大/收起；互补融合无空白；柔和关闭卡片）

- **层级规则（Skill / 宿主装配）**：全应用只保留 `Scaffold(bottomBar)` 一条 `EgNavigationBar`（与宿主页面同层级）；禁止在牌堆层 / `EgPopupDeckHost` 之后渲染 `EgNavigationBar(backdrop = null)` 副本。`EgPopupDeckHost` 放根 `Box` 最后并铺满整屏，**牌堆打开时整屏只有牌堆一个层级**（遮罩 + 卡牌盖住底栏，导航栏不可见不可点），收起 / 最小化后自然恢复。
- **绿色 + 放大动效**：去除固定 420ms 曲线与 `POPUP_EXPAND_MS`；改 Miuix `folmeSpring(damping = ExpandSpringDamping = 0.74f, response = ExpandSpringResponse = 0.36f)` 从 `p=0` 弹性等比放大到 `p=1`，轻微过冲时全屏内容最多 +5% 轻放大回落（Q 弹落定）；`expandTop()` 的 `reveal` 260ms 与放大并行启动，仅用于交互门槛。
- **互补融合无空白**：`EgPopupExpandScale.contentBlendAlpha(p)`（`BlendStart = 0.52f` → `BlendEnd = 0.92f` smoothstep）驱动缩放态卡内容（`1 - blend`）与全屏页面（`blend`）透明度之和恒为 1；展开与收起严格镜像，彻底消除中段空白黑屏、巨大裁切字与内容错位；缩放层保持同构 42dp 交通灯窗口栏。
- **收起 / 返回 / 关闭展开卡**：`folmeSpring(damping = CollapseSpringDamping = 0.86f, response = CollapseSpringResponse = 0.30f)` 柔和收回，`contentBlendAlpha` 反向先淡出全屏页面再露回缩放态卡内容，落到卡片位与顶卡逐像素重合后卸载。
- **关闭卡片动效**：`EgTokens.POPUP_EXIT_MS` 180→**240**；退出卡不再被 depth 压暗/叠缩，改由 `exitProgress`（`FastOutSlowInEasing` 240ms）统一驱动：缩放至 0.93 + 下移 26dp + 淡出；Host `AnimatedVisibility` 退场与离场计时同长 240ms。
- **测试与检查**：`EgPopupExpandScaleTest` 新增 `contentBlendAlpha` 端点/单调/互补断言；Android-only `:egui:assemble :egui:testAndroidHostTest` 64 项全绿；`tools/check_egui_architecture.py` 升 0.20.0 / V1.19.0。

## 0.19.2（Skill V1.18.2：绿色 + 放大补齐 420ms 缩放动画 + 展开层窗口栏对齐）

- **绿色 + 放大动画**：`expandTop()` 冷展开不再直接跳到满屏，改为从牌堆顶卡姿态 `p=0` 到满屏 `p=1` 走 **420ms** `tween(POPUP_EXPAND_MS = 420, CubicBezierEasing(0.4f, 0f, 0.2f, 1f))` 等比放大，到位后再走 260ms 独立 reveal；宿主重建时已展开仍直接就位满屏。
- **无空白卡面**：展开期全屏内容透明度改为 `max(expandPageAlpha(progress), pageContentAlpha(reveal))`——旧缩放内容 0.02→0.16 淡出、全屏内容 0.02→0.42 在扩大中的圆角卡片窗口内交叉渐显；收起期仍只走 `collapseReveal` 随进度淡出。
- **缩放层与顶卡对齐**：`EgPopupExpandLayer` 的缩放态内容补回 `EgPopupTrafficLights` 顶部窗口栏（42dp、16dp 圆点、置灰不可点），`p=0` 与栈层顶卡逐像素同构（无小横条、无内容上跳），到 `p=1` 让位给正常字号全屏内容。
- **文档**：更新 `EgPopupDeckHost` 过期 KDoc（删除横条 / 上滑关闭旧描述）；`EgTokens` 新增 `POPUP_EXPAND_MS = 420`。
- **测试与检查**：Android-only `:egui:assemble :egui:testAndroidHostTest` 64 项全绿；`tools/check_egui_architecture.py` 升 0.19.2 / V1.18.2。

## 0.19.1（Skill V1.18.1：交通灯三色圆点比例放大）

- **交通灯加大**：`PopupTrafficLightSize` 12dp → **16dp**、`PopupTrafficLightHitSize` 24dp → **28dp**、`PopupWindowBarHeight` 38dp → **42dp**；圆心距随触控盒子 28dp（视觉圆间距 12dp），符号描边 1.15dp → 1.3dp、外圈描边 0.6dp → 0.7dp，保持红 `#FF5F57` / 黄 `#FEBC2E` / 绿 `#28C840` 与 `#C8C8CC` 非活动灰不变；左内边距仍 12dp。
- **其余不变**：无小横条、红 × 关闭 / 黄 − 最小化 `state.hide()` / 绿 + 放大 `state.expandTop()`、背景卡与预览卡置灰不可点、竖版卡牌比例 0.70、正文 `verticalScroll`、左右循环切卡与左滑覆盖拉回。
- **测试与检查**：`EgDeckTouchRouterScrollTest` token 断言同步 42 / 16 / 28；Android-only `:egui:assemble :egui:testAndroidHostTest` 64 项全绿；`tools/check_egui_architecture.py` 升 0.19.1 / V1.18.1。

## 0.19.0（Skill V1.18.0：删除小横条；顶部左侧 1:1 macOS 交通灯控制按钮）

- **删除小横条**：删除顶部视觉小横条、44dp 横条触控留白与旧 `GlassIconButton` 关闭按钮；删除 `EgTokens.PopupHandleTouchHeight / PopupHandleVisualWidth / PopupHandleVisualHeight / PopupCloseButtonSize`；删除 `EgDeckTouchZone.HANDLE`、`EgDeckGeometry.handle`、`onHandleGeometry` 与 `handleRect` 测量；`:egui` 移除仅为旧图标添加的 `miuixIconsSymbol` 显式依赖。
- **1:1 macOS 交通灯（顶部左侧）**：新增 `EgPopupTrafficLights` + `EgTrafficLightButton`（Canvas 自绘）：水平排列红 `#FF5F57`、黄 `#FEBC2E`、绿 `#28C840` 三色圆点，直径 `PopupTrafficLightSize = 12.dp`、触控盒子 `PopupTrafficLightHitSize = 24.dp`、窗口栏高 `PopupWindowBarHeight = 38.dp`、左内边距 12dp、圆心间距 24dp；圆点带 0.6dp 半透明描边，内部常显深色半透明符号：红 ×、黄 −、绿 +（圆头 1.15dp）。活动顶卡彩色可点；背景堆叠卡 / 左滑拉回预览卡统一置灰 `#C8C8CC` 不可点（macOS 非活动窗口语义）。
- **功能接线**：红 × = `card.onCancel()` + `state.dismissCard(card.id)` 永久关闭；黄 − = 终结待提交横滑、重置展开/渐显动画后 `state.hide()` 最小化隐藏整副牌堆（保留数据，点「新加卡片」再次唤出）；绿 + = 终结待提交横滑后 `state.expandTop()` 复用现有程序化展开层把顶卡等比放大铺满整屏（即原横条上拉展开入口的替代）。无障碍描述按 `LocalEgLanguage` 输出「关闭卡片 / Close card」「最小化 / Minimize」「放大 / Expand」。
- **保留**：竖版卡牌比例 `PopupCardAspectRatio = 0.70f`、正文 `verticalScroll(enabled = interactive)`、标题/按钮固定、横向左右循环切卡、左滑覆盖拉回、关闭永久移出、全部销毁 `nextId=1`、程序化展开裁剪圆角。
- **测试**：更新 `EgDeckTouchRouterScrollTest`（移除 HANDLE 用例，新增交通灯按钮区属于 BODY 且 down 不消费 + 交通灯/窗口栏 token 断言）；Android-only `:egui:assemble :egui:testAndroidHostTest` 全绿 **64 项 / 9 套件**；`tools/check_egui_architecture.py` 升 **0.19.0 / Skill V1.18.0**。

## 0.18.0（Skill V1.17.0：彻底删除整卡上滑排队；卡身纵向滚动正文；卡片做长成竖版卡牌；关闭按钮用 Miuix Close1 图标）

- **上滑只滚卡片内容**：删除 `EgQueueSwipe.kt` / `EgQueueSwipeTest` / `EgDeckTouchRouterQueueTest`；`EgDeckTouchRouter` 的 `BODY` 纵向拖动永不认领、永不消费（向上 / 向下 / 回拖全部放行给卡内 `verticalScroll`），仅保留横滑切卡、横条 PASSIVE 与空白 toggle；`EgDeckTouchConfig` 移除 `queueThresholdPx`，`EgDeckRelease` 移除 `queueCommitted`，回调移除 `onQueueClaim/onQueueDrag/onQueueRelease`。`EgPopupDeckHost` 删除 `queueSettle/queue*` 状态、卡片队列位移与缩放、下一张抬升接替逻辑——上滑不再移动整卡、不切换队列、不关闭卡片。
- **卡片内部滚动**：`EgPopupCardContent` 正文行 `Column` 改为 `weight(1f) + verticalScroll(rememberScrollState(), enabled = interactive)`；牌堆态即可上下滑动滚动 rows，底部 Cancel / Confirm 按钮固定在卡底不随内容滚动；标题 / 徽标固定在顶部。
- **竖版卡牌比例**：新增 `EgTokens.PopupCardAspectRatio = 0.70f`（宽 / 高，扑克牌约 0.70–0.71）；`EgPopupCardSurface` 外层 Box 改为 `.fillMaxWidth(0.94f).widthIn(max = 420.dp).aspectRatio(EgTokens.PopupCardAspectRatio)`，`Card` 用 `fillMaxHeight()` 填满，正文区 `weight(1f)`；同样约束下卡片明显变长（手机 330dp 宽 ≈ 470dp 高，原约 240–480dp 高由内容决定），背景堆叠卡自动共享同一尺寸。
- **关闭按钮用 Miuix 原生图标**：右上角仍是 `GlassIconButton`（30dp、`0x66FF5A52` 半透明红玻璃、macOS 窗口关闭语义），内部 X 由自绘 Canvas 改为 Miuix 图标 `Icon(painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1), tint = White)`；`:egui` 的 `commonMain` 增加 `implementation(projects.miuixIconsSymbol)`（运行时依赖随 Maven POM 传递）。Miuix 本身提供 `GlassIconButton` 按钮组件与 `Close1 / Close2 / Close3 / CloseSetCircleBottom` 关闭图标（无单独 macOS 关闭窗口成品组件）。
- **测试**：新增 `EgDeckTouchRouterScrollTest`（8 项：横条 PASSIVE、卡身上滑 / 下滑不认领、纵向拖动后横向仍可切卡、横向切卡与取消、空白 toggle、卡牌比例 token）；Android-only `:egui:assemble :egui:testAndroidHostTest` 全绿 **64 项 / 9 套件**；`tools/check_egui_architecture.py` 升 **0.18.0 / Skill V1.17.0**。

## 0.17.0（Skill V1.16.0：移除横条上滑交互；新增右上角液态玻璃关闭按钮；卡身上滑改为滑动排队）

- **小横条改为纯装饰**：删除顶部小横条所有交互（轻触回弹 / 按住上拉 / 阈值展开全部移除），删除 `EgExpandGesture.kt` 与对应单测；横条尺寸迁到 `EgTokens.PopupHandleTouchHeight = 44.dp` / `PopupHandleVisualWidth = 36.dp` / `PopupHandleVisualHeight = 4.dp`。`EgDeckTouchZone.HANDLE` 改为 PASSIVE（`consumeDown = false`），不再消费事件。
- **右上角液态玻璃关闭按钮**：`EgPopupCardSurface` 在顶卡（非退场）右上角增加 macOS 窗口关闭风格按钮：使用上游 Miuix `GlassIconButton`（`EgTokens.PopupCloseButtonSize = 30.dp`，`fill = 0x66FF5A52` 半透明红玻璃，13dp Canvas 白色圆头 X），位置 top 7dp / end 12dp 位于 44dp 顶部留白内；`contentDescription` 按 `LocalEgLanguage` 输出「关闭卡片 / Close card」；点击执行 `card.onCancel()` + `state.dismissCard(card.id)` 永久关闭。背景卡 / 预览卡 / 展开层不渲染该按钮。
- **删除上滑关闭卡片，改为滑动排队**：卡身上滑不再关闭卡片。新增 `EgQueueSwipe`：`ThresholdMin = 112.dp`、`ThresholdHeightRatio = 0.38f`，`thresholdPx = max(112dp, 顶卡高 × 0.38)`（较长抽卡比例）、`progress`、`topScale = 1 - 0.025 × progress`、`CancelDampingRatio = 0.60f` / `CancelStiffness = 280f`、`ExitDurationMs = 190`；顶卡 1:1 跟手向上并轻微缩小，背景 depth1 下一张随 `queueProgress` 从深度姿态抬到顶卡姿态；松手当前行程 ≥ 阈值且活跃卡 >1 → 顶卡继续上滑出屏 190ms 后 `goPrevious()` 循环队列（旧顶卡沉底、新顶卡无缝接管）；未达阈值或仅 1 张活跃卡 → `0.60/280` 弹簧 Q 弹回位；不看甩速；**上滑永不关闭卡片**。
- **路由 / 回调更新**：`EgDeckTouchConfig` 移除 `handleCommitDragPx/handleFollowDragPx/bodyThresholdPx`，新增 `queueThresholdPx`；回调改为 `onQueueClaim/onQueueDrag/onQueueRelease`（移除 `onHandle*` / `onBody*`）；`EgDeckRelease` 用 `queueCommitted` 替代 `committed`/`dismissed`。
- **程序化展开保持不变**：`expandTop()` / `collapseExpanded()` / 返回键收起仍可用；`onExpandRequested` 首帧 `releaseStart=1` 直接就位满屏再独立 reveal 260ms；展开层保留 `drawWithContent + clipPath` 裁剪。
- **测试**：新增 `EgQueueSwipeTest` 与 `EgDeckTouchRouterQueueTest`（横条 passive 放行按钮、卡身上滑跟手/长阈值提交/拉出再拉回取消/不看甩速/向下 passive/横向仍转横滑/取消），删除 `EgExpandGestureTest` / 旧 `EgDeckTouchRouterExpandTest`；Android-only `:egui:assemble :egui:testAndroidHostTest` 全绿；`tools/check_egui_architecture.py` 升 **0.17.0 / Skill V1.16.0**。

## 0.16.0（Skill V1.15.0：修复展开白屏闪与生硬，丝滑交叉渐显）

- **展开缓动放柔**：`ExpandDurationMs = 420`（420ms 展开动画），缓动改 `CubicBezierEasing(0.4, 0, 0.2, 1)`（缓和加速 / 减速），解决 340ms 激进曲线起步过猛、第一帧整卡突然放大裁字的问题。
- **消除空白卡面停留**：旧内容 `FadeStart = 0.02 → ScaledFadeEnd = 0.16` 快速退场；全屏内容新增 `ExpandPageFadeStart = 0.02 → ExpandPageFadeEnd = 0.42` 与纯函数 `expandPageAlpha(progress)`，在扩大中的卡片圆角窗口内提前淡入，与旧内容交叉过渡，不留空白纯色卡面。
- **新内容裁剪在扩展窗口内**：`EgPopupExpandLayer` 的全屏自适应内容改用 `Modifier.drawWithContent + Path + clipPath` 按当前 `pose`（left/top/scaledWidth/scaledHeight/cornerPx）实时裁剪，正常字号新内容不会提前浮到卡片外，也不会把旧字放大裁切；旧内容归零时新内容已可见。
- **保留铺满后独立 reveal**：`PageRevealDurationMs = 260` 仍保留，驱动交互阈值与程序化展开；拖动提交展开期间 `revealProgress` 取 `expandPageAlpha(progress)` 与 reveal 的较大值，无回退闪烁。
- **测试**：`EgPopupExpandScaleTest` 新增 `expandPageAlpha` 端点 / 单调 / 与旧内容重叠无空窗断言；Android-only `:egui:assemble :egui:testAndroidHostTest` 全绿；`tools/check_egui_architecture.py` 升 **0.16.0 / Skill V1.15.0**。

## 0.15.0（Skill V1.14.0：横条上拉改为整卡 Q 弹；展开动画丝滑接力）

- **移除顶部流体拉伸**：删除 `EgExpandGesture.elasticTopLiftAt` 与 `EgPopupCardSurface` 的 `drawBehind + Path` 顶部钟形绘制；横条固定在卡片顶部触控区中心，随整卡一起移动，不再拉出尖角。
- **整卡跟手**：按住横条上拉时，顶卡整卡 `translationY` 向上跟手并轻微放大（`FollowDrag = 128dp`、`DragScaleBoost = 0.022f`，`dragScale()` 与 lift 同源）；拖动 / 轻触 / 取消 / 提交姿态连续，不做局部变形。
- **统一 Q 弹回位**：轻触整卡托起 `TapBounceLift = 12.dp` 后按 `BounceDampingRatio = 0.46f` / `BounceStiffness = 330f` 弹簧回落；短拉 / 拉出阈值再拉回按 `CancelDampingRatio = 0.60f` / `CancelStiffness = 280f`（与左右滑取消一致）整卡 Q 弹归位；保留提交阈值 `CommitDrag = 72dp` 且只看松手时当前行程、不看甩速。
- **展开丝滑接力**：`EgPopupExpandScale.pose` 新增 `startLiftPx` / `startScale` 参数；提交时展开层 `p=0` 精确继承拖动最后一帧的整卡姿态（上移 + 轻微放大），用 `ExpandDurationMs = 340` + `CubicBezierEasing(0.2, 0, 0, 1)` 平滑等比放大到铺满宿主，无跳回原位、无顶部缩回顿挫；后续旧内容淡出 / 全屏 reveal 保持原两阶段。
- **测试**：更新 `EgExpandGestureTest`（移除流体曲线测试，新增 `dragScale` 与常量）、`EgPopupExpandScaleTest`（新增提交起始姿态连续 + 单调测试）；Android-only `:egui:assemble :egui:testAndroidHostTest` 全绿；`tools/check_egui_architecture.py` 升 **0.15.0 / Skill V1.14.0**。

## 0.14.0（Skill V1.13.0：SDK 内置中英文切换；全弹窗统一走排队）

- **SDK 内置中英文**：新增 `EgStrings.kt`：`EgLanguage.Chinese("zh") / English("en")`、`LocalEgLanguage`（默认中文）、`EgLanguageProvider(language)`；`EgTheme(language = ...)` 可直接提供语言；`EgStrings.cancel/confirm` 与 `eglcPanelTexts/egmPanelTexts` 提供全部内置中英文文案。
- **面板默认本地化**：`EgEglcPanel(state, texts = null, …, onClearRequest, modifier)`（文案 22 字段）、`EgEgmPanel(state, texts = null, …)`（14 字段）；`texts == null` 自动按当前 `LocalEgLanguage` 取 `EgStrings`，仍可传自定义覆盖。排队卡片 `cancelText` / `confirmText` 留空时自动取内置中英文默认值。
- **所有弹窗只走排队**：移除 `EgEglcPanel` 内嵌 `GlassDialog` 清空确认弹窗与 `showClearConfirm` / `onClearDismiss` / `onClearConfirm` / `clearDialog*` 字段；清空按钮仅 `onClearRequest`，由宿主 `LocalEgPopupDeck.current?.push(...)` 打开排队确认卡。SDK 源码已无 `GlassDialog` / `AlertDialog` / `BasicAlertDialog`；架构检查把「SDK 不得含其它弹窗」与「Skill 规定所有弹窗必须走 EgPopupDeck」设为门禁。
- **测试**：新增 `EgStringsTest`（中英文按钮 / 面板文案完整性 / 语言 code）；Android-only `:egui:assemble :egui:testAndroidHostTest` 全绿；`tools/check_egui_architecture.py` 升 **0.14.0 / Skill V1.13.0**。
- **说明**：SDK 无法运行时拦截宿主自己直接调用的系统 / 其它库 Dialog；SDK 侧保证自身只提供 `EgPopupDeck` 一种弹窗，Skill 红线 + 架构检查约束宿主所有弹窗走排队。

## 0.13.1（Skill V1.12.1：横条改顶部流体拉伸 + 缩回后整卡 Q 弹；左滑拉回弹簧放慢）

- **顶部流体拉伸（不再整卡上提）**：`EgExpandGesture.elasticTopLiftAt(x, cardWidthPx, cornerPx, liftPx)` 按中心 `cos²` 钟形计算顶边鼓起：中心精确等于拉伸量，两侧平滑回落并贴回顶边，钟形半宽 `w*0.16 + lift*0.35` 随拉高变宽（把附近线条一起带起）、限制在圆角内。`EgPopupCardSurface` 改为外层 `Box`（`drawBehind + Path` 用卡面同色填充并向下重叠圆角半径遮缝），卡片 `Card` 本体仍在原位；视觉横条独立画在 `Card` 裁剪层之外，随峰 `translationY` 上移；`EgPopupCardItem` 移除整卡 `- handleLift` 位移，`EgPopupExpandLayer` 也不再有跟手位移。
- **缩回后整卡 Q 弹**：`ExpandHolder.bounce` 驱动顶卡缩放；松手未提交时先把顶边缩回（轻触先顶起 `TapBounceLift = 10dp`），随后 `BounceScaleBoost = 0.028f`（70ms 起跳）→ `BounceDampingRatio = 0.42f` / `BounceStiffness = 420f` 弹簧回落（可轻微压缩过冲）；提交时顶边 90ms 快速缩回、展开层从原位等比放大铺满。
- **左滑拉回弹放慢变柔**：`EgEdgeDrawPose.historySpringEase` c1 1.35 → **1.22**（峰值≈1.046）；`HISTORY_RESTORE` 提交单独用 `HistoryCommitDampingRatio = 0.92f` / `HistoryCommitStiffness = 300f` / 初速度上限 `HistoryCommitMaxVelocityFactor = 1.2×屏宽/s`（右滑仍 700/0.88/3×）；取消回位刚度 220（右滑 280）。
- **测试与检查**：`EgExpandGestureTest` 增 2 项顶部流体钟形测试（共 10）；`EgPopupEdgeGestureTest` 增 1 项左滑弹簧减速断言（共 11）；Android-only `:egui:assemble :egui:testAndroidHostTest` 70 项全绿；`tools/check_egui_architecture.py` 升 **0.13.1 / Skill V1.12.1**。
- **未验证**：真机观感待宿主确认（流体拉伸轮廓、缩回→整卡 Q 弹节奏、左滑拉回速度）。

## 0.13.0（Skill V1.12.0：横条改为轻触 Q 弹回位、按住上拉跟手、松手越阈值才缩放展开）

- **新交互**：牌堆顶部横条不再“按下即跟手缩放、30% 进度或 900dp/s 甩速就展开”。现在：
  - 轻触横条 / 短拉 / 按住未拉出阈值 / 拉出阈值后再拉回（松手时当前向上行程 < `CommitDrag = 72dp`）→ 不展开，只做 Q 弹回位：`TapBounceLift = 10dp` 顶起后 `BounceDampingRatio = 0.42f` / `BounceStiffness = 420f` 弹簧回落（可向下过冲回稳）；
  - 按住上拉 → 顶卡跟手向上位移（`FollowDrag = 128dp` 参考行程，向下拖动夹到 0），不缩放；拖动期不挂载展开层；
  - 松手瞬间当前向上行程 ≥ 72dp → 提交展开当前顶卡完整活动页：展开层从 p=0 + 当前抬升位移无缝接力，等比弹簧 `CommitDampingRatio = 0.72f` / `CommitStiffness = 220f` 放大铺满宿主，跟手位移随缩放进度收敛到 0；铺满后启动 260ms 独立 reveal 渐显页面内容；不再看甩速（拉出后拉回阈值内仍回弹）。
- **纯函数 / 路由 / 渲染**：`EgExpandGesture` 改为 `CommitDrag = 72.dp` / `FollowDrag = 128.dp` / `TapBounceLift = 10.dp` / `BounceDampingRatio = 0.42f` / `BounceStiffness = 420f` / `CommitDampingRatio = 0.72f` / `CommitStiffness = 220f` + `followProgress(dragUpPx, followDragPx)` + `shouldExpand(dragUpPx, commitDragPx)`；移除旧 `FullDrag / CommitFraction / FlingVelocity / progress(...)`。`EgDeckTouchRouter` 的 `EgDeckTouchConfig` 改为 `handleCommitDragPx` / `handleFollowDragPx`；`onHandleRelease(progress, velocityYPx, committed)` 的 `committed` 只看松手时当前位置，`velocityYPx` 仅作弹簧初速度。`ExpandHolder` 新增 `liftPx / liftAnim / releaseLift / liftStarted`，顶卡与展开层在 `graphicsLayer` 读取抬升位移（拖动 / 回弹不重组 Host）。
- **回归测试**：`EgExpandGestureTest` 重写（8 项：跟手进度、向下/越界夹取、仅当前位移阈值、拉出后拉回不提交、常量区间、routeHit）；新增 `EgDeckTouchRouterExpandTest`（8 项：轻触、短拉跟手、阈值提交、拉出后回拉、快甩不提交、向下不提交、横滑转交、cancel）；Android-only `:egui:assemble :egui:testAndroidHostTest` 全绿；`tools/check_egui_architecture.py` 升 **0.13.0 / Skill V1.12.0** 并加新规则断言。
- **不变**：`EgTabContent` 整页平移 + 旧页 1/4 视差 + 缩放退后；左滑只拉回（顶卡冻结 + `LayerEdgePreview` 覆盖拉回）；永久关闭 / 全部销毁 `nextId=1` / 循环牌堆；上滑等比展开 + 圆润圆角；默认底栏固定在 `Scaffold(bottomBar)` 不参与转场。

## 0.12.2 修复（Skill V1.11.2：EgTabContent 改为完整页面级切页转场——整页平移 + 旧页 1/4 视差 + 缩放退后，约 300ms）

- **问题**：0.12.1 的 `EgTabContent` 只有 20dp 微滑 + 旧页静止（`ExitTransition.None`），新页一开始就几乎盖满旧页，肉眼仍是“闪一下换页”，没有过渡感。
- **重写 `EgTabContent` 转场**（公开签名 `EgTabContent(selectedIndex: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit)` 与 `EgNavigationBar` 5 参数白名单不变）：
  - 不透明页面保留：外层 `Box(modifier.fillMaxSize().background(MiuixTheme.colorScheme.background))` + 每页 `Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background).zIndex(if (index == selectedIndex) 1f else 0f))`，新页 `zIndex 1` 盖在旧页之上。
  - 新页：`slideInHorizontally(initialOffsetX = { fullWidth -> egTabEnterOffsetPx(dir, fullWidth) }) + scaleIn(initialScale = EgTabEnterStartScale = 0.98f)` —— **整页宽度**从方向侧滑入（前进 `dir = +1` 从右 `+fullWidth → 0`，后退 `-1` 从左 `-fullWidth → 0`），同时缩放 0.98 → 1。
  - 旧页：`slideOutHorizontally(targetOffsetX = { fullWidth -> egTabExitOffsetPx(dir, fullWidth) }) + scaleOut(targetScale = EgTabExitScale = 0.96f)` —— 向相反方向做 **1/4 屏宽**（`EgTabExitParallaxFraction = 0.25f`，`egTabExitOffsetPx(dir, w) = -dir × round(w × 0.25)`）视差平移，并轻微缩小 1 → 0.96，形成「旧页退后缩小 + 新页整页平移覆盖」的明显过渡。
  - 时长 **300ms**（`EgTabTransitionDurationMs = 300`，280–320 区间），缓动 `CubicBezierEasing(0.2f, 0f, 0f, 1f)`；纯函数 `egTabSlideDirection(initial, target)`、`egTabEnterOffsetPx(dir, widthPx)`、`egTabExitOffsetPx(dir, widthPx)`。
  - **全程不透明、无透明度淡变 / 无交叉淡变**：无 `fadeIn` / `fadeOut` / alpha / `delayMillis` / `SizeTransform`；已移除 0.12.1 的 `ExitTransition.None` 20dp 微滑；任何时刻整屏都是满不透明页面 → 无黑闪、无亮度凹陷、无重影、无尺寸抖动；任意 Tab 数 / 连续快速点击都不闪不叠。宿主标准接法不变（`EgTabContent(selectedIndex = selectedTab) { tab -> when (tab) { … } }`，禁止裸 `when (selectedTab)`）。
- **回归测试与检查**：`EgTabContentTest` 重写为纯函数（方向 / 进入整页全宽偏移 / 旧页 1/4 视差偏移 / 常量区间 300ms·0.25·0.96·0.98）+ 源码结构断言（含 `slideInHorizontally`、`slideOutHorizontally`、`scaleOut`、`scaleIn`、`zIndex`、双层背景、全宽偏移 `egTabEnterOffsetPx(dir, fullWidth)` / `egTabExitOffsetPx(dir, fullWidth)`；禁含 `ExitTransition.None` / `fadeIn` / `fadeOut` / `delayMillis` / `SizeTransform` / `AnimatedVisibility` / `.alpha(`）；`tools/check_egui_architecture.py` 版本升 **0.12.2 / Skill V1.11.2** 并加对应断言；Android-only `:egui:assemble :egui:testAndroidHostTest` + 架构检查全 PASS（见下方测试行）。
- **保持不变**：0.12.0 / 0.12.1 的左滑「只拉回来不推出去」（顶卡冻结 + `LayerEdgePreview` 覆盖拉回）与上滑等比展开 + 圆润圆角逻辑完全未动。

## 0.12.1 修复（Skill V1.11.1：EgTabContent 转场改不透明页面覆盖式轻微滑入，消除黑闪 / 叠影）（历史：0.12.2 已改为完整页面级转场）

- **问题（真机录屏逐帧）**：0.12.0 的 `EgTabContent` 在 `AnimatedContent` 里同时跑旧页淡出 + 延迟淡入新页 + 缩放，两页都没有不透明背景：转场中间帧整页发暗 / 发黑（亮度突然下陷、只剩底部导航），同时新旧页面文字重叠成幽灵叠影，非常刺眼。
- **重写 `EgTabContent` 转场**（公开签名 `EgTabContent(selectedIndex: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit)` 不变，`EgNavigationBar` 不变）：外层 `Box(modifier.fillMaxSize().background(MiuixTheme.colorScheme.background))` + 每页 `Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background).zIndex(if (index == selectedIndex) 1f else 0f))`，**双层不透明 Miuix 主题底色**、进入的新页永远盖在静止旧页之上；`AnimatedContent` 转场改为 `slideInHorizontally(tween(EgTabTransitionDurationMs = 240ms, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)), initialOffsetX = { egTabSlideStartOffsetPx(dir, slideDistancePx) }) togetherWith ExitTransition.None`（方向 `egTabSlideDirection(initial, target)`：前进 +1 从右侧 +`EgTabSlideDistanceDp = 20dp` 滑入，后退 −1 从左侧 −20dp 滑入；旧页 `ExitTransition.None` 静止不透明作底）。**无交叉淡变**、无 `fadeIn` / `fadeOut` / `scaleIn` / `scaleOut`、无延迟、无透明度动画、无 `SizeTransform`；任何时刻整屏都是满不透明页面 → 无黑闪、无亮度凹陷、无文字叠影，任意 Tab 数 / 连续快速点击都不闪不叠。宿主标准接法不变（`EgTabContent(selectedIndex = selectedTab) { tab -> when (tab) { … } }`，禁止裸 `when (selectedTab)`）。
- **回归测试与检查**：`EgTabContentTest` 重写为纯函数（方向 / 滑入偏移 / 时长 220–260ms / 距离 16–24dp）+ 源码结构断言（含不透明背景 ≥2 处、`slideInHorizontally`、`ExitTransition.None`、`togetherWith`、`MiuixTheme.colorScheme.background`、`CubicBezierEasing`、`zIndex(`；禁含 `fadeIn` / `fadeOut` / `scaleIn` / `scaleOut` / `delayMillis` / `SizeTransform` / `AnimatedVisibility` / `.alpha(`）；`tools/check_egui_architecture.py` 版本升 **0.12.1 / Skill V1.11.1** 并新增上述断言；Android-only `:egui:assemble :egui:testAndroidHostTest` + 架构检查全 PASS（见下方测试行）。
- **保持不变**：0.12.0 的左滑「只拉回来不推出去」（顶卡冻结 + `LayerEdgePreview` 覆盖拉回）与上滑等比展开 + 圆润圆角逻辑完全未动。

## 0.12.0 变更（Skill V1.11.0：左滑=覆盖式拉回且顶卡冻结 / 新增 EgTabContent Tab 转场）

- **左滑（`HISTORY_RESTORE`）语义纠正为纯「拉回来」的覆盖式预览，当前顶卡原地完全冻结**：用户明确「右滑=把当前顶卡推出去（现有 `STACK_PREVIOUS` 逻辑不变）；左滑=把之前划走的底部活跃卡从屏幕右侧拉回来覆盖到顶上，顶卡必须原地不动（不跟手左移、不旋转、不缩放、不下沉）」。撤销 0.11.2 的居中抬升（删除 `restoreScale / restoreY / restoreRotation / restoreX / restoreDim / restoreShadow / restoreTintAlpha`）与 0.11.0 的顶卡跟手左移；恢复 `EgEdgeDrawPose.LayerEdgePreview = 140f` 预览层（高于顶卡 `LayerTop=100` 与离场卡 `LayerLeaving=120`）、`isHistoryEdge` 顶卡冻结分支（translation 0 / rotation 0 / scale 1 / y 0）、`topFollowFactor(targetKind)`（`HISTORY_RESTORE` → 0f，其余 → 1f）与 `backgroundParallaxX` 对 `HISTORY_RESTORE` 归零（顶卡与后台卡都不动）；`EgPopupDeck` 把 `HISTORY_RESTORE` 目标卡从栈层剔除、改在预览浮层绘制并带 Q 弹：`historyX(p, dir, hostWidth, cardWidth) = -dir × exitDist × (1 − historySpringEase(p))`（`dir = -1` 时 `p=0` 整卡在右侧屏外、`p=1` 精确居中与顶卡重合，弹簧轻微过冲越过中心）、`historyScale(p) = 0.92 + 0.08 × ease`（0.92→1）、`historyRotation(p, dir) = -dir × 2.2° × (1 − ease)`、`historyY(p, hostH) = hostH × 0.018 × (1 − ease)`、`historyAlpha(p) = (p ≤ 0 ? 0 : 1)`，全部走 `historySpringEase`（back-out，c1=1.35，峰值≈1.06）。提交 `goNext` 后目标卡无缝接管为顶卡、旧顶卡沉到 depth1；取消时预览卡滑回屏外、顶卡保持不动；循环队列 / 永久关闭 / commit ledger 状态机不变。
- **新增 `EgTabContent` 底部 Tab 切页内容转场**（历史：0.12.0 的交叉淡变转场已在 0.12.1 改为不透明页面覆盖式滑入）：公开 `@Composable fun EgTabContent(selectedIndex: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit)`，内部 `AnimatedContent(targetState = selectedIndex)`，Miuix 风格克制 Q 弹转场（约 220–260ms）：进入 `fadeIn(220ms) + scaleIn(0.965) + slideInHorizontally(240ms)`（前进/后退按索引方向 ±w/14），离开 `fadeOut(150ms) + scaleOut(0.985)`；内容包 `Box(Modifier.fillMaxSize())`，尺寸稳定、切页不闪白不重叠、支持任意 Tab 数。**宿主标准接法**（底部 `EgNavigationBar` 的 `selectedIndex` 变化时）：
  ```kotlin
  EgTabContent(selectedIndex = selectedTab) { tab ->
      when (tab) { 0 -> PageA(); 1 -> PageB(); else -> PageC() }
  }
  ```
  **禁止裸 `when (selectedTab)` 直接切换页面内容**（无过渡、生硬瞬切）；`EgNavigationBar` 参数白名单不变（`items, selectedIndex, onSelect, modifier, backdrop`）。
- **上滑展开保持 0.11.2**：等比缩放（`scale = 1 + (coverScale − 1) × p`，`scaleX` 与 `scaleY` 恒相等）+ 圆角更圆润（`CornerShrinkStart = 0.82`、`CornerRoundnessBoost = 0.30`、`cornerRoundness` / `cornerShrink`）。
- **测试与检查**：重写 `EgPopupEdgeGestureTest` 左滑覆盖拉回姿态断言（顶卡零变化 `topFollowFactor(HISTORY_RESTORE)==0`、`historyX/Y/Scale/Rotation/Alpha` 端点与过冲、右滑顶卡仍跟手、`backgroundParallaxX` 归零）、新增 `EgTabContentTest`；`tools/check_egui_architecture.py` 升版本断言 0.12.1 / Skill V1.11.1 并新增断言（`EgTabContent` 存在且公开、Skill 含 Tab 转场接入说明、旧左滑 `restore*` / 顶卡跟手左移已清除、`historyX` / `LayerEdgePreview` 已恢复）；Android-only `:egui:assemble :egui:testAndroidHostTest` + 架构检查全 PASS（见下方测试行）。

## 0.11.2 变更（Skill V1.10.2：左滑拉回改居中抬升 / 上滑展开恢复等比 + 圆角更圆润）

- **左滑拉回（`HISTORY_RESTORE`）改为居中抬升，修复「两张卡左右并排分屏」**：底部活跃卡不再用 `historyX` 从屏幕右缘整卡横移滑入（同时顶卡镜像左移导致两卡各占半屏、中间露大空隙）；改为留在居中牌堆下层原地抬升到顶卡姿态，与右滑 `STACK_PREVIOUS` 同构。新增 `restoreScale / restoreY / restoreRotation / restoreX / restoreDim / restoreShadow / restoreTintAlpha(p, depth)`，按 `historySpringEase`（back-out，c1=1.35，峰值≈1.06）从深度基线插值到顶卡姿态（p=0 与深度卡逐项同值、p=1 精确为顶卡姿态，轻微过冲 Q 弹）；删除 `historyX / historyScale / historyY / historyRotation / historyAlpha`、`LayerEdgePreview` 预览浮层与相关常量。顶卡仍跟手左移 / 旋转 / 缩放 / 下沉（与右滑镜像对称）；循环队列、永久关闭、commit ledger 状态机不变。
- **上滑展开恢复等比缩放**：撤销 0.11.0 的「高度先拉长、宽度滞后」非等比，`EgExpandPose` 恢复 `scale = 1 + (coverScale − 1) × p`（`coverScale = max(hostW/cardW, hostH/cardH)`，`scaleX` 与 `scaleY` 恒相等，字段保留兼容）；`p=1` 精确覆盖宿主，无白边 / 裁切。
- **展开圆角更圆润柔和**：`CornerShrinkStart` 由 0.72 推迟到 **0.82**；新增 `CornerRoundnessBoost = 0.30` 与纯函数 `cornerRoundness(p)`（1 → 1.30 平滑增益，p=0 为 1 不跳变）、`cornerShrink(p)`（0.82 之前为 0，之后 `1 − (1 − t)²` 平滑收拢）；视觉圆角 `cornerPx = 原始圆角 × scale × cornerRoundness(p) × (1 − cornerShrink(p))`：`p=0` 等于原卡圆角、`[0, 0.82]` 单调不减、`[0.82, 1]` 单调递减到 0（全屏方形铺满宿主）。
- **测试**：重写 `EgPopupEdgeGestureTest` 的居中抬升（`restore*`）断言与 `EgPopupExpandScaleTest` 的等比 + 圆角单调性断言；Android-only `:egui:assemble :egui:testAndroidHostTest` 通过（46 项）；`python3 tools/check_egui_architecture.py` PASS=84（0 FAIL）。

## 0.11.1 变更（Skill V1.10.1：决策纯函数单测 / 低层接线 API 归类 / 健壮性与清理）

- **手势决策单测**：为 `EgEdgeGesture`（`commit` / `overscrollPx` / `projectedVelocity` / `commitInitialVelocity` / `thresholdPx`）、`EgEdgeCommitLedger`（`begin` / `settle` / `finalizePending` / `cancel` 代次与只落账一次）、`EgExpandGesture`（`progress` / `shouldExpand` / `routeHit`）补 commonTest 用例；替换两条恒真断言为有约束力的端点 / 单调 / 对称断言。
- **低层接线 API 归类**：`finishLeaving` / `releaseEdgeTarget` / `isLeaving` / `leavingTokenFor` / `leavingCards` 在 KDoc 与 Skill 方法表标注为自绘宿主低层接线（常规宿主不直接调用），签名不变。
- **只读列表返回快照**：`cards` / `closedCards` / `forwardCards` getter 改为 `.toList()` 快照，外部无法改到内部状态。
- **`clear()` 退场代次对称**：`clear()` 先推进 `leaveToken` 并清空旧 `_leaving` 再 park 当前活跃卡，与 `clearImmediately()` 对齐；`push()` 空牌堆分支补 `_closed.clear()` 防御。
- **清理**：发布约定头注释版本号更新；删除未引用的 `GenerateVersionInfoTask.kt`；修正 forward 过期注释；`EgEdgeDrawPose.commitTravel` 委托 `EgEdgeGesture.commitTravel` 去重。
- **Skill V1.11.1**：步骤 9 动作枚举去重「刷新」；补低层接线 API 归类；版本锚点对齐 0.12.1。
- **测试**：Android-only `:egui:assemble :egui:testAndroidHostTest` 通过（42 项）；`python3 tools/check_egui_architecture.py` PASS=81（0 FAIL）。

## 0.11.0 变更（Skill V1.10.0：关闭 API 收口 / 牌堆重置 / 拉回弹簧 / 非等比展开）

- **关闭 API 收口为 `internal`**：`dismissTop()`、`dismissCard(id)`、`clear()`、`clearImmediately()` 移出公开 API，仅供 SDK 内 Host / 卡片 Cancel·Confirm / 返回键 / 展开桥使用；宿主只保留 `push(...)` 创建入口 + 卡片手势（上滑关闭、左右循环、横条上拉展开）+ 返回键 `handleBack()`。**宿主页面只放一个「新加卡片」按钮，禁止再放「关闭最上 / 全部关闭」等关闭按钮**。
- **全部销毁后重新从 1 编号**：最后一张活跃卡关闭或 `clear()` / `clearImmediately()` 后整副重置 `nextId=1`、清空 `_closed`（`closedCount=0` / `closedCards=[]`）与 `_forward`；`push()` 空牌堆时清掉残留 `_leaving` 并递增离开 token，新 id=1 不与旧退场冲突、旧计时器不误删新卡；部分关闭时编号继续递增。
- **左滑拉回镜像 Q 弹**：`HISTORY_RESTORE` 不再让顶卡静止；顶卡与右滑一样跟手横移 / 倾斜 / 缩放 / 下沉，后台同样视差；预览卡 `historyX/Y/Scale/Rotation` 改走 back-out 弹簧 `historySpringEase`（缩放 0.90→1、轻微旋转、抬升与过冲回弹），提交 / 取消同一套弹簧。
- **非等比展开（高先拉长、宽慢跟上）**：`EgExpandPose` 新增 `scaleX` / `scaleY`（`scale` 保留为几何平均兼容），高度用 easeOutCubic 领先、宽度用 smoothstep 滞后，`p=0` 原卡尺寸、`p=1` 精确覆盖宿主；宿主 `graphicsLayer` 改用 `pose.scaleX` / `pose.scaleY`；中间进度 `scaledHeight/cardH > scaledWidth/cardW`，宽高单调不倒退。
- **测试**：新增 `EgPopupDeckClosedTest` 全关重置 / 局部递增 / 离场冲突用例、`EgPopupEdgeGestureTest` 弹簧姿态用例、`EgPopupExpandScaleTest` 非等比用例；Android-only `:egui:assemble :egui:testAndroidHostTest` 通过（17 项）；`python3 tools/check_egui_architecture.py` PASS=81（含关闭 API internal 与展开非等比断言）。

## 0.10.2 变更（Skill 文档 V1.9.1：EGS 收紧 + 宿主页面装配契约）

- **SDK 源码无变更**：`com.elegantgeek.egui:egui:0.10.2` 与 0.10.1 的 API / 行为一致（仅为携带更新后的 Skill 文档与版本号）。
- **Skill V1.9.1（EGS 4.0.0 收紧）**：新增 `A` 键复用「宿主页面装配」契约，精简事实快照 / 流程 / 红线中的重复描述；修正悬浮导航栏版式基线（内容全高从胶囊下穿过，`innerPadding` 只进滚动 `contentPadding` / 尾部留白，禁止 `Modifier.padding(innerPadding)` 裁视口）；补齐 `layerBackdrop` 捕获层边界与自采样 logcat 判据、`miuix-icons-symbol:0.9.5` 显式依赖、`miuix-blur` minSdk 33 的 `overrideLibrary` + `isRuntimeShaderSupported()` 门控。
- **测试**：`python3 tools/check_egui_architecture.py` PASS=70；Android-only `:egui:assemble :egui:testAndroidHostTest` 通过；Maven 打包复验。

## 0.10.1 修复（关闭即永久移出，不可被横滑恢复）

- **`EgPopupDeck` 关闭不可恢复 + 循环牌堆**：活跃牌堆 `[A,B,C]` 右滑 `C` 沉底得 `[C,A,B]` 显示 `B`，继续右滑循环；左滑把最底部活跃卡升顶回退；`canGoPrevious` / `canGoNext` 只看 `_cards.size > 1`，仅 1 张时两向均 `BOUNDARY`。`goPrevious()`、`goNext()`、`previousPreviewCard`、`nextPreviewCard`、`releaseEdgeTarget` 只操作 `_cards`，绝不从 `_closed` 拉回已关闭卡片；`_closed` 仅保留为 `closedCount` / `closedCards` 只读诊断记录，`_forward` 恒空（兼容保留）；`EgPopupNavResult.RESTORED` 仅兼容保留，不再返回。
- **测试**：新增 `EgPopupDeckClosedTest`（commonTest，纯状态机）覆盖 A/B/C 三连右滑循环、右滑后左滑回退、关闭后循环不复活关闭卡、全部关闭后新 push、单卡双向 boundary，每步 `checkInvariants()`。
- **Skill V1.8.1**：同步关闭语义与排障说明。

## 0.10.0 变更（纯度清理 + 破坏性 API 改名）

- **移除历史 View 模块**：删除历史 View 层模块目录、`settings.gradle.kts` include 及 README / 文档 / 检查脚本中的全部说明；仓库只含 10 个完整上游 `miuix-*` + `:egui`。
- **公开 API 统一 `Eg*` 前缀**：`EgPopupEdgeGesture.kt` 的公开枚举更名为 `EgEdgeTargetKind`，同步 `EgPopupDeck` 引用与文档；按 SemVer 破坏性调整升版 0.9.0 → **0.10.1**。
- **清理过时注释**：`EgPopupDeck.kt` 中依赖 Demo 的说明改为「宿主的同层底部导航栏」通用表述。
- **重写 `AGENTS.md`**：替换上游旧开发说明为当前 EGUI 仓库规则（完整上游 Miuix 不改、EGUI 只做 `:egui` 加法、无 Demo/APK、校验与 egr 发布）；移除失效 Demo 命令。
- **检查脚本重命名**：检查脚本更名为 `tools/check_egui_architecture.py`，并加入模块集合严格校验、无历史模块/旧工具引用、公开顶层声明 Eg 前缀检查。
- **清理旧产物**：删除本地历史旧减法压缩包；仓库无旧方案目录 / 压缩包 / 脚本。
- **文档同步**：README / `docs/EGUI-SKILL.md`（V1.8.1）/ `.user_skills/egui/SKILL.md` / 两份本地副本 / 飞书权威文档逐字节一致。

## Release

- 最新 Release：<https://github.com/ElegantGeek/egui/releases/tag/v0.12.1>
- 发布资产（4 件）：`EGUI-0.12.1-maven.zip`（自包含本地 Maven 仓库：EGUI + 完整上游 Miuix 0.9.5 必要模块）、`EGUI-0.12.1-src.zip`（源码包）、`EGUI-CHANGELOG-v0.12.1.md`、`EGUI-SHA256SUMS-v0.12.1.txt`；无 APK，不含旧减法压缩包。
- 许可：EGUI 与 Miuix 均为 Apache-2.0；见 `LICENSE` 与 `THIRD_PARTY_NOTICES.md`。

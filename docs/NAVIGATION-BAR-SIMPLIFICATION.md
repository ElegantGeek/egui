# EGUI 导航栏精简规范与上游同步模板（0.7.0 起，0.7.1 信息架构更新）

> 本文件是 EGUI 对上游 [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) 导航栏做**硬精简**的唯一权威规范，面向未来维护者与 AI：每次同步上游 Miuix 后，按第 5 节「上游同步 SOP」批量处理导航栏精简，并以第 6 节的自动检查脚本验收。
>
> 本文件与 `docs/EGUI-SKILL.md` 分工不同：`EGUI-SKILL.md` 面向接入方讲「怎么用 EGUI」；本文件面向维护者讲「EGUI 相对上游删掉了什么、锁定了什么、同步时不能回退什么」。

## 1. 目的与适用范围

- **背景**：EGUI 是固定以上游 Miuix 为基线的硬分叉。上游 Miuix 提供了一整套导航变体（底部导航栏、悬浮导航栏、导航 Rail、玻璃导航栏/ Rail、拖拽指示器等），EGUI 只保留**一个**底部悬浮玻璃导航栏组件，其余变体一律删除，避免 Demo 与 SDK 暴露多余样式/交互旋钮。
- **适用范围**：
  - SDK 模块 `:egui`（`egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/`）对外公开的导航栏组件；
  - 宿主 Demo（`egui-app`）的导航栏接线、设置项、i18n 词条；
  - 上游 `miuix-ui` / `miuix-glass` / `miuix-material` 中被精简组件复用或牵连的内部实现；
  - 四份 Skill/接入文档与版本号同步。
- **不适用**：`miuix-nav`（导航栈、预测返回、返回手势）整模块保留，不属于本精简范围；其他玻璃组件（面板、弹窗、卡片、搜索浮层等）不在本文件约束内。

## 2. 唯一导航栏契约

### 2.1 公开签名

`:egui` 对外只暴露以下两个模型/组件（包名 `com.elegantgeek.egui.ext`，前缀 `Eg*`）：

```kotlin
@Composable
fun EgNavigationBar(
    items: List<EgNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
)

@Immutable
data class EgNavItem(
    val icon: ImageVector,
    val label: String,
    val contentDescription: String? = null,
)
```

- `backdrop` 类型是 miuix-blur 的 `top.yukonga.miuix.kmp.blur.Backdrop?`，仅作为玻璃采样源；不传（`null`）时回退到主题色实底材质。
- **参数白名单只允许**：`items, selectedIndex, onSelect, modifier, backdrop`。
- **禁止出现的参数/旋钮**（上游变体上有，EGUI 全部锁死，不得再开放）：
  `style`、`shape`、`material`、`height`、`indicatorColor`、`selectedColor`、`unselectedColor`、`visible`、`alpha`、`stroke`、`shadow`、`alignment`、`displayMode`、`trailingAction`、`defaultWindowInsetsPadding`，以及任何样式/交互旋钮。

### 2.2 锁定视觉默认值

组件内部硬编码以下视觉，不对外暴露调整入口；同步上游时若上游默认值变化，只把动画/手势/布局 diff 移植进来，**颜色/形状/高度/材质等锁定项不得随上游放开**。

| 项 | 锁定值 | 说明 |
| --- | --- | --- |
| 选中色 | `MiuixTheme.colorScheme.primary` | 明确跟随主题主色；**删除**上游 `MiuixTheme.isDynamicColor` 动态取色分支 |
| 指示器 tint | `MiuixTheme.colorScheme.primary` | 指示器背景/按压色基于主色叠 alpha，不另取配色 |
| 高度 | 54 dp | 内部常量，不开放参数 |
| 形状 | 胶囊 shape | 胶囊圆角，固定 |
| 阴影 | `GlassShadows.Float` | 悬浮玻璃阴影 |
| 描边 | `GlassEdgeStrokes.forTheme(isDark)` | 按亮/暗主题取玻璃描边 |
| 材质 | `puredThinGlass` + `surfaceContainerHigh` 第三层 0.6 透明度 | 玻璃材质层级固定 |
| 显隐 | 常显 | 无 `visible` 显隐参数 |
| 图标/标签尺寸 | 来源上游既有布局常量 | 沿用上游尺寸与排版逻辑，不另设字号/图标尺寸参数 |

### 2.3 宽屏策略（无 Rail / 侧栏）

- 组件内部就是**单一底部悬浮玻璃导航栏**：`widthIn(max = 480.dp)` 居中，水平边距 16 dp，底部与水平 insets 由组件内部处理（保留 miuix-ui `InternalNavigationBarApi` 的 `navigationBarBottomPadding` 基础设施）。
- **任何宽度都不存在 rail / 侧栏 / 竖排分支**：宽屏不切换成侧边导航，页面自适应布局（如 `LocalIsWideScreen` / `shouldShowSplitPane()`）可保留，但那是页面分栏，不是导航 Rail。

### 2.4 主题色规则

- `selectedColor = MiuixTheme.colorScheme.primary`，指示器色同样固定取 `colorScheme.primary`。
- 代码中**不得**再出现 `isDynamicColor` 分支；主题主色来自 EGUI 固定主题色体系，不读壁纸动态取色。

### 2.5 `backdrop` 语义

- `backdrop` 是玻璃采样源：宿主用 miuix-blur 的 `rememberLayerBackdrop` 记录页面层并加到内容上，再把同一个 backdrop 传入本组件，玻璃才能采样到下层内容。
- 传 `null`（或运行时不支持着色器）时，回退为 `surfaceContainer` 实底材质，不报错。

### 2.6 宿主固定交互规则（不是设置项）

- `EgPopupDeck` 展开态（`egPopupDeck.isExpansionActive`）与牌堆浮层期间，Demo 在 `AppContent.kt` 里以**同一条 `EgNavigationBar(backdrop = null)`** 作为牌堆同层副本渲染；`isExpansionActive` 时隐藏主栏，回到牌堆后恢复。
- 这条规则是宿主固定行为，不进设置页、不暴露开关。

## 3. 允许 / 禁止导航栏组件清单

### 3.1 允许保留（EGUI 自身 + 复用的基础设施）

| 类别 | 符号 / 文件 | 说明 |
| --- | --- | --- |
| EGUI 公开组件 | `EgNavigationBar`、`EgNavItem`（`ext/EgNavigationBar.kt`） | 唯一对外导航栏 |
| miuix-nav | 整模块（导航栈 / 预测返回 / 返回手势） | 全部保留 |
| miuix-glass 基础设施 | `GlassMotion`、`GlassPanel`（`Modifier.glassPanel`）、`GlassPress`（`glassPressScale`）、`Glass.kt`、`GlassSearchOverlay.kt`、`GlassDialog*`、`GlassCard`、`NavigationDragTarget.kt`（拖拽几何内部基础设施）等 | 被其他组件复用，保留 |
| miuix-material 基础设施 | `GlassMaterials` / `GlassEdgeStrokes` / `GlassShadows` / `GlassShape` / `GlassStyle` / `GlassMaterial` / `isRuntimeShaderSupported` / `internal/GraphicsResourceLifecycle` | 玻璃材质与资源生命周期，保留 |
| miuix-ui 基础设施 | `internal/NavigationBarInsets.kt`（`navigationBarBottomPadding` 等） | 供 `EgNavigationBar` 取底部 inset，保留 |

### 3.2 禁止出现（上游变体，仓库中不得再存在）

| 模块 | 禁止文件 / 符号 |
| --- | --- |
| miuix-ui | `basic/NavigationBar.kt`：`NavigationBar` / `NavigationBarItem` / `FloatingNavigationBar` / `FloatingNavigationBarItem` / `NavigationBarDefaults` / `FloatingNavigationBarDefaults` / `NavigationBarDisplayMode` / `LocalNavigationBarDisplayMode` / `NavigationItem` / `NavigationBarItemColors` |
| miuix-ui | `basic/NavigationRail.kt`：`NavigationRail` / `NavigationRailItem` / `NavigationRailDefaults` / `NavigationRailState` / `NavigationRailValue` / `rememberNavigationRailState` 等 |
| miuix-ui 测试 | `commonTest/.../NavigationBarItemColorsTest.kt` |
| miuix-glass | `GlassNavigationBar.kt`、`GlassNavigationRail.kt`、`GlassNavigationBarLayout.kt`、`GlassNavigationIndicator.kt`、`NavigationRailInteraction.kt`（`NavigationDragTarget.kt` 已保留为基础设施，见 3.1） |
| miuix-glass 测试 | `commonTest/.../GlassNavigationDragTest.kt`；`desktopTest/.../` 下 `GlassNavigationActionTest.kt`、`GlassNavigationBarInteractionTest.kt`、`GlassNavigationBlurTest.kt`、`GlassNavigationColorTest.kt`、`GlassNavigationRailBadgeTest.kt`、`GlassNavigationRailInteractionTest.kt`、`GlassNavigationRailTest.kt`（`GlassRecompositionTest.kt` 中涉及 GlassNavigationBar/Rail 的用例一并删改） |
| 裸 token | `GlassNavigation`、`FloatingNavigationBar`、`NavigationRail` 不得出现在 `miuix-ui` / `miuix-glass` / `egui` 的 `src/*Main/kotlin` 中 |

### 3.3 `:egui` 依赖

- `api(projects.miuixUi)` + `implementation(projects.miuixBlur)` + `implementation(projects.miuixGlass)` + foundation。
- `:egui` 公共 API **不暴露** glass 类型；`backdrop` 只引用 miuix-blur 的 `Backdrop?`。

## 4. 实现文件地图

### 4.1 `EgNavigationBar.kt` 上游移植对应关系

`egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgNavigationBar.kt` 由上游 Miuix 0.9.5 以下文件移植合并而来：

| 上游文件 | 移植内容 |
| --- | --- |
| `miuix-glass/.../GlassNavigationBar.kt` | 底部导航栏主体布局、条目渲染、选中/未选中样式 |
| `miuix-glass/.../GlassNavigationIndicator.kt` | 胶囊指示器动画、按压态 |
| `miuix-glass/.../NavigationDragTarget.kt` | 拖拽/触摸目标区域与命中计算（几何算法移植进 `:egui` 私有副本） |

> 注：上游 `NavigationDragTarget.kt` 在 miuix-glass 内**保留为 internal 玻璃基础设施**，被 `GlassTabRow.kt` 的 `GlassSegmentedTabRow` / `ChipTabRow` 复用；`:egui` 的 `EgNavigationBar.kt` 自带私有移植副本（`EgDragTarget`、`egDragTarget`、`egIndicatorBounds`），**不依赖** miuix-glass 内部符号。仅服务 rail 的几何符号（`navigationSlotAt`、`navigationDragWidth`）不得回流到保留文件。

动画、手势、布局逻辑**保持上游原样**，只做两件事：① 锁定默认值（见 2.2）；② 删掉所有样式/交互旋钮（见 2.1）。

> 实现内部命名：私有条目内容 `EgNavBarItemContent`、私有指示器 `EgNavBarIndicator`、私有拖拽几何 `EgDragTarget` / `egDragTarget` / `egIndicatorBounds`；私有布局常量 `NavigationBarMaxWidth`（480 dp）、`NavigationBarHorizontalMargin`（16 dp）、`EgNavBarHeight`（54 dp）等。

### 4.2 删除与保留清单

- **删除**：见 3.2 表中的 miuix-ui / miuix-glass 全部导航栏/Rail 源码与测试。
- **保留**：见 3.1 表；`miuix-nav` 整模块、玻璃面板/弹窗/卡片/搜索浮层、`NavigationDragTarget.kt` 拖拽几何基础设施、material 玻璃材质与资源生命周期、ui 的 insets 基础设施。
- **`GlassSearchOverlay` 内联还原**：上游 `GlassSearchOverlay.kt` 原先复用 `GlassNavigationRailDefaults.material()` / `.stroke()`；删除 rail 后，改为在 `GlassSearchOverlay` 内部**内联同等实现**，不得再引用 `GlassNavigationRail*`。

### 4.3 `egui-app` 精简点

- `AppState.kt`：删除导航相关字段 `showNavigationBar`、`navigationRailStyle`、`showNavigationBarBadge`、`navigationBarMode`、`useFloatingNavigationBar`、`floatingNavigationBarPosition`、`floatingNavigationBarStyle`。
- `AppContent.kt`：删除 `WideScreenContent` / `CompactScreenLayout` 的 rail/侧栏分支、`PersistentNavigationRail`、`PersistentGlassNavigationRail`、`FloatingNavigationBarAlignment`、旧私有 `NavigationBar` 多态实现；所有宽度统一一个 Scaffold `bottomBar = EgNavigationBar(...)`；保留牌堆同层副本规则（2.6）；导航项类型为 `EgNavItem`。
- `SettingsPage.kt`：删除所有导航相关开关/下拉（`Show NavigationBar`、`Show NavigationRail`、`Sidebar Style`、`Show Navigation Badge`、`NavigationBar Mode`、`Use FloatingNavigationBar`、`FloatingNavigationBar Style`、`FloatingNavigationBar Position`、`IconAndText` / `IconOnly` / `IconWithSelectedLabel` 选项）；不得再放 EGUI 自有入口（EGLC / EGM 面板等统一归 EGUI 页）。
- **整份 `egui-app` 源码中不得再出现** `rail` / `sidebar` / `侧栏` / `侧边栏` / `导轨` / `NavigationRail` / `GlassNavigationRail` / `GlassNavigationBar` / `FloatingNavigationBar` / `NavigationBarItem` / `showNavigationBar` / `navigationBarMode` / `useFloatingNavigationBar` 等 token（`EgNavigationBar` / `EgNavItem` 除外）。
- i18n：`i18n/I18n.kt` 的 `ZH_MAP` 删除已删词条 key（见 5.6）。

### 4.4 旧真实日志 / MCP 功能删除 + 两个纯 UI 面板

- **必须不存在的文件/目录**：
  - `egui-app/shared/src/commonMain/kotlin/LogPage.kt`；
  - `egui-app/shared/src/commonMain/kotlin/com/elegantgeek/egui/app/log/`、`.../debug/EgDebugTrace.kt`；
  - `egui-app/shared/src/androidMain/kotlin/com/elegantgeek/egui/app/log/`、`egui-app/shared/src/androidMain/kotlin/dev/eg/eglc/`；
  - `egui-app/src/main/jniLibs/`；`egui-app/src/main/res/xml/eglc_file_paths.xml`；
  - 仓库根 `egui-log-jni/`、`eglc/`；`tools/build-eglc-android.sh`。
- **demo 源码不得出现**：`EgLog`、`EgLogNative`、`EgShare`、`EgDebugTrace`、`EgDebugSink`、`initEgLog`、`shutdownEgLog`、`LogPage`、`Route.Logs`、`nativeStartMcp`、`libegui_log_jni`。
- `AndroidManifest.xml` 不得含 `android.permission.INTERNET` 与 `egui_log` 相关 `FileProvider`（`fileprovider` 字样）；`proguard-rules.pro` 不得含 `EgLog` / `EgShare`；`build.gradle.kts` 不得含 `jniLibs` / `eglc` / `egui-log-jni`。
- **新增纯 UI 组件**（`:egui` 公开 API）：
  - `ext/EgEglcPanel.kt`：`EgEglcPanel`、`EgEglcPanelState`、`EgEglcPanelStats`、`EgEglcLogEntry`、`EgEglcLogLevel`、`EgEglcPanelTexts`；
  - `ext/EgEgmPanel.kt`：`EgEgmPanel`、`EgEgmPanelState`、`EgEgmTool`、`EgEgmPanelTexts`。
  - 两个面板纯 UI、文案全部通过 `texts` 参数注入、零真实功能代码；不得出现 `java.io`、`java.net`、`java.nio`、`java.util.concurrent`、`android.content.Context`、`ProcessBuilder`、`Runtime.getRuntime`、`System.loadLibrary`、`Socket`、`URL(`、`HttpURLConnection`、`okhttp`、`ktor`、`rmcp`、`eglc`（独立词）、`Dispatchers.IO`、`File(`。
- **Demo 页面与接线**：
  - `egui-app/shared/src/commonMain/kotlin/panel/EglcPanelDemoPage.kt`（`EglcPanelDemoPage(padding)`，调用 `EgEglcPanel(`）；
  - `panel/EgmPanelDemoPage.kt`（`EgmPanelDemoPage(padding)`，调用 `EgEgmPanel(`）；
  - `navigation/Route.kt` 含 `EglcPanel`、`EgmPanel`；`EguiPage.kt` 含 `Route.EglcPanel`、`Route.EgmPanel`、`Route.ThemeSettings`（EGUI 自有入口统一归 EGUI 页）；`SettingsPage.kt` 不得含 `Route.EglcPanel` / `Route.EgmPanel`（只保留 `Route.About` 等系统设置项）；`AppContent.kt` 含 `entry<Route.EglcPanel>`、`entry<Route.EgmPanel>`；
  - 测试文件 `egui-app/src/test/kotlin/com/elegantgeek/egui/app/EgPanelsTest.kt` 存在。

### 4.5 文档四份同步 + 版本

- 三份本地文档需一致（外部两份若存在，与仓库源逐字节一致；缺失记 WARN）：
  - 仓库源：`docs/EGUI-SKILL.md`；
  - `~/.doubao/agent_mode/workspace/.user_skills/egui/SKILL.md`；
  - `~/Doubao/chats/38461138180043522/EGUI-Skill-开发文档.md`。
- 文档 token 约束（`README.md`、`docs/EGUI-SKILL.md`，不含本模板与 `RELEASE.md`）：必须含 `EgNavigationBar`、`EgNavItem`、`EgEglcPanel`、`EgEgmPanel`；不得含 3.2 表中变体名及 `EgLog`、`EgDebugTrace`、`LogPage`、`egui-log-jni`、`build-eglc-android.sh`、`eglc/`、`MCP 服务`。`EGLC 面板` / `EGM 面板` 是合法新名称，不要误伤。
- 版本：`build-logic/.../BuildConfig.kt` 的 `APPLICATION_VERSION_NAME` 与 `EGUI_SDK_VERSION` 相等；`egui-app/build.gradle.kts` 的 `versionCode` 为正整数；`README.md` 含 `com.elegantgeek.egui:egui:<ver>`。

## 5. 上游同步 SOP

> 每次拉取/同步上游 Miuix 后，按以下编号步骤执行。每步给出「检查点」与「常见坑」。

### 5.1 拉取并对比上游

1. 把上游 Miuix 最新基线合入本仓库（EGUI 固定以上游为基线，不替换上游）。
2. 列出上游本次变更中涉及导航栏的文件（`miuix-ui/.../basic/NavigationBar*`、`NavigationRail*`、`miuix-glass/.../GlassNavigation*`、`NavigationDragTarget`、`NavigationRailInteraction` 及对应测试）。

- **检查点**：能说清本次上游 diff 动了哪些导航相关文件。
- **常见坑**：上游可能顺手改了共享的玻璃材质/指示器工具类，注意区分「要保留的基础设施」与「要删的导航变体」。

### 5.2 删除任何非 `EgNavigationBar` 的导航变体

1. 按 3.2 表删除全部导航栏/Rail 源码与测试文件。
2. 全局搜索 `GlassNavigation`、`FloatingNavigationBar`、`NavigationRail` 等 token，确认在 `miuix-ui` / `miuix-glass` / `egui` 主源码中零残留。

- **检查点**：`tools/check_egui_simplification.py` 的 A 组全绿。
- **常见坑**：测试目录（`commonTest` / `desktopTest`）最容易漏；注释里的旧类名也要清。

### 5.3 移植上游动画/手势/布局 diff 到 `EgNavigationBar.kt`

1. 把上游 `GlassNavigationBar` / `GlassNavigationIndicator` / `NavigationDragTarget` 的动画、手势、布局改动重新移植进 `ext/EgNavigationBar.kt`。
2. 移植后复核：参数仍满足 2.1 白名单；视觉锁定项（2.2）未被放开；无 `isDynamicColor` 分支；宽屏仍是单一底部栏（2.3）。

- **检查点**：C 组参数白名单、主色绑定、宽屏约束、无 dynamic 分支全绿。
- **常见坑**：上游可能新增可选颜色/高度参数——一律不接到 `EgNavigationBar` 签名上，需要时在组件内部硬编码默认值。

### 5.4 修 `miuix-glass` 内部引用

1. 检查 `GlassSearchOverlay.kt` 等保留文件是否还引用被删的 `GlassNavigationRailDefaults*`；改为内联同等实现（4.2）。
2. 检查其他保留组件（面板/弹窗/卡片）是否误引用被删符号。

- **检查点**：A 组裸 token 零命中；保留基础设施清单（3.1）未被删。
- **常见坑**：`GlassNavigationRailDefaults.material()/stroke()` 的等价实现要保持亮/暗主题与材质层级一致。

### 5.5 同步 `egui-app`

1. `AppState.kt` / `AppContent.kt` / `SettingsPage.kt` 按 4.3 精简；确认所有宽度只用一个 `EgNavigationBar`，牌堆同层副本规则保留。
2. 接上两个纯 UI 面板演示页与路由（4.4）。
3. 清理旧日志/MCP 文件、Manifest 权限、proguard、gradle 依赖（4.4）。

- **检查点**：D 组（宽屏/侧栏清零）、E 组（旧日志/MCP 清零 + 面板就位）全绿。
- **常见坑**：`AppContent.kt` 至少要有 2 处 `EgNavigationBar(`（主栏 + 牌堆同层副本）；设置页里残留一个旧导航开关都会被 D 组扫出。

### 5.6 清理 i18n 词条

1. 从 `ZH_MAP` 删除以下已删词条 key：
   `Show NavigationBar`、`Show NavigationRail`、`NavigationBar Mode`、`Sidebar Style`、`Use FloatingNavigationBar`、`FloatingNavigationBar Style`、`FloatingNavigationBar Position`、`Show Navigation Badge`、`IconAndText`、`IconOnly`、`IconWithSelectedLabel`、`NavigationBar Search Button`。

- **检查点**：G 组 i18n 禁用 key 清零，`tools/check_i18n.py` 通过。
- **常见坑**：只删中文映射不删 key 会被 i18n 门禁反向扫出未覆盖；反过来也一样。

### 5.7 同步四份 Skill/文档与版本号

1. 更新 `docs/EGUI-SKILL.md` 中的导航栏/面板说明（用 `EgNavigationBar` / `EgNavItem` / `EgEglcPanel` / `EgEgmPanel`）。
2. 把仓库源逐字节复制到外部两份文档（存在才同步）；更新 `README.md` 的 SDK 坐标与版本。
3. 对齐 `BuildConfig.kt` 的 `APPLICATION_VERSION_NAME` 与 `EGUI_SDK_VERSION`，核对 `versionCode`。

- **检查点**：F 组文档 token、md5 一致、版本一致全绿。
- **常见坑**：`EGLC 面板` / `EGM 面板` 是合法名，禁用列表只拦独立 `eglc/` 等精确 token；不要把新面板写进「MCP 服务」旧段落。

### 5.8 跑门禁与发布

1. 运行 `python3 tools/check_egui_simplification.py`（本仓库根目录）。
2. 运行 `python3 tools/check_i18n.py`（脚本 G 组会自动调用，独立跑一次便于定位）。
3. 走 `RELEASE.md` 发布门禁；通过后按 EGR 流程打包、发 GitHub Release。

- **检查点**：精简规范检查与 i18n 门禁均为退出码 0。
- **常见坑**：本脚本只做静态断言，不替代编译/真机验证；发布前仍需按 RELEASE.md 完成构建与验收。

## 6. 自动检查说明

- **脚本路径**：`tools/check_egui_simplification.py`（相对仓库根）。
- **运行方式**：在仓库根目录执行 `python3 tools/check_egui_simplification.py`；脚本通过 `Path(__file__).resolve().parents[1]` 定位仓库根，可从任意目录调用。
- **退出码**：全部 PASS（允许 WARN）→ `0`；任一 FAIL → `1`。先打印汇总计数（PASS / FAIL / WARN），再逐条列 PASS / WARN / FAIL 明细，FAIL 明细带文件路径与行号。
- **检查项分组**：

| 组 | 名称 | 断言要点 |
| --- | --- | --- |
| A | 导航栏变体清零 | 禁止文件不存在；禁止符号正则零命中；`GlassNavigation` 裸 token 零残留 |
| B | 唯一公开 API | `:egui` 导航 fun/类型只允许 `EgNavigationBar` / `EgNavItem`；无上游导航 token |
| C | 参数锁定 | 参数白名单 ⊆ `{items, selectedIndex, onSelect, modifier, backdrop}`；主色绑定；宽屏约束；无 `isDynamicColor` |
| D | 宽屏/侧栏清零 | demo 无 rail/sidebar/侧栏/导轨 token；`AppContent` ≥2 处 `EgNavigationBar(`；`AppState` 无旧导航字段 |
| E | 旧日志/MCP 清零 + 面板就位 | 禁止文件/目录不存在；旧 token 清零；Manifest/proguard/gradle 干净；两个面板文件、符号、禁用 token、Demo 页与接线、测试文件就位 |
| F | 文档与 Skill | README/SKILL 必需/禁用 token；文档 md5 一致；版本号一致；versionCode 为正整数 |
| G | i18n | ZH_MAP 禁用 key 清零；复用 `tools/check_i18n.py` 门禁，非零退出记 FAIL |
| H | 模板文档自身 | 本文件存在且含关键小节关键词，防止模板被误删 |

- **与其他门禁的关系**：本脚本是上游同步精简的专用门禁；`tools/check_i18n.py` 是文案双语门禁（被 G 组串联调用）；`RELEASE.md` 是发布全流程门禁，三者都通过才允许发布。

## 7. 0.7.0 首次落地记录

- **基线**：上游 Miuix 0.9.5；EGUI 由 0.6.8（versionCode 25）升级到 0.7.0（versionCode 26 起）。
- **删除清单**：
  - miuix-ui：`NavigationBar.kt`、`NavigationRail.kt`、`NavigationBarItemColorsTest.kt`；
  - miuix-glass：`GlassNavigationBar.kt`、`GlassNavigationRail.kt`、`GlassNavigationBarLayout.kt`、`GlassNavigationIndicator.kt`、`NavigationRailInteraction.kt`，及 1 个 commonTest、7 个 desktopTest 导航测试；`NavigationDragTarget.kt` 保留为 internal 拖拽几何基础设施；
  - egui-app：旧日志/MCP 目录、`jniLibs/`、`eglc_file_paths.xml`、根目录 `egui-log-jni/`、`eglc/`、`tools/build-eglc-android.sh`；
  - 旧导航设置字段、设置页开关、i18n 词条（见 5.6）。
- **新增组件清单**：
  - `ext/EgNavigationBar.kt`（`EgNavigationBar`、`EgNavItem`）；
  - `ext/EgEglcPanel.kt`（`EgEglcPanel` 等 6 个符号）；
  - `ext/EgEgmPanel.kt`（`EgEgmPanel` 等 4 个符号）；
  - Demo：`panel/EglcPanelDemoPage.kt`、`panel/EgmPanelDemoPage.kt`、`EgPanelsTest.kt`。
- **落地日期**：2026-12-25。

## 8. 0.7.1 信息架构更新记录

- **范围**：仅 demo 信息架构（SDK 公共 API / 行为不变），版本号 0.7.1 / versionCode 27。
- **EGUI 页（`EguiPage.kt`）**：集中承载全部 EGUI 自有内容入口——Popup Deck 牌堆演示 + 交互说明（保留）；EGLC Panel 分区（`Route.EglcPanel`）；EGM Panel 分区（`Route.EgmPanel`）；Fixed Theme Color 分区（`Route.ThemeSettings`）；随后保留原 Other 测试入口。
- **Settings 页（`SettingsPage.kt`）**：Other 分组删除 EGLC / EGM 面板入口，仅保留 About。
- **检查脚本 E 组**：断言 `EguiPage.kt` 含 `Route.EglcPanel` / `Route.EgmPanel` / `Route.ThemeSettings`；`SettingsPage.kt` 不得出现 `Route.EglcPanel` / `Route.EgmPanel` / `EglcPanel` / `EgmPanel`，且保留 `Route.About`。
- **文档四份**：README / EGUI-SKILL（V1.4.1）及两份外部副本同步至 0.7.1。

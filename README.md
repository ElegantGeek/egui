# EGUI — Elegant Geek UI

> Miuix 的固定上游硬分叉分支：在 Miuix 基线上只增加 EGUI 自有能力——`EgPopupDeck` 牌堆、唯一底部悬浮玻璃导航栏 `EgNavigationBar`、两个纯 UI 面板（`EgEglcPanel` / `EgEgmPanel`）与固定主题色（默认绿 `#36D167`，无默认系统壁纸取色）。

EGUI 是 [Miuix](https://github.com/compose-miuix-ui/miuix)（Apache-2.0）的 fork 分支，上游始终固定为 Miuix；Miuix 源码保留原包名与许可声明。在此基础上 EGUI 目前只增加自有能力：
- **PopupDeck 牌堆**：唯一 Maven artifact `com.elegantgeek.egui:egui:0.7.1`，以 `Eg*` 公共 API 提供牌堆与手势原语；
- **唯一导航栏 `EgNavigationBar`**：液态玻璃质感的底部悬浮导航栏，参数与视觉锁定，不提供样式旋钮；
- **纯 UI 面板**：`EgEglcPanel`（日志查看面板 UI）与 `EgEgmPanel`（MCP 状态面板 UI），数据经参数传入、动作经回调上抛、文案由宿主注入；
- **固定主题色**：默认绿色 `#36D167`，可在绿 / 蓝 / 紫 / 黄 / 橙 / 粉 / 青 7 套预设色间切换，默认/系统壁纸动态取色已移除；亮 / 暗 / 跟随系统仍走 MiuixTheme。

本仓库同时保留 Miuix 源码以及一个只通过 SDK 公共 API 组装的 Demo / Showcase 验证壳。

## 功能

- **单模块 EGUI SDK**：模块 `:egui`，artifact `com.elegantgeek.egui:egui:0.7.1`，包名 `com.elegantgeek.egui.ext`，公共 API 前缀 `Eg*`；组件按需 import，不拆分 egui-core / egui-popupdeck 等多模块。
- **固定主题色**：默认绿 `#36D167`，7 套预设色（绿 / 蓝 / 紫 / 黄 / 橙 / 粉 / 青），无 Default / 系统壁纸动态取色；亮 / 暗 / 跟随系统用 `ThemeController` + `MiuixTheme` 派生。
- **弹出式卡片牌堆（`EgPopupDeck`）**：多张叠放、卡片弹入/沉底/浮回、顶部横条上拉展开为完整全屏页（无横条、无收起按钮，返回键退出放大）、点空白直接收起回宿主正常页、再次「新加」重新展开、关闭手势。牌堆显示期间与唯一底部悬浮导航栏同层：导航栏仍显示在牌堆遮罩之上并可点击切页。
- **唯一导航栏（`EgNavigationBar`）**：移植并锁定上游 Miuix 玻璃导航栏的胶囊材质 / `GlassMotion` 弹簧 / 拖动指示器 / 按压反馈，动画手感保持上游原样；参数白名单只有 `items` / `selectedIndex` / `onSelect` / `modifier` / `backdrop`，无样式、形状、高度、颜色、对齐或显示模式旋钮；选中色与指示器色固定跟随 `MiuixTheme.colorScheme.primary`；任何屏幕宽度下都是同一条底部悬浮导航栏（内部最大宽度 480dp 居中 + 16dp 水平边距 + 系统栏 insets 适配），不切换侧栏 / 导轨形态。
- **EGLC 面板 / EGM 面板（纯 UI 组件，0.7.0 新增）**：`EgEglcPanel` 提供统计卡、搜索框 + 级别筛选、刷新 / 导出 / 清空（带确认弹窗）、状态提示与最近日志列表；`EgEgmPanel` 提供运行状态卡 + 启停 / 刷新、监听地址 / 端口、ADB 转发命令与连接提示、工具列表。两组件不含任何真实日志 SDK、文件读写、采集 / 查询 / 导出 / 清空实现，也不含任何服务端 / 客户端、端口监听、工具调用、网络或启停实现；全部可见文案经 `texts` 参数由宿主注入。
- **Demo 全组件 Showcase**：`egui-app` 只通过 `:egui` 公共 API 组装所有组件与交互，兼作验收台。

## SDK 与 Demo 的关系

- **SDK**：`egui` 模块（`com.elegantgeek.egui:egui:0.7.1`，包名 `com.elegantgeek.egui.ext`，公共 API 前缀 `Eg*`）——唯一交付物，组件按需 import。
- **Demo**：`egui-app` + `egui-app:shared`（版本同为 0.7.1 / versionCode 27，`applicationId = com.elegantgeek.egui.app`）。它是 **EGUI 全部组件的组装示例 / 验收台**：只通过 `:egui` 的公共 API 把 PopupDeck 全套交互（新加卡片、点空白直接收起、再次新加唤出、横滑切卡、展开 / 收起等）、唯一导航栏与两个面板演示页拼在一起，用来证明把所有 SDK 组件组装起来就是 EGUI 的完整样子。Demo 不是第二套产品线或另一套牌堆代码，后续 SDK 新增组件时继续在 Demo 中拼入展示。
- **SDK 边界**：`egui` 模块只依赖 `miuix-ui`（`api`）、`miuix-blur`（`implementation`）、`miuix-glass`（`implementation`）与 Compose foundation，**不包含也不依赖** App 外壳、真实日志 SDK、JNI、网络服务或任何宿主进程能力。

## 技术栈 / 目录

- 技术栈：Kotlin 2.5.0 · Compose Multiplatform 1.13 · Miuix 0.9.5 · AGP 9.5.3 · JDK 21 · Android minSdk 26 / compileSdk·targetSdk 37。

| 模块 | 说明 |
| --- | --- |
| `egui` | **唯一 EGUI SDK**（KMP library，Android 目标；`group = com.elegantgeek.egui`，artifact `egui`，版本 0.7.1；包名 / namespace `com.elegantgeek.egui.ext`）。包含牌堆 `EgPopupDeckHost` / `EgPopupDeckState` / `EgPopupCard` / `EgCardRow` / `LocalEgPopupDeck` / `rememberEgPopupDeckState` 及手势原语；导航栏 `EgNavigationBar` / `EgNavItem`；面板 `EgEglcPanel` / `EgEglcPanelState` / `EgEglcPanelStats` / `EgEglcLogEntry` / `EgEglcLogLevel` / `EgEglcPanelTexts` 与 `EgEgmPanel` / `EgEgmPanelState` / `EgEgmTool` / `EgEgmPanelTexts`；另有 `EgDeckTouchRouter`（纯手势路由 + 默认静默的 `EgPopupDeckDebug`）、`EgExpandGesture`、`EgPopupExpandScale`、`EgTokens` |
| `egui-app` | 内部验证 Demo / 全组件组装 Showcase（源 Miuix example:android），版本 0.7.1 (27)；底部 6 个分页 Home / Icon / Color / TextStyle / EGUI / Settings，统一底部悬浮玻璃导航栏（唯一形态）；EGUI 页集中提供牌堆演示、EGLC / EGM 面板演示入口、固定主题色入口与 Other 测试入口，Settings → Other 仅 About；全界面支持简体中文 / English 双语切换；ABI 仅 `arm64-v8a`，依赖 `projects.egui` 并仅通过 SDK 公共 API 组装 |
| `egui-app:shared` | Demo 的共享 UI 源码（源 example:shared，仅保留 Android 目标，依赖 `projects.egui`） |
| `egui-native` | Elegant Geek UI 原生 View 框架（`com.elegantgeek.egui`，类前缀 `Eg*`，纯 Kotlin + 原生 View），保留源码、单元测试、docs 与 NOTICE；不属于 Compose SDK，也不参与 App 打包 |
| `miuix-core` / `miuix-ui` / `miuix-preference` / `miuix-material` / `miuix-blur` / `miuix-glass` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-nav` / `miuix-window` | Miuix 源码（硬分叉基线，基本保持原样；SDK 实际只引用 `miuix-ui`、`miuix-blur` 与 `miuix-glass`） |
| `build-logic` | Gradle 约定插件（AGP 9.5.3 / Kotlin 2.5.0 / Compose 1.13 / compileSdk·targetSdk 37 / minSdk 26 / JDK 21 toolchain）；`module.egui-publication` 为 EGUI SDK 专用发布约定 |
| `tools/` | 仓库静态校验脚本：`check_i18n.py`（双语文案覆盖审计）、`check_egui_simplification.py`（上游同步精简检查 A–H 组：导航栏变体清零 / 唯一公开 API / 参数锁定 / 宽屏无侧栏 / 旧宿主功能清零 / 面板就位 / 文档 Skill 一致 / i18n） |
| `docs/` | 上游文档（参考用）；`docs/EGUI-SKILL.md` 为面向接入方的 EGUI SDK 0.7.1 使用手册，`docs/NAVIGATION-BAR-SIMPLIFICATION.md` 为维护者导航栏精简模板与上游同步 SOP |

已移除用不到的桌面 / Web / macOS / iOS 示例模块与 baselineprofile 模块；原 `egui-ext` 已整体迁移为单模块 `egui`（不存在 egui-ext / egui-core / egui-popupdeck 多模块拆分）。

## 使用

### Agent Skill（接入开发文档）

- [EGUI Skill 开发文档](docs/EGUI-SKILL.md)：面向接入方 AI 的 EGUI SDK 0.7.1 使用手册（Gradle 依赖、MiuixTheme 前置、Demo/宿主接线、`EgPopupDeck` 公共 API、`EgNavigationBar` 接线、两个纯 UI 面板接入、固定主题色、常见坑与验收）；可直接作为 Agent Skill `egui` 使用。

### 坐标与依赖

```kotlin
// settings.gradle.kts 或根 build.gradle.kts 中（本地仓库 zip 解压后的目录）
repositories {
    maven { url = uri("/path/to/EGUI-0.7.1-maven") }
}

dependencies {
    implementation("com.elegantgeek.egui:egui:0.7.1")
}
```

- **单 artifact 坐标**：`com.elegantgeek.egui:egui:0.7.1`（KMP 根模块 `pom`/`module` + Android 目标模块 `com.elegantgeek.egui:egui-android:0.7.1`，含 `-sources.jar`；Gradle 通过 root `.module` 的 `available-at` 自动解析到 Android 变体，消费者只需声明根坐标）。
- **包名与 API**：`com.elegantgeek.egui.ext`，公共名保持 `Eg*`（如 `EgPopupDeckHost`、`EgPopupDeckState`、`EgPopupCard`、`EgCardRow`、`LocalEgPopupDeck`、`rememberEgPopupDeckState`、`EgNavigationBar`、`EgNavItem`、`EgEglcPanel`、`EgEgmPanel`、`EgPopupDeckDebug` 等），按需 import。
- **Miuix 传递依赖**：SDK 的 POM / `.module` 声明 `top.yukonga.miuix.kmp:miuix-ui:0.9.5`（compile / api）、`miuix-blur:0.9.5`（runtime）、`miuix-glass:0.9.5`（runtime），经 `miuix-ui` 传递出 `miuix-core` / `miuix-squircle` / `miuix-material` / `miuix-icons-symbol` 等，以及 `org.jetbrains.compose.foundation:foundation:1.13.0`、`kotlin-stdlib:2.5.0`。**Miuix 0.9.5 是本仓库 vendored 版本，Maven Central 只有 `0.9.5-rc06`，不能只靠 Maven Central 解析**；本仓库 `EGUI-0.7.1-maven.zip` 只含 `com/elegantgeek/egui/**`，不打包 Miuix。消费者需先在本仓库执行 `./gradlew -Prelease :miuix-core:publishToMavenLocal :miuix-squircle:publishToMavenLocal :miuix-material:publishToMavenLocal :miuix-icons-symbol:publishToMavenLocal :miuix-ui:publishToMavenLocal :miuix-blur:publishToMavenLocal :miuix-glass:publishToMavenLocal --no-daemon --console=plain`，并在宿主 `repositories` 加 `mavenLocal()`（或把七个模块各自的 `build/repository/local/` 合并进 EGUI 本地仓库目录，只配该本地仓）；宿主 `dependencies` **只声明** `com.elegantgeek.egui:egui:0.7.1`，不要单独引入 Miuix——它只是传递依赖解析来源。
- **本地 Maven 包**：`EGUI-0.7.1-maven.zip` 只包含 EGUI SDK 自身（`com/elegantgeek/egui/**`，即 `egui` 根模块与 `egui-android` 目标：pom/module/aar/sources.jar/checksum），不混入 Miuix 发布物；Demo 的示例数据与宿主逻辑均不在包内。

### 发布 / 本地仓库

```bash
# 发布到仓库本地仓库：/home/user/egui/build/repository/local
./gradlew -Prelease :egui:publishAllPublicationsToLocalRepository --no-daemon --console=plain
# 或发布到 ~/.m2/repository
./gradlew -Prelease :egui:publishToMavenLocal --no-daemon --console=plain
```

`build-logic/src/main/kotlin/module.egui-publication.gradle.kts` 提供 `maven-publish`（无 signing、无云端凭据要求），POM 元数据为 EGUI（Apache-2.0、`https://github.com/ElegantGeek/egui`），不会复用 Miuix 的 group/url/签名配置。

## Demo（全组件 Showcase）与交互能力

Demo 独立成页：底部导航第 5 页（EGUI，`EguiPage`）集中承载全部 EGUI 自有内容，分区顺序为：1) Popup Deck（牌堆演示 + 交互说明，原有保留）；2) EGLC Panel 分区（ArrowPreference 入口「打开 EGLC 面板演示 / Open EGLC Panel demo」，点击进入现有 `Route.EglcPanel` 演示页）；3) EGM Panel 分区（入口「打开 EGM 面板演示 / Open EGM Panel demo」，点击进入现有 `Route.EgmPanel` 演示页）；4) Fixed Theme Color 分区（入口「主题设置 / Theme Settings」，点击进入现有 `Route.ThemeSettings` 页，页内含 7 套固定预设色，默认绿 `#36D167`）；5) Other 分区（原有 Navigation test / MultiScaffold Test / Nested Navigation Test / Overscroll + Load More Test 入口，位置不变）。Home / Icon / Color / TextStyle / Settings 等 Miuix 原生页面不插入任何 EGUI 包装组件或 EGUI 页面入口。Settings 页（`SettingsPage`）的 Other 分组已删除「EGLC 面板 / EGLC Panel」「EGM 面板 / EGM Panel」两个入口，只保留 About；Settings 其它分组（Language / FPS / Theme Settings / Layout）不变。两个面板演示页与演示页（`EglcPanelDemoPage` / `EgmPanelDemoPage`，内存假数据）继续由 EGUI 页进入，用假数据演示组件全部状态与回调，没有真实日志或 MCP 后端；Demo 展示的就是 `:egui` 里的同一套公开组件。

### 唯一导航栏 `EgNavigationBar`

- 签名：`EgNavigationBar(items: List<EgNavItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, backdrop: Backdrop? = null)`；条目模型 `EgNavItem(icon: ImageVector, label: String, contentDescription: String? = null)`。
- `backdrop` 为玻璃采样源：宿主用 miuix-blur `rememberLayerBackdrop` 记录页面层（配合 `Modifier.layerBackdrop`）后传入；传 `null` 时固定回退为 `surfaceContainer` 实底外观，用于牌堆同层这类无法采样的浮层。
- 颜色：选中色与指示器色固定 `MiuixTheme.colorScheme.primary`，跟随 EGUI 主题主色；主题主色在 Theme Settings 里改，导航栏没有单独配色入口。
- 宽屏 / 平板 / 折叠屏：始终同一条底部悬浮导航栏，组件内部最大宽度 480dp 居中、16dp 水平边距、底部 24dp / 系统栏 insets 适配；不存在侧栏 / 导轨 / 竖排分支，不切换导航形态。
- 牌堆同层副本（固定交互规则，不是设置项）：牌堆浮层态（`Route.Main` 且 `egPopupDeck.isShowing && !egPopupDeck.isExpansionActive`）在 `EgPopupDeckHost` 之后渲染同一条 `EgNavigationBar(backdrop = null)` 作为同级副本；牌堆显示时可点切页，卡片上拉展开为全屏窗口期间隐藏、回到牌堆恢复。
- 最小用法：

```kotlin
val items = remember {
    listOf(
        EgNavItem(icon = MiuixIcons.Symbol.HomeScreen.toImageVector(), label = tr("Home")),
        EgNavItem(icon = MiuixIcons.Symbol.AppSettings.toImageVector(), label = tr("Settings")),
    )
}
EgNavigationBar(
    items = items,
    selectedIndex = selectedPage,
    onSelect = { selectedPage = it },
    backdrop = backdrop, // rememberBlurBackdrop()，记录在页面内容层；不传则实底回退
)
```

### EGLC 面板 / EGM 面板（纯 UI 组件）

- **`EgEglcPanel`**：状态 `EgEglcPanelState(stats?, entries, query, levelFilter?, isLoading, isBusy, error?, statusMessage?, showClearConfirm)`，纯派生 `visibleEntries`（query trim + 忽略大小写匹配 message / source / details、按级别筛选）；模型 `EgEglcLogLevel{Trace, Debug, Info, Warn, Error, Fatal}`、`EgEglcLogEntry(id, time, level, source?, message, details?)`、`EgEglcPanelStats(records, bytes, segments, dropped, queued, failedWrites, oldest, newest: 均为调用方格式化文本)`；文案 `EgEglcPanelTexts`（26 个字段，含 `levelLabels: Map<EgEglcLogLevel, String>`）。回调：`onQueryChange` / `onLevelFilterChange` / `onRefresh` / `onExport` / `onClearRequest` / `onClearDismiss` / `onClearConfirm`。UI 含统计卡、搜索框 + 级别筛选、刷新 / 导出 / 清空（`isBusy` 禁用）、状态提示 / 错误条、最近日志列表（级别语义色）、加载 / 空态 / 无匹配态、清空确认弹窗（GlassDialog），宽屏（≥600dp）两列布局。
- **`EgEgmPanel`**：状态 `EgEgmPanelState(running, host, port: Int?, adbCommand, connectionHint?, tools, isLoading, isBusy, error?, statusMessage?, lastRefreshed?)`；模型 `EgEgmTool(name, description, readOnly = true)`；文案 `EgEgmPanelTexts`（16 字段）。回调：`onStart` / `onStop` / `onRefresh`。UI 含运行状态卡 + 启停 / 刷新、监听地址 / 端口、ADB 转发命令与连接提示、工具列表（只读徽标 / 空态 / 加载态 / 错误条），宽屏并排布局。
- **纯 UI 边界**：两组件不含任何真实 EGLC 日志 SDK、文件读写、日志采集 / 查询 / 导出 / 清空实现，也不含任何本地服务端 / 客户端、端口监听、工具调用、网络或启停实现；数据 / 状态全部经参数传入、动作全部经回调上抛。文案**全部**通过 `texts` 参数由宿主注入（:egui 无内置 i18n，组件内无硬编码文案，SDK 不含默认英文文案）。宿主按当前语言构造 texts；Demo 用 `tr(en, zh)` 两参构造，中文模式下全部字段为中文、英文模式下为英文。

### 弹出式卡片牌堆（SDK 的 `EgPopupDeck`）

Compose + Miuix 实现。点击触发按钮卡片弹出（spring 缩放 + 上移 + 淡入，背景模糊遮罩），28dp 大圆角，顶部拖拽小横条、标题/副标题、序号徽标；无右上角圆形清除/关闭按钮，可滚动正文行，底部 Cancel / Confirm 按钮条。

- 多张叠放与「新加 / 收起」：正常页点「新加」即 push 一张卡并弹出排队窗口；不显示顶部工具条 / 计数 / 控制按钮，也没有独立隐藏界面。点空白直接收起回宿主正常界面（`hide()`，保留全部卡片与顺序）；再次点「新加」重新唤出牌堆并新增一张。新卡 push 时旧卡 spring 沉到后台（每层缩放 −6.5%、下移 +24dp、左右交错 ±5dp、压暗 12%、旋转 ±1.7°/层、阴影递减），关闭顶卡后下一张逆向 spring 浮回前景。
- 顶部横条上拉展开（0.6.3 等比缩放 + 两阶段淡变）：**拖动手势全程跟手缩放预览 + 圆角卡片等比放大铺满 + 旧文字先淡出 + 铺满后页面内容再渐显**。外框以顶卡 host-local 几何为起点严格等比放大（`scaleX==scaleY`、长宽同时增大、中心移到宿主中心、不透明 `surfaceContainer`）；拖动 / 松手回弹期间展开层用当前顶卡做预览（`state.expandedCard ?: state.topCard`），不再等提交后才出现；视觉圆角随卡片等比放大像整张圆角卡一起 scale，接近铺满（0.72–1）才平滑收到 0；不再铺全屏背景层，缩放全程圆角边界可见。旧卡文字随放大早期淡出（`FadeStart 0.04 → ScaledFadeEnd 0.42`），只剩圆角空卡表面继续铺满；**铺满完成后**再启动独立的页面渐显动画（`PageRevealDurationMs = 260`，`pageContentAlpha/TranslateY/Scale` 从 0 渐显，不再借用缩放进度），两阶段严格串行、无拖大残字与双字叠影。提交/取消使用带手势进度与初速度的 spring；松手首帧通过 `releasing/releaseStart` 承接进度不闪回，展开 / 渐显动画有可取消 Job 与归零清理，避免拖动、横滑、收起互相覆盖。展开完成是完整独立全屏页：不显示顶部横条、无「收起」按钮/文字，整屏不透明 `surfaceContainer` 铺满并延伸到状态栏/导航栏，内容按 `statusBars/navigationBars/imePadding` 安全留白，正常 Miuix 字号、正文可滚动、底部 Cancel/Confirm 固定可达，不套 0.94f/420dp 卡片限宽；返回键在展开态先平滑收起回牌堆（不关闭卡片），折叠后才关顶卡；展开态调度器 PASSIVE，进度 ≥0.97 且页面渐显 ≥0.90 才启用正文滚动与按钮，反向收起走同一弹簧回到原卡位置。拖动中进度与透明度只在 draw lambda 内求值，pointer move 不重组宿主/卡片列表；44dp 触控区、190dp 满进度与单一宿主 Initial-pass 调度器/HANDLE 路由保留。
- 顶卡横滑切卡（0.6.0 深度抬升 + 0.6.2 打磨）：
  - 两种目标分别用 `EgEdgeDrawPose` 连续姿态函数计算（纯函数，只在 `graphicsLayer{}` / draw lambda 读取进度，pointer move 不触发宿主 / 卡片列表 / 预览 / 工具条 / 遮罩重组）：
    - **previous-from-stack（右滑把栈内后面的卡 1 拉回，重点修复）**：后卡不从屏外平推，而是留在栈层按拖动进度从深度姿态（`scale 0.935 → 1`、下移 `24dp → 0`、旋转 `+1.7° → 0`、压暗系数 `0.88 → 1`、阴影 `21dp → 26dp`、交错位移收回）连续抬升到顶卡姿态；压暗用整卡绘制后的 draw-phase 黑色叠层 `targetTintAlpha = (1 − targetDim)·0.8` 连续提亮（同时压暗背景、文字与按钮），阴影用 `graphicsLayer.shadowElevation` 连续变化；抬升用 smoothstep（前半段保持深度、后半段扶正），目标卡水平终点精确为 0、不再额外侧偏 4dp，后台视差只叠在非目标卡上；顶卡 1:1 跟手横移并带轻微缩放（1→0.97）、旋转（反向 2.5°）、下沉避让 10dp。`p=0` 与栈内 depth=1 姿态一致、`p=1` 与顶卡颜色/阴影/姿态完全一致，提交同帧无跳变。
    - **forward / closed-restore（左滑下一张或从 forward / closed 历史恢复，0.6.6 覆盖语义）**：把划走的恢复卡重新拉回并盖在当前顶卡之上——当前顶卡（B）全程原地不动（`edgeX/Y = 0`、`scale = 1`、`rotation = 0`，不下沉不旋转不跟手）；恢复卡与顶卡共用同一实测卡宽 C（Host `topCardWidthPx`，未测量时按卡片约束兜底），令 m=(W−C)/2、exitDist=(W+C)/2，`historyX(p, dir, W, C) = −dir · exitDist · (1 − p)`：dir=−1（左滑拉 forward）p=0 位移 +exitDist、左缘 = W 整卡在右侧屏外；dir=+1（右滑拉 closed 历史）p=0 左缘 = −C、右缘 = 0 整卡在左侧屏外；p=1 位移精确 0 居中并与顶卡完全重合。恢复卡全程 `scale = 1`、整卡不透明（p=0 屏外隐藏防阴影渗出）、垂直偏移 0、旋转 0，只做横向平移。恢复预览在牌堆内层 `zIndex = 140`（高于当前顶卡 100 与离场卡 120），拖入过程盖在顶卡上，提交后作为新顶卡同帧无缝接管；取消时滑回屏外，顶卡原样不动。目标手势期间普通后卡整卡 `alpha = 0`（不销毁节点）。
  - 动量与弹簧（0.6.2 修正）：宿主 `VelocityTracker` 同时读取 x / y 速度，x 速度经 `EgEdgeRelease.velocityXPx` 透传并以 `projectedVelocity(vx, dir)` 投影到「沿语义方向的非负行程」坐标系后喂给释放弹簧（`initialVelocity`），修复左滑提交先反向缩回再前进的顿挫；提交用速度感知弹簧平滑滑到完整屏宽（0.6.7 起 `spring(dampingRatio = 0.88, stiffness = 700, visibilityThreshold = 0.5px)` + 投影初速度 clamp 到 `0..3×屏宽/秒`，约 0.25~0.35s 视觉到位即结算切卡；此前为 `spring(0.88 / 460)` 默认 0.01px 阈值，尾拖 0.57~0.77s），取消用 `spring(0.6 / 280)`（无目标边界 0.38 / 280）弹性回位；方向一致且 `|vx| ≥ 900 px/s` 的快速甩动即使行程未达阈值也提交，反向或低速仍回弹，`canNavigate=false` 的边界任何速度都不提交。松手后动画协程同步 `settle` 前继续读 `dragPx`，消除松手首帧闪回 0；同一手势反向越过 touchSlop 会重新认领方向与目标，不再卡在 0 行程。0.6.7 起提交松手即同步登记 `EgEdgeCommitLedger` 待提交事务，弹簧到位凭 token 落账一次；指针按下 / 横条 / 卡身 / 空白点击 / 横滑认领前先 `finalizePending()` 提前落账（清空手势姿态 + 同步 `goNext/goPrevious`，旧 token 作废），已提交切卡不会被下一次手势吞掉，也不存在 `goPrevious` 晚到导出的边界回弹帧。
  - 保留 0.5.5：共享 `EgPopupCardSurface`（Miuix Card、圆角、阴影、0.94f/420dp 约束、横条 + 内容排版）、无叠影 / 目标卡不重复绘制、提交后同帧衔接无跳变（旧顶卡 `parkedOffscreen` 不重播侧滑，新顶卡/恢复卡 `settledDirect` 直接就位且 `restored` 直接不透明，不再从 alpha 0 淡入造成闪回/双曝）、边界 34dp 阻尼 overscroll + 弹性回弹、card / closed / forward 单一归属历史、`leaving` 旁路单调代次 token、`edgeGeneration` + 旧 job cancel 防快速连续滑动重复提交；横滑 / 展开全程保持同一层 `textureBlur` 遮罩；预览/展开过渡态只锁定交互、按钮保持正常启用态配色不发灰；`PlainHolder` 避免组合期写 snapshot state，渲染集合按 id 去重防重复 key。
  - 手势仲裁：与卡身上滑关闭在同一宿主级单调度器里按主轴仲裁；down 不消费（卡内按钮可点），越过 touchSlop 后 `|dx| >= |dy|` 横向优先认领切卡，纵向向上走卡身上滑关闭；顶部横条默认纵向向上展开，首次明显位移为横向则复位横条转横滑。
  - `EgPopupDeckDebug` 默认完全静默（保留 listener 与 `eventCount` / `lastEvent` 观测机制；仅显式 `enabled = true` 且未设置 listener 时才输出 `egui-popup-deck` logcat 日志），不产生默认 println 噪音。
  - 关闭手势：展开态返回键先收起回牌堆；折叠态返回键只关闭最上层一张（`dismissTop`），无卡片时交还系统；在卡片除顶部横条外的区域上滑关闭当前卡（位移 + 淡出 + 下一张浮回）；Cancel / Confirm 保持关闭顶卡语义。
  - 点空白：调 `hide()` 直接收起整副堆叠回宿主正常界面（不销毁数据，`isShowing=false`，隐藏态不消费返回键；再次「新加」push 才重新展开）；不渲染独立隐藏提示界面或顶部控制按钮。
- **0.5.1 稳定性修复（保留）**：`EgPopupDeckHost` 不在 State 中持有 `LayoutCoordinates`（宿主回收后旧坐标 detach，读取 `positionInRoot()` 会抛异常），改为只保留 `Offset` 原点快照；所有 `onGloballyPositioned` 回调读取坐标前检查 `isAttached`。`LayerBackdropNode.draw()` 增加活跃录制检测与嵌套兜底，并保留 `EGUI_BLUR_NESTED` 诊断日志。
- **主题**：EGUI 固定主题色默认绿（`#36D167`），设置页可在绿 / 蓝 / 紫 / 黄 / 橙 / 粉 / 青之间切换；亮 / 暗 / 跟随系统模式均走 Miuix 主题系统，无 Default / 系统壁纸动态取色。
- **EGUI 独立页**：集中承载全部 EGUI 自有内容——牌堆演示（点「新加」新增并唤出排队窗口；点空白直接收起回本页；再点「新加」重新唤出）与交互说明、EGLC / EGM 面板演示入口、固定主题色入口，以及原主页 Other 区的 EGUI 导航/滚动测试页入口；Settings → Other 仅 About。
- **中英双语**：`i18n/I18n.kt` 内置 `tr(en, zh)` 与完整中英词典/模板规则；`App(...)` 组合最前通过 `applyAppLanguage(appState.language)` 写入 `EgLocale.isChinese`，设置页提供「跟随系统 / 简体中文 / English」切换，立即生效并持久化（SharedPreferences）。
- **自动化校验**：`python3 tools/check_i18n.py` 审计全部 `tr(...)` 词典覆盖（882 调用 / 562 词条 + 23 模板规则；0 缺失 / 0 空 zh / 0 残留硬编码中文 / 0 裸英文 UI 字面量）；`python3 tools/check_egui_simplification.py` 跑上游同步精简检查 A–H 组；`egui-app` JVM 单测 **188 测**（含新增 `EgPanelsTest` 18 个面板用例）；`egui-native` 保留 **55 测**。
- **应用图标**：不打包自定义 launcher 图标，改用 Android 系统默认图标；About 页仅保留标题与版本信息。
- **已移除**：原悬浮球/星形装饰组件、`egui-ext` 旧模块名，以及 `egui-core` / `egui-popupdeck` 多模块拆分均不存在；保留单一 SDK 模块 `egui`。

## 破坏性变更（0.6.x → 0.7.0）

- **导航栏破坏性精简**：只保留唯一 `EgNavigationBar` / `EgNavItem`；删除上游其余导航栏变体（基础导航栏、悬浮导航栏、导航导轨、玻璃导航导轨及可定制玻璃导航栏的公开形态）与仅服务它们的 defaults / item / state / panel 代码；保留 `miuix-nav` 导航栈 / 预测返回 / 返回手势框架与玻璃材质等基础设施（`GlassMotion`、`glassPanel`、`glassPressScale`、`NavigationDragTarget.kt` internal 拖拽几何等）。接入方原引用的旧导航组件需替换为 `EgNavigationBar`。
- **旧真实日志 / MCP 宿主功能删除**：Demo 内的真实日志采集、文件导出 / 清空、JNI 桥与内置本地服务端全部移除；SDK 不再附带相关适配层与原生库。接入方如需日志查看或状态面板 UI，使用纯 UI 的 `EgEglcPanel` / `EgEgmPanel`，自行实现数据源与动作。
- **面板文案必填**：两个面板的 `texts` 无默认文案，宿主必须按目标语言全量注入；`EgEglcPanelTexts` 26 字段、`EgEgmPanelTexts` 16 字段。

## 构建与运行

```bash
export JAVA_HOME=/home/user/egui-build/jdk21
export GRADLE_USER_HOME=/home/user/egui-build/gradle-home
export ANDROID_HOME=/home/user/android-sdk
export ANDROID_SDK_ROOT=/home/user/android-sdk
# i18n 审计、精简检查、全模块单测、SDK 独立编译与 Release Demo APK
python3 tools/check_i18n.py
python3 tools/check_egui_simplification.py
./gradlew :egui:assemble :egui-app:testDebugUnitTest :egui-native:testDebugUnitTest :egui-app:assembleRelease --no-daemon --console=plain
# 发布 EGUI SDK 到本地仓库并检查 com/elegantgeek/egui/egui/0.7.1
./gradlew -Prelease :egui:publishAllPublicationsToLocalRepository --no-daemon --console=plain
```

`local.properties` 中配置 `sdk.dir` 与签名（`KEYSTORE_PATH`/`KEYSTORE_PASS`/`KEY_ALIAS`/`KEY_PASSWORD`，keystore 别名 `egui`）。签名密钥与构建缓存放在仓库外 `/home/user/egui-build/`，不入库。

## 版本与发布

- 当前版本：`0.7.1`（Demo versionCode 27；SDK 与 Demo 统一版本）。0.7.1 仅调整 Demo 信息架构（EGLC / EGM 面板与固定主题色入口统一归入 EGUI 页，Settings → Other 仅 About），SDK 公共 API 与行为不变。
- 产物 / 下载：SDK 坐标 `com.elegantgeek.egui:egui:0.7.1`；Release 资产 `EGUI-0.7.1.apk`（Demo 验证包）、`EGUI-0.7.1-maven.zip`（SDK 本地 Maven 仓库）、`EGUI-0.7.1-src.zip`（源码包）；仓库 <https://github.com/ElegantGeek/egui>，Release <https://github.com/ElegantGeek/egui/releases/tag/v0.7.1>，最新 Release <https://github.com/ElegantGeek/egui/releases/latest>。

## 许可证与来源

- 根 `LICENSE`：Apache License 2.0（Miuix 上游及本分叉）；各源文件保留原版权/SPDX 头。
- `egui-native/NOTICE.md` 与 `egui-native/docs/`：Elegant Geek UI 来源说明与设计文档。
- 关于页「License / Third Party Licenses」保留第三方开源许可声明。

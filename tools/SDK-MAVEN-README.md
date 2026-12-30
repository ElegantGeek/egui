# EGUI SDK @@EGUI_VERSION@@ — 本地 Maven 仓库说明

本压缩包是一份**自包含的本地 Maven 仓库**：同时包含 EGUI 插件层 SDK（`com.elegantgeek.egui:egui:@@EGUI_VERSION@@`）与它依赖的**完整上游 Miuix @@MIUIX_VERSION@@** 产物。解压到任意目录、在宿主工程声明这一个仓库并依赖 `com.elegantgeek.egui:egui:@@EGUI_VERSION@@`，即可解析全部依赖（无需再把 Miuix 模块逐个发布到 mavenLocal）。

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

### EGUI 插件层（`com.elegantgeek.egui`）

- 根模块：`com.elegantgeek.egui:egui:@@EGUI_VERSION@@`（`.pom` / `.module` / `-sources.jar`）。
- Android 目标模块：`com.elegantgeek.egui:egui-android:@@EGUI_VERSION@@`（`.aar` / `.pom` / `.module` / `-sources.jar`）。
- 包名 / namespace：`com.elegantgeek.egui.ext`；公共 API 前缀 `Eg*`。

### 随包附带、完整上游 Miuix @@MIUIX_VERSION@@（`top.yukonga.miuix.kmp`）

Android 消费方所需的 7 个必要模块，每个都包含根模块元数据（`.pom` / `.module`）与 `-android` 产物（`.aar` / `.pom` / `.module` / `-sources.jar`）：

`miuix-core`、`miuix-material`、`miuix-squircle`、`miuix-icons-symbol`、`miuix-ui`、`miuix-blur`、`miuix-glass`。

## 2. 依赖坐标

`egui-android` 的 POM / module 声明：

- `top.yukonga.miuix.kmp:miuix-ui:@@MIUIX_VERSION@@`（api）
- `top.yukonga.miuix.kmp:miuix-blur:@@MIUIX_VERSION@@`（api）
- `top.yukonga.miuix.kmp:miuix-glass:@@MIUIX_VERSION@@`（api）
- `org.jetbrains.compose.foundation:foundation:1.13.0`
- `org.jetbrains.kotlin:kotlin-stdlib:2.5.0`

`miuix-*-android` 之间的传递依赖（`miuix-core-android`、`miuix-squircle-android`、`miuix-material-android`、`miuix-icons-symbol-android` 等）全部在包内 `@@MIUIX_VERSION@@` 目录中，因此宿主只需一个本地仓库即可解析。

其余第三方依赖（AndroidX、Jetpack Compose、Material Color Utilities、NavigationEvent 等）由宿主的 `google()` / `mavenCentral()` 解析。

## 3. SDK 要点（附 egui CLI）

- **牌堆：上滑只滚卡片内容**：卡身上滑绝不移动整卡、绝不切换队列、绝不关闭；纵向事件全部放行给卡内正文 `verticalScroll`，rows 多时可上下滚动，底部 Cancel / Confirm 固定卡底。
- **牌堆：竖版卡牌比例**：`EgTokens.PopupCardAspectRatio = 0.70f`（宽/高，扑克牌比例），卡片做长；背景堆叠卡同尺寸缩放。
- **牌堆层级（宿主）**：全应用仅一条 overlay `EgNavigationBar`（根级 `Box` 内 `Modifier.align(Alignment.BottomCenter)` 贴底，禁止 `Scaffold(bottomBar)`），禁止在 `EgPopupDeckHost` 之后叠加导航栏副本；牌堆打开时整屏只有牌堆一个层级，收起 / 最小化后导航栏恢复。
- **牌堆：macOS 交通灯控制按钮**：删除小横条；顶卡顶部左侧 1:1 复刻 macOS 红 `#FF5F57` ×（关闭卡片）/ 黄 `#FEBC2E` −（最小化 `state.hide()` 隐藏牌堆保留数据）/ 绿 `#28C840` +（放大 `state.expandTop()`：Miuix `folmeSpring` 弹性等比放大铺满整屏 + 方向性透明度 + 轻微过冲回落 Q 弹）；显隐走方向性透明度：展开 `openCardAlpha` 0.05→0.17 先淡出卡内容、外框按 `ExpandFrameComplete = 0.92f` 纯表面放大铺满后 `openPageAlpha` 0.92→1.0 淡入页面；收起 `CollapseShrinkStart = 0.72f` 前外框保持满屏，`collapsePageAlpha` 0.90→0.72 淡出页面后再缩回原卡，`collapseCardAlpha` 0.14→0.04 仅近原卡大小时淡入卡内容；关闭卡片 `POPUP_EXIT_MS = 240` 缩至下一张卡 depth1 姿态（0.935 / +5dp / 24dp）并淡出；窗口栏 42dp、圆点 16dp、触控 28dp，背景卡与预览卡置灰不可点；关闭 API 为 internal，宿主只保留 `push` / 左右横滑循环 / 返回键。
- **牌堆：左右切卡**：活跃牌堆循环队列 `[A,B,C] → [C,A,B]`（右滑切卡）；左滑顶卡冻结、底部活跃卡覆盖拉回（`LayerEdgePreview` / `historySpringEase`）；关闭永久移出；全部销毁后 `nextId=1` 重新编号。
- **完整上游 Miuix + EGUI 插件层**：同一仓库内 Miuix 10 个模块与上游 0.9.5 逐文件一致；`:egui` 只依赖 / 封装 Miuix，做加法，不改 Miuix 源码。
- **内置中英文**：`EgLanguage` / `LocalEgLanguage` / `EgLanguageProvider` / `EgStrings`；`EgTheme(language = ...)` 切换，面板 `texts` 可省略默认取内置中英文，弹窗默认取消/确认自动本地化。
- **所有弹窗只走 EgPopupDeck**：SDK 自身仅 `EgPopupDeck` 提供弹窗 UI（无 GlassDialog / AlertDialog）。
- **主题色（默认绿色 `#36D167`）**：`EgTheme` / `rememberEgThemeController` / `EgThemeColor` / `EgColorMode`；7 套固定预设 + `EgThemeColor.System` 跟随系统主题色（keyColor=null 平台动态取色）；`EgColorMode.System/Light/Dark` 夜间 / 日间 / 跟随系统切换。
- **默认底部悬浮玻璃导航栏**：`EgNavigationBar(items, selectedIndex, onSelect, modifier, backdrop)` + `EgNavItem`，上游 `GlassNavigationBar` 薄封装（直接映射 `GlassNavigationItem` 调用上游，仅额外 480dp 最大宽度 + 16dp 边距）；必须真悬浮 overlay：全屏内容层挂 `layerBackdrop`，导航栏用 `Modifier.align(Alignment.BottomCenter)` 贴底，禁止放 `Scaffold(bottomBar)`；页面底部只留一份 `NavClearance（88.dp）+ navigationBars` 滚动余量。
- **Tab 切页转场**：`EgTabContent(selectedIndex, modifier, content)`，0.25.x 常驻页面缓存 + `graphicsLayer` 整页平移（旧页 1/4 视差、缩放退后，300ms）+ 稳定 `semantics { hideFromAccessibility() }` 语义隐藏；不重建页面、无布局型转场、无无障碍事件风暴、无淡变 / 黑闪 / 重影。
- **程序化展开**：`expandTop()` / `collapseExpanded()` / 返回键；横条上滑展开已移除。
- **纯 UI 面板**：`EgEglcPanel` 与 `EgEgmPanel` 的状态、回调与文案全部由宿主注入，不包含任何 IO / 网络 / 进程调用；`EgEglcPanel` 日志列表为有界高度 `LazyColumn` 懒加载（`EgEglcLogListMaxHeight = 420.dp`、`key = { it.id }`）；`EgEgmPanel` 不展示 ADB 转发相关内容（`EgEgmPanelState` 无 `adbCommand` / `connectionHint`，`EgEgmPanelTexts` 14 字段）。

## 4. egui CLI

- `egui version` / `egui doctor` / `egui audit <project>` / `egui scaffold <out> --package <pkg>` / `egui api [--check|--update]`；源码见仓库 `tools/egui_cli.py`。

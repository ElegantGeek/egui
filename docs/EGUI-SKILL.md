---
name: egui
description: "V1.24.1 · 接入、使用与验收 EGUI 插件层 SDK 0.25.1（完整上游 Miuix 0.9.5 基线 + Eg* 组件 + egui CLI）。触发词：EGUI、EGUI SDK、接入 EGUI、EgPopupDeck、EgNavigationBar、EgTabContent、EgNavItem、EgEglcPanel、EgEgmPanel、EgTheme、EgThemeColor、弹出卡片牌堆、EGLC 面板、EGM 面板、egui CLI。仅当涉及 EGUI SDK 的接入、使用、排障、验收或版本同步时使用；不用于改 SDK / Miuix 源码或发版打包（走 egr）、EGLC 日志（eglc）、EGM MCP（egm）。"
metadata:
  version: "1.24.1"
  category: "workflow"
  tags: "egui, sdk, android, compose, miuix, popupdeck, navigation, theme, cli"
  owner: "ElegantGeek"
---

# EGUI — 接入、使用与验收

`:egui` 是建立在完整上游 Miuix 0.9.5（同仓库 1:1 原样保存，不改上游源码）上的加法插件层。公开 `Eg*` 组件与 `egui` CLI 是唯一接入面；SDK 当前仅 Android（`desktop` 目标只用于仓库内 Compose UI 测试，不发布）。机械校验、常量与 API 清单以 CLI 与源码为准；本文件只讲判断、接线边界与验收。

## 速查键

- `V` = SDK 基线 `0.25.1`（坐标 `com.elegantgeek.egui:egui:0.25.1`，Release 资产 `EGUI-0.25.1-maven.zip`）；宿主版本不一致时以 Release 实物与 `README.md` 为准。
- `R` = 仓库根（含 `egui/`、`docs/EGUI-SKILL.md`、`tools/`、`.github/workflows/`）。
- `A` = 环境：Kotlin 2.5.0 · Compose Multiplatform 1.13 · Miuix 0.9.5 · AGP 9.5.3 · JDK 21 · compileSdk/targetSdk 37 · minSdk 24；`miuix-blur` 要求 minSdk 33，宿主 minSdk < 33 必须 `tools:overrideLibrary="top.yukonga.miuix.kmp.blur"`。
- `H` = 宿主工程：模块、包名、主题入口、根 Composable、导航/页面、返回键接线。

## 配套 CLI（`egui`，在 PATH；源码 `R/tools/egui_cli.py`）

先跑 CLI 再读源码细节；退出码 0 通过（可有 WARN）、1 FAIL、2 用法/文件错误：

| 命令 | 作用 |
| --- | --- |
| `egui version` | 打印 SDK / Skill 版本与仓库路径。 |
| `egui doctor` | 核对版本、架构检查、仓库与外部 Skill 副本一致性。 |
| `egui audit <H> [--json]` | 审计宿主接线（依赖版本、导航栏 overlay 贴底/禁止 `bottomBar`/参数白名单、`layerBackdrop`、`EgTabContent` 位置、`EgPopupDeckHost`、旧 API 残留）；代码检查已剥离注释与字符串，FAIL 必须修完。 |
| `egui scaffold <输出目录> --package <包名> [--force]` | 生成标准 `EguiHostScaffold.kt` 与依赖说明；宿主模板优先用它，不在 Skill 里手抄。 |
| `egui api [--check\|--update]` | 输出 / 校验 `:egui` 公开声明快照 `R/tools/egui-public-api.txt`；改公开 API 后显式 `--update`。 |

## 流程

1. **确认版本**：`egui version` / `egui doctor`；宿主依赖必须是 `com.elegantgeek.egui:egui:0.25.1`。出口：版本对齐。
2. **取现状**：读 `H` 的 Gradle、主题入口、根 Composable、页面与返回键，并跑 `egui audit <H>`。出口：审计结果与缺口清单齐。
3. **加依赖**：解压 `EGUI-0.25.1-maven.zip` 到宿主本地目录，`repositories` 指向它，模块加 `implementation("com.elegantgeek.egui:egui:0.25.1")`；不要单独声明 Miuix（用 `MiuixIcons.Symbol.*` 时另加 `miuix-icons-symbol:0.9.5` 编译期依赖）；minSdk < 33 加 `overrideLibrary`。出口：Gradle 配置通过。
4. **主题与语言**：根主题用 `EgTheme(colorMode = EgColorMode.System, themeColor = EgThemeColor.Default, language = EgLanguage.Chinese)`；`EgThemeColor` 7 固定预设（默认绿 `#36D167`）+ `System` 跟随系统主题色，`EgColorMode.System/Light/Dark` 控制日夜/跟随系统并即时生效；`EgTheme` 不自动改系统栏图标，宿主 `SideEffect` 按亮暗设置 `isAppearanceLightStatusBars / isAppearanceLightNavigationBars`；宿主已有 `MiuixTheme` 时可用 `rememberEgThemeController(...)`。出口：主题、语言、系统栏图标接线完成。
5. **根级牌堆**：根级只建一次 `val deck = rememberEgPopupDeckState()`，`CompositionLocalProvider(LocalEgPopupDeck provides deck)`；根 `Box` 依次放页面、最后铺满整屏的 `EgPopupDeckHost(state = deck)`、`BackHandler(enabled = deck.canHandleBack) { deck.handleBack() }`。**所有弹窗只走 `EgPopupDeck`，禁止 `GlassDialog` / `AlertDialog` 等其他弹窗**；牌堆打开时整屏只有牌堆。出口：根级接线与返回键生效。
6. **导航栏（必须 overlay）**：全应用只放一条 `EgNavigationBar`，**禁止放进 `Scaffold(bottomBar = ...)`**（bottomBar 是占位槽，会把内容压到导航栏上方，导航栏不再悬浮、玻璃也采样不到背后内容）。根级 `Box(Modifier.fillMaxSize())` 先放全屏内容层 `Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier))`，再放 `EgNavigationBar(items, selectedIndex, onSelect, modifier = Modifier.align(Alignment.BottomCenter), backdrop = backdrop)`；`backdrop` 在 `isRuntimeShaderSupported()` 时用 `rememberLayerBackdrop()`，否则 `null`；参数白名单仅 `items / selectedIndex / onSelect / modifier / backdrop`，不得传样式参数。`layerBackdrop` 只挂全屏内容层，**不得包住 `EgNavigationBar` / `EgPopupDeckHost`**；也不得在牌堆层 / `EgPopupDeckHost` 之后渲染任何 `EgNavigationBar` 副本。页面内容全屏铺到导航栏背后，底部只保留一份 `NavClearance（88.dp）+ WindowInsets.navigationBars` 的滚动 `contentPadding`；若仍用 `Scaffold`（如放 TopAppBar），不得设置 `bottomBar`，也不得用 `padding(inner)` 压缩内容根或再叠一份底部留白。出口：单 overlay 导航栏、内容可从导航栏下方滚过、玻璃真实模糊（真机 `adb logcat -d | grep -c "Skipping backdrop self-sampling"` 为 0）、无双留白。
7. **Tab 转场**：底部导航索引变化时页面主体必须包 `EgTabContent(selectedIndex = selectedTab) { tab -> ... }`，**禁止裸 `when (selectedTab)` 直切**；`EgTabContent` 只包全屏内容层内页面主体，**禁止包 Scaffold / EgNavigationBar**，导航栏固定不参与转场。实现为常驻页面缓存 + `graphicsLayer` 转场（300ms、旧页视差、`hideFromAccessibility` 隐藏非活跃页、`MiuixTheme.colorScheme.background` 不透明底），无淡变/黑闪/重影/布局型转场。出口：切页走缓存 + graphicsLayer 转场且导航栏固定。
8. **弹卡与状态**：页面只留一个「新加卡片」按钮调用 `deck.push(...)`，**禁止宿主加关闭最上 / 全部关闭等按钮**；关闭由顶卡左上角 macOS 交通灯红 × / 底部 Cancel·Confirm / 返回键执行；`dismissTop()` / `dismissCard(id)` / `clear()` / `clearImmediately()` 均为 `internal`，宿主不得调用。`hide()` / `expandTop()` / `collapseExpanded()` / `handleBack()` / `goNext()` / `goPrevious()` 公开；关闭永久移出、绝不恢复；活跃牌堆循环，单张双向 boundary，全销毁后重置 `nextId=1`。卡片竖版比例 `0.70f`、圆角/按钮/交通灯尺寸与弹簧动画常量统一查 `EgPopupDeck.kt` / `EgPopupDeckChrome.kt`；正文 `verticalScroll` 滚动，标题/按钮固定，**无整卡上滑 / 整卡滑动排队 / 上滑关闭**。出口：弹卡、切卡、关闭、返回、空白收起全走通。
9. **牌堆动效**：macOS 交通灯（红关闭 / 黄最小化隐藏 / 绿放大，置灰态见源码）；放大用弹簧外框 + 卡内容淡出、全屏页淡入，收起先保满屏再淡页缩回，关闭卡片缩向下一张卡；左滑覆盖式拉回（顶卡冻结、`historyX` 覆盖），展开层内容 `clipPath` 裁剪。动效参数与实现以源码/API 快照为准，不凭记忆改常量。出口：三色按钮、放大/收起/关闭、左滑拉回观感正确。
10. **纯 UI 面板**：`EgEglcPanel(state, texts = null, ...)` 与 `EgEgmPanel(state, texts = null, onStart, onStop, onRefresh)`；`texts == null` 默认按 `LocalEgLanguage` 取内置中英文。两面板纯 UI 无 IO/网络/进程，状态宿主注入、动作回调上抛；`EgEglcPanel` 日志列表用有界高度 `LazyColumn` 懒加载（`key = { it.id }`），禁止全量渲染；`EgEgmPanelState` 14 字段、**不含任何 ADB 转发字段/展示**。出口：面板纯展示接线完成。
11. **中英文**：`EgLanguage.Chinese / English`、`LocalEgLanguage`、`EgLanguageProvider`、`EgStrings`；`EgTheme(language = ...)` 可直接设；卡片 `cancelText / confirmText` 留空自动用内置中英文。出口：中英文切换即时生效。
12. **验收与发布**：仓库侧跑 `egui doctor`、`egui api --check`、`python3 tools/check_egui_architecture.py`、`egs-lint`、`./gradlew :egui:assemble :egui:testAndroidHostTest :egui:desktopTest --no-daemon --console=plain`；宿主侧跑 `egui audit <H>`（必须无 FAIL）并按真机核对导航栏 overlay（内容可从下方滚过、玻璃真实模糊、无双重底部留白）、Tab 转场、牌堆关闭/放大/左滑/三色按钮、主题与中英文切换；CLI 与 Compose UI 测试不能替代真机验收。改 SDK 发版走 `egr` / GitHub Release 4 资产并同步四份 Skill + 飞书，CI 由 `.github/workflows/ci.yml` 与 `release.yml` 校验。出口：验收清单全过或列明未测项。

## 接线红线（出现分歧时按此判断）

- 上游 Miuix 0.9.5 完整保留、只做加法；`EgNavigationBar` 是上游 `GlassNavigationBar` 薄封装，不复制/不改写上游内部。
- 不把 Demo / APK 放进仓库；SDK 文档只列当前能力，历史只留 CHANGELOG。
- 关闭 API 一律 `internal`；宿主只保留「新加卡片」入口；牌堆打开时整屏只有牌堆。
- 导航栏、Tab、牌堆三处层级最容易错：`EgNavigationBar` 是根级 Box 的 overlay 贴底（`Modifier.align(Alignment.BottomCenter)`，禁止 `Scaffold(bottomBar)`）、`layerBackdrop` 只挂全屏内容层、`EgTabContent` 只包内容、`EgPopupDeckHost` 放根 Box 最后。
- 主题、语言、面板状态都是纯 UI 组件；`EgTheme` 不改系统栏图标，`EgEgmPanel` 不碰 ADB，`EgEglcPanel` 不全量渲染日志。
- 公开 API 或宿主可见行为变化时必须更新 `egui api --update` 快照、版本号、架构检查与文档，不走隐蔽改名。

## 常见坑

| 现象 | 根因 | 处理 |
| --- | --- | --- |
| 导航栏像贴在底部槽位里的胶囊 / 内容滚不到导航栏下方 / 玻璃变实心 / 底部双留白 | 把 `EgNavigationBar` 放进 `Scaffold(bottomBar)`，内容被 `padding(inner)` 压到上方，页面又叠加 `NavClearance` | 改根级 `Box` overlay：全屏内容层挂 `layerBackdrop`，`EgNavigationBar` 用 `Modifier.align(Alignment.BottomCenter)` 贴底；页面只留一份 `NavClearance（88.dp）+ navigationBars` 余量 |
| 切 Tab 卡顿 / 闪退 / 黑闪 | 旧版 `AnimatedContent` 销毁重建 + 布局型转场 | 用 `EgTabContent` 常驻缓存 + `graphicsLayer` + `hideFromAccessibility`，升级到 `0.25.1` |
| 底栏玻璃缺失 / 透字 / 两份底栏 | `layerBackdrop` 包住导航栏或牌堆，或每页各带底栏，或底栏跟切页平移 | 单条 overlay `EgNavigationBar`（`Alignment.BottomCenter`）+ `layerBackdrop` 只挂全屏内容层 + `EgTabContent` 只包内容 |
| 牌堆打开时底栏仍可见 | `EgPopupDeckHost` 后还有 `EgNavigationBar` 副本 | 单底栏，牌堆 host 置根 Box 最后铺满整屏 |
| 宿主自行关闭牌堆 / 上滑关闭 | 误用旧关闭 API 或旧整卡上滑 | 只留「新加卡片」；关闭走交通灯/Cancel/Confirm/返回；上滑只滚卡内正文 |
| 放大闪屏 / 裁切巨字 / 收起跳变 | 卡内容随外框放大、全屏页提前叠入、收起过早切回卡内容 | 走现有弹簧与互补 alpha 实现；不要凭旧版经验调参 |
| 面板出现 ADB 转发 / 全量日志卡顿 | 旧 `EgEgmPanel` 字段或普通 Column 渲染 | `EgEgmPanel` 无 ADB 字段；`EgEglcPanel` 用有界 `LazyColumn` |
| 宿主 minSdk < 33 构建失败 | `miuix-blur` AAR minSdk 33 | Manifest 加 `<uses-sdk tools:overrideLibrary="top.yukonga.miuix.kmp.blur" />` |

## 验收命令（仓库根）

```bash
egui doctor
egui api --check
python3 tools/check_egui_architecture.py
egs-lint <SKILL.md 路径>
./gradlew :egui:assemble :egui:testAndroidHostTest :egui:desktopTest --no-daemon --console=plain
egui audit <宿主工程目录>
```

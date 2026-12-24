---
name: egui
description: "V1.3.6 · 在 Android / Compose Multiplatform 工程接入并使用 EGUI SDK 0.6.8（com.elegantgeek.egui:egui:0.6.8）的 Eg* 组件：Gradle 依赖、MiuixTheme 前置、EgPopupDeck 牌堆接线（状态 / LocalEgPopupDeck / Host / 返回键）、push 卡片与 EgCardRow、新加/点空白收起、手势原语、固定主题色（默认绿 #36D167）与排障。触发词：EGUI、EGUI SDK、接入 EGUI、EgPopupDeck、EgPopupDeckHost、EgPopupDeckState、EgCardRow、弹出卡片牌堆、牌堆组件、EGUI 弹窗。仅当涉及 EGUI SDK 的接入、使用、排障或版本同步时使用。"
metadata:
  version: "1.3.6"
  category: "workflow"
  tags: "egui, sdk, android, compose, popupdeck, miuix"
  owner: "ElegantGeek"
---

# EGUI — 接入与使用 EGUI SDK

职责边界：这是 EGUI SDK 的接入与使用手册。EGUI 是固定以 Miuix 为上游的 fork 分支，在 Miuix 基线上只增加两处自有能力：`EgPopupDeck` 牌堆（`com.elegantgeek.egui:egui:0.6.8`，包名 `com.elegantgeek.egui.ext`，前缀 `Eg*`）与固定主题色选择（默认绿色 `#36D167`，7 套预设色，无默认/系统壁纸动态取色，亮/暗/跟随系统仍走 MiuixTheme）。按 SDK 实际公共 API 在宿主工程完成依赖、主题色、接线、弹卡、文案、手势原语与排障；仅 Android 目标。SDK 里有什么就对接什么，API 或行为异常以 SDK 源码与实物为准。

## 键

- `H` = 宿主工程根；未给先问或读上下文，缺省用占位，不猜。
- `R` = EGUI 源码仓库根（`https://github.com/ElegantGeek/egui`，本地 clone 则用本地路径）；查 EGUI SDK 读 `R/README.md`、`R/docs/EGUI-SKILL.md` 与 `R/egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/`。
- `V` = SDK 版本，基线 `0.6.8`；宿主 / prompt / `R` 出现其他版本号或冲突 → 以 `R` 的 `README.md` 与 Release 实物为准，先同步本 skill 再执行，不按 prompt 直接改坐标。

## 事实快照（EGUI SDK 0.6.8）

- 坐标：`com.elegantgeek.egui:egui:0.6.8`（KMP 根；Gradle 经 `.module` 的 `available-at` 解析到 `egui-android:0.6.8`，含 `-sources.jar`）。
- 获取：GitHub Release <https://github.com/ElegantGeek/egui/releases/tag/v0.6.8> 或 `EGUI-0.6.8-maven.zip`（解压即本地 maven 仓库，只含 `com/elegantgeek/egui/**`，**不含 Miuix jar**）；本地产物 `<EGUI 构建产物目录>/EGUI-0.6.8-maven.zip`、`<R>/build/repository/local/com/elegantgeek/egui/`；源码仓重新发布：`./gradlew -Prelease :egui:publishAllPublicationsToLocalRepository --no-daemon --console=plain`。
- 传递依赖：`top.yukonga.miuix.kmp:miuix-ui:0.9.5`（api）、`miuix-blur:0.9.5`（runtime）、`org.jetbrains.compose.foundation:foundation:1.13.0`、`kotlin-stdlib:2.5.0`。**Miuix 0.9.5 是 `R` 内 vendored 版本，Maven Central 只有 `0.9.5-rc06`，无法从 Central 解析**；消费者须在 `R` 执行 `./gradlew -Prelease :miuix-core:publishToMavenLocal :miuix-squircle:publishToMavenLocal :miuix-material:publishToMavenLocal :miuix-icons-symbol:publishToMavenLocal :miuix-ui:publishToMavenLocal :miuix-blur:publishToMavenLocal --no-daemon --console=plain`，把 Miuix 0.9.5 发布到本机 mavenLocal，宿主 repositories 加 `mavenLocal()`（或把上述模块各自 `build/repository/local` 合并进 EGUI maven 仓库目录，只配该本地仓）。这只是依赖来源仓库；宿主 dependencies **只声明 EGUI 坐标**，不单独引入 Miuix、不改其版本。
- 环境：Kotlin 2.5.0 · Compose Multiplatform 1.13 · Miuix 0.9.5 · AGP 9.5.3 · JDK 21 · minSdk 26 / compileSdk·targetSdk 37；仅 Android 目标。
- 主题色：EGUI 固定预设色，默认绿 `#36D167`；可选 绿 `#36D167` / 蓝 `#3482FF` / 紫 `#7C4DFF` / 黄 `#FFB21D` / 橙 `#FF5722` / 粉 `#E91E63` / 青 `#00BCD4`。无 Default / 系统壁纸动态取色；亮 / 暗 / 跟随系统用 `MiuixTheme(controller = ThemeController(colorSchemeMode = MonetLight/MonetDark/MonetSystem, keyColor = 具体色值, colorSpec = ThemeColorSpec.Spec2021, paletteStyle = ThemePaletteStyle.TonalSpot, isDark = …))` 派生整套 `MiuixTheme.colorScheme`。

## 流程（接入线）

1. **确认目标**：用 `V` 的 EGUI SDK 接入 / 使用 / 排障 → 第 2 步；改 SDK 源码或发版打包 → 转 egr。出口：场景确认。
2. **取现状**：读 `H` 的 `settings.gradle.kts` / 根 `build.gradle.kts` / 目标模块 `build.gradle.kts`、主题入口（`MiuixTheme` 所在处）、Activity / 根 Composable、已有返回键接线；确认 SDK 来源（maven zip 路径、本地仓库、`~/m2` 或源码模块），缺的只问一次。出口：仓库路径、模块、主题入口、根 Composable、返回键方案齐。
3. **加依赖**：repositories 加 `maven { url = uri("<EGUI-0.6.8-maven 解压目录>") }` 与 `mavenLocal()`（Miuix 0.9.5 已按事实快照发布到本机；或配合并后的单一本地仓）；目标模块**只加** `implementation("com.elegantgeek.egui:egui:0.6.8")`，不单独声明 Miuix；核对能解析 Miuix 0.9.5、foundation 1.13.0、kotlin-stdlib 2.5.0，minSdk ≥ 26，JDK 21，Kotlin 2.5.0 / Compose 1.13；用 `backdrop` 模糊时核对 `miuix-blur`（上游文档称 Android 需 minSdk 33，`backdrop = null` 自动走渐变遮罩）。出口：宿主 Gradle 构建通过。
4. **固定主题色与前置主题**：主题入口用 `MiuixTheme(controller = …)`，`ThemeController` 必须传具体预设 `keyColor`（默认绿 `#36D167`，不传 null、不回退系统壁纸取色）；亮/暗/跟随系统用 `MonetLight/MonetDark/MonetSystem` 并带 `ThemeColorSpec.Spec2021`、`ThemePaletteStyle.TonalSpot`。含 `EgPopupDeckHost` 的子树必须在 `MiuixTheme` 之下（组件颜色 / 文字层级读 `MiuixTheme.colorScheme` / `textStyles`，无独立兜底）；edge-to-edge 与系统栏由宿主 Activity 自行处理，SDK 不调。出口：固定主题色与主题层级就位。
5. **接线牌堆**：根级 `rememberEgPopupDeckState()` 建一次 → `CompositionLocalProvider(LocalEgPopupDeck provides deck)` → 原有内容之后的覆盖 `Box` 挂 `EgPopupDeckHost(state = deck, modifier = …, backdrop = null|LayerBackdrop)`（铺满父容器，无文案参数）→ 宿主自接返回键：`enabled / isBackEnabled = deck.canHandleBack`、`onBack / onBackCompleted = deck.handleBack()`（`BackHandler` / `NavigationBackHandler` 按宿主体系）。出口：空牌堆可编译启动。
6. **弹卡与操作**：页面 `LocalEgPopupDeck.current`（可空）→ `push(title, subtitle, rows = listOf(EgCardRow(title, subtitle, status, dotColor, statusColor)), badge, cancelText, confirmText, onCancel, onConfirm)` 弹卡并打开排队窗口；`dismissTop()` / `dismissCard(id)` / `clear()` / `clearImmediately()` / `hide()` / `expandTop()` / `collapseExpanded()` / `handleBack()` / `goNext()` / `goPrevious()`；审计接 `deck.onEvent = { action, phase, message, fields -> … }`。`onCancel` / `onConfirm` 只写业务，宿主随后自动 `dismissCard(card.id)`，回调里不要再 dismiss。出口：弹卡、按钮、上滑关闭、横滑切卡、横条上拉展开、点空白收起都走通。
7. **新加与收起**：宿主正常页放「新加」按钮，点击 `push(...)` 新增一张卡并弹出排队窗口；点击空白由 Host 调 `hide()` 直接收起回正常界面（不保留独立隐藏界面，不渲染顶部控制按钮）；收起后再次点「新加」继续 `push(...)`，原牌堆连同新卡重新召唤出来，数据与顺序保留。出口：新增、点空白收起、再次新加唤出都走通。
8. **调试与自定义原语**：`EgPopupDeckDebug` 默认完全静默，查问题才设 `listener = { … }` 或 `enabled = true`（挂了 listener 走 listener；未挂 listener 且 `enabled = true` 才 `println`）；只有不用 Host、自绘牌堆 / 手势时才直接消费 `EgDeckTouchRouter` / `EgEdgeGesture` / `EgEdgeDrawPose` / `EgExpandGesture` / `EgPopupExpandScale` / `EgTokens`（阈值见下表）。出口：调试路径或自绘接线明确。
9. **验收**：构建通过；按「手势硬参数」核对展开 / 关闭 / 切卡 / 隐藏行为；核对主题色在亮 / 暗 / 跟随系统下不取系统壁纸色、默认绿且切换 7 色即时生效；真机未测就写「未实测」；返回键 `deck.handleBack()` 先收起展开、再关顶卡、无卡返回 false 交还系统。出口：验收清单过或列明未测项。
10. **交付**：报改动文件、SDK 与 Miuix 仓库配置、接线位置、已跑命令与结果、未实测项。出口：用户可复跑。

## 维护（`V` 变更时）

1. 读 `R/README.md`、`R/egui/src/.../ext/` 与 Release 资产名，核对坐标、版本矩阵、传递依赖、公共符号、手势阈值是否变化。出口：核对完 → 第 2 步。
2. 按 egs `EDIT` 只改相关处，不删既有规则与实测结论；升 frontmatter 的 `V` 与 `metadata.version`；发版 / 打包仍走 egr。出口：skill 与 SDK 一致。

## 模板

Gradle 接入：
```kotlin
// 根 build.gradle.kts 或 settings.gradle.kts（解压 EGUI-0.6.8-maven.zip 后的目录）
repositories { maven { url = uri("/path/to/EGUI-0.6.8-maven") } }

dependencies { implementation("com.elegantgeek.egui:egui:0.6.8") }
```

固定主题色（EGUI 预设色，默认绿 #36D167；不读取系统壁纸）：
```kotlin
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.*

val EguiKeyColors = listOf(0xFF36D167, 0xFF3482FF, 0xFF7C4DFF, 0xFFFFB21D, 0xFFFF5722, 0xFFE91E63, 0xFF00BCD4).map { Color(it) }

@Composable
fun EguiTheme(colorIndex: Int = 0, isDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val keyColor = EguiKeyColors.getOrElse(colorIndex) { EguiKeyColors[0] } // 默认绿
    val controller = remember(keyColor, isDark) {
        ThemeController(
            colorSchemeMode = ColorSchemeMode.MonetSystem, // 或 MonetLight / MonetDark
            keyColor = keyColor,
            colorSpec = ThemeColorSpec.Spec2021,
            paletteStyle = ThemePaletteStyle.TonalSpot,
            isDark = isDark,
        )
    }
    MiuixTheme(controller = controller, content = content)
}
```

根级接线（宿主已有 `MiuixTheme` 与返回键体系时只需补 ①–⑤）：
```kotlin
import com.elegantgeek.egui.ext.*

@Composable
fun AppRoot() {
    val deck = rememberEgPopupDeckState()                           // ① 根级只建一次
    MiuixTheme {                                                     // 宿主已有主题时直接复用其外层
        CompositionLocalProvider(LocalEgPopupDeck provides deck) {   // ② 供页面 LocalEgPopupDeck.current 取
            Box(Modifier.fillMaxSize()) {
                HostPages()                                          // ③ 宿主已有页面
                EgPopupDeckHost(                                     // ④ 覆盖层宿主，铺满父容器；点空白自动 hide 回本页
                    state = deck,
                    // backdrop = null,  // null = 渐变遮罩；传 Miuix LayerBackdrop 则走 textureBlur
                )
                BackHandler(enabled = deck.canHandleBack) { deck.handleBack() } // ⑤ SDK 不接管系统返回
            }
        }
    }
}
```

页面内弹卡与操作：
```kotlin
@Composable
fun HostPage() {
    val deck = LocalEgPopupDeck.current ?: return

    Button(onClick = {
        deck.push(
            badge = "#1",
            title = "删除设备？",
            subtitle = "确认后不可恢复",
            rows = listOf(EgCardRow(title = "EG-5G", subtitle = "Wi-Fi", status = "已连接")),
            cancelText = "取消", confirmText = "确认",
            onCancel = { /* 仅业务，Host 随后自动 dismissCard */ },
            onConfirm = { /* 仅业务 */ },
        )
    }) { Text("新加") }
}
```

## 公共 API 速查（`com.elegantgeek.egui.ext`）

| 符号 | 签名 / 要点 |
| --- | --- |
| `rememberEgPopupDeckState()` | `@Composable fun rememberEgPopupDeckState(): EgPopupDeckState = remember { EgPopupDeckState() }` |
| `LocalEgPopupDeck` | `val LocalEgPopupDeck = staticCompositionLocalOf<EgPopupDeckState?> { null }`（默认 null，宿主自行 provide） |
| `EgPopupDeckHost` | `@Composable fun EgPopupDeckHost(state: EgPopupDeckState, modifier: Modifier = Modifier, backdrop: LayerBackdrop? = null)`；内部 `fillMaxSize()` + `AnimatedVisibility(state.isShowing)`；无工具条 / 无隐藏提示；点空白调 `state.hide()` 整体收起 |
| `EgPopupDeckState.push` | `push(title: String, subtitle: String? = null, rows: List<EgCardRow> = emptyList(), badge: String? = null, cancelText: String = "", confirmText: String = "", onCancel: () -> Unit = {}, onConfirm: () -> Unit = {}): EgPopupCard`；会取消 hidden / expanded |
| 状态读取 | `cards` `count` `isShowing`（`!hidden && (cards\|leaving 非空)`） `topCard` `closedCount` `forwardCount` `canGoNext` `canGoPrevious` `leavingCards` `closedCards` `forwardCards` `nextPreviewCard` `previousPreviewCard` `expandedCard` `isExpanded` `isExpansionActive`（完整窗口展开层是否正在显示 / 过渡：拖动展开、松手展开、展开态保持、收起回牌堆动画全程 true，彻底回到牌堆才 false） `hidden` `expanded` `canHandleBack`（隐藏态 false） |
| 状态方法 | `dismissTop()` `dismissCard(id: Long)` `clear()` `clearImmediately()` `hide()` `expandTop()` `collapseExpanded()` `handleBack(): Boolean` `goNext(): EgPopupNavResult` `goPrevious(): EgPopupNavResult` `finishLeaving(id, token)` `checkInvariants()` `attachExpandBridge(EgExpandBridge?)` `endExpansion()`；`hide()` 保留数据，后续 `push()` 自动重新展开；空栈关闭最后一张卡会清掉 `forward` 暂存（`_closed` 保留），展开态 `dismissCard(expandedCardId)` 经桥先连续收回到卡片位再退场 |
| 状态钩子 | `var onEvent: ((action: String, phase: String, message: String, fields: Map<String, Any?>) -> Unit)?`（异常被吞，不影响状态机；事件 `deck.card.push/dismiss/clear`、`deck.hide`、`deck.expand/collapse`、`deck.switch`） |
| `EgPopupCard` | `internal constructor`；字段 `id title subtitle rows badge cancelText confirmText onCancel onConfirm` + 只读 `isRestored/isSettledDirect/isParkedOffscreen`；**只能由 `push` 创建** |
| `EgCardRow` | `data class EgCardRow(title: String, subtitle: String? = null, status: String? = null, dotColor: Color? = null, statusColor: Color? = null)`；正文只有数据行，不能塞 Composable |
| `EgPopupNavResult` | `BOUNDARY` / `MOVED` / `RESTORED` |
| `EgDeckTouchRouter` | 宿主级触摸纯状态机；方法 `classify/down/move/up/cancel`、`isClaimed`；回调 `onHandleClaim/onHandleProgress/onHandleRelease`、`onBodyClaim/onBodyDrag/onBodyRelease`、`onBlankTap`、`onEdgeClaim/onEdgeDrag/onEdgeRelease`、`edgeCanNavigate`；配套类型 `EgDeckMode` / `EgDeckTouchZone` / `EgDeckRect` / `EgDeckGeometry` / `EgDeckTouchConfig` / `EgDeckTouchDecision` / `EgEdgeRelease` / `EgDeckRelease`；Host 内部已接，宿主勿重复接线 |
| `EgEdgeGesture` | `OverscrollDp = 34f`、`FlingVelocityPx = 900f`、`thresholdPx(minDp, widthPx, widthFraction)`、`commit(canNavigate, traveledPx, thresholdPx, velocityPx = 0f, dir = 0, flingVelocityPx = 900f): Boolean`、`overscrollPx(traveledPx, maxPx, damping = 0.16f)`、`projectedVelocity(velocityXPx, dir)`、`commitTravel(hostWidth)`；提交弹簧参数 `CommitSpringDampingRatio = 0.88f`、`CommitSpringStiffness = 700f`、`CommitVisibilityThresholdPx = 0.5f`、`CommitMaxVelocityFactor = 3f`，`commitInitialVelocity(projectedVelocity, hostWidth)` = 投影初速度夹在 `0..commitTravel × 3`（px/s） |
| `EgExpandBridge` | 0.6.8 展开层与状态机同步交接桥：`onExpandRequested(cardId: Long)`（`expanded` false→true 前回调：宿主确保展开层已挂载，程序化展开直接就位满屏并渐显）、`onCollapseRequested(): Boolean`（`expanded` true→false 前回调：保持挂载并进入收起动画，返回 true 表示已接管）、`onExpandedDismissRequested(cardId: Long): Boolean`（展开卡被关闭：先收回到卡片位，到位后再 `dismissCard`）、`onExpansionAborted()`（`clear/clearImmediately` 立刻卸载）。`EgPopupDeckHost` 已自动 `attachExpandBridge`，自绘宿主可 `state.attachExpandBridge(自己的桥)` 并配合 `EgExpandLayerController` |
| `EgExpandLayerController` | 0.6.8 展开层挂载连续性纯状态机：快照状态 `mounted`（展开层是否保持挂载）、`collapsing`（是否处于向回收起）、`pendingDismissId`；方法 `onDragStart()`（横条认领即挂载）、`onExpanded(): Boolean`（返回 true 表示此前未挂载＝程序化冷展开）、`onCollapse(): Boolean`（未挂载返回 false；挂载则保持 mounted 并置 collapsing）、`onDismissExpanded(cardId): Boolean`、`onCollapseFinished(): Long?`（弹簧回 0 时卸载并返回待退场卡 id）、`abort()`。不变量：mounted 只在回弹到位 / 收起到位 / 强制中止时变 false，收起请求本身绝不卸载 |
| `EgEdgeCommitLedger` | 边缘切卡「待提交事务」账本（0.6.7）：`pendingDirection`（+1 右滑 / -1 左滑 / 0 无）、`hasPending`、`begin(dir): Int`（返回本次 token）、`settle(token, dir): Int`（token 仍有效且方向一致时清空并返回切卡方向，只生效一次，否则 0）、`finalizePending(): Int`（新操作前提前落账：返回 pending 方向并作废旧 token，无则 0）、`cancel()`（回弹 / 取消作废）。Host 内部已接：提交松手即 `begin`，弹簧到位 `settle` 落账，新指针按下 / 横条 / 卡身 / 空白点击 / 横滑认领前先 `finalizePending()` 落账再做新操作；只有自绘横滑（直接用 `EgDeckTouchRouter`）时才需要自己按同一协议接线 |
| `EgEdgeDrawPose` | 层级 `LayerEdgePreview=140 / LayerLeaving=120 / LayerTop=100`（恢复预览叠在顶卡之上）、`layerDepth(depth)`；深度基线 `depthScale/Y/Rotation/Dim/Shadow/StaggerX(depth)`（depth 裁 0..4）；顶卡 `topOffsetX(traveledPx, hasTarget, maxOverscrollPx) / backgroundOffsetX(traveledPx, hasTarget, maxOverscrollPx, progress = 0f) / backgroundParallaxX(traveledPx, hasTarget, targetKind, maxOverscrollPx, progress) / topScale/topRotation/topY/progress`（0.6.8：后台视差随 `progress` 线性衰减到 0，`HISTORY_RESTORE` 恒 0；`progress = 0` 与旧值一致）；目标卡 `targetScale/Y/Rotation/Dim/Shadow/X/Alpha/TintAlpha`；历史恢复覆盖滑入 `historyX(p,dir,hostW,cardW) = -dir · exitDist · (1 − p)`（m=(W−C)/2、exitDist=(W+C)/2；dir=-1 左滑从右侧屏外拉回，p=0 左缘=W、p=1 居中；dir=+1 镜像，p=0 右缘=0；全程顶卡不动、恢复卡纯平移；`historyScale=1 / historyY=0 / historyAlpha=(p<=0?0:1) / historyRotation=0`）、`commitTravel`、`easeOut/liftEase`；`EdgeTargetKind = NONE / STACK_PREVIOUS / HISTORY_RESTORE` |
| `EgExpandGesture` | `FullDrag = 190.dp`、`CommitFraction = 0.30f`、`FlingVelocity = 900.dp`、`HandleTouchHeight = 44.dp`、`HandleVisualWidth = 36.dp`、`HandleVisualHeight = 4.dp`、`HitTarget = HANDLE/BODY/BACKDROP`、`progress/shouldExpand/inHandleZone/routeHit` |
| `EgPopupExpandScale` | `AdaptiveInteractiveThreshold = 0.97f`、`PageRevealDurationMs = 260`、`PageRevealInteractiveThreshold = 0.90f`；两阶段：旧内容 `FadeStart 0.04 → ScaledFadeEnd 0.42` 淡出（只剩圆角空卡等比放大），铺满完成后页面内容按独立 reveal 进度 `pageContentAlpha` 渐显；圆角 `CornerShrinkStart 0.72 → 1` 随等比缩放保留并平滑收到 0；`scaledContentAlpha/pageContentAlpha/pageContentTranslateY/pageContentScale/pose(...)/layoutSpec(...)`；0.6.8 收起阶段 `CollapseRevealStart = 0.55f` 与 `collapseReveal(progress)`（全屏正文随进度平滑淡出，与展开方向 `ScaledFadeEnd 0.42` 留空档） |
| `EgTokens` | `PopupCorner = 28.dp`、`PopupButtonHeight = 50.dp`、`POPUP_ENTER_MS = 320`、`POPUP_EXIT_MS = 180` |
| `EgPopupDeckDebug` | `enabled = false`、`listener: ((String) -> Unit)?`、`eventCount`、`lastEvent`、`emit(tag, detail = "")`、`reset()` |

## 手势硬参数

| 手势 | 阈值 / 行为 |
| --- | --- |
| 横条上拉展开 | 满拖 190dp；松手进度 ≥ 30% 或上甩速度 > 900dp/s 即展开；展开后无收起按钮，返回键先收起 |
| 卡身上滑关闭 | 上移 ≥ `max(76dp, 顶卡高 × 0.12)` 关闭顶卡（down 不消费，卡内按钮可点） |
| 卡身横滑切卡 | 越 touchSlop 后 `|dx| ≥ |dy|` 横向优先；阈值 `max(88dp, 屏宽 × 0.18)` 或同向速度 ≥ 900px/s；无目标边界按 34dp 阻尼回弹；无边缘热区；提交弹簧 `dampingRatio = 0.88 / stiffness = 700 / visibilityThreshold = 0.5px`，初速度 clamp 到 `0..3×屏宽/秒`，约 0.25~0.35s 视觉到位即切状态；提交尾段被新手势打断时先落账再开始新手势（`EgEdgeCommitLedger`），不会丢切卡或瞬间跳回 |
| 点空白 | 调 `hide()` 直接收起整副回宿主正常界面（保留数据与顺序，`isShowing=false`、返回键不消费）；不渲染隐藏界面 / 顶部工具条；再次点「新加」`push()` 时重新展开 |
| 返回键 | `handleBack()`：展开态先 `collapseExpanded()` 再关顶卡；无卡返回 false 交还系统 |
| 展开动画 | 顶卡严格等比缩放（scaleX==scaleY）铺满宿主，拖动手势全程显示圆角缩放预览；旧文字 0.04→0.42 淡出只留圆角空卡，**铺满完成后**启动独立 reveal（260ms）渐显页面内容（不重叠双字）；松手回弹首帧不闪回，展开 / 渐显协程可取消；不再铺全屏背景层 |
| 展开交互 | `expanded && !collapsing && 进度 ≥ 0.97 && reveal ≥ 0.90` 才启用正文滚动与按钮；牌堆态正文不可滚动（把纵向手势让给上滑关闭）；0.6.8 起展开层过渡期（拖起 / 回弹 / 收起）层层保持挂载且拦截全部指针事件，调度器按 EXPANDED PASSIVE，不穿透误触下方卡片 |
| 多指 / 中断 | 第二指按下或取消 → 当前拖动回弹，不认领动作 |

## 坑（现象 → 根因 → 修法）

| 现象 | 根因 | 修法 |
| --- | --- | --- |
| 依赖解析失败：找不到 `top.yukonga.miuix.kmp:*:0.9.5` | maven.zip 不含 Miuix；Central 只有 `0.9.5-rc06` | 在 `R` 把六个 vendored Miuix 模块 `publishToMavenLocal`，宿主加 `mavenLocal()`（或合并 `build/repository/local` 到 EGUI maven 目录）；宿主仍只声明 EGUI 坐标 |
| 编译过但颜色 / 字体异常或 Host 崩 | 不在 `MiuixTheme` 下 | 把 Host 子树包进 `MiuixTheme { }` |
| 主题色跟随壁纸变化 / 出现 Default 取色 | 用了默认主题或 `keyColor = null`，回退到系统动态色 | 用固定预设 `keyColor`（默认绿 `#36D167`），`ThemeController` 传 `MonetLight/MonetDark/MonetSystem` 且非空 `keyColor`，不提供 Default 选项 |
| 返回键没反应 / 直接退出页面 | SDK 不注册系统返回 | 宿主用 `BackHandler` / `NavigationBackHandler` 接 `canHandleBack` 与 `handleBack()` |
| `LocalEgPopupDeck.current` 为 null 或点了没反应 | Local 默认 null；页面各建了一份 state | 根级 `rememberEgPopupDeckState()` 一次并 `LocalEgPopupDeck provides deck`；页面 `?.` 安全调用 |
| Confirm 后卡片闪或不关 | 回调里又调用 `dismissCard` | `onCancel/onConfirm` 只做业务，Host 已自动 `dismissCard(card.id)` |
| 不能给卡片塞自定义内容 | `EgPopupCard` internal 构造，卡面由 `title/subtitle/badge/rows/cancelText/confirmText` 决定 | 改 `rows: List<EgCardRow>` 数据；要新卡面先改 SDK 并同步本 skill |
| 牌堆态正文滚不动、按钮点不到 | 牌堆态禁用正文滚动；展开进度 < 0.97 不交互 | 展开后滚动；或减少 rows 行数 |
| 点空白后以为丢数据 | `hide()` 只是收起回宿主页，不销毁数据 | `hide()` 保留历史与顺序；再次「新加」`push()` 自动重新展开；`clear()` 才清 |
| 展开态找不到收起按钮 | 设计如此（返回键收起） | 用系统返回或 `deck.collapseExpanded()` |
| 放大后旧文字拖大/和新页面叠影 | 旧逻辑交叉淡变 / 页面渐显借用缩放进度 | 两阶段解耦：放大早期旧文字淡出（`FadeStart 0.04→0.42`），铺满完成后由独立 reveal 动画（260ms）才渐显页面文字 |
| 上拉没有跟手缩放 / 松手闪回 / 动画互相打架 | 拖动未提交时 `expandedCard` 为空；松手首帧未承接进度；expand/reveal 无取消 Job | 展开层用 `expandedCard ?: topCard` 做拖动 / 回弹预览；`releasing/releaseStart` 首帧承接；expand/reveal Job 按代次取消与归零，横滑 / 关闭手势认领时同步清理 |
| 左滑提交顿挫 / 同一手势反向拖卡住 / 恢复卡沉底跳变 | 速度未投影到语义方向；反向未重新认领；`settledDirect` 永久生效 / 退场半透明淡回 | Host 用 `projectedVelocity(velocityX, dir)` 喂弹簧；Router 同手势反向越过 slop 会 `onEdgeClaim` 切换方向与目标；松手首帧读 `dragPx` 防闪回；`direct` 仅在 `isTop` 时生效、保留深度动画状态，恢复卡 alpha 立即置 1（0.6.7 起 `direct` 顶卡当帧直出精确顶卡姿态，见下表） |
| 左滑拉回卡盖住离场顶卡 / 前半段突然抢到中央 | 历史恢复预览曾是牌堆内层兄弟层 `zIndex 90` 实际盖在顶卡上；`historyX/Y/Scale/Alpha` 用 easeOut，拖 10% 时恢复卡已冲进 27% | 0.6.4 预览移入牌堆内层 `zIndex 99`（普通后卡 ≤50 之上、顶卡 100 之下）；全程 scale=1 / 不淡入 / 下沉 0 / 旋转 0；p=0 整卡在屏外且隐藏 |
| 展开成完整窗口后底部悬浮导航栏仍压在卡片按钮上 | Demo 同层导航栏只看 `egPopupDeck.isShowing`，卡片上拉展开 / 展开态 / 收起过渡期仍显示 | 0.6.6 起 `EgPopupDeckState.isExpansionActive` 由 Host 同步展开层可见性（拖动展开 / 松手展开 / 展开保持 / 收起回牌堆全程 true，回到牌堆才 false）；同层导航栏条件加 `!egPopupDeck.isExpansionActive`，展开页内不补 padding |
| 左滑拉回方向理解错：顶卡跟着滑走露出后卡 | 0.6.4/0.6.5 走的是「顶卡 B 离场 + 恢复卡 C 从另一侧平推」，用户期望的是「B 不动，A 后面的 C 被拉回来盖在 B 上」 | 0.6.6 覆盖语义：`HISTORY_RESTORE` 期间顶卡原地不动（`edgeX/Y=0、scale=1、rotation=0`），恢复卡 `historyX = -dir · exitDist · (1 − p)` 从屏外 1:1 线性滑入，预览层 `LayerEdgePreview=140` 高于 `LayerTop`；`STACK_PREVIOUS` 右滑保持原样 |
| 左滑全程两卡中间夹缝露出整列后卡 / 松手提交顶卡露边条带 / 右滑提交右侧露边 | 顶卡与恢复卡都按屏宽 W 平移而卡宽 C<W，节距错出约一个留白（视频 720/618 约 90px）；提交弹簧期顶卡用未钳制 signedPx 且后卡视差 0.12×；提交后 `settle.snapTo(0)` 是挂起点留下「新顶卡 + 旧手势姿态」中间帧 | 0.6.4/0.6.5 曾用节距贴合模型，0.6.6 已改为覆盖语义（见上行）；0.6.5 节距贴合模型：HISTORY_RESTORE 期间顶卡纯平移 `historyTopX = dir·(W−m)·p`（不缩放 / 不旋转 / 不下沉）、恢复卡 `historyX` 前 6% 收口后与顶卡边缘严格贴合（同一个实测卡宽 C，由 Host `topCardWidthPx` 同时喂给顶卡与预览层），p≥pb 恢复卡居中、顶卡独自滑出；目标手势期间普通后卡整卡 alpha=0（不销毁节点，回弹不播进场动画）；提交先原子清零手势字段再无挂起点 `goNext/goPrevious` |
| 右滑提交后立刻左滑瞬间跳回旧顶卡 / 左滑偶尔没有拉回过渡直接切卡或不跟手 | 提交弹簧用默认 0.01px 到位阈值，视觉静止后状态还要拖 0.57~0.77s 才 `goNext/goPrevious`；期间新手势认领调 `cancelEdgeGesture()` 取消旧协程 → pending 的切卡被吞掉：`cards` 仍停在旧顶卡、`forward` 为空，左滑查不到目标退化成边界 overscroll / 瞬间回弹 | 0.6.7：`EgEdgeCommitLedger` 松手提交即同步登记待提交方向；新指针按下 / 横条 / 卡身 / 空白点击 / 横滑认领前先 `finalizePending()` 提前落账（清空手势姿态 + 同步 `goNext/goPrevious`，旧 token 作废）；弹簧到位 `settle(token, dir)` 只落账一次；提交弹簧 `visibilityThreshold = 0.5px` + stiffness 700 + 初速度 clamp 到 `0..3×屏宽/秒`，状态切换紧跟视觉到位（约 0.25~0.35s） |
| 每次滑动提交瞬间闪一下 / 叠影闪一下（新顶卡一帧缩卡） | 新顶卡深度姿态由 `animateFloatAsState/animateDpAsState` 驱动，`settledDirect` 的 `tween(0)` 也要下一帧才生效，切换那一帧仍读旧 depth1 值（缩放 0.935 / 下移 24dp / 交错 ±5dp / 压暗 / 低阴影），随后再弹回顶卡位 | 0.6.7：`direct`（`card.settledDirect && !exiting && isTop`）当帧直接取顶卡精确姿态绘制 —— `poseScale = 1 / poseOffset = 0 / poseOffsetX = 0 / poseDim = 1 / poseShadow = 26dp / alpha = 1 / rotation = 0`，不等动画收口；旧顶卡沉底仍走原 spring 连续下沉，普通 push / 关闭浮回动画不受影响 |
| 展开窗口按返回键收起 / 收起动画期间「闪一下」牌堆；展开窗口点 Cancel/Confirm 全屏瞬移成小卡片 | 0.6.7 用 `expansionVisible = state.expanded \|\| active \|\| releasing` 派生：`expanded` 翻 false 那一帧 `releasing` 还没被 `LaunchedEffect` 置 true → 展开层被卸载露牌堆一帧；`dismissCard(expandedCardId)` 只 `expanded=false` 无收起交接 | 0.6.8：`collapseExpanded()` / `dismissCard(expandedCardId)` 在翻 `expanded` 前先同步回调 `EgExpandBridge` → `EgExpandLayerController` 保持 `mounted` 并置 `collapsing`，`beginCollapseFrom(expandProgress())` 弹簧收到 0 才 `onCollapseFinished()` 卸载；展开卡关闭时到 0 后 `endExpansion()` 清标记再由 `dismissCard` 走正常退场；收起阶段 `collapseReveal(progress)` 让正文平滑淡出；过渡期 `!interactive` 时展开层内透明 Box 消费全部指针事件、调度器 mode 判 `expandSession.mounted → EXPANDED`（PASSIVE） |
| 多卡（≥3 张）横滑时背景卡闪烁 / 叠影 / 整叠抖一下；取消时瞬间弹出旧深度卡 | 0.6.6/0.6.7 `hiddenUnderEdge = edgeHasTarget && !isLeaving && !isTop && !edgeIsTarget` 在 claim 瞬间把所有更深层背景卡整卡 `alpha = 0`；commit 后 depth ±1，`animate*AsState` 还停在旧 depth，隐藏条件瞬间变 false → 以旧深度姿态出现再 spring 追新 depth；后台视差 0.12×行程在提交清空手势时整叠横跳 | 0.6.8：删除 `hiddenUnderEdge`，背景卡恒可见；姿态 = 离散 depth 连续弹簧值 + `backgroundParallaxX(..., progress)` 随 p 衰减到 0（p=1 视差 0 → 与提交后新 depth 弹簧起点同值；取消随 settle 连续退回；`HISTORY_RESTORE` 恒 0） |
| 边缘扶正 / 恢复过的卡后来经普通路径（新卡压顶、关闭上卡浮回、栈内变化）回到顶卡时直接吸附跳帧；空栈关闭最后一张后重新 push，右缘左滑复活上一副牌堆的幽灵卡 | `settledDirect` 永久粘滞；`dismissCard` 空栈时只清 `cards` 不清 `_forward` | 0.6.8：`settledDirect` 仅顶卡有效的一次性标记 —— 新卡压顶 / 恢复卡盖住 / 普通关闭浮回 / 退场都清；`dismissCard` 空栈时清 `_forward`（日志 `droppedForward`，`_closed` 保留）；`checkInvariants()` 校验「空栈无 forward」「`settledDirect` 至多一张且只在顶卡」 |
| 查不到调试日志 | `EgPopupDeckDebug` 默认静默 | 临时设 `listener = { log(it) }` 或 `enabled = true`，查完还原 |
| 用了 blur 的低版本机崩 | 上游文档称 `miuix-blur` Android 需 minSdk 33 | `backdrop = null` 走渐变遮罩，或按 minSdk 分支 |

## 红线

- 只用公共 API：不构造 `EgPopupCard`、不碰 internal / private 状态、用了 Host 就别再包一层 `EgDeckTouchRouter`；不编造默认文案、不把 i18n 塞进 SDK。
- EGUI 接入只按 SDK 实际公共 API 与源码行为对接；SDK 里有什么就对接什么，SDK 有问题就修 SDK 并同步本 skill，不在接入层自造能力。
- 主题色固定走 7 套预设、默认绿 `#36D167`，不提供 Default / 系统壁纸取色；所有组件颜色仍从 `MiuixTheme.colorScheme` 读取，不绕过主题硬编码颜色。
- 版本、坐标、依赖、发布资产以 `R` 的 `README.md` / `BuildConfig` 与 Release 实物为准；未实测写「未实测」，不编造。
- 不写死机器路径（用 `<…>` 占位）；改宿主已有主题、导航、依赖版本前先说清影响，破坏性操作先问。
- 测试本 skill 自身（试构建、试跑）开子代理，只带结论回主上下文。
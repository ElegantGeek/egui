# EGUI 迁移指南

> 面向场景：你现在有一个几千行的巨型 Activity，所有 UI 都是手写 `addView`，要迁到 EGUI。
> 框架包名 `com.elegantgeek.egui`，模块 `:egui`（Android Library）；基线 AGP 9.4.1 / Gradle 9.8.2 / JDK 17 / compileSdk 35 / minSdk 26。
>
> 本文对照的原始代码是 AppReplacer 3.0 的 `HomeActivity.kt`（6539 行，Kotlin + 原生 View 全自绘）及同目录 `Ui.kt` / `DockView.kt` / `SplitGroupView.kt` / `SwipeEditRow.kt` / `AfterLayout.kt` / `LiquidGlass.kt` / `Blur.kt` / `MorphView.kt`。下文行号区间均指该快照文件。

---

## 1. 迁移总览：原代码位置 → 框架组件

### 1.1 页面与骨架

| 原代码位置（HomeActivity.kt，函数 / 行号区间） | 原职责 | 框架对应 | 框架文件 |
| --- | --- | --- | --- |
| `pageShell()` 第 409–418 行 | ScrollView + 竖向 LinearLayout，底部留 150dp | `EgPage`（滚动容器 + 内容列 + 150dp 底部留白） | `egui/src/main/java/com/elegantgeek/egui/EgPage.kt` |
| `header(column, title, meta)` 第 424–446 行 | 32sp 大标题 + 右侧 12sp 元信息 | `EgPage.setHeader(title, meta)` / `EgPage.title` / `EgPage.meta` | 同上 |
| `go(i)` 第 287–313 行 | 切页：清选择、切 Dock、恢复牌堆、刷新背景 | `EgShell.showPage(i, animate)` / `EgShell.onPageChanged` | `egui/src/main/java/com/elegantgeek/egui/EgShell.kt` |
| `renderPageUnsafe(first)` 第 337–397 行 | 装配新页、侧边压入动画、280ms 后拍背景灌给玻璃卡 | `EgShell.showPage` + `EgShell.scheduleBackdropCapture`（内部）；`EgPage.addCard` / `attachBackdrop` / `captureBackdrop` | `EgShell.kt`、`EgPage.kt` |
| `capturePageBackdrop()` 第 400–407 行 | 先隐掉玻璃卡再拍页面，避免卡片文字拍进玻璃底 | `EgPage.captureBackdrop()` | `EgPage.kt` |
| `refreshCardBackdrops()` 第 316–327 行 | 切页后把每张卡玻璃底换到新页面 | `EgCardDeck.refreshBackdrops(full)` / `EgPage.attachBackdrop(full)` | `EgCardDeck.kt`、`EgPage.kt` |
| `ballTapped()` 第 5658–5676 行 | 点球解除静止态、恢复牌堆、置顶本页主卡 | `EgShell.onBallTap` + `EgShell.openCard` / `expandDeck` | `EgShell.kt` |
| `ensurePageCard(page, bringToTop)` 第 5682–5702 行 | 本页主卡入口：已有置顶，没有才创建 | 业务自行在 `onBallTap` 里用 `deck.push` 实现；框架不记“本页主卡”归属 | — |
| 整页装配（`content` / `overlay` / `dock` 三层） | 页面容器、牌堆舞台、Dock 依次 addView | `EgShell` 内部四层：`content` → `deck` → `dock` → `morph` | `EgShell.kt` |

### 1.2 行、组与卡片

| 原代码位置（函数 / 行号区间） | 原职责 | 框架对应 | 框架文件 |
| --- | --- | --- | --- |
| `ruleGroupCard(key, list)` 第 4818–4876 行 | 组头 + 子卡清单 + 展开态记忆 + 组头长按整组启停 | `EgSplitGroup` + `EgGroupRow`；展开态由业务字段记忆；长按整组启停业务自己绑 | `EgSplitGroup.kt`、`EgRows.kt` |
| `ruleChildCard(...)` 第 4883–4986 行 | 子条：状态点 + 两行文字 + 右侧动作，外包 `SwipeEditRow` | `EgChildRow` + `EgGlassPanel`（24dp 圆角）+ 按需 `EgSwipeRow` | `EgRows.kt`、`EgGlassPanel.kt`、`EgSwipeRow.kt` |
| `groupHeader(dotColor, title, showHint)` 第 4988–5025 行 | 组头内容：点 + 标题 + “展开/收起”提示 | `EgGroupRow` | `EgRows.kt` |
| `applyGroupOpen(childBox, hint, open, animate)` 第 5031–5097 行 | 组条高度动画展开 / 收起，文案切换 | `EgSplitGroup.expand()` / `collapse()` / `toggle(open, animate)` | `EgSplitGroup.kt` |
| `toggleSettingRow(title, checked, onChange)` 第 5716–5766 行 | 开关长条：点 / 长按切换，右侧“已开启/未开启” | `EgToggleRow` | `EgRows.kt` |
| `settingsActionRow(title, detail, action, ...)` 第 5869–5914 行 | 普通动作长条：点 + 标题 + 副文案 + 右侧动作 | `EgRow`（`subtitle` + `setTrailing`） | `EgRows.kt` |
| `cardHeader(title, subtitle, close)` 第 5796–5827 行 | 卡片抬头：点 + 标题 + 副标题 + 30dp 关闭键 | `EgCardHeader` | `EgCardParts.kt` |
| `confirmCard(title, desc, action, onOk)` 第 5631–5654 行 | 确认卡：抬头 + 取消 / 主按钮行 + `pushCard` | `EgCardHeader` + `EgFloatingBar`（`addGhost` / `addAccent`）+ `deck.push` | `EgCardParts.kt`、`EgCardDeck.kt` |
| `glassCard(content)` 第 6041–6046 行 | 包一层 24dp/2dp 玻璃卡并登记进 `pageGlass` | `EgGlassPanel`；登记由 `EgPage.addCard` 自动完成 | `EgGlassPanel.kt`、`EgPage.kt` |
| `sectionLabel(text)` 第 5829 行起 | 卡片内小标题 | `EgSectionLabel` | `EgRows.kt` |
| `dot(color)` / `ovalBackground(color)` / `roundedBg(radius, color)` / `selectionWash()` / `rowBg()` / `divider(ctx, skin)` 第 5837、5841、5846、6036、6017、6048 行 | 状态点、圆角实底、选中罩层、行底色、分隔线 | `egDot` / `egRoundBackground` / `egSelectionWash` / `egRowBackground` / `egDivider` | `EgButtons.kt` |
| `themedSwitch(checked, onChange)` 第 5705–5709 行 | 自绘小开关 | `EgToggle` | `EgButtons.kt` |
| `Ui.kt` 的 `AccentButton` / `GhostButton` / `GlassCloseButton` 第 298、340、368 行 | 主 / 次 / 关闭按钮 | `EgAccentButton` / `EgGhostButton` / `EgCloseButton` | `EgButtons.kt` |
| `Ui.kt` 的 `GlassPanel` 第 39 行起 | 玻璃面板三层绘制 | `EgGlassPanel` | `EgGlassPanel.kt` |
| `Ui.kt` 的 `Skin` 第 22–32 行 | 深浅配色 | `EgSkin` / `EgTheme` / `EgThemeMode` | `EgTheme.kt` |

### 1.3 牌堆与过场

| 原代码位置（函数 / 行号区间） | 原职责 | 框架对应 | 框架文件 |
| --- | --- | --- | --- |
| `smartCardSize()` 第 3961–3978 行 | 卡片尺寸：min(89vw, 420dp, (可用高-190dp) × 1285/1660) | `EgCardDeck.cardSize()`；阈值 `maxCardWidthDp` / `cardHeightReserveDp` / `cardAspect` | `EgCardDeck.kt` |
| `ensureDeckStage(full)` 第 3985–4009 行 | 压暗 + 模糊舞台层（背景 ImageView + scrim） | `EgCardDeck.ensureStage()`（内部） | 同上 |
| `pushCard(body, primary, scrollBody, footer)` 第 4011–4139 行 | 推卡：包 ScrollView、裁背景、加盾牌、从球长出来 | `EgCardDeck.push(body, footer, scrollBody)`；`EgShell.openCard` | 同上 |
| `DeckGesture` 内部类 第 4213–4336 行 | 横向拖牌拦截、速度判定、回位 / 翻页 | `EgCardDeck.DeckGesture`（内部），经 `EgGlassPanel.touchInterceptor / touchHandler` 接线 | `EgCardDeck.kt`、`EgGlassPanel.kt` |
| `bindCardGestures(card)` 第 4338–4343 行 | 把手势接到面板拦截 / 触摸回调 | `EgCardDeck.bindGestures(card)`（内部） | `EgCardDeck.kt` |
| `attachDeckLock(vararg targets)` 第 4349–4357 行 | 横向控件按下锁牌堆 | `EgCardDeck.lockDeckWhileTouching(vararg targets)` | 同上 |
| `prepareDeckForRight()` 第 4363–4375 行 / `cancelDeckRight()` 第 4377–4389 行 | 右滑回翻：把上一张提到最上层 / 取消归位 | `EgCardDeck.prepareRight()` / `cancelRight()`（内部） | 同上 |
| `DeckPose` 数据类 第 4204–4211 行 / `deckPose(slot, width, leavingRight)` 第 4396–4453 行 | 槽位 → 位移 / 缩放 / 透明度 / 层级 | `EgDeckPose` / `EgDeckPoseMath.pose(...)` | `EgDeckPose.kt` |
| `renderDeck(progress, animate)` 第 4455–4543 行 | 按槽位渲染各卡姿态、点击态、层级脏标记 | `EgCardDeck.render(p, animate)`（内部） | `EgCardDeck.kt` |
| `restackCards()` 第 4545–4567 行 | 统一卡片尺寸后重排落位 | `EgCardDeck.restack(animate)` | 同上 |
| `commitDeck(target)` 第 4569–4597 行 / `settleDeck(target)` 第 4599–4657 行 | 落定提交翻页 / 吸附动画 | `EgCardDeck.commit(target)` / `settle(target)`（内部） | 同上 |
| `collapseAll()` 第 4660–4703 行 | 点空白：全部缩回球、露球、记 `deckDismissed` | `EgCardDeck.collapseAll()`；`deckDismissed` 状态由业务字段补记（见第 3 节坑 5） | 同上 |
| `restoreCards()` 第 4706–4735 行 | 点球从球展开牌堆 | `EgCardDeck.restore()` | 同上 |
| `closeTop()` 第 4737–4774 行 | 关闭最上一张 | `EgCardDeck.closeTop()` | 同上 |
| `closeAll()` 第 4776–4796 行 | 整副牌真销毁 | `EgCardDeck.closeAll()` | 同上 |
| `removeCard(v)` 第 4798–4814 行 | 业务主动摘卡后恢复父卡透明度 | 业务自行调 `closeTop()` / `restack(animate=true)` | 同上 |
| `MorphView.kt` 整文件 | 球 ↔ 卡全屏过场层 | `EgMorphView` | `EgMorphView.kt` |
| `DockView.kt` 整文件（几何第 191–235 行） | 胶囊 + 球 + 镜片 + 管理条 | `EgDock` + `EgDockGeometry` | `EgDock.kt`、`EgDockGeometry.kt` |
| `SplitGroupView.kt` 整文件 | 组条分裂容器 | `EgSplitGroup` | `EgSplitGroup.kt` |
| `SwipeEditRow.kt` 整文件 | 左滑编辑手势壳 | `EgSwipeRow` | `EgSwipeRow.kt` |
| `AfterLayout.kt` 整文件 | 下一帧布局后执行队列 | `EgAfterLayout` | `EgAfterLayout.kt` |
| `Blur.kt` 整文件 | 盒式模糊 | `EgBlur` | `EgBlur.kt` |
| `LiquidGlass.kt` 整文件 | AGSL 玻璃着色器 | `EgLiquidGlass` | `EgLiquidGlass.kt` |

---

## 2. 六步迁移路径

### Step 1 抽 Token：把散落的 `dp()` 数字换成 `EgDimens / EgRadii / EgDurations / EgType`

**可执行动作**
1. 全局搜 `dp(`、`dpi(`、`setTextSize(`、`setDuration(`、`setPadding(`，把下面这些魔法数字逐一替换成对应 token 常量（对照 `egui/src/main/java/com/elegantgeek/egui/EgTokens.kt`）：

| 原始数字（HomeActivity.kt 典型出处） | 含义 | 替换为 |
| --- | --- | --- |
| `dp(52f)`（`settingsRowParams()` 第 6023–6026 行等） | 设置行长条高度 | `EgDimens.ROW_HEIGHT_DP` |
| `dp(70f)`（`groupHeader()` 第 4996 行、`SplitGroupView` 第 44 行等） | 组头高度 | `EgDimens.GROUP_HEADER_HEIGHT_DP` |
| `dp(72f)`（`ruleChildCard()` 第 4897、4944 行） | 子条最小高度 | `EgDimens.CHILD_ROW_HEIGHT_DP` |
| `dp(22f)`（`pageShell` 边距、`pushCard` 内边距等） | 页边距 / 卡片内边距 | `EgDimens.PAGE_SIDE_DP` / `EgDimens.CARD_PADDING_DP` |
| `dp(150f)`（`pageShell()` 第 413 行） | 页面底部留白 | `EgDimens.PAGE_BOTTOM_DP` |
| 圆角 `28f`（大卡 `pushCard` 第 4045 行） | 卡片圆角 | `EgRadii.CARD_DP` |
| 圆角 `24f`（子条 `ruleChildCard` 第 4941 行、`glassCard` 第 6042 行） | 组条 / 子条圆角 | `EgRadii.GROUP_DP` |
| 圆角 `16f`（`rowBg()` 第 6018 行） | 行圆角 | `EgRadii.ROW_DP` |
| `setDuration(260)`（组条展开 / Dock 镜片） | 组分裂 / 镜片时长 | `EgDurations.GROUP_SPLIT_OPEN_MS` / `DOCK_LENS_MS` |
| `setDuration(300)`（牌堆回位、卡关闭） | 落定 / 收拢时长 | `EgDurations.DECK_SETTLE_MS` / `CARD_COLLAPSE_MS` |
| `setDuration(420)`（卡片成长，`pushCard` 第 4125 行） | 卡片入场时长 | `EgDurations.CARD_EXPAND_MS` |

2. 字号换成 `EgType.*`：32sp 页标题、17sp 卡标题、16sp 组标题、14.5sp 行标题、15sp 正文、12.5sp 副标题、12sp 元信息、11.5sp 标签、10.5sp 小字、13.5sp Dock 标签。
3. 剩余业务专有数字（如自家卡片特殊间距）留在业务常量里，不要回填进框架 token。

**验收标准**
- 组件源码路径下不再出现裸 `dp(52f)` 这类字面量；所有尺寸 / 圆角 / 时长 / 字号都能在 `EgTokens.kt` 找到出处。
- 视觉与迁移前一致（行高、圆角、动画速度逐项对一遍录屏）。

### Step 2 把 Skin 换成 EgSkin（三档主题落地）

**可执行动作**
1. 删除原 `Ui.kt` 的 `class Skin(val night: Boolean)`，改用：
   ```kotlin
   val mode = EgThemeMode.fromKey(prefs.getString("theme_mode", null))
   val skin: EgSkin = EgTheme.skin(this, mode)
   ```
2. 三档落地方案（存 SharedPreferences + recreate）：
   - 浅色：`Store.setThemeMode(this, "light")`；
   - 深色：`Store.setThemeMode(this, "dark")`；
   - 跟随系统：存 `"system"`（或删除键），`EgTheme.isNight` 读系统 uiMode。
   - 写入后调 `recreate()` 重建 Activity；重建时在 `onCreate` 顶部用 `fromKey` 读回模式。
3. 业务持有一个 `var skin: EgSkin`，换肤时整体下发；框架组件的 `skin` 属性赋值会自己清透镜缓存并 invalidate。
4. 强调色要定制时传 `EgTheme.skin(context, mode, accent = 0xFF2D7FF0.toInt())`；不传用默认绿。

**验收标准**
- 三档切换后文字、玻璃、按钮、Dock 配色全部跟随；没有残留旧 `Skin` 类型引用。
- 杀进程重进后主题不丢。

### Step 3 页面拆成 EgPage（原 pageShell + header 的替代）

**可执行动作**
1. 每个业务页面建一个 `EgPage(context, skin, 标题, 元信息)`，替换原来的 `pageShell()` + `header()` 两段拼装。
2. 原来 `column.addView(...)` 的卡片，改用 `page.addCard(view)`；段落标题用 `page.addSection(text)`，空白用 `page.addGap(dp)`。
3. 玻璃卡传给 `addCard` 会自动登记进背景快照；手写的非 `EgGlassPanel` 容器需要调 `page.registerGlass(panel)` 纳入。
4. 状态栏高度通过 `page.topInsetPx`（或交给 `EgShell.topInsetPx`）设置。

**验收标准**
- 页面滚动、底部 150dp 留白、抬头标题 / 元信息位置与旧版一致。
- 玻璃卡背景能正确透出页面；页面重建前调过 `clearGlassRegistry()`，没有旧视图被持有。

### Step 4 组条换成 EgSplitGroup（原 SplitGroupView + applyGroupOpen 的替代）

**可执行动作**
1. 每个分组建 `EgSplitGroup(context, skin, initialOpen = 已保存的展开态)`，`setHeader(EgGroupRow(...))`，子卡逐个 `addChild(panel)`。
2. **展开状态要记在页面字段里**（原 `expandedRuleGroups` 那套集合，`ruleGroupCard()` 第 4822、4841 行的做法保留到业务层）：
   ```kotlin
   group.onOpenChanged = { open ->
       if (open) expandedGroups.add(key) else expandedGroups.remove(key)
   }
   ```
3. 页面重建 / 数据刷新后，用 `group.toggle(saved, animate = false)` 恢复上次展开，不要依赖 `initialOpen` 重放动画。
4. 组头整组启停（原 `header.setOnLongClickListener` 第 4868–4874 行）绑在 `EgGroupRow` 的长按事件上；子条手势按需外包 `EgSwipeRow`。

**验收标准**
- 展开 / 收起动画与旧版一致；刷新数据后已展开的组不会自己弹回收起。
- 动画进行中重复点头部不会造成高度打架（框架内部 `isAnimating` 拦截）。

### Step 5 卡片换成 EgCardDeck.push（原 pushCard + ensureDeckStage + renderDeck + DeckGesture 的替代）

**可执行动作**
1. 舞台、背景快照、牌堆手势、拖回翻页、落定吸附、层级脏标记全部由 `EgCardDeck` 内置，不再自己写 `ensureDeckStage` / `renderDeck` / `DeckGesture` / `restackCards`。
2. 开卡：`deck.push(body, footer = bar, scrollBody = true)`；搜索 / 筛选类固定头卡传 `scrollBody = false`。
3. 锚点接球：`deck.anchorProvider = { dock.ballCenterOnScreen() }`。
4. 横向滚动控件（类型条等）按下锁牌堆：`deck.lockDeckWhileTouching(typeStrip)`，否则长按类型条再横拖会把整张卡拖走。
5. 关闭：顶卡 `deck.closeTop()`；整副销毁 `deck.closeAll()`；点空白收起由框架 `collapseAll()` 处理，再点球 `restore()`。

**框架已经内置、不用自己写的**
- 舞台压暗层与模糊背景图；卡片从球长成的属性动画；后层升起；左滑翻下一张 / 右滑翻回上一张（一级返回栈）；速度 + 位移吸附；后层盾牌挡住关闭键与滚动；卡片尺寸统一。

**仍要自己写的**
- “本页主卡”归属与置顶逻辑（原 `ensurePageCard`）；多层导航栈（框架返回栈只记一级）；卡片业务数据的保存 / 恢复；关闭前是否拦截确认。

**验收标准**
- 连续推入多张卡：第一张从球长出，后续从后层升起；横拖前卡可翻页 / 回翻，松手吸附正确。
- 一屏多张卡时拖动不掉帧（无拖动帧 `bringChildToFront`、无 `onDraw` 新建 Paint）。

### Step 6 收口到 EgShell（切页、背景快照、球隐现）

**可执行动作**
1. 用 `EgShell(context)` 替换原来的根 `content` + `overlay` + `dock` 手工装配；`setPages(listOf(...))` 传入各 `EgPage`。
2. `dock.labels` 设导航文案；`onBallTap` 里按当前页 push 主卡；`onPageChanged` 里刷新页内数据。
3. 背景快照由 `EgShell` 切页后 280ms 拍一次，同时喂 Dock、牌堆、所有玻璃卡；窗口尺寸变化后调 `shell.refreshBackdrops()`。
4. 球隐现：有卡时 `openCard` 自动藏球居中，牌堆收空后 `onEmpty` 回调里露球复位（框架已接线）。
5. Activity `onDestroy` 调 `shell.dispose()`，清 `EgAfterLayout` 排队任务与过场层。

**验收标准**
- 三页切换无空白帧；新页压入、旧页位移退出；背景快照全页共用一次。
- 开卡藏球、收卡露球时序正确；销毁后没有残留的后台任务或位图。

---

## 3. 常见坑（现象 → 原因 → 解法）

### 坑 1 玻璃里套了一层白玻璃（背景没裁进圆角 / 拍快照时没先把玻璃卡 alpha 设 0）

- **现象**：玻璃卡看起来像“玻璃里又套了一块白色矩形”；或玻璃底蒙着一层洗不掉的脏灰，能看到卡片文字的重影。
- **原因**：① 背景模糊片没 `clipPath` 进圆角，矩形边露出来；② 拍页面快照时没先把本页玻璃卡 `alpha = 0`，卡片文字被拍进背景再贴回玻璃。
- **解法**：背景片一律走 `EgBackdrop.crop / cropAtScreen` 裁进圆角；拍快照用 `EgPage.captureBackdrop()`（内部先隐卡、拍完恢复 alpha）；不要自己 `view.draw(Canvas)` 整屏。

### 坑 2 一屏十张卡时卡顿（每卡各拍一次整屏 / 拖动帧里 bringChildToFront / onDraw 里 new Paint）

- **现象**：卡片一多就掉帧，拖动时尤其明显，主线程超时。
- **原因**：① 每张卡各自拍整屏快照、各自模糊；② 拖动帧反复 `bringChildToFront` 触发 requestLayout；③ `onDraw` / 拖动帧里新建 Paint、Shader、Interpolator。
- **解法**：一页只拍一次背景，所有卡共用（`EgShell` 已实现）；层级只在增删 / 换序时按 dirty 标志重排（`EgCardDeck` 内部）；画笔 / 渐变随尺寸主题缓存，插值器从 `EgEase` 拿复用。

### 坑 3 点格子跳错页（用 round 而不是 floor）

- **现象**：手指落在第 1 格中心，松手却切到第 2 格；边界处左右吸错。
- **原因**：格子中心在边界坐标的 `i + 0.5`，用 `round` 会把中心吸到相邻格。
- **解法**：命中取格走 `EgMath.cellAt`（floor 实现），或 `EgDockGeometry.cellAt`；不要自己写 `Math.round`。

### 坑 4 点 Dock 两侧空白也切页（没做 hitCell 边界判定）

- **现象**：点胶囊左边留白、球与胶囊之间、底部留白，居然也切了页。
- **原因**：命中结果被 `coerceIn(0, count-1)` 归到首格 / 末格，没先判横向是否在胶囊内、纵向是否在条高内。
- **解法**：用 `EgDockGeometry.cellAt(x, y, barHeight)`，返回 -1 表示“这一下不该切页”；`hitBall` 单独判球区。

### 坑 5 牌堆收起后切页又自己弹回来（没记 deckDismissed 之类的状态）

- **现象**：点空白收起整副牌，切到别的页再切回来，卡片又自动弹出来。
- **原因**：旧 `go()` 第 303 行用 `deckDismissed` 标记“用户已主动收起”，切页只换页面、不恢复；框架 `EgCardDeck` 只暴露 `isCollapsed`，这个业务静止标记需要自己记。
- **解法**：业务维护 `var deckDismissed = false`：`collapseAll()` 回调里置 true，主动 `push` / `restore` / 点球时置 false；切页恢复牌堆前先判断该标记。

### 坑 6 长按类型条再横拖把整张卡拖走（没 lockDeckWhileTouching）

- **现象**：在卡片内的横向类型条 / 选择器上长按再左右拖，整张智能卡被拖出页面，类型条自己反而没滚。
- **原因**：牌堆手势接管了横向拖动；子控件中途不再收事件时，根布局仍会收到 UP/CANCEL。
- **解法**：对横向控件调 `deck.lockDeckWhileTouching(typeStrip)`，DOWN 锁牌堆、UP/CANCEL 解锁；返回 false 不影响控件自身滚动 / 点击。

### 坑 7 卡片一张高一张矮（窗口变化后没统一 cardSize）

- **现象**：分屏 / 折叠展开 / 旋转后，新推入的卡和旧卡尺寸不一样，牌堆顶边参差。
- **原因**：窗口尺寸变化后新旧卡拿到不同 layoutParams 尺寸，没先统一回同一个舞台尺寸再落位。
- **解法**：窗口变化后调 `deck.restack(animate = false)`（内部 `cardSize()` 统一宽高并回填 `maxHeightPx`）；`EgShell.refreshBackdrops()` 配合刷新背景。

### 坑 8 API 33 以下玻璃没有折射（AGSL 不可用，退回渐变，属预期）

- **现象**：Android 12 及以下设备上玻璃卡片没有边缘折射 / 色散，只有渐变。
- **原因**：`RuntimeShader`（AGSL）要 API 33+；`EgLiquidGlass.isSupported` 为 false 时 `build` 返回 null，调用方退回渐变绘制。
- **解法**：这是预期降级，不要在 33 以下强行编 shader；若低端机观感不足，调 `EgGlassPanel.highlight` 与实体底透明度补足层次。

### 坑 9 崩溃在 removeOnGlobalLayoutListener（observer 已死，用 EgAfterLayout 而不是自己缓存 ViewTreeObserver）

- **现象**：页面 / 浮层反复重建后，主线程抛 `IllegalStateException`，崩在移除全局布局监听的那一行。
- **原因**：View 被 remove / re-add 后旧 `ViewTreeObserver` 已经 `!isAlive`，缓存下来再 `removeOnGlobalLayoutListener` 就崩。
- **解法**：不要自己缓存 observer；下一帧动作一律走 `EgAfterLayout.run(view) { ... }`，销毁前 `EgAfterLayout.cancelAll()`；内部每次重新取 observer、判 `isAlive`、remove 全包 try/catch。

### 坑 10 切页后卡里透出上一页内容

- **现象**：翻到新页面，卡片玻璃底 / 舞台背景还映着上一页的文字。
- **原因**：换页后没把舞台背景与各卡玻璃底刷新到新页面快照。
- **解法**：切页后调 `deck.refreshBackdrops(full)`；`EgShell.showPage` 内部已在 280ms 后统一做，手写舞台时不要漏掉这一步。

---

## 4. 框架没覆盖 / 要自己实现的部分

### 4.1 星芒球原图 / 新玻璃质感

- **现状**：原版是两张 40KB 缎面 PNG（亮 / 暗各一张）。框架已换成新的星芒玻璃球：`EgStarGlass` 用四段三次贝塞尔（K=0.275）+ 径向渐变画暖白中心 → 银灰翼尖的四芒星，外面包一颗九层代码渐变的冷灰玻璃球；`EgStarGlassButton`、`EgDock` 球、`EgSparkle` 三处同一份画法，仍然零位图。
- **要做的**：需要别的贴图质感时，把自己的 drawable 塞进自定义 View 里画（参照 `EgStarGlassButton` 的 onDraw 位置）；框架不提供 PNG 资源位。想微调比例改 `EgDimens.STAR_GLYPH_RATIO` / `STAR_BEZIER_K`，想微调色板改 `EgStarGlass` 内的 `NIGHT` / `DAY`。

### 4.2 导航栈与“上一张滑回”细节

- **现状**：框架实现了一级返回栈（`backStack`）：左滑翻下一张压栈，右滑只翻回刚刚被划走的卡；“上一张从左侧滑回”的专属姿态在 `EgCardDeck.render` 内已做。
- **要做的**：多层导航栈（卡片 A → B → C，返回要逐级退）、栈深上限、按业务回退拦截（未保存确认）需要自行扩展数据结构与 `push / close` 逻辑。

### 4.3 业务耦合部分（框架完全没抽）

以下在原 AppReplacer 里属于业务层，框架不提供任何基类或接口，迁移时原样保留在自己的 Activity / ViewModel / 仓库里：

- 规则 / 标记 / 快捷方式的数据模型与匹配逻辑（原 `Rule` / `Mark` / `SavedShortcut`、`TargetRules` / `MarkMatch`）；
- Shizuku / Root 权限检测与启动器（原 `PrivilegeLaunch` / `ShizukuIntentLauncher` / `ShizukuLauncherService` / `SwitchGate`）；
- 无障碍服务与节点探测（原 `UsageAccess` / `NodeMatcher` / `NodeSelector` / `NodeSnapshot` / `ActivityProbe`）；
- MCP / 对外桥接、配置导入导出（原 `exportConfig` / `importConfig` / `handleExportConfig` / `handleImportConfig`）；
- 更新检查与安装（原 `Update.kt`）、日志面板（原 `Log.add` / 导出日志）；
- 图标加载（原 `appIconView` / `IconView`，`PackageManager.getApplicationIcon`）；
- 设置项数据存储（原 `Store.themeMode` 等偏好读写）；
- 捕获浮层、截屏 / 录屏业务（原 `CaptureOverlay` / `CaptureCardUi` / `CaptureSession`）。

### 4.4 第三套配色与动态取色

- **现状**：`EgSkin.of(night, accent)` 只有深 / 浅两档骨架，强调色可传参；没有第三套主题色，也没有 Material You 动态取色。
- **要做的**：自定义配色需自己构造 `EgSkin` 字段（构造器是 `internal`，模块内扩展或加工厂）；动态取色从系统取色后换算成 `bg/ink/soft/faint/accent` 等字段再下发。

### 4.5 其他未内置能力

- 列表侧滑删除：框架 `EgSwipeRow` **刻意不提供删除手势**，删除只能出现在明确管理态；管理态选中 / 多选 / 批量操作由业务自己实现。
- 表单控件：输入框、下拉、分段选择器、滑块等框架未提供，用系统控件或自绘后嵌入 `EgGlassPanel` / `EgChildRow`。
- 空状态 / 错误态：原 `emptyBlock(kind, title, desc)` 属于业务视图，框架未抽。
- 自定义过场：`EgMorphView` 已就位，但“球 → 卡”的业务起始 / 终点矩形由 `EgCardDeck.anchorRect` / `topCardRect` 提供，定制动画逻辑自己写。

---

## 5. 迁移前后代码量对比（估算）

> 以下为**估算**，依据是对 `HomeActivity.kt` 6539 行按函数职责归类的粗略统计，不是精确行数；实际迁移结果随业务复杂度浮动。

### 5.1 原 Activity 构成（估算）

| 类别 | 估算行数 | 说明 |
| --- | --- | --- |
| UI 装配与绘制（页面、行、组、卡、玻璃、按钮、抬头、小部件） | 约 1700–2000 行 | `rulesPage/marksPage/diagPage`、各 `*ChildCard`、`cardHeader`、`toggleSettingRow`、`settingsActionRow`、`glassCard`、小工具函数等 |
| 牌堆 / 手势 / 过场（舞台、推卡、手势、姿态、翻页、收拢、恢复、关闭） | 约 1100–1300 行 | `ensureDeckStage` 到 `removeCard` 一带（第 3961–4814 行）+ `MorphView` |
| 导航 / Dock / 背景快照 / 切页装配 | 约 500–700 行 | `go` / `renderPageUnsafe` / `capturePageBackdrop` / `refreshCardBackdrops` / `ballTapped` / `ensurePageCard` + Dock 接线 |
| 业务逻辑（模型、权限、服务、存储、更新、日志、图标、启动） | 约 2200–2600 行 | Shizuku/Root、无障碍、节点匹配、规则/标记匹配、配置导入导出、更新、日志、图标加载等 |

合计 UI 相关大致 **3300–4000 行**，业务相关 **2200–2600 行**。

### 5.2 迁完后业务 Activity 预计规模（估算）

| 部分 | 预计行数 | 说明 |
| --- | --- | --- |
| 页面装配（三个 `EgPage` + 行 / 组 / 卡片组装） | 约 250–400 行 | 原来每页几百行 `addView` 拼装，换成组件调用后大幅缩短 |
| 数据绑定与回调（点击、开关、长按、选中、推卡） | 约 200–350 行 | 模型到组件属性的映射 + 业务回调 |
| 业务逻辑（保留不迁） | 约 1500–2200 行 | 权限、服务、存储、更新、日志等原样留在业务层 |
| 合计业务 Activity | 约 **500–900 行**（不含保留的业务模块） | UI 容器、玻璃、手势、牌堆、Dock、过场由 `:egui` 承担 |

**估算依据**：
- 原 UI 代码里重复度最高的是“手写一行 / 一卡”的拼装（行内边距、状态点、标题 / 副标题、右侧文字、背景 Drawable 各写一遍），组件化后每处约缩到 3–6 行调用；
- 牌堆与手势原占千行级，框架内部收敛为 `push / closeTop / collapseAll / restore / lockDeckWhileTouching` 等少量入口；
- 业务逻辑不随 UI 迁移减少，仍按原模块保留；
- 若业务页面数量多、卡片表单复杂，装配与回调部分会上浮到 900–1200 行，属正常范围。

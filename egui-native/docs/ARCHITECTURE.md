# 架构

本文回答四个问题：这套东西怎么分层、玻璃到底怎么画出来的、线程和生命周期有什么约定、以及它靠什么做到"跟业务无关"。

---

## 1. 定位与边界

EGUI 是一个 **View 层框架**，不是 App 框架。它提供：

- 一套视觉语言（玻璃 + 单一强调色 + 灰阶层级）的**可复用实现**；
- 一套交互范式（Dock 切页、牌堆卡片、组条裂开、左滑编辑）的**状态机**；
- 一套**设计 token**（尺寸 / 圆角 / 时长 / 字号 / 手势阈值）。

它**不**提供：路由、依赖注入、状态管理、数据持久化、网络、列表分页、图片加载、动画编排 DSL。
这些应该由业务层自己选型 —— 框架刻意不碰，才能被拷进任何工程。

```
        ┌──────────────────────────────────────────┐
   4    │ 页面骨架  EgShell / EgPage / EgCardDeck   │  装配、切页、背景快照、球的隐现
        ├──────────────────────────────────────────┤
   3    │ 组件      EgDock / EgSplitGroup /         │  交互状态机 + 绘制
        │           EgSwipeRow / EgRow / 按钮 ...   │
        ├──────────────────────────────────────────┤
   2    │ 绘制原语  EgGlassPanel / EgLiquidGlass /  │  一次绘制 = 可预测的像素
        │   EgBlur / EgBackdrop / EgSparkle /       │
        │   EgStarGlass（星芒玻璃球渲染器）           │
        ├──────────────────────────────────────────┤
   1    │ Token     EgSkin / EgDimens / EgRadii /   │  纯数据，无 Android 依赖（除 skin 解析）
        │           EgDurations / EgType / EgColor  │
        └──────────────────────────────────────────┘
```

**依赖方向只能向下**：token 不知道组件存在；绘制原语不认识牌堆；组件不认识页面。
所以你可以只用第 1–2 层（拿 `EgGlassPanel` 换掉自家的 `CardView`），也可以只用第 4 层（一把梭）。

| 层 | 文件 | 是否依赖 Android 类 |
| --- | --- | --- |
| Token | `EgTokens.kt` `EgTheme.kt` `EgColor.kt` `EgMath.kt` | 部分（`EgSkin` 解析 uiMode、`EgEase` 用 `Interpolator`） |
| 绘制原语 | `EgGlassPanel.kt` `EgLiquidGlass.kt` `EgBlur.kt` `EgBackdrop.kt` `EgStarGlass.kt` `EgSparkle`(在 `EgButtons.kt`) | 是（但 `EgStarGlass.starCubics` 是纯几何；`EgSpring` / `EgStarPressState` 在 `EgMath.kt` 里是纯 Kotlin） |
| 组件 | `EgDock.kt` `EgStarGlassButton.kt` `EgSplitGroup.kt` `EgSwipeRow.kt` `EgRows.kt` `EgButtons.kt` `EgMorphView.kt` `EgCardParts.kt` | 是 |
| 页面骨架 | `EgPage.kt` `EgCardDeck.kt` `EgShell.kt` | 是 |
| 工具 | `EgAfterLayout.kt` | 是（`View` + `ViewTreeObserver`） |

---

## 2. 渲染管线：玻璃是怎么画出来的

### 2.1 为什么不能"让卡片自己画背后的自己"

`View.draw(Canvas)` 画的是自己。一个子 View 看不到自己下面那层的像素，所以"透明玻璃"只有两条路：
系统级模糊（`RenderEffect` / `Window.setBackgroundBlurRadius`，API 31+ 且高度依赖厂商实现），
或者**先拍一张页面快照，再从快照里取像**。EGUI 选后者：可预测、可在所有 API 26+ 上退化成渐变。

### 2.1.1 两套"玻璃"不要混

- **背景折射玻璃**（`EgGlassPanel` / `EgLiquidGlass` / `EgDock` 胶囊）：靠"页面快照 → 盒式模糊 → 裁块 → AGSL 透镜"，透的是背后真实内容；
- **星芒玻璃球**（`EgStarGlass` / `EgStarGlassButton` / `EgDock` 球）：**自给自足**的冷灰玻璃球，九层径向 / 线性 / 扫描渐变全在球内，不依赖 backdrop、不需要 AGSL（API 26 也能画），所以放在任何背景上都成立。日夜两套调色板随 `EgSkin.night` 切换。

### 2.2 一次拍摄，全页复用

```
EgPage.captureBackdrop()
   ├─ 1. 把本页所有已登记玻璃卡的 alpha 设为 0     ← 否则会把卡片里的字也拍进玻璃底
   ├─ 2. EgBackdrop.capture(page)                  ← view.draw(canvas) 到一个 1/6 尺寸的 Bitmap
   ├─ 3. EgBlur.of(small, radius=6, passes=3)      ← 三遍盒式模糊 ≈ 高斯，再降饱和到 0.94
   └─ 4. 恢复 alpha
        ↓  得到一张"整页模糊图"
   ├─→ dock.backdrop = full        （Dock 自己裁胶囊块 / 球块）
   ├─→ deck.refreshBackdrops(full) （每张卡裁自己的矩形）
   └─→ page.attachBackdrop(full)   （每块玻璃卡裁自己的矩形）
```

成本：1080×2400 的屏幕，快照 180×400 = 72k 像素；`passes=3` 的盒式模糊在算术上是 `2 * 3 * 2 * 72k` 次整数运算，
实测在中端机约 **4–8ms**，一页只做一次。对比"每张卡各拍一次整屏"，一屏 10 张卡会变成 40–80ms，必掉帧。

### 2.3 一块玻璃的三层叠加

`EgGlassPanel.onDraw()` 严格按顺序画三层，顺序不能换：

```
① 实体底   LinearGradient(solidTop → solidBottom)   alpha 0xC4(日) / 0xBC(夜)
② 背景片   canvas.clipPath(圆角) → drawBitmap(backdrop)   ← 必须裁进圆角
③ 透镜     EgLiquidGlass.build(...) → RuntimeShader      ← 只有 API 33+ 且背景存在
   ──────────────────────────────────────────────
④ 高光     顶边 1dp 渐变高光 + 左上 RadialGradient 柔光 + 左侧 42dp 冷转折 + 底边内侧压暗
```

- **① 存在的原因**：纯透明的玻璃是"纸"。底色留到 76%–77% 不透明度，剩下的透给②③。
- **② 必须裁圆角**：不裁就会在圆角外面露出一块矩形边，视觉上就是"玻璃里又套了一块白玻璃"。
- **③ 的 shader**（`EgLiquidGlass`）：用圆角矩形的 SDF 判断"离边缘多近"，对 `backdrop` 做沿径向朝内的采样偏移（折射），
  R/G/B 三个通道各偏 0.35dp（色散），再混入容器色、加一道朝光面的湿润高光、内侧一道极细亮边、底部压暗。
- **失败即降级**：`RuntimeShader` 编不出来（厂商裁了 AGSL、语法被拒）时 `build()` 返回 `null`，
  `onDraw` 退回①②④，绝不抛异常。

### 2.4 缓存与失效

绘制里的一切"重对象"（`Paint` / `Shader` / `Path`）都在字段上复用，**`onDraw` 里不 new 任何东西**。
失效条件：

| 缓存 | 失效于 |
| --- | --- |
| `baseShader` / `hiShader` / `glowShader` / `leftShader` / `bottomShader` | `onSizeChanged`、`skin` 变化 |
| `liquid`（AGSL） | `backdrop` 变化、`tint` 变化、`skin` 变化、尺寸变化 |
| `EgDock` 的 `liquid` / `ballLiquid` | 拖动中、吸入中、`centerShift` 处于动画中间时**主动不用**（退回渐变），避免每帧重编 |

Dock 的这条规则值得单独记：**动画过程中主动降级**。`ensureLiquid()` 在 `drag || suck > 0.01f` 时直接返回 `null`，
因为拖动帧里每秒 60 次编译着色器的代价远超"少一层折射"的观感损失。

### 2.5 牌堆的"舞台"

卡片不是直接浮在列表上：`EgCardDeck` 会铺一层 `ImageView(整页模糊图, alpha 0.30) + View(黑色 scrim 0x99/0xE6)`。
否则卡片背后透出的是列表文字，牌堆边缘会显脏。舞台在第一次 `push()` 时懒创建。

---

## 3. 交互状态机

### 3.1 Dock

```
             ┌──────────── idle ────────────┐
  DOWN 在格内 │ drag=true, dragFraction=格   │ DOWN 在球上 → postDelayed(520ms) 长按
             ↓                              ↓
         MOVE 超 slop                    MOVE 超 slop → 取消长按
             ↓                              ↓
      navDragging=true                   UP：tap → onBallTap
      lensFractionAt(x)                  UP：长按已触发 → 无
             ↓
      UP → round(dragFraction) 吸附 → onSelect(i)
```

- 命中判定全部走 `EgDockGeometry`（纯函数，有单测）：**纵向必须在 `barH` 内、横向必须在胶囊内**，
  两侧空白返回 `-1`，绝不 `coerceIn` 到首末格。
- 按下取格用 `floor`：格子中心在边界坐标的 `i + 0.5`，用 `round` 会把第 0 格中心吸到第 1 格。
- 长按球 → `setManageAnimated(true)`：胶囊从左往右被"吃掉"（`suck` 0→1，440ms）→ 换内容 → 吐回来（620ms 回弹）。
- `onManageToggle` **传真实状态**，调用方只同步，不要自己取反 —— 否则动画回调会把状态翻回去。

### 3.2 牌堆

```
                 push(body)                        closeAll() / 空
                    ↓                                   ↑
   ┌──────────── visible(叠着 N 张) ────────────┐   ┌── empty ──┐
   │ 前卡横拖：progress ∈ [-1, 1]               │   │           │
   │   progress > 0.24 或左向 fling → 翻下一张   │   └───────────┘
   │   progress < -0.24 或右向 fling → 翻上一张  │         ↑
   │ 点空白 → collapseAll()                     │    onEmpty()
   └────────────────┬───────────────────────────┘
                    ↓ 所有卡缩向球心（280ms）
                 collapsed ──── 点球 → restore() ───→ visible
```

- 槽位 → 形态是纯函数 `EgDeckPoseMath.pose(slot, width, xStep, yStep, leavingRight)`，边界（slot = 1、2）严格连续，有单测。
- 返回栈 `backStack` 只记"被划走的前卡"。没有它，一开局右滑会把牌堆底部那张当成"上一张"。
- **层级只在增删 / 换序时更新**（`zOrderDirty`）。拖动帧里调 `bringChildToFront` 会触发 `requestLayout`，必卡。
- 拖动开始才 `cancel()` 卡片属性动画并撤掉硬件层；拖动帧里不 cancel、不 new。

### 3.3 左滑编辑

```
DOWN → postDelayed(460ms 长按)
  ├─ UP 在 slop 内且长按未触发 → onTap
  ├─ 长按触发 → onLongPress（一次性，之后 UP 不再触发 onTap）
  └─ |dx| > slop 且 |dx| > |dy| * 1.25 → horizontal=true，取消长按
        ├─ 松手 dx < -36dp → onEdit
        └─ 否则回弹（150ms）
右滑：位移恒为 0，也不触发 onTap —— 不给"右滑"赋任何语义，就不会有误操作。
```

---

## 4. 线程与生命周期

### 4.1 线程

- **所有 View 操作都在主线程**。框架里没有一处自己开线程，也没有 `Handler` 轮询。
- `EgAfterLayout.run()` 允许从任意线程调用，内部会 `view.post` 回主线程。
- 模糊（`EgBlur.of`）是同步的，跑在调用线程 —— 也就是主线程。这是**有意的**：
  一页一次、4–8ms，比"切到后台线程再回主线程"少一次跨线程同步与一帧延迟。
  如果你要在超大屏（>1440p）上用它，调大 `downscale` 即可，不要改成异步 —— 异步会让玻璃闪一帧空白。

### 4.2 一次性布局回调：为什么必须有 `EgAfterLayout`

`View.post` 不保证在布局之后执行；缓存 `viewTreeObserver` 更危险 —— View 被 remove/re-add 后旧 observer 已 `!isAlive`，
再 `removeOnGlobalLayoutListener` 会抛 `IllegalStateException`，在主线程没人接就是整进程崩（AppReplacer 0.1.2 的真实崩溃）。

`EgAfterLayout` 的规矩：

1. 每次 add / remove 都重新取 `view.viewTreeObserver`，先判 `isAlive`；
2. remove 包 `try/catch`；
3. `OnAttachStateChangeListener` + `done` 标志保证只跑一次；
4. detach 就放弃 action；
5. observer 已死但 view 仍 attached 时，退回 `view.post` 再等一帧；
6. 页面销毁前 `cancelAll()`。

### 4.3 生命周期清单

| 时机 | 必须做 |
| --- | --- |
| `Activity.onCreate` | `EgTheme.skin(this, mode)` → `EgShell(this, skin)` → `setPages(...)` |
| `onDestroy` | `shell.dispose()`（清 `EgAfterLayout` 队列 + 取消 morph） |
| 页面重建 / 数据刷新 | `shell.refreshCurrentPage()` 或重设 pages；组条的展开状态要自己记在字段里 |
| 窗口尺寸变化 | `shell.refreshBackdrops()`（`EgCardDeck.restack()` 会统一卡片尺寸） |
| 配置变化（横竖屏） | 建议 `android:configChanges` 里吃掉 `orientation|screenSize`，或直接 `recreate()` |

### 4.4 Bitmap 的归属

- `EgBackdrop.capture()` 每次返回**新** Bitmap；框架**不 recycle** 任何 Bitmap。
  原因：同一张快照会被 Dock、牌堆、多张卡同时持有，recycle 的时机无法安全判定；
  而一张 180×400 的 ARGB 图只有约 288KB，随页面切换自然被 GC 回收。
- 大量切页的 App 建议在 `onTrimMemory` 时把 `dock.backdrop` 与各卡 `backdrop` 置 null。

---

## 5. 与业务解耦的方式

### 5.1 五条硬规则

1. **组件不认识业务模型**。`EgRow` 只认 `CharSequence`，`EgCardDeck` 只认 `View`，`EgToggleRow` 只认 `Boolean`。
2. **状态由调用方持有，组件只报告**。`EgToggleRow.checked` 是 `private set`，改它只能通过 `onChanged` 后由外部再同步（或用 `setCheckedSilently`）。
3. **管理态用 id 集合，不用对象引用**。组条只管"我裂开了"，选中哪些项由页面的 `Set<String>` 决定。
4. **不做 id → 数据的反查**。框架不维护任何 `Map<String, Any>` 缓存。
5. **不解析资源**。框架没有 `res/`，所有文案由调用方给 —— 这在多语言 App 里是必须的。

### 5.2 数据流入的三个口子

```
业务仓库 (DB / 内存)
   │  组装成 View 树
   ▼
EgPage.addCard(EgSplitGroup(...))      ← 列表型数据
EgCardDeck.push(body, footer)          ← 编辑 / 详情型数据
EgDock.labels / onSelect               ← 页面结构
```

框架内部**没有任何数据缓存**。页面刷新 = 重新组装一遍 View（AppReplacer 的做法），或者自己做个
"按 key 复用 View"的局部刷新 —— 后者框架不管，但 `EgRow` 的 setter 都是"改文字不重建"，足够细粒度。

---

## 6. 扩展点

### 6.1 加一个新组件

下面这段是示意写法，`EgStatCard` 不是框架内置组件。

```kotlin
// 1) 继承最贴近的原生容器
class EgStatCard @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = ""
) : FrameLayout(context) {

    // 2) 想有玻璃就用 EgGlassPanel 包一层，别自己画渐变
    private val panel = EgGlassPanel(context, EgRadii.CARD_DP).apply { this.skin = skin }

    // 3) 尺寸一律从 token 取
    init {
        addView(panel, LayoutParams(LayoutParams.MATCH_PARENT, context.egDpi(120f)))
        setPadding(context.egDpi(EgDimens.CARD_PADDING_DP), 0, context.egDpi(EgDimens.CARD_PADDING_DP), 0)
    }

    // 4) 需要玻璃背景时把自己登记给页面
    fun glassPanel(): EgGlassPanel = panel
}
```

然后在页面里 `page.addCard(card.glassPanel())`，页面会负责给它裁背景。

### 6.2 换一套视觉

- 只改强调色：`EgSkin.of(night, accent = 0xFF7A5CF0.toInt())`
- 改整体尺寸：改 `EgDimens` 常量（唯一出处）
- 换星芒：`EgStarGlass.starPath(cx, cy, half, k)` 调 `k`（默认 `EgDimens.STAR_BEZIER_K = 0.275`，越大腰越细）；比例改 `EgDimens.STAR_GLYPH_RATIO` / `STAR_BALL_RATIO`。旧的二次曲线 `EgSparkle.path(cx, cy, r, waist)` 仍可用
- 换星芒玻璃球质感：改 `EgStarGlass` 里的 `NIGHT` / `DAY` 两套 `Palette`（玻璃底、反光团、描边、星体五段渐变都在那）；按压倍率 / 弹簧调 `EgDurations.STAR_*`
- 换玻璃质感：调 `EgGlassPanel(radiusDp, elevationDp)`、`EgLiquidGlass.DEFAULT_REFRACTION_DP`

---

## 7. 测试策略

单测**只覆盖不碰 Android 类的纯逻辑**，因此不需要 Robolectric、不需要设备，`./gradlew :egui:testDebugUnitTest` 在任何机器上都能跑：

| 测试 | 锁住什么 |
| --- | --- |
| `EgMathTest` | 插值、`cellFraction`、`cellAt` 的 floor 语义、`lensFraction` 夹取 |
| `EgColorTest` | ARGB 打包 / `withAlpha` 取整 / `mix` / 亮度 / 两套配色 |
| `EgDockGeometryTest` | 胶囊宽度、居中位移、命中边界（两侧空白 -1）、格中心、镜片位置 |
| `EgDeckPoseTest` | 槽位 0/1/2 的形态、**边界连续性**、离场方向 |
| `EgBlurTest` | 纯色不变、单点摊开、边缘不渗黑、alpha 参与、非法输入不崩 |
| `EgTokensTest` | token 之间的层级关系（行高、底部留白、圆角、字号、时长、滑动阈值） |

不测的部分（需要设备/像素对比）：AGSL 折射观感、玻璃实际亮度、动画曲线手感。
这些靠 `demo/` 目视验收，不要试图用截图测试锁死 —— 它们本来就该跟着设计调。
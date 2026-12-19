# Design Token

所有数值的唯一出处是 `egui/src/main/java/com/elegantgeek/egui/EgTokens.kt` 与 `EgTheme.kt`。
组件构造函数只用这里的东西，**任何组件内部都不允许出现魔法数字**。
改风格 = 改这里的常量，不要改组件。

单位约定：`*_DP` = dp（用 `context.egDp()` / `egDpi()` 换算），`*_SP` = sp，`*_MS` = 毫秒。

---

## 1. 颜色

### 1.1 基础色板（`EgSkin`）

| 字段 | 浅色 | 深色 | 用在哪 | 不能用在 |
| --- | --- | --- | --- | --- |
| `bg` | `#FFFFFF` | `#000000` | 页面底色、导航栏 | 卡片内部 |
| `ink` | `#0D0D0F` | `#F2F2F4` | 主文字、标题、Dock 选中文字 | 次要说明 |
| `soft` | `#6E6E73` | `#9A9AA0` | 次要文字、副标题、未选中文字 | 长正文 |
| `faint` | `#B5B5BA` | `#5C5C62` | 占位、未启用状态点、最弱提示 | 可点击文字 |
| `accent` | `#12A45C` | `#3AD67F` | **唯一强调色**：选中 / 启用 / 主操作 | 大面积填充 |
| `glassTop` | `#BEF3F5F8` | `#B81C1C1F` | 玻璃渐变上端（半透明） | 实体底 |
| `glassBottom` | `#AAE7EBF0` | `#A8141416` | 玻璃渐变下端 | 实体底 |
| `highlight` | `#AAFFFFFF` | `#33FFFFFF` | 顶边高光、卡片描边替代 | 大面积 |
| `hair` | `#0A000000` | `#0DFFFFFF` | 分隔线（几乎只是气口） | 卡片边界 |
| `solidTop` | `#FFFFFF` | `#1A1B1F` | 玻璃**实体底**渐变上端 | 直接铺满屏幕 |
| `solidBottom` | `#F7F8FA` | `#111216` | 玻璃实体底渐变下端 | — |
| `rowFill` | `#F4F4F6` | `#0DFFFFFF` | 设置行长条的浅填充 | 玻璃卡内部 |

> ARGB 打包：`0xAARRGGBB`。上表按 CSS 习惯写，代码里是 `0xFF...`.

### 1.2 派生色（由 `EgSkin` 算出，不要自己手写）

| 属性 | 值 | 用途 |
| --- | --- | --- |
| `skin.accentWash(f)` | `accent` 的 f 倍透明度，默认 `0.10` | 管理态选中罩层 |
| `skin.accentButtonFill` | 日 `#12000000` / 夜 `#20FFFFFF` | 主按钮的透明玻璃底 |
| `skin.ghostButtonFill` | 日 `#0E000000` / 夜 `#1CFFFFFF` | 次要按钮的透明玻璃底 |
| `skin.shadow` | 日 `#33000000` / 夜 `#66000000` | 手绘柔影的基色 |

### 1.3 玻璃内部使用的固定透明度（不改 token，改代码时要成对改）

| 位置 | 日 | 夜 | 说明 |
| --- | --- | --- | --- |
| 实体底 alpha | `0xC4` (196) | `0xBC` (188) | 76% / 74% 不透明，剩下交给背景与透镜 |
| 背景片 alpha | 白 `0x40` → 黑 `0x34` | — | `backdropPaint.alpha`，压住背景细节 |
| Dock 胶囊 tint | 0.62 | 0.68 | 胶囊比卡片更透一点 |
| Dock 圆球 tint | 0.66 | 0.64 | 球体更冷更透 |
| 舞台 scrim | `0x99000000` | `0xE6000000` | 牌堆背后压暗 |
| 舞台模糊图 alpha | 77 | 82 | — |

**规则**：一个界面里只能出现一种彩色，就是 `accent`。红 / 黄 / 蓝只允许出现在"错误 / 警告"这类必须打断用户的场景，
而且要由业务层自己决定，框架不提供。

---

## 2. 圆角（`EgRadii`）

| Token | 值 | 用在哪 |
| --- | --- | --- |
| `CARD_DP` | `28f` | 牌堆卡片、页面大卡 |
| `PANEL_DP` | `28f` | 独立玻璃面板（与卡片同值） |
| `GROUP_DP` | `24f` | 组条、组内子卡 |
| `ROW_DP` | `16f` | 设置行长条的浅底 |
| `PILL_DP` | `-1f` | 语义标记：取高度一半（按钮、胶囊、开关轨道） |

层级规则：**卡片 > 组条 > 行**，`28 > 24 > 16`。反过来会让"卡片里的小条比卡片还圆"，边界立刻糊掉。

---

## 3. 高度与尺寸（`EgDimens`）

### 3.1 长条

| Token | 值 | 说明 |
| --- | --- | --- |
| `ROW_HEIGHT_DP` | `52f` | 设置行长条**固定**高度；有没有状态点都不变 |
| `GROUP_HEADER_HEIGHT_DP` | `70f` | 组头长条高度 |
| `CHILD_ROW_HEIGHT_DP` | `72f` | 组内子条最小高度（两行文字，比组头还高一点） |
| `DOT_SIZE_DP` | `9f` | 组内子条的状态点直径；设置行与组头用 8f（`EgRow` / `EgGroupRow` 内部固定） |
| `DOT_GAP_DP` | `12f` | 状态点与文字的间距 |

### 3.2 页面

| Token | 值 | 说明 |
| --- | --- | --- |
| `PAGE_SIDE_DP` | `22f` | 页面左右安全边距（卡片、抬头都用它） |
| `PAGE_BOTTOM_DP` | `150f` | 页面底部留给 Dock 的空白（必须 > 胶囊 62 + 底距 24） |
| `PAGE_HEADER_TOP_DP` | `44f` | 抬头距内容区顶部的留白 |
| `CARD_GAP_DP` | `14f` | 卡片之间的竖直间距 |
| `ROW_GAP_DP` | `10f` | 组内子条之间的竖直间距 |

### 3.3 卡片内部

| Token | 值 | 说明 |
| --- | --- | --- |
| `CARD_PADDING_DP` | `22f` | 卡片正文内边距 |
| `CARD_HEADER_PADDING_DP` | `18f` | 卡片标题区内边距 |
| `SECTION_LABEL_TOP_DP` | `13f` | 卡内小标题上边距 |
| `CARD_FOOTER_HEIGHT_DP` | `48f` | 底部悬浮按钮条高度 |
| `CARD_FOOTER_RESERVE_DP` | `76f` | 正文为按钮条预留的底部空隙（必须 > 48） |
| `CARD_ELEVATION_DP` | `6f` | 卡片阴影高度 |
| `ROW_ELEVATION_DP` | `2f` | 组条 / 子条阴影高度 |

### 3.4 Dock

| Token | 值 | 说明 |
| --- | --- | --- |
| `DOCK_BAR_HEIGHT_DP` | `62f` | 胶囊高度（也是圆角半径来源：取一半） |
| `DOCK_BALL_DP` | `62f` | 星芒球直径 |
| `DOCK_GAP_DP` | `12f` | 胶囊与球的间隙 |
| `DOCK_SIDE_DP` | `22f` | Dock 左右边距（与页面同值，视觉对齐） |
| `DOCK_BOTTOM_DP` | `24f` | 距屏幕底部 |

### 3.5 滑动编辑

| Token | 值 | 说明 |
| --- | --- | --- |
| `SWIPE_MAX_DP` | `78f` | 左滑最大位移 |
| `SWIPE_COMMIT_DP` | `36f` | 松手判定为"要编辑"的阈值 |
| `SWIPE_HINT_DP` | `56f` | 提示文字完全显形所需位移（必须 > COMMIT，否则用户滑到一半看不到反馈） |

### 3.6 星芒玻璃球（`EgStarGlassButton` / `EgDock` 球 / `EgSparkle` 共用）

比例照参考前端「星芒玻璃按钮 runtime」录成常量，改这几项就是整体缩放外观（球、星、描边一起变）：

| Token | 值 | 说明 |
| --- | --- | --- |
| `STAR_BUTTON_DP` | `144f` | 星芒玻璃按钮默认边长（dp）。`EgStarGlassButton` 的默认尺寸 |
| `STAR_GLYPH_RATIO` | `0.615f` | 星芒外接直径 / 控件边长（= 0.615 边长）。星不顶满球，四周留一圈玻璃 |
| `STAR_BALL_RATIO` | `0.477f` | 球体半径 / 控件边长（= 0.477 边长 → 球直径 0.954 边长，剩 2.3% 每边给落影） |
| `STAR_RIM_RATIO` | `0.010f` | 外缘描边宽度 / 控件边长 |
| `STAR_RIM_MIN_DP` | `1.1f` | 描边最小宽度（dp 下限）。62dp 的 Dock 球按 0.62dp 算会细到看不见，走这个下限 |
| `STAR_BEZIER_K` | `0.275f` | 四芒星三次贝塞尔的控制系数 K：每段两个控制点沿出发翼尖轴线收 `K × 外接半径`。越大腰越细、凹得越深 |

约束（`EgTokensTest` 锁住）：`STAR_GLYPH_RATIO / 2 × STAR_PRESS_GLYPH_SCALE < STAR_BALL_RATIO`（星芒放大到 1.08 后也不能戳出球）；`STAR_BALL_RATIO × 2 < 1`（留落影）；`STAR_BUTTON_DP > DOCK_BALL_DP`。

---

## 4. 动画时长（`EgDurations`）

| Token | 值 | 用在哪 | 曲线 |
| --- | --- | --- | --- |
| `PAGE_SWITCH_MS` | `240` | 切页：新页从侧边压入 | `EgEase.entrance()` |
| `DECK_SETTLE_MS` | `300` | 牌堆重排 / 吸附 | `EgEase.standard()` |
| `CARD_EXPAND_MS` | `420` | 卡片从球长出来 | `EgEase.entrance()` |
| `CARD_COLLAPSE_MS` | `300` | 卡片关闭 | 默认 |
| `MORPH_MS` | `460` | `EgMorphView` 形变过场 | `EgEase.entrance()` |
| `DOCK_LENS_MS` | `260` | Dock 镜片滑动 | `EgEase.decelerate()` |
| `DOCK_SUCK_IN_MS` | `440` | 胶囊被吸进球 | `EgEase.decelerate()` |
| `DOCK_SUCK_OUT_MS` | `620` | 胶囊从球里吐出来 | `EgEase.overshoot(1.1)` |
| `DOCK_ABORT_MS` | `260` | 吸入中途反悔，胶囊退回 | 默认 |
| `DOCK_BALL_FADE_MS` | `220` | 星芒球隐现 | 默认 |
| `GROUP_SPLIT_OPEN_MS` | `260` | 组条裂开 | `EgEase.split()` |
| `GROUP_SPLIT_CLOSE_MS` | `240` | 组条合上 | `EgEase.split()` |
| `SWIPE_RESET_MS` | `150` | 左滑回弹 | 默认 |
| `TOGGLE_MS` | `180` | 开关滑块 | 默认 |
| `PRESS_DOWN_MS` | `90` | 关闭键按下 | 默认 |
| `PRESS_UP_MS` | `120` | 关闭键回弹 | 默认 |

### 4.1 星芒玻璃球按压（`EgDurations.STAR_*`，不是毫秒，是倍率 / 弹簧参数）

这组和时长放在一起，因为同属"动画与交互节奏"；由 `EgStarPressState` 统一消费，**别在组件里写第二份**。

| Token | 值 | 说明 |
| --- | --- | --- |
| `STAR_PRESS_SCALE` | `0.93f` | 按下时球体缩放倍率（整颗球连同星与描边一起缩） |
| `STAR_PRESS_GLYPH_SCALE` | `1.08f` | 按下时星芒缩放倍率（球缩星胀，捏合感） |
| `STAR_PRESS_DIM` | `0.16f` | 按下时球内暗层最大不透明度（0 → 16% 黑） |
| `STAR_DISABLED_ALPHA` | `0.45f` | 禁用整体透明度（`saveLayerAlpha` 罩整颗按钮） |
| `STAR_PRESS_STIFFNESS` | `300f` | 球体缩放弹簧刚度 |
| `STAR_PRESS_DAMPING` | `17.5f` | 球体缩放弹簧阻尼（阻尼比 ≈ 0.505，欠阻尼 → 松手回弹过冲约 1.009） |
| `STAR_GLYPH_STIFFNESS` | `460f` | 星芒缩放弹簧刚度（比球硬，跟手更快） |
| `STAR_GLYPH_DAMPING` | `43f` | 星芒缩放弹簧阻尼（阻尼比 ≈ 1.003，接近临界阻尼 → 不过冲） |
| `STAR_DIM_TAU_MS` | `55f` | 暗层一阶平滑时间常数（`1 - exp(-dt/tau)`，不走弹簧） |
| `STAR_PULSE_DECAY_PER_S` | `3.8f` | 松手点击后星芒脉冲衰减速率（每秒） |
| `STAR_PULSE_SCALE` | `0.025f` | 脉冲对星芒尺寸的最大放大（`1 + pulse² × 0.025`，即最多 +2.5%） |

**节奏规则**：普通位移 240–300ms；"从某个物体里长出来"这类需要解释因果的动作用 400–460ms；
跟手元素（镜片、滑块、回弹）一律 150–260ms。**没有一处超过 700ms** —— 超过就会被感知成"卡"。

---

## 5. 字体层级（`EgType`）

| Token | 值 (sp) | 字重 | 用在哪 |
| --- | --- | --- | --- |
| `PAGE_TITLE_SP` | `32` | Bold | 页面大标题（一页只有一个） |
| `CARD_TITLE_SP` | `17` | Bold | 卡片标题 |
| `GROUP_TITLE_SP` | `16` | Bold | 组头标题 |
| `ROW_TITLE_SP` | `14.5` | Bold | 设置行标题 |
| `BODY_SP` | `15` | Bold | 子条主文字、主按钮文字 |
| `CAPTION_SP` | `12.5` | Regular | 子条副文字（"→ 目标"） |
| `META_SP` | `12` | Regular | 页面抬头右侧元信息 |
| `LABEL_SP` | `11.5` | Bold（提示类）/ Regular（标签） | 行右侧状态、小标题、动作文字 |
| `SMALL_SP` | `10.5` | Regular | 行副标题、最弱的辅助信息 |
| `DOCK_LABEL_SP` | `13.5` | Bold（选中）/ Regular | Dock 格子文字（Canvas 绘制，用 dp 换算） |

层级单调：**32 > 17 > 16 > 14.5 > 12.5 > 11.5 > 10.5**。单测 `EgTokensTest` 会检查这个顺序。

字重只有两档：`Typeface.DEFAULT_BOLD` 与 `Typeface.DEFAULT`。
**不要引入第三种字重**，也不要用 `setTypeface(Typeface.create(...))` 造 Medium —— 各家 ROM 的 Medium 字面差异极大。

---

## 6. 手势阈值（`EgGestures`）

| Token | 值 | 说明 |
| --- | --- | --- |
| `LONG_PRESS_MS` | `460` | 子条 / 左滑壳的长按判定 |
| `DOCK_LONG_PRESS_MS` | `520` | Dock 球的长按判定（比普通长按更宽松，避免误触切页） |
| `DECK_LEAVE_RATIO` | `1.06` | 前卡拖出屏幕时，位移相对卡宽的倍数（1.06 保证圆角与阴影完全出画） |

其他硬编码但必要的阈值（在组件里，且都有注释）：

| 位置 | 值 | 为什么 |
| --- | --- | --- |
| 横向判定 | `\|dx\| > slop && \|dx\| > \|dy\| * 1.25` | 1.25 而不是 1.0：手指斜着划时优先让竖直滚动赢 |
| 牌堆翻页 | `> 0.24` 或 fling `> 900dp/s` | 0.24 保证"随手一划"也能翻，fling 保证快划不用划到位 |
| 牌堆拖动系数 | `/ (w * 0.94)` | 让手指走完 94% 卡宽时 progress 正好到 1 |
| 长列表滚动 | `overScrollMode = NEVER` | 玻璃界面里的蓝色拉伸边太跳 |

---

## 7. 使用规则

**必须**

- 新组件的尺寸参数默认值从 token 取，允许调用方覆盖。
- 同一个界面里同类元素用同一个 token（三个组条的高度必须一致）。
- 状态色只用 `accent / soft / faint` 三档，不要造第四档灰。

**禁止**

- 在组件里写 `24f`、`0xFFxxxxxx` 这类裸值（除纯几何比例，且必须带注释）。
- 用 `setTextSize(TypedValue.COMPLEX_UNIT_PX, ...)` —— 一律 `COMPLEX_UNIT_SP`。
- 给行列加 `divider` 当装饰 —— 这一套的层次靠间距与折射，不靠线。

---

## 8. 改 token 的影响面

| 改这个 | 会连带影响 |
| --- | --- |
| `ROW_HEIGHT_DP` | 所有设置卡高度、组内子条与组头的高度关系（单测会红） |
| `PAGE_BOTTOM_DP` | 页面最后一条是否被 Dock 压住（单测会红） |
| `DOCK_*` | 胶囊宽度 = 屏宽 − 2×side − ball − gap，改完三格文字可能挤在一起 |
| `STAR_*` | 星芒玻璃按钮 / Dock 球 / EgSparkle 三处同时变；球与星的比例关系破了单测会红；`STAR_BEZIER_K` 改大星会变细腰 |
| `Dock` 的 `STAR_PRESS_*` | 只影响按压手感（球缩 / 星胀 / 回弹幅度），不影响布局 |
| `EgRadii.CARD_DP` | 玻璃 shader 的 SDF 半径、牌堆"从球长出来"的起止圆角 |
| 任意 `EgDurations` | 只影响手感，不影响布局 |
| `EgType.*` | 32sp 标题在 1.3 倍系统字体下会换行，窄屏请自行 `maxLines` |
| `accent` | 全面替换强调色，请同时检查深色档的对比度（`EgColor.inkOn` 可辅助判断） |
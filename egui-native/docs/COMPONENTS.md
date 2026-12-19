# EGUI 组件参考手册

> 框架包名：`com.elegantgeek.egui`，模块 `:egui`（Android Library）。工程基线：AGP 9.4.1 / Gradle 9.8.2 / JDK 17 / compileSdk 35 / minSdk 26。
>
> 本文逐个记录框架内每个公开类型：定位、构造签名（与源码逐字一致）、属性与方法、回调、最小可运行示例、注意事项、来源标注。所有示例代码块均为 ```kotlin。

---

## 一、主题与 Token

### 1.1 EgThemeMode

**一句话定位**
三档主题枚举：浅色 / 深色 / 跟随系统，是业务层持久化主题偏好与 `EgTheme` 解析之间的桥梁。

**完整构造签名**

```kotlin
enum class EgThemeMode {
    LIGHT,
    DARK,
    SYSTEM;

    companion object {
        fun fromKey(key: String?): EgThemeMode
    }
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `LIGHT` | 枚举项 | — | 强制浅色 | — |
| `DARK` | 枚举项 | — | 强制深色 | — |
| `SYSTEM` | 枚举项 | — | 跟随系统 uiMode | — |
| `fromKey(key)` | `(String?) -> EgThemeMode` | — | 把持久化字符串还原成模式；`"light"` → LIGHT，`"dark"`/`"night"` → DARK，其余与 null → SYSTEM | 未知值一律回落 SYSTEM，不会抛异常 |

**回调**：无。

**最小可运行示例**

```kotlin
val mode = EgThemeMode.fromKey(prefs.getString("theme_mode", null))
val skin = EgTheme.skin(this, mode)
```

**注意事项**
- 业务层建议把 `mode.name` 存进 `SharedPreferences`，读回时用 `fromKey` 解析。
- 枚举本身不碰 Context；是否夜间由 `EgTheme.isNight` 结合系统配置判定。

**来源标注**：新增（原 AppReplacer 用 `Store.themeMode` 存字符串，无枚举类型）。

---

### 1.2 EgSkin

**一句话定位**
一套完整配色的只读对象；框架里所有绘制只读它，不再各自算颜色。全应用只有一个强调色，其余状态退到灰阶。

**完整构造签名**

```kotlin
class EgSkin internal constructor(
    val night: Boolean,
    val bg: Int,
    val ink: Int,
    val soft: Int,
    val faint: Int,
    val accent: Int,
    val glassTop: Int,
    val glassBottom: Int,
    val highlight: Int,
    val hair: Int,
    val solidTop: Int,
    val solidBottom: Int,
    val rowFill: Int
) {
    fun accentWash(fraction: Float = 0.10f): Int
    val accentButtonFill: Int
    val ghostButtonFill: Int
    val shadow: Int
    override fun toString(): String

    companion object {
        const val ACCENT_LIGHT: Int   // 0xFF12A45C
        const val ACCENT_DARK: Int    // 0xFF3AD67F
        fun of(night: Boolean, accent: Int? = null): EgSkin
    }
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `night` | `Boolean` | — | 是否夜间；所有绘制分支只看这一个布尔 | 影响各派生色与玻璃实体底走向 |
| `bg` | `Int` | 白 `#FFFFFF` / 黑 `#000000` | 页面底色 | 换页面背景 |
| `ink` | `Int` | 日 `#0D0D0F` / 夜 `#F2F2F4` | 主文字色 | 换标题/正文文字 |
| `soft` | `Int` | 日 `#6E6E73` / 夜 `#9A9AA0` | 次要文字色 | 换副标题、未选中文字 |
| `faint` | `Int` | 日 `#B5B5BA` / 夜 `#5C5C62` | 最弱文字 / 占位色 | 换禁用状态点、提示文字 |
| `accent` | `Int` | 日 `#12A45C` / 夜 `#3AD67F` | 唯一强调色 | 换选中/启用/主操作色 |
| `glassTop` / `glassBottom` | `Int` | 见 `EgTheme.of` 内联值 | 玻璃渐变上/下端 | 换玻璃外壳观感 |
| `highlight` | `Int` | 日 `#AAFFFFFF` / 夜 `#33FFFFFF` | 顶边高光 | 换玻璃亮边 |
| `hair` | `Int` | 日 `#0A000000` / 夜 `#0DFFFFFF` | 分隔线毛色（气口） | 换分隔线 |
| `solidTop` / `solidBottom` | `Int` | 日 `#FFFFFF`/`#F7F8FA`，夜 `#1A1B1F`/`#111216` | 玻璃实体底渐变 | 换卡片不透明底 |
| `rowFill` | `Int` | 日 `#F4F4F6` / 夜 `#0DFFFFFF` | 设置行长条浅填充 | 换行底色 |
| `accentWash(fraction)` | `(Float) -> Int` | `0.10f` | 强调色按比例压透明度 | 用于管理态选中罩层 |
| `accentButtonFill` | `Int`（get） | 夜 `0x20FFFFFF` / 日 `0x12000000` | 主按钮透明玻璃底 | 随 night 切换 |
| `ghostButtonFill` | `Int`（get） | 夜 `0x1CFFFFFF` / 日 `0x0E000000` | 次按钮透明玻璃底，比主按钮更淡 | 随 night 切换 |
| `shadow` | `Int`（get） | 夜 `0x66000000` / 日 `0x33000000` | 卡片投影色 | 随 night 切换 |
| `of(night, accent)` | 工厂 | `accent = null` | 传 null 用默认绿；传具体色值浅色档照用，深色档自动提亮一档 | 得到一套新配色 |

**回调**：无。

**最小可运行示例**

```kotlin
val light: EgSkin = EgSkin.of(night = false)
val green: EgSkin = EgSkin.of(night = false, accent = 0xFF2D7FF0.toInt())
val wash: Int = light.accentWash(0.12f)
```

**注意事项**
- 构造函数是 `internal`，模块外**不能直接 `new EgSkin(...)`**，必须走 `EgSkin.of(...)` 或 `EgTheme.skin(...)`。
- 所有字段均为 `val`，运行期换肤请整体替换 `skin` 属性，不要改字段。
- 第三套配色（非深/非浅）与动态取色（Material You）框架未提供，需业务自行扩展（见 MIGRATION.md 第 4 节）。

**来源标注**：抽取自 AppReplacer 的 `Ui.kt`（`class Skin(val night: Boolean)`，原文件第 22–32 行），配色字段与默认值逐字保留，派生色（`accentButtonFill` / `ghostButtonFill` / `shadow`）为框架重写抽象。

---

### 1.3 EgTheme

**一句话定位**
从 Context 解析主题：三档模式 → 是否夜间 → 具体配色，是拿到 `EgSkin` 的入口。

**完整构造签名**

```kotlin
object EgTheme {
    fun isNight(context: Context, mode: EgThemeMode = EgThemeMode.SYSTEM): Boolean
    fun skin(context: Context, mode: EgThemeMode = EgThemeMode.SYSTEM, accent: Int? = null): EgSkin
}

fun Context.egDp(value: Float): Float
fun Context.egDpi(value: Float): Int
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `isNight(context, mode)` | `(Context, EgThemeMode) -> Boolean` | `SYSTEM` | LIGHT 恒 false，DARK 恒 true，SYSTEM 读 `configuration.uiMode` | 决定 `of(night)` 的分支 |
| `skin(context, mode, accent)` | `(Context, EgThemeMode, Int?) -> EgSkin` | `SYSTEM`, `null` | 一步拿到配色；`accent` 透传给 `EgSkin.of` | 得到整套皮肤 |
| `Context.egDp` | `(Float) -> Float` | — | dp → px（浮点） | 绘制用 |
| `Context.egDpi` | `(Float) -> Int` | — | dp → px（取整，布局参数用） | 布局用 |

**回调**：无。

**最小可运行示例**

```kotlin
val mode = EgThemeMode.fromKey(prefs.getString("theme_mode", null))
val skin: EgSkin = EgTheme.skin(this, mode)
val px: Float = context.egDp(22f)
```

**注意事项**
- 主题切换后若不重建 Activity，需要把新 `skin` 逐一赋给各组件的 `skin` 属性；`EgShell` 赋值会自动下发到页面、牌堆、Dock、过场层。
- `egDp` / `egDpi` 是 Context 扩展函数，在 View 外使用需持有 Context。

**来源标注**：重写抽象（原逻辑散落在 HomeActivity 的 `nightOf` 与 `dp()/dpi()` 工具函数中）。

---

### 1.4 EgDimens

**一句话定位**
全框架尺寸唯一出处：页面边距、行长条、玻璃卡、Dock、卡片内部、滑动编辑的 dp 值集中在此。

**完整构造签名**

```kotlin
object EgDimens {
    const val PAGE_SIDE_DP: Float            // 22f
    const val PAGE_BOTTOM_DP: Float          // 150f
    const val PAGE_HEADER_TOP_DP: Float      // 44f
    const val CARD_GAP_DP: Float             // 14f
    const val ROW_GAP_DP: Float              // 10f
    const val ROW_HEIGHT_DP: Float           // 52f
    const val GROUP_HEADER_HEIGHT_DP: Float  // 70f
    const val CHILD_ROW_HEIGHT_DP: Float     // 72f
    const val DOT_SIZE_DP: Float             // 9f
    const val DOT_GAP_DP: Float              // 12f
    const val CARD_ELEVATION_DP: Float       // 6f
    const val ROW_ELEVATION_DP: Float        // 2f
    const val DOCK_BAR_HEIGHT_DP: Float      // 62f
    const val DOCK_BALL_DP: Float            // 62f
    const val DOCK_GAP_DP: Float             // 12f
    const val DOCK_SIDE_DP: Float            // 22f
    const val DOCK_BOTTOM_DP: Float          // 24f
    const val STAR_BUTTON_DP: Float          // 144f
    const val STAR_GLYPH_RATIO: Float        // 0.615f
    const val STAR_BALL_RATIO: Float         // 0.477f
    const val STAR_RIM_RATIO: Float          // 0.010f
    const val STAR_RIM_MIN_DP: Float         // 1.1f
    const val STAR_BEZIER_K: Float           // 0.275f
    const val CARD_PADDING_DP: Float         // 22f
    const val CARD_HEADER_PADDING_DP: Float  // 18f
    const val SECTION_LABEL_TOP_DP: Float    // 13f
    const val CARD_FOOTER_HEIGHT_DP: Float   // 48f
    const val CARD_FOOTER_RESERVE_DP: Float  // 76f
    const val SWIPE_MAX_DP: Float            // 78f
    const val SWIPE_COMMIT_DP: Float        // 36f
    const val SWIPE_HINT_DP: Float           // 56f
}
```

**属性与方法表**

| 分组 | 常量 | 值 | 含义 |
| --- | --- | --- | --- |
| 页面 | `PAGE_SIDE_DP` | 22 | 页面左右安全边距 |
| 页面 | `PAGE_BOTTOM_DP` | 150 | 页面底部留给悬浮 Dock 的空白 |
| 页面 | `PAGE_HEADER_TOP_DP` | 44 | 页面抬头距顶部（状态栏之下）留白 |
| 页面 | `CARD_GAP_DP` | 14 | 卡片之间竖直间距 |
| 页面 | `ROW_GAP_DP` | 10 | 组内子条之间竖直间距 |
| 长条 | `ROW_HEIGHT_DP` | 52 | 设置行长条固定高度 |
| 长条 | `GROUP_HEADER_HEIGHT_DP` | 70 | 组头长条高度 |
| 长条 | `CHILD_ROW_HEIGHT_DP` | 72 | 组内子条最小高度 |
| 长条 | `DOT_SIZE_DP` | 9 | 左侧状态点直径 |
| 长条 | `DOT_GAP_DP` | 12 | 状态点与文字间距 |
| 玻璃卡 | `CARD_ELEVATION_DP` | 6 | 大卡片默认阴影高度 |
| 玻璃卡 | `ROW_ELEVATION_DP` | 2 | 组条 / 子条默认阴影高度 |
| Dock | `DOCK_BAR_HEIGHT_DP` | 62 | 底部胶囊条高度 |
| Dock | `DOCK_BALL_DP` | 62 | 星芒球直径 |
| Dock | `DOCK_GAP_DP` | 12 | 胶囊与球之间横向间隙 |
| Dock | `DOCK_SIDE_DP` | 22 | Dock 左右安全边距 |
| Dock | `DOCK_BOTTOM_DP` | 24 | Dock 距屏幕底部留白 |
| 星芒玻璃球 | `STAR_BUTTON_DP` | 144 | `EgStarGlassButton` 默认边长 |
| 星芒玻璃球 | `STAR_GLYPH_RATIO` | 0.615 | 星芒外接直径 / 控件边长（参考 runtime 0.615） |
| 星芒玻璃球 | `STAR_BALL_RATIO` | 0.477 | 球体半径 / 控件边长（四周留落影） |
| 星芒玻璃球 | `STAR_RIM_RATIO` | 0.010 | 外缘描边宽度 / 控件边长 |
| 星芒玻璃球 | `STAR_RIM_MIN_DP` | 1.1 | 外缘描边最小宽度（dp 下限） |
| 星芒玻璃球 | `STAR_BEZIER_K` | 0.275 | 四芒星三次贝塞尔控制系数 K |
| 卡片内部 | `CARD_PADDING_DP` | 22 | 卡片正文内边距 |
| 卡片内部 | `CARD_HEADER_PADDING_DP` | 18 | 卡片顶部标题区内边距 |
| 卡片内部 | `SECTION_LABEL_TOP_DP` | 13 | 卡片内小标题上边距 |
| 卡片内部 | `CARD_FOOTER_HEIGHT_DP` | 48 | 卡片悬停底栏高度 |
| 卡片内部 | `CARD_FOOTER_RESERVE_DP` | 76 | 正文为底栏预留的底部空隙 |
| 滑动 | `SWIPE_MAX_DP` | 78 | 左滑最大位移 |
| 滑动 | `SWIPE_COMMIT_DP` | 36 | 松手判定“要编辑”的左滑阈值 |
| 滑动 | `SWIPE_HINT_DP` | 56 | 左滑提示文字完全显形所需位移 |

**回调**：无。

**最小可运行示例**

```kotlin
val rowH = context.egDpi(EgDimens.ROW_HEIGHT_DP)
val bottomGap = context.egDp(EgDimens.PAGE_BOTTOM_DP)
```

**注意事项**
- 组件构造函数默认值都从这里取；业务层要改风格只改这里（或用自己的常量显式覆盖），不要在组件里塞魔法数字。
- 单位：`*_DP` 为 dp，绘制时用 `egDp`、布局参数用 `egDpi`。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（散落的 `dp(52f)` / `dp(70f)` / `dp(72f)` / `dp(22f)` / `dp(150f)` 等行高与边距）；`STAR_*` 六个比例常量照参考前端「星芒玻璃按钮 runtime」的 `glyphRatio 0.615 / bezierK 0.275 / ball 0.477 / rim 0.010` 录制。

---

### 1.5 EgRadii

**一句话定位**
圆角集中出处：卡片 28、组条 24、行 16；`PILL_DP = -1` 表示“取高度一半”的药丸形。

**完整构造签名**

```kotlin
object EgRadii {
    const val CARD_DP: Float   // 28f
    const val GROUP_DP: Float   // 24f
    const val ROW_DP: Float    // 16f
    const val PANEL_DP: Float  // 28f
    const val PILL_DP: Float   // -1f
}
```

**属性与方法表**

| 常量 | 值 | 含义 |
| --- | --- | --- |
| `CARD_DP` | 28 | 大卡片圆角 |
| `GROUP_DP` | 24 | 组条 / 子条圆角 |
| `ROW_DP` | 16 | 普通行长条圆角 |
| `PANEL_DP` | 28 | 面板圆角 |
| `PILL_DP` | -1 | 药丸形占位标记；传 -1 给组件时取高度一半 |

**回调**：无。

**最小可运行示例**

```kotlin
val panel = EgGlassPanel(context, radiusDp = EgRadii.GROUP_DP)
val pill = egRoundBackground(context, skin.accent, EgRadii.PILL_DP)
```

**注意事项**：`PILL_DP` 只是约定值，具体“取高度一半”的换算由各组件自己完成。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`GlassPanel(this, 28f, 6f)` / `GlassPanel(this, 24f, 2f)` / `rowBg()` 16dp 等圆角）。

---

### 1.6 EgDurations

**一句话定位**
动画时长集中出处，单位毫秒；跟手感优先于观感，普通位移一律 240–300ms。

**完整构造签名**

```kotlin
object EgDurations {
    const val PAGE_SWITCH_MS: Long        // 240
    const val DECK_SETTLE_MS: Long        // 300
    const val CARD_EXPAND_MS: Long        // 420
    const val CARD_COLLAPSE_MS: Long      // 300
    const val MORPH_MS: Long              // 460
    const val DOCK_LENS_MS: Long          // 260
    const val DOCK_SUCK_IN_MS: Long       // 440
    const val DOCK_SUCK_OUT_MS: Long      // 620
    const val DOCK_ABORT_MS: Long         // 260
    const val DOCK_BALL_FADE_MS: Long     // 220
    const val GROUP_SPLIT_OPEN_MS: Long   // 260
    const val GROUP_SPLIT_CLOSE_MS: Long  // 240
    const val SWIPE_RESET_MS: Long        // 150
    const val TOGGLE_MS: Long             // 180
    const val PRESS_DOWN_MS: Long         // 90
    const val PRESS_UP_MS: Long           // 120

    // ---- 星芒玻璃球按压（弹簧物理参数，不是时长，但同属交互节奏） ----
    const val STAR_PRESS_SCALE: Float        // 0.93f
    const val STAR_PRESS_GLYPH_SCALE: Float  // 1.08f
    const val STAR_PRESS_DIM: Float          // 0.16f
    const val STAR_DISABLED_ALPHA: Float     // 0.45f
    const val STAR_PRESS_STIFFNESS: Float    // 300f
    const val STAR_PRESS_DAMPING: Float      // 17.5f
    const val STAR_GLYPH_STIFFNESS: Float    // 460f
    const val STAR_GLYPH_DAMPING: Float      // 43f
    const val STAR_DIM_TAU_MS: Float         // 55f
    const val STAR_PULSE_DECAY_PER_S: Float  // 3.8f
    const val STAR_PULSE_SCALE: Float        // 0.025f
}
```

**属性与方法表**

| 常量 | 值（ms） | 用途 |
| --- | --- | --- |
| `PAGE_SWITCH_MS` | 240 | 切页位移 |
| `DECK_SETTLE_MS` | 300 | 牌堆回位落定 |
| `CARD_EXPAND_MS` | 420 | 卡片从球长成 |
| `CARD_COLLAPSE_MS` | 300 | 卡片关闭收拢 |
| `MORPH_MS` | 460 | 球 ↔ 卡过场层 |
| `DOCK_LENS_MS` | 260 | Dock 镜片滑动 |
| `DOCK_SUCK_IN_MS` | 440 | 胶囊被吸进球里 |
| `DOCK_SUCK_OUT_MS` | 620 | 胶囊从球里吐出 |
| `DOCK_ABORT_MS` | 260 | 吸入中途反悔放回 |
| `DOCK_BALL_FADE_MS` | 220 | 星芒球隐现 |
| `GROUP_SPLIT_OPEN_MS` | 260 | 组条分裂展开 |
| `GROUP_SPLIT_CLOSE_MS` | 240 | 组合并收回 |
| `SWIPE_RESET_MS` | 150 | 滑动编辑回弹 |
| `TOGGLE_MS` | 180 | 开关滑块 |
| `PRESS_DOWN_MS` | 90 | 按下缩放 |
| `PRESS_UP_MS` | 120 | 抬起回弹 |

星芒玻璃球按压（`EgStarGlassButton` 与 `EgDock` 球共用，见 `EgStarPressState`）：

| 常量 | 值 | 含义 |
| --- | --- | --- |
| `STAR_PRESS_SCALE` | 0.93 | 球体按压缩放倍率（松手弹回 1） |
| `STAR_PRESS_GLYPH_SCALE` | 1.08 | 星芒按压缩放倍率（球缩星胀） |
| `STAR_PRESS_DIM` | 0.16 | 按压暗层最大不透明度 |
| `STAR_DISABLED_ALPHA` | 0.45 | 禁用时整体透明度 |
| `STAR_PRESS_STIFFNESS` / `STAR_PRESS_DAMPING` | 300 / 17.5 | 球体缩放弹簧（阻尼比 ≈ 0.505，欠阻尼 → 松手回弹） |
| `STAR_GLYPH_STIFFNESS` / `STAR_GLYPH_DAMPING` | 460 / 43 | 星芒缩放弹簧（阻尼比 ≈ 1.003，临界阻尼 → 跟手不晃） |
| `STAR_DIM_TAU_MS` | 55 | 暗层一阶平滑时间常数（指数逼近，不走弹簧） |
| `STAR_PULSE_DECAY_PER_S` | 3.8 | 松手脉冲衰减速率（每秒） |
| `STAR_PULSE_SCALE` | 0.025 | 脉冲对星芒尺寸的最大放大比例（`1 + pulse² × 0.025`） |

**回调**：无。

**最小可运行示例**

```kotlin
animator.duration = EgDurations.DECK_SETTLE_MS
val press = EgStarPressState()
press.setPressed(true)                       // 目标：0.93 / 1.08 / 0.16
```

**注意事项**：`EgDock.moveBarTo` 的 380ms 是其内部默认参数，未收进 token，改胶囊居中时长请直接改该方法入参。`STAR_*` 这组不是毫秒时长而是倍率 / 弹簧参数，放这里只是因为它们同属"动画与交互节奏"，**不要再在组件里写第二份**。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt` / `DockView.kt`（`setDuration(240/300/420/460/260/440/620)` 等散落时长）。

---

### 1.7 EgType

**一句话定位**
字号层级集中出处，单位 sp；只有自定义 Canvas 文本才需要按 dp 换算后绘制。

**完整构造签名**

```kotlin
object EgType {
    const val PAGE_TITLE_SP: Float   // 32f
    const val CARD_TITLE_SP: Float   // 17f
    const val GROUP_TITLE_SP: Float  // 16f
    const val ROW_TITLE_SP: Float    // 14.5f
    const val BODY_SP: Float         // 15f
    const val CAPTION_SP: Float      // 12.5f
    const val META_SP: Float         // 12f
    const val LABEL_SP: Float        // 11.5f
    const val SMALL_SP: Float        // 10.5f
    const val DOCK_LABEL_SP: Float   // 13.5f
}
```

**属性与方法表**

| 常量 | 值（sp） | 用途 |
| --- | --- | --- |
| `PAGE_TITLE_SP` | 32 | 页面大标题 |
| `CARD_TITLE_SP` | 17 | 卡片标题 |
| `GROUP_TITLE_SP` | 16 | 组头标题 |
| `ROW_TITLE_SP` | 14.5 | 设置行标题 |
| `BODY_SP` | 15 | 正文 / 子条主标题 |
| `CAPTION_SP` | 12.5 | 子条副标题 |
| `META_SP` | 12 | 页面右侧元信息 |
| `LABEL_SP` | 11.5 | 标签 / 右侧动作 / 小标题 |
| `SMALL_SP` | 10.5 | 最弱小字 |
| `DOCK_LABEL_SP` | 13.5 | Dock 格子文字 |

**回调**：无。

**最小可运行示例**

```kotlin
titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.CARD_TITLE_SP)
```

**注意事项**：TextView 用 sp；若在 `onDraw` 里手画 `Canvas.drawText`，字号需按密度换算。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`setTextSize(32f/17f/16f/14.5f/15f/12.5f/12f/11.5f/10.5f)` 等）。

---

### 1.8 EgGestures

**一句话定位**
手势 / 命中判定阈值集中出处。

**完整构造签名**

```kotlin
object EgGestures {
    const val LONG_PRESS_MS: Long       // 460
    const val DOCK_LONG_PRESS_MS: Long // 520
    const val DECK_LEAVE_RATIO: Float   // 1.06f
}
```

**属性与方法表**

| 常量 | 值 | 含义 |
| --- | --- | --- |
| `LONG_PRESS_MS` | 460ms | 普通长按判定时间（`EgSwipeRow` 用） |
| `DOCK_LONG_PRESS_MS` | 520ms | Dock 球长按判定，比普通长按更宽松，避免误触 |
| `DECK_LEAVE_RATIO` | 1.06 | 卡片拖离页面时，位移相对自身宽度的倍数 |

**回调**：无。

**最小可运行示例**

```kotlin
postDelayed(longRunnable, EgGestures.LONG_PRESS_MS)
```

**注意事项**：`DECK_LEAVE_RATIO` 同时被 `EgDeckPoseMath.LEAVE_RATIO` 引用，改这里牌堆离场距离同步生效。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（长按 `460` / Dock 长按 `520` / 离场 `1.06f`）。

---

## 二、绘制原语

### 2.1 EgColor

**一句话定位**
纯函数颜色运算，只吃 Int、不依赖 `android.graphics.Color`，可直接在 JVM 单测里跑；ARGB 打包顺序 `0xAARRGGBB`。

**完整构造签名**

```kotlin
object EgColor {
    fun alpha(color: Int): Int
    fun red(color: Int): Int
    fun green(color: Int): Int
    fun blue(color: Int): Int
    fun argb(a: Int, r: Int, g: Int, b: Int): Int
    fun withAlpha(color: Int, fraction: Float): Int
    fun mix(from: Int, to: Int, t: Float): Int
    fun scale(color: Int, f: Float): Int
    fun luminance(color: Int): Float
    fun inkOn(background: Int): Int
}
```

**属性与方法表**

| 方法 | 类型 | 含义 | 改了会怎样 |
| --- | --- | --- | --- |
| `alpha/red/green/blue` | `(Int) -> Int` | 提取各通道 0–255 | — |
| `argb(a,r,g,b)` | `(Int,Int,Int,Int) -> Int` | 打包颜色；各通道先与 `0xFF` 夹紧 | 得到 ARGB Int |
| `withAlpha(color, fraction)` | `(Int,Float) -> Int` | 按比例压 alpha；`fraction` 夹到 0..1 | 得到淡色罩层 |
| `mix(from,to,t)` | `(Int,Int,Float) -> Int` | 两色线性插值，含 alpha；`t` 夹到 0..1 | 得到过渡色 |
| `scale(color,f)` | `(Int,Float) -> Int` | 保留色相，亮度拉到 `f` 倍（0..1 变暗，>1 上限 255） | 明暗变体 |
| `luminance(color)` | `(Int) -> Float` | 相对亮度 0..1（标准伽马公式） | 判断深字/浅字 |
| `inkOn(background)` | `(Int) -> Int` | 给定背景返回黑或白里对比更强的一个；阈值亮度 0.45 | 自适应文字色 |

**回调**：无。

**最小可运行示例**

```kotlin
val dim = EgColor.withAlpha(skin.accent, 0.10f)
val mid = EgColor.mix(0xFF12A45C.toInt(), 0xFF000000.toInt(), 0.3f)
val ink = EgColor.inkOn(0xFFFFFFFF.toInt())   // 0xFF0D0D0F
```

**注意事项**
- 所有方法不碰 `ColorDrawable` / 资源，可脱离 Android 框架单测。
- `withAlpha` 的 `fraction` 是“不透明度比例”，不是直接 alpha 值。

**来源标注**：抽取自 AppReplacer 的 `Ui.kt`（私有 `withAlpha` / `mix`，原文件第 281–298 行），补齐为公开纯函数对象。

---

### 2.2 EgMath / EgEase

**一句话定位**
`EgMath` 是纯数值插值与格子命中计算；`EgEase` 是缓动器工厂，统一从这里拿插值器，保证曲线一致、拖动帧可复用同一实例。

**完整构造签名**

```kotlin
object EgMath {
    fun lerp(from: Float, to: Float, t: Float): Float
    fun lerpInt(from: Int, to: Int, t: Float): Int
    fun inverseLerp(from: Float, to: Float, value: Float): Float
    fun cellFraction(x: Float, left: Float, itemWidth: Float): Float
    fun cellAt(x: Float, left: Float, itemWidth: Float, count: Int): Int
    fun lensFraction(x: Float, left: Float, itemWidth: Float, count: Int): Float
}

object EgEase {
    fun standard(): Interpolator
    fun entrance(): Interpolator
    fun split(): Interpolator
    fun decelerate(): Interpolator
    fun overshoot(tension: Float = 1.1f): Interpolator
}

/** 二阶阻尼弹簧（显式欧拉积分，纯 Kotlin，可单测）。 */
class EgSpring(initial: Float, val stiffness: Float, val damping: Float) {
    val value: Float
    val target: Float
    val velocity: Float
    fun setTarget(v: Float)
    fun step(dtSeconds: Float)          // dt 夹在 MIN_DT..MAX_DT（1..32ms）
    fun isSettled(): Boolean
    fun snap()
}

/** 星芒玻璃球的按压物理：球体缩放 / 星芒缩放 / 暗层 / 松手脉冲。纯 Kotlin。 */
class EgStarPressState {
    val orb: EgSpring
    val glyph: EgSpring
    val dim: Float
    val pulse: Float
    val pressed: Boolean
    val orbScale: Float
    val glyphScale: Float
    val pulseScale: Float
    val isSettled: Boolean
    fun setPressed(value: Boolean)
    fun firePulse()
    fun reset()
    fun tick(dtSeconds: Float): Boolean  // 返回是否还在动
}
```

**属性与方法表**

| 成员 | 类型 | 含义 |
| --- | --- | --- |
| `lerp` | `(Float,Float,Float) -> Float` | 线性插值；`t` 不在 0..1 按端点处理 |
| `lerpInt` | `(Int,Int,Float) -> Int` | 整型线性插值 |
| `inverseLerp` | `(Float,Float,Float) -> Float` | 反向插值：值在区间内的位置 0..1；`from == to` 返回 0 |
| `cellFraction` | `(Float,Float,Float) -> Float` | 连续位移换算成“第几格”的连续值；落在第 i 格中心返回 `i + 0.5` |
| `cellAt` | `(Float,Float,Float,Int) -> Int` | 按下位置属于哪一格；**用 floor 不用 round**，结果夹在 `0..count-1` |
| `lensFraction` | `(Float,Float,Float,Int) -> Float` | 镜片位置：格中心 `i+0.5` 减 0.5 得 `f=i`，夹在 `0..count-1` |
| `standard()` | `() -> Interpolator` | 通用位移：`PathInterpolator(0.22,0.82,0.16,1)`；牌堆回位、组条展开 |
| `entrance()` | `() -> Interpolator` | 进出场：`PathInterpolator(0.18,0.9,0.1,1)`；页面切换、卡片成长 |
| `split()` | `() -> Interpolator` | 组条分裂 / 合并：`PathInterpolator(0.2,0.9,0.1,1)` |
| `decelerate()` | `() -> Interpolator` | 常规减速 `DecelerateInterpolator()`；镜片跟手、位移动画 |
| `overshoot(tension)` | `(Float) -> Interpolator` | 轻微回弹 `OvershootInterpolator(tension)`，默认 1.1；“从球里吐出来” |
| `EgSpring.step(dt)` | `(Float) -> Unit` | 推进一帧：`v += (-k·(x-target) - d·v)·dt; x += v·dt`；`dt` 夹在 `EgSpring.MIN_DT`(0.001) .. `MAX_DT`(0.032) 秒；`|v|<4e-4 且 |x-target|<4e-4` 时吸附到目标 |
| `EgSpring.isSettled()` / `snap()` | `() -> Boolean` / `() -> Unit` | 是否已静止 / 立刻停在目标值 |
| `EgStarPressState.setPressed(on)` | `(Boolean) -> Unit` | 按下 → 球弹簧目标 0.93、星弹簧目标 1.08；抬起 → 都回 1（暗层目标 0.16 ↔ 0） |
| `EgStarPressState.tick(dt)` | `(Float) -> Boolean` | 推进一帧：暗层按 `1 - exp(-dt / 55ms)` 指数逼近，两根弹簧 `step`，`pulse` 按 3.8/s 衰减；**返回是否还在动**，false 时调用方可以停帧循环 |
| `EgStarPressState.firePulse()` / `reset()` | `() -> Unit` / `() -> Unit` | 松手成功点击：`pulse = 1`（`pulseScale = 1 + pulse² × 0.025`）；禁用 / 取消：弹簧直接 `snap`、暗层与脉冲清零 |
| `orbScale` / `glyphScale` / `dim` / `pulseScale` | `Float`（get） | 当前弹簧值：1 ↔ 0.93、1 ↔ 1.08、0 ↔ 0.16、1 ↔ 1.025 |

**回调**：无。

**最小可运行示例**

```kotlin
val cell = EgMath.cellAt(x, barLeft, itemWidth, 3)
anim.interpolator = EgEase.standard()
val back = EgEase.overshoot(1.0f)
```

**注意事项**
- 命中判定务必走 `cellAt`，自己写 `round` 会把第 1 格中心吸到第 2 格（详见 MIGRATION.md 常见坑）。
- 拖动帧里不要每个 MOVE 都 `new PathInterpolator`，复用 `EgEase` 返回的实例。
- `EgSpring` 没依赖任何 Android 类，单测里直接 `step(1f/60f)` 就能验证过冲 / 收敛；`dt` 的上下限夹在 `step` 内部做，掉帧不会把弹簧一步跨飞。

**来源标注**：重写抽象（原缓动器是 HomeActivity 第 4200 行的 `deckEase`，格子命中逻辑在 `DockView.kt` 第 203–235 行）。

---

### 2.3 EgBlur

**一句话定位**
零依赖盒式模糊：整屏快照压小后做几遍盒式模糊，供玻璃裁切；纯 `IntArray` 运算部分可在 JVM 单测验证。

**完整构造签名**

```kotlin
object EgBlur {
    const val DEFAULT_DOWNSCALE: Int   // 6
    const val DEFAULT_RADIUS: Int       // 6
    const val DEFAULT_PASSES: Int        // 3

    fun of(
        src: Bitmap,
        radius: Int = DEFAULT_RADIUS,
        passes: Int = DEFAULT_PASSES,
        saturation: Float = 0.94f
    ): Bitmap?

    fun blurPixels(pix: IntArray, w: Int, h: Int, radius: Int, passes: Int = 1)
}
```

**属性与方法表**

| 成员 | 类型 | 含义 |
| --- | --- | --- |
| `DEFAULT_DOWNSCALE` | `Int` 常量 | 默认降采样倍数 6；1440px 宽 → 240px |
| `DEFAULT_RADIUS` | `Int` 常量 | 默认模糊半径（作用于降采样后像素） |
| `DEFAULT_PASSES` | `Int` 常量 | 默认盒式模糊遍数 3；3 遍 ≈ 高斯，看不出方块 |
| `of(src, radius, passes, saturation)` | `(Bitmap,Int,Int,Float) -> Bitmap?` | 对一张位图做盒式模糊 + 轻微降饱和；`saturation=1f` 不处理，0.94 是玻璃默认值；失败返回 null，`src` 不会被回收 |
| `blurPixels(pix,w,h,radius,passes)` | `(IntArray,Int,Int,Int,Int) -> Unit` | 就地模糊 ARGB 数组；边缘 clamp 采样（不补透明），否则四周向内渗黑 |

**回调**：无。

**最小可运行示例**

```kotlin
val blurred: Bitmap? = EgBlur.of(snapshot, radius = 6, passes = 3, saturation = 0.94f)
EgBlur.blurPixels(pix, w, h, radius = 6, passes = 3)
```

**注意事项**
- 不用 RenderEffect / RenderNode：那套要 API 31+，且同一时刻多玻璃卡反复取帧代价更高；这里一张整屏缩略图一次模糊，所有卡片从同一张图裁。
- `of` 内部会分配新位图，调用方负责在合适时机回收，不要在拖动帧里反复整屏模糊。

**来源标注**：抽取自 AppReplacer 的 `Blur.kt`（原 `of(src, radius = 8, passes = 3)`，半径由 8 调整为 6）。

---

### 2.4 EgLiquidGlass

**一句话定位**
一块“真玻璃”的 AGSL 着色器：拿背后模糊过的屏幕快照，按圆角矩形 SDF 做边缘折射 + 轻微色散，最后混入容器色得到实体感。

**完整构造签名**

```kotlin
object EgLiquidGlass {
    const val DEFAULT_REFRACTION_DP: Float  // 5.5f
    const val DEFAULT_DISPERSION_DP: Float   // 0.35f

    val isSupported: Boolean

    fun build(
        backdrop: Bitmap,
        width: Float,
        height: Float,
        radiusPx: Float,
        tint: Int,
        refractionPx: Float,   // 单位 px，必须自己换算，故意不给默认值
        dispersionPx: Float    // 单位 px，同上
    ): Shader?
}
```

**属性与方法表**

| 成员 | 类型 | 含义 |
| --- | --- | --- |
| `DEFAULT_REFRACTION_DP` | `Float` 常量 | 推荐的折射强度（**dp**）：大卡 5.5，胶囊条 10，圆球 8。而 `build` 收 px，用前先换算 |
| `DEFAULT_DISPERSION_DP` | `Float` 常量 | 推荐的色散强度（**dp**），一般是折射的 6% 左右，再大边缘出彩条 |
| `isSupported` | `Boolean`（get） | API 33+（TIRAMISU）才可能编出 AGSL |
| `build(backdrop,width,height,radiusPx,tint,refractionPx,dispersionPx)` | `(Bitmap,Float,Float,Float,Int,Float,Float) -> Shader?` | 编一块玻璃着色器；编不出来（ROM 裁了 AGSL、语法被拒、尺寸非法）返回 null，不抛异常 |

**回调**：无。

**最小可运行示例**

```kotlin
val shader: Shader? = EgLiquidGlass.build(
    backdrop = localBmp,
    width = panel.width.toFloat(),
    height = panel.height.toFloat(),
    radiusPx = context.egDp(EgRadii.CARD_DP),
    tint = tintColor,
    refractionPx = context.egDp(EgLiquidGlass.DEFAULT_REFRACTION_DP),
    dispersionPx = context.egDp(EgLiquidGlass.DEFAULT_DISPERSION_DP)
)
```

**注意事项**
- `refractionPx` / `dispersionPx` 两个形参收 **px**，而 `DEFAULT_*_DP` 常量是 **dp**。这两个参数**故意没有默认值**：给了默认值就等于在 3 倍屏上把折射强度砍成 1/3，还看不出来是哪错了。调用一律写成 `context.egDp(EgLiquidGlass.DEFAULT_REFRACTION_DP)`。
- 同一尺寸 / 圆角 / 背景组合要缓存，别每帧重建；重建一次约 1–3ms，拖动帧里做会掉帧（组件内部已按 key 缓存）。
- API 33 以下 `isSupported = false`，调用方退回渐变绘制，属预期行为。

**来源标注**：抽取自 AppReplacer 的 `LiquidGlass.kt`。

---

### 2.5 EgBackdrop

**一句话定位**
玻璃“透”的像素来源：先拍页面快照 → 压小 → 模糊 → 每个玻璃块从这张图裁自己那一块。一次拍摄、全页复用，是多卡同时出现还不卡的关键。

**完整构造签名**

```kotlin
object EgBackdrop {
    fun capture(
        view: View,
        downscale: Int = EgBlur.DEFAULT_DOWNSCALE,
        radius: Int = EgBlur.DEFAULT_RADIUS,
        passes: Int = EgBlur.DEFAULT_PASSES,
        saturation: Float = 0.94f
    ): Bitmap?

    fun crop(
        full: Bitmap?,
        left: Int,
        top: Int,
        w: Int,
        h: Int,
        stageW: Int,
        stageH: Int
    ): Bitmap?

    fun cropAtScreen(
        full: Bitmap?,
        view: View,
        localRect: RectF,
        screenW: Int,
        screenH: Int
    ): Bitmap?
}
```

**属性与方法表**

| 方法 | 类型 | 含义 |
| --- | --- | --- |
| `capture(view, downscale, radius, passes, saturation)` | `(View,Int,Int,Int,Float) -> Bitmap?` | 拍一张 `view` 快照并模糊，返回尺寸为 `view/downscale` 的位图；宽高为 0 返回 null |
| `crop(full,left,top,w,h,stageW,stageH)` | `(Bitmap?,Int,Int,Int,Int,Int,Int) -> Bitmap?` | 从整页快照裁一块（页面坐标系像素）；`stageW/stageH` 是拍快照时那个 View 的尺寸，用于换算快照坐标 |
| `cropAtScreen(full,view,localRect,screenW,screenH)` | `(Bitmap?,View,RectF,Int,Int) -> Bitmap?` | 把 View 在屏幕上的位置换算成快照裁片；适合 Dock 这类“浮在页面之上、只有屏幕坐标”的组件 |

**回调**：无。

**最小可运行示例**

```kotlin
val full = EgBackdrop.capture(pageView)
val piece = EgBackdrop.crop(full, left, top, w, h, pageView.width, pageView.height)
val ballPiece = EgBackdrop.cropAtScreen(full, dock, ballRect, screenW, screenH)
```

**注意事项**
- 调用时机必须在布局完成之后（用 `EgAfterLayout` 或 `post`），否则宽高为 0 返回 null。
- 页面里有玻璃卡时，拍快照前先把自己的玻璃卡 `alpha = 0`，否则会把卡片文字拍进玻璃，变成洗不掉的脏灰。
- 换算裁片坐标要用拍摄 View 的真实尺寸，不要用 `displayMetrics`：分屏、手势条、状态栏不同的窗口里会错位。
- 不要每个卡片各自 `draw(Canvas)` 一次整屏。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`capturePageBackdrop()` 第 400–407 行、`cropBackdrop()` 第 4141 行起、`captureBackdrop()` 第 4159 行起）。

---

### 2.6 EgAfterLayout

**一句话定位**
一次性“下一帧布局后执行”队列；解决 `view.post` 可能跑在布局之前（宽高仍为 0），以及缓存 `ViewTreeObserver` 已死再移除会抛 `IllegalStateException` 的崩溃。

**完整构造签名**

```kotlin
object EgAfterLayout {
    var logger: ((String) -> Unit)? = null

    fun run(view: View, action: () -> Unit)
    fun cancelAll()
    fun pendingCount(): Int
    fun fallbackCount(): Int
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `logger` | `((String) -> Unit)?` | `null` | 需要看日志时接一个，默认静默 | 接上后观察 observer 生命周期 |
| `run(view, action)` | `(View, () -> Unit) -> Unit` | — | 主线程调用；同一 View 只保留最新任务，旧的先取消；非主线程调用会自己转回主线程 | 下一帧布局后执行 `action` |
| `cancelAll()` | `() -> Unit` | — | 销毁 / 整页重建时取消所有待执行任务 | 避免残留任务拿到已销毁位图 |
| `pendingCount()` | `() -> Int` | — | 当前排队数，调试与单测用 | — |
| `fallbackCount()` | `() -> Int` | — | 当前退回 `post` 的任务数 | — |

**回调**：`action` 在布局完成且 View 仍 attached 时触发；View 已 detach 或 observer 已死时放弃执行（observer 已死但 View 仍 attached 时退回 `view.post` 再等一帧）。

**最小可运行示例**

```kotlin
EgAfterLayout.run(page) {
    val full = page.captureBackdrop()
    dock.backdrop = full
    page.attachBackdrop(full)
}
// 销毁前：
EgAfterLayout.cancelAll()
```

**注意事项**
- 每次 add / remove 都重新取 `view.viewTreeObserver` 并先判 `isAlive`，remove 全包在 try/catch 里；不要自己缓存 observer。
- 用 `OnAttachStateChangeListener` + `done` 标志保证只跑一次；重新 attach 不复活旧 action。
- 页面 / 浮层销毁前必须调 `cancelAll()`。

**来源标注**：抽取自 AppReplacer 的 `AfterLayout.kt`。

---

## 三、基础件

### 3.1 EgGlassPanel

**一句话定位**
一块玻璃，整个框架的视觉基石：所有卡片、长条、组条都是它。三层叠加：实体底 → 背景模糊片（裁进圆角）→ AGSL 透镜；没有 `backdrop` 时自动退化成实体渐变玻璃，不会崩。

**完整构造签名**

```kotlin
class EgGlassPanel @JvmOverloads constructor(
    context: Context,
    private val radiusDp: Float = EgRadii.CARD_DP,
    elevationDp: Float = EgDimens.CARD_ELEVATION_DP
) : FrameLayout(context) {

    var skin: EgSkin = EgSkin.of(true)
    var highlight: Boolean = true
    var tint: Int? = null
    var backdrop: Bitmap? = null
    var maxHeightPx: Int = Int.MAX_VALUE
    var touchInterceptor: ((MotionEvent) -> Boolean)? = null
    var touchHandler: ((MotionEvent) -> Boolean)? = null

    fun ensureLiquid()
}
```

**属性与方法表**

| 属性 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `radiusDp` | `Float`（构造参数，`private val`） | `28f` | 圆角 dp；卡片 28，组条 / 子条 24 | 改圆角外形 |
| `elevationDp` | `Float`（构造参数，非属性） | `6f` | 阴影高度 dp；卡片 6，长条 2 | 改投影高度 |
| `skin` | `EgSkin` | `EgSkin.of(true)` | 当前皮肤；赋值会清掉透镜缓存并 invalidate | 换肤 / 换主题 |
| `highlight` | `Boolean` | `true` | 是否画顶边高光与内侧柔光 | 密集小条关掉省绘制 |
| `tint` | `Int?` | `null` | 额外色偏；内层小条用它压一层带透明度的底色 | 赋值清透镜缓存并 invalidate |
| `backdrop` | `Bitmap?` | `null` | 自己背后那块模糊快照；改变后着色器失效重建 | 赋值清透镜缓存并 invalidate |
| `maxHeightPx` | `Int` | `Int.MAX_VALUE` | 内容太多时别顶出屏幕，超出交给内部 ScrollView | 限高 |
| `touchInterceptor` | `((MotionEvent) -> Boolean)?` | `null` | 牌堆手势接口：根布局先判断“这一下是不是横向拖整张牌”，是就截住事件 | 返回 true 拦截 |
| `touchHandler` | `((MotionEvent) -> Boolean)?` | `null` | 已进入拖动后的事件流处理 | 返回 true 消费事件 |
| `ensureLiquid()` | `() -> Unit` | — | 先把 AGSL 透镜编好，别等第一次显形才编译（那一帧会闪一下）；牌堆在入场动画前调它 | 预热透镜 |

**回调**：`touchInterceptor` / `touchHandler` 由牌堆（`EgCardDeck`）注入；普通业务页面一般不直接绑。

**最小可运行示例**

```kotlin
val card = EgGlassPanel(context).apply {
    skin = EgTheme.skin(context)
    addView(yourRow)
}
```

**注意事项**
- 背景模糊片必须裁进圆角，否则矩形边露出，看起来像“玻璃里又套了一块白玻璃”。
- 渐变 / 画笔只随尺寸与主题变化，**绝不能在 `onDraw` 里 new Paint / Shader**；拖动缩放时每秒几十帧，新建对象会把主线程拖掉帧。
- 系统默认 elevation 阴影又硬又黑；组件只保留一点朝下 spot shadow，四周 ambient 已收掉（API 28+ 清 ambient）。
- 手写页面要自己算坐标裁好 `backdrop` 塞进来；用 `EgPage` / `EgShell` 时背景由框架统一灌入。

**来源标注**：抽取自 AppReplacer 的 `Ui.kt`（`class GlassPanel`，原文件第 39 行起；原默认 elevation 10f，框架改为 6f）。

---

### 3.2 EgAccentButton

**一句话定位**
主按钮：透明液态玻璃底 + 强调色文字；不填整块绿色、不加绿色描边，玻璃边界靠明暗折射。

**完整构造签名**

```kotlin
class EgAccentButton(context: Context) : TextView(context) {
    var skin: EgSkin = EgSkin.of(false)
}
```

**属性与方法表**

| 属性 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | `EgSkin.of(false)` | 皮肤；赋值 invalidate | 换按钮底色与文字色 |

**回调**：无内部回调；点击走标准 `setOnClickListener`。`setEnabled(false)` 时整体 alpha 0.42。

**最小可运行示例**

```kotlin
EgAccentButton(context).apply {
    skin = this@Example.skin
    text = "保存"
    setOnClickListener { save() }
}
```

**注意事项**
- 字号固定 `BODY_SP`(15sp)、加粗、居中；内边距 26/13dp；圆角取高度一半（药丸形）。
- 文字色由 `skin.accent` 驱动，不要手动 `setTextColor` 覆盖。

**来源标注**：抽取自 AppReplacer 的 `Ui.kt`（`class AccentButton`，原文件第 298 行起）。

---

### 3.3 EgGhostButton

**一句话定位**
次要按钮：比主按钮更淡一层填充，文字同样用强调色。

**完整构造签名**

```kotlin
class EgGhostButton(context: Context) : TextView(context) {
    var skin: EgSkin = EgSkin.of(false)
}
```

**属性与方法表**

| 属性 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | `EgSkin.of(false)` | 皮肤；赋值 invalidate | 换按钮底色与文字色 |

**回调**：无内部回调；点击走 `setOnClickListener`。

**最小可运行示例**

```kotlin
EgGhostButton(context).apply {
    skin = skin
    text = "取消"
    setOnClickListener { closeTop() }
}
```

**注意事项**
- 字号固定 13sp、居中；内边距 18/10dp；药丸圆角。
- 与 `EgAccentButton` 搭配时，次要动作放左边、主动作放右边（见 `EgFloatingBar`）。

**来源标注**：抽取自 AppReplacer 的 `Ui.kt`（`class GhostButton`，原文件第 340 行起）。

---

### 3.4 EgCloseButton

**一句话定位**
右上角关闭键：中性透明玻璃球；故意不带红黄绿，不跟主题抢颜色，只表达“关掉这张卡”。

**完整构造签名**

```kotlin
class EgCloseButton @JvmOverloads constructor(
    context: Context,
    skin: EgSkin = EgSkin.of(true),
    private val onTap: () -> Unit = {}
) : View(context) {
    var skin: EgSkin = skin
}
```

**属性与方法表**

| 属性 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | 构造参数 `EgSkin.of(true)` | 皮肤；赋值 invalidate | 换球体质感 |
| `onTap` | `() -> Unit`（构造参数，`private val`） | `{}` | 点击回调 | 构造时传入，运行期不可替换 |

**回调**：`onTap()` 在 `performClick()` 内触发；按下 90ms 缩放到 0.92 / alpha 0.72，抬起 120ms 回弹；ACTION_CANCEL 只回弹不回调。

**最小可运行示例**

```kotlin
EgCloseButton(context, skin) { deck.closeTop() }
```

**注意事项**
- 直径建议 30dp（`EgDimens.DOT_SIZE_DP` 9dp 不是它，卡片标题区用的是 30dp）。
- 内容描述固定为“关闭”。
- `onTap` 是构造期捕获的 lambda，后续想换行为请整体替换视图。

**来源标注**：抽取自 AppReplacer 的 `Ui.kt`（`class GlassCloseButton`，原文件第 368 行起）。

---

### 3.5 EgToggle

**一句话定位**
自绘小开关：46×28dp，开是强调色，关是浅灰；不用 SwitchCompat，避免厂商主题改色改尺寸。

**完整构造签名**

```kotlin
class EgToggle(context: Context) : View(context) {
    var skin: EgSkin = EgSkin.of(false)
    var checked: Boolean
        private set
    var onChange: ((Boolean) -> Unit)? = null

    fun setChecked(v: Boolean, animate: Boolean = false)
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | `EgSkin.of(false)` | 皮肤；赋值 invalidate | 换轨道 / 滑块配色 |
| `checked` | `Boolean` | `false`（`private set`） | 当前开关状态 | 只读，外部用 `setChecked` 改 |
| `onChange` | `((Boolean) -> Unit)?` | `null` | 手指点击切换后的回调，传的是新状态 | — |
| `setChecked(v, animate)` | `(Boolean,Boolean) -> Unit` | `animate=false` | 从外部同步状态；`animate=true` 走 180ms 滑块动画；状态相同且不带动画时只 invalidate | 不回调 `onChange` |

**回调**：`onChange` 只在用户 `ACTION_UP` 切换时触发，回调值是切换后的真实 `checked`；`setChecked` 不回调。

**最小可运行示例**

```kotlin
val toggle = EgToggle(context).apply {
    skin = skin
    setChecked(true, animate = false)
    onChange = { enabled -> store.setEnabled(enabled) }
}
```

**注意事项**
- 尺寸由 `onMeasure` 强制为 46×28dp，布局参数改宽高无效。
- `isEnabled=false` 时触摸直接返回 false，不响应切换。

**来源标注**：抽取自 AppReplacer 的 `Ui.kt`（`class Toggle`，原文件第 536 行起）。

---

### 3.6 EgSparkle

**一句话定位**
四芒星绘制工具。新外观和 `EgStarGlassButton` / `EgDock` 球里的星芒同源（都走 `EgStarGlass.drawStar`）：四段三次贝塞尔（K = 0.275）、暖白中心 → 银灰翼尖的径向渐变、暖白柔光晕、中心亮核。纯 Path + 渐变，不带任何 PNG / 位图；旧版「两段二次曲线 + 线性渐变」的 `path()` 仍保留，老调用方不用改。

**完整构造签名**

```kotlin
object EgSparkle {
    fun draw(
        context: Context,
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        skin: EgSkin,
        tint: Int? = null
    )

    @JvmOverloads
    fun starPath(cx: Float, cy: Float, half: Float, k: Float = EgDimens.STAR_BEZIER_K): Path

    fun path(cx: Float, cy: Float, r: Float, waist: Float = 0.18f): Path
}
```

**属性与方法表**

| 方法 | 类型 | 含义 |
| --- | --- | --- |
| `draw(context,canvas,cx,cy,radius,skin,tint)` | `(Context,Canvas,Float,Float,Float,EgSkin,Int?) -> Unit` | 画一颗星芒（柔光晕 + 星体 + 亮核，不含球）。`radius` 是外接半径（px）= 翼尖到中心；独占控件时传 `min(width, height) / 2 × EgDimens.STAR_GLYPH_RATIO`（0.615）。`tint` 非空时整颗星走「中心提亮 45% → 本色 → 翼尖压暗 14%」三段渐变（Dock 管理态传 `skin.accent`） |
| `starPath(cx,cy,half,k)` | `(Float,Float,Float,Float) -> Path` | **新**四芒星路径：四段三次贝塞尔，`k` 默认 `EgDimens.STAR_BEZIER_K`（0.275），`half` = 外接半径。等价于 `EgStarGlass.starPath` |
| `path(cx,cy,r,waist)` | `(Float,Float,Float,Float) -> Path` | **旧**四尖路径（四段二次曲线），保留只为兼容。`waist` 越小尖越细，默认 0.18，夹在 0.02..0.6 |

**回调**：无。

**最小可运行示例**

```kotlin
// 独占控件：外接半径 = 控件边长一半 × 0.615
val radius = minOf(width, height) / 2f * EgDimens.STAR_GLYPH_RATIO
EgSparkle.draw(context, canvas, cx, cy, radius, skin, tint = null)

// 只要路径
val p: Path = EgSparkle.starPath(cx, cy, radius)
```

**注意事项**
- 日夜配色由 `EgStarGlass` 内部处理：夜间暖白星 + 银灰翼尖；白天翼尖压到冷银灰，并在星下垫一层错位冷灰影，业务不用自己判断 `skin.night`。
- `radius <= 0` 直接返回，不绘制。
- 这是「裸星」：柔光晕在浅色底上会偏淡，属预期；要完整的玻璃球观感直接用 `EgStarGlassButton`。

**来源标注**：重写抽象。旧版来自 `Ui.kt` 的 `object Sparkle`（PNG 贴图）；新版照参考前端「星芒玻璃按钮 runtime」的 `starburstPath(K=0.275)` 与星体径向渐变移植。

---

### 3.7 EgStarGlass

**一句话定位**
星芒玻璃球渲染器：「冷灰透明玻璃球 + 暖白中心 → 银灰翼尖的四芒星」的整套代码绘制都在这。`EgStarGlassButton`、`EgDock` 的球、`EgSparkle` 三处共用它，所以三处外观是同一个东西。零位图：全部是径向 / 线性 / 扫描渐变 + `Path`。

**完整构造签名**

```kotlin
object EgStarGlass {
    @JvmOverloads
    fun starCubics(cx: Float, cy: Float, half: Float, k: Float = EgDimens.STAR_BEZIER_K): FloatArray

    @JvmOverloads
    fun starPath(cx: Float, cy: Float, half: Float, k: Float = EgDimens.STAR_BEZIER_K): Path

    @JvmOverloads
    fun draw(
        context: Context,
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        skin: EgSkin,
        orbScale: Float = 1f,
        glyphScale: Float = 1f,
        pressAlpha: Float = 0f,
        glyphTint: Int? = null,
        dropShadow: Boolean = true
    )

    @JvmOverloads
    fun drawStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        half: Float,
        skin: EgSkin,
        activePress: Boolean = false,
        tint: Int? = null
    )
}
```

**属性与方法表**

| 成员 | 类型 | 含义 |
| --- | --- | --- |
| `starCubics(cx,cy,half,k)` | `(Float,Float,Float,Float) -> FloatArray` | 四芒星四段三次贝塞尔的纯数据：每段 8 个数 `x0,y0,c1x,c1y,c2x,c2y,x1,y1`，共 32 个，顺序「上尖 → 右尖 → 下尖 → 左尖 → 上尖」。控制点沿出发翼尖的轴线收 `k × half`（顶段为 `(cx, cy-c)` 与 `(cx+c, cy)`，`c = half × k`）；`k` 默认 `STAR_BEZIER_K = 0.275`。**纯函数，单测直接覆盖** |
| `starPath(cx,cy,half,k)` | `-> Path` | 把 `starCubics` 拼成闭合 `Path` |
| `draw(context,canvas,cx,cy,size,skin,orbScale,glyphScale,pressAlpha,glyphTint,dropShadow)` | `-> Unit` | 画整颗球。顺序：落影 → 剪圆 → 冷灰底 → 四团反光（左上云雾 / 左侧纵向反光带 / 右侧弧面 / 底部雾光）→ 玻璃弧带 / 沉降阴影 / 内缘暗角 / 折射脊 / 两段亮弧 / 两条复线 → 按压暗层 → 外缘渐变描边 + 顶部高光弧 → 星芒。`size` 是控件边长：球半径 `size × 0.477`，星芒外接直径 `size × 0.615`，描边宽 `max(1.1dp, size × 0.010)`。`orbScale` 球整体缩放（按压缩到 0.93）；`glyphScale` 星芒缩放（按压 1.08，可再叠脉冲）；`pressAlpha` 0..0.16 暗层（> 0.02 时星芒光晕按按压态提亮）；`glyphTint` 非空时星芒改走染色渐变；`dropShadow=false` 不画落影（Dock 球贴视图顶边时用） |
| `drawStar(canvas,cx,cy,half,skin,activePress,tint)` | `-> Unit` | 只画星芒：柔光晕 → 浅色主题的错位冷灰影 → 底晕 → 星体（暖白中心 → 银灰翼尖；染色时提亮 → 本色 → 压暗）→ 中心暖白亮核。`half` 是外接半径；`activePress` 提亮柔光晕与光晕色 |

**回调**：无。

**最小可运行示例**

```kotlin
// 在一个自定义 View 的 onDraw 里画一颗 96dp 的星芒玻璃球（不需要 EgStarGlassButton 的手势）
override fun onDraw(canvas: Canvas) {
    val size = minOf(width, height).toFloat()
    EgStarGlass.draw(context, canvas, width / 2f, height / 2f, size, skin)
}
```

**注意事项**
- 日夜两套调色板（内部 `NIGHT` / `DAY`）：夜间数值逐条照参考 runtime 的 rgba；白天把玻璃底与描边加深、翼尖压深、星下垫冷灰影 —— 否则暖白星在浅底上会糊成一片。
- Android 硬件加速不能给 `Path` 做 `shadowBlur`，参考 runtime 里的柔光全部用「同一形状更宽更淡的描边 / 径向光晕」近似；`RadialGradient` 只有正圆，参考里偏心内圈的外径按同圆心等比放大近似。观感一致，实现不是逐指令照抄。
- 每次 `draw` 约 20 个 Shader，复用 2 个 `Paint`（`fill` / `stroke`，每次使用前重置）。全部绘制都在 UI 线程；demo 读数条的 `draw x.xx ms` 就是 `EgStarGlassButton.lastDrawNanos` 的滚动平均。
- 球体缩放是 `canvas.scale(orbScale)` 绕球心缩，**星与描边一起缩**；`glyphScale` 只改星芒外接半径。

**来源标注**：重写抽象。照参考前端「星芒玻璃按钮 runtime」的 `StarGlassButton.draw()` 逐层翻译（玻璃 9 层 + 星芒 5 层），日夜两套色值由 framework 重新配色。

---

### 3.8 EgStarGlassButton

**一句话定位**
可点击的星芒玻璃球按钮：默认边长 144dp，按下球缩 0.93 / 星涨 1.08 / 暗层 16% / 弹簧回弹，抬起点一下脉冲，禁用 45% 透明度。触摸、键盘（Space / Enter / DPAD_CENTER）、`setOnClickListener` / 无障碍全部走标准 `View` 通道。

**完整构造签名**

```kotlin
class EgStarGlassButton @JvmOverloads constructor(
    context: Context,
    skin: EgSkin = EgSkin.of(false)
) : View(context) {

    var skin: EgSkin
    var diameterDp: Float = EgDimens.STAR_BUTTON_DP      // 144f
    var glyphTint: Int? = null
    var forcedPressed: Boolean? = null
    var onPressChanged: ((Boolean) -> Unit)? = null

    val orbScaleNow: Float
    val glyphScaleNow: Float
    val dimNow: Float
    var lastDrawNanos: Long
        private set

    // 继承自 View：isEnabled / setOnClickListener / performClick / contentDescription
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | 构造传入（默认浅色） | 皮肤（决定日夜调色板） | 只重绘，不重置弹簧 |
| `diameterDp` | `Float` | `EgDimens.STAR_BUTTON_DP`（144） | 按钮边长（dp） | `requestLayout` + 重绘；父容器给 EXACTLY 时以父为准 |
| `glyphTint` | `Int?` | `null` | 星芒染色；null = 暖白 → 银灰；非空 = 该色三段渐变 | 重绘 |
| `forcedPressed` | `Boolean?` | `null` | 静态按压预览：null 正常交互；true 永远画按压态（0.93 / 1.08 / 0.16）；false 永远画默认态。不接手势、不起帧循环 | 切静态对照 |
| `onPressChanged` | `((Boolean) -> Unit)?` | `null` | 按压态变化（按下 true / 抬起或滑出 false）。**点击用 `setOnClickListener`** | — |
| `orbScaleNow` / `glyphScaleNow` / `dimNow` | `Float`（get） | — | 当前弹簧值，给读数 / 调试用 | 只读 |
| `lastDrawNanos` | `Long`（get） | — | 最近一次 `onDraw` 耗时（ns） | 只读 |
| `isEnabled` | `Boolean` | `true` | 禁用：外观锁死静止态、整体 45% 透明度、不响应触摸与键盘 | 禁用时立刻 `reset()` 弹簧并停帧循环 |

**回调**：`onPressChanged(Boolean)` 报告按压态；点击走 `setOnClickListener`（`ACTION_UP` 且手指仍在按钮内 → `press.firePulse()` → `performClick()`）。手指滑出按钮（含 touchSlop 容差）撤销按压态，滑回来恢复，抬起不触点击；`ACTION_CANCEL` / 失焦同样撤销。

**最小可运行示例**

```kotlin
val star = EgStarGlassButton(context, skin).apply {
    diameterDp = EgDimens.STAR_BUTTON_DP
    setOnClickListener { openSomething() }
    onPressChanged = { pressed -> hint.text = if (pressed) "按压中" else "按住预览" }
}
parent.addView(star)

// 静态对照（不接手势）
val pressedPreview = EgStarGlassButton(context, skin).apply {
    diameterDp = 64f
    forcedPressed = true
}
val disabledPreview = EgStarGlassButton(context, skin).apply {
    diameterDp = 64f
    isEnabled = false
}
```

**注意事项**
- 帧循环用 `Choreographer.postFrameCallback`：一次只排一帧，`EgStarPressState.tick` 返回 false 就停；`onDetachedFromWindow` 会移除回调，`onAttachedToWindow` 若弹簧未静止会续上。
- `setEnabled(false)` 会把弹簧 `snap` 回 1、暗层清零、停帧并重绘；不要绕过 `isEnabled` 自己改 `alpha`。
- 键盘：获得焦点后 Space / Enter / DPAD_CENTER 按下即进入按压态，抬起触发 `performClick()`；`forcedPressed != null` 的静态预览不参与键盘与触摸。
- 尺寸不要用 `setScaleX/Y` 做"小号按钮"：会连 `lastDrawNanos` 的测量范围一起缩；改 `diameterDp` 或直接给 LayoutParams。
- 一个页面放很多颗时，静止状态不重绘（只在 invalidate 时 draw），只有按压中的那一颗跑帧循环。

**来源标注**：重写抽象。照参考前端「星芒玻璃按钮 runtime」的 `StarGlassButton`（pointer / keydown / spring tick / forcedPressed / disabled 逻辑）移植到 Android `View`，用 `EgSpring` + `EgStarPressState` 复刻两根弹簧与暗层。

---

### 3.9 小工具函数

**一句话定位**
五个零视图层级的小工厂函数：分隔线、状态点、圆角实底、选中罩层、行底色。

**完整构造签名**

```kotlin
fun egDivider(context: Context, skin: EgSkin, sideMarginDp: Float = 0f): View
fun egDot(context: Context, color: Int, sizeDp: Float = EgDimens.DOT_SIZE_DP): View
fun egRoundBackground(context: Context, color: Int, radiusDp: Float): android.graphics.drawable.Drawable
fun egSelectionWash(context: Context, skin: EgSkin, radiusDp: Float = EgRadii.GROUP_DP): android.graphics.drawable.Drawable
fun egRowBackground(context: Context, skin: EgSkin, radiusDp: Float = EgRadii.ROW_DP): android.graphics.drawable.Drawable
```

**属性与方法表**

| 函数 | 类型 | 含义 |
| --- | --- | --- |
| `egDivider` | `(Context,EgSkin,Float) -> View` | 一像素横向分隔（实际高 0.6dp），颜色 `skin.hair`；`sideMarginDp` 左右边距 |
| `egDot` | `(Context,Int,Float) -> View` | 圆形状态点（OVAL），默认 9dp |
| `egRoundBackground` | `(Context,Int,Float) -> Drawable` | 带圆角的实底 `GradientDrawable` |
| `egSelectionWash` | `(Context,EgSkin,Float) -> Drawable` | 管理态选中：不画勾选框，只罩一层 10% 强调色；默认圆角 24dp |
| `egRowBackground` | `(Context,EgSkin,Float) -> Drawable` | 极淡行底色；默认圆角 16dp |

**回调**：无。

**最小可运行示例**

```kotlin
row.background = egRowBackground(context, skin)
val dot = egDot(context, skin.accent)
card.foreground = egSelectionWash(context, skin)
addView(egDivider(context, skin, sideMarginDp = 18f))
```

**注意事项**
- Drawable 工厂复用同一 `GradientDrawable` 实例即可；主题切换后重新取一次。
- 选中罩层是前景（`foreground`），不是背景，别盖在文字上面导致点击态不清。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`dot()` / `ovalBackground()` / `selectionWash()` / `rowBg()` / `divider()`，原文件第 5837、5841、6036、6017、6048 行起）。

---

## 四、行与组

### 4.1 EgRow

**一句话定位**
设置行长条：左侧状态点 + 标题（可带副标题）+ 右侧状态文字。固定 52dp 高，整卡所有行等高——有没有状态点、有没有副标题都不改变外框。

**完整构造签名**

```kotlin
open class EgRow @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    subtitle: String? = null
) : LinearLayout(context) {

    var skin: EgSkin
    val trailingView: TextView
    var title: CharSequence
    var subtitle: CharSequence?
    var trailing: CharSequence
    var dotVisible: Boolean

    fun setDotColor(color: Int)
    fun setTrailing(text: CharSequence, color: Int)

    protected open fun onSkinChanged()
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | 构造传入 | 皮肤；赋值触发 `refreshColors()` 重刷颜色（不重建视图，避免丢焦点），随后调用 `onSkinChanged()` | 换肤 |
| `onSkinChanged()` | `() -> Unit`（`protected open`） | 空实现 | 换肤钩子：子类若内嵌了别的控件（如 `EgToggleRow` 里的小开关），在这里把子控件也刷一遍 | 仅子类覆写 |
| `title` | `CharSequence` | `""` | 标题文字；改后同步 `contentDescription` | 换标题 |
| `subtitle` | `CharSequence?` | `null` | 副标题；空串等价隐藏 | 显隐副标题 |
| `trailing` | `CharSequence` | `""` | 右侧文字；空串隐藏 | 显隐右侧状态 |
| `dotVisible` | `Boolean` | `true` | 是否显示左侧状态点；false 不占位 | 显隐状态点 |
| `trailingView` | `TextView` | — | 右侧状态 / 动作文字（只读暴露，便于精细样式） | — |
| `setDotColor(color)` | `(Int) -> Unit` | — | 改状态点颜色（启用=强调色，未启用=灰） | 换点色 |
| `setTrailing(text, color)` | `(CharSequence,Int) -> Unit` | — | 改右侧文字与其颜色，一步到位 | 换右侧文案与色 |

**回调**：无内置回调；点击走 `setOnClickListener`，长按走 `setOnLongClickListener`。

**最小可运行示例**

```kotlin
val row = EgRow(context, skin, "Wi-Fi", "已连接 EG-5G").apply {
    setDotColor(skin.accent)
    setTrailing("已开启", skin.accent)
    setOnClickListener { /* 跳转 */ }
}
```

**注意事项**
- 行高固定 52dp，标题单行省略，副标题单行省略；不要在内部塞第二行主标题。
- 状态点初始 8dp；`setDotColor` 用 99dp 圆角把圆点兜住。
- 主题切换后父类会重刷颜色，子类覆写 `refreshColors()` 时先调 `super`。
- 子类如果有内嵌控件，**优先覆写 `onSkinChanged()` 而不是重写 `skin` 的 setter**（Kotlin 里父类属性 setter 不能只覆写一半），而且 `refreshColors()` 不一定会刷到子控件的内部状态。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`settingsActionRow()` 第 5869–5914 行 + `toggleSettingRow()` 的行结构第 5716–5766 行）。

---

### 4.2 EgToggleRow

**一句话定位**
开关行：整条点击 / 长按都能切，右侧写“已开启 / 未开启”；可选再挂一个小开关。

**完整构造签名**

```kotlin
class EgToggleRow @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    checked: Boolean = false,
    subtitle: String? = null,
    private val withSwitch: Boolean = false
) : EgRow(context, skin, title, subtitle) {

    var checked: Boolean
        private set
    var onChanged: ((Boolean) -> Unit)? = null

    fun setCheckedSilently(value: Boolean)
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `checked` | `Boolean` | 构造 `checked`（`private set`） | 当前开关状态 | 只读；外部用 `setCheckedSilently` 或点击切换 |
| `withSwitch` | `Boolean`（构造参数，`private val`） | `false` | true 时右侧再挂一个 `EgToggle`；默认 false，只靠状态点和文字表达 | 构造后不可改 |
| `onChanged` | `((Boolean) -> Unit)?` | `null` | 状态变化回调，传切换后的真实值 | — |
| `setCheckedSilently(value)` | `(Boolean) -> Unit` | — | 从外部同步状态，**不回调** `onChanged` | 静默同步 |
| `onSkinChanged()` | `() -> Unit`（覆写） | — | 父类换肤钩子；覆写后把 `skin` 透传给内嵌 `EgToggle`，所以**原地换肤时开关配色会跟着变** | 自动 |

**回调**：`onChanged(Boolean)` 在整条点击、长按、或内置 `EgToggle` 切换后触发；传的是新状态。长按会先触发 `LONG_PRESS` 触感反馈再切换。

**最小可运行示例**

```kotlin
val row = EgToggleRow(context, skin, "后台运行", checked = true, withSwitch = true).apply {
    onChanged = { enabled -> store.setBackgroundEnabled(enabled) }
}
```

**注意事项**
- 整条点击和长按都会切换；若只需点击，子类覆写长按行为。
- `withSwitch` 为构造期决定，运行期想加 / 去开关需重建行。
- 状态点颜色、右侧文字在 `applyState` 里成对刷新，不要手动改 `trailingView`。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`toggleSettingRow()` 第 5716–5766 行），内置开关来自 `themedSwitch()` 第 5705–5709 行。

---

### 4.3 EgChildRow

**一句话定位**
组内子条：左侧状态点 + 两行文字（主 + “→ 目标”）+ 右侧动作。和 52dp 的 `EgRow` 是两种东西：子条表达“一条记录”，行表达“一个设置项”；最小高度 72dp，允许标题折行。

**完整构造签名**

```kotlin
open class EgChildRow @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    subtitle: String? = null
) : LinearLayout(context) {

    var skin: EgSkin
    val titleView: TextView
    val subtitleView: TextView
    val actionView: TextView
    var title: CharSequence
    var subtitle: CharSequence?

    fun setDotColor(color: Int)
    fun setAction(text: CharSequence, color: Int, onClick: (() -> Unit)? = null)
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | 构造传入 | 皮肤；赋值 `refreshColors()` | 换肤 |
| `title` | `CharSequence` | `""` | 主标题（15sp 加粗） | 换主文案 |
| `subtitle` | `CharSequence?` | `null` | 副标题（12.5sp）；空串隐藏 | 显隐副文案 |
| `titleView` / `subtitleView` / `actionView` | `TextView` | — | 三个内部文本视图（只读暴露） | — |
| `setDotColor(color)` | `(Int) -> Unit` | — | 状态点颜色 | 换点色 |
| `setAction(text, color, onClick)` | `(CharSequence,Int,(() -> Unit)?) -> Unit` | `onClick=null` | 右侧动作文字 + 颜色 + 点击；空文字隐藏 | 换动作 |

**回调**：`setAction` 的 `onClick` 绑在 `actionView` 上；条身点击 / 长按 / 左滑由外层 `EgSwipeRow` 或业务自己接。

**最小可运行示例**

```kotlin
val child = EgChildRow(context, skin, "微信", "→ 打开最近聊天").apply {
    setDotColor(skin.accent)
    setAction("触发", skin.accent) { triggerRule() }
}
```

**注意事项**
- 最小高度 72dp，内边距 18/10/16/10；动作按钮本身可点，注意别和条身手势冲突。
- 副标题默认单行省略；需要两行请自行改 `subtitleView.maxLines`。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`ruleChildCard()` 的行结构第 4894–4939 行）。

---

### 4.4 EgSectionLabel

**一句话定位**
卡片内小标题：11.5sp、加字距、灰色，用来切分卡片里的段落。

**完整构造签名**

```kotlin
class EgSectionLabel @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    text: String = ""
) : TextView(context)
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 |
| --- | --- | --- | --- |
| `text`（继承自 TextView） | `CharSequence` | 构造 `text` | 段落标题文字 |
| 颜色 | — | `skin.soft` | 加字距 0.12；上边距 13dp、下边距 5dp |

**回调**：无。

**最小可运行示例**

```kotlin
EgSectionLabel(context, skin, "快捷方式")
```

**注意事项**：颜色随构造传入的 `skin`；换肤后重建或自行赋值 `setTextColor`。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`sectionLabel()` 第 5829 行起；原 `groupLabel()` 第 3945 行近似）。

---

### 4.5 EgGroupRow

**一句话定位**
组头长条内容：状态点 + 标题 + 右侧提示（“展开 / 收起”）。抽成独立类是因为三条页面原本各写一遍，字号、间距、点击区都不一致。

**完整构造签名**

```kotlin
class EgGroupRow @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    hint: String = "展开"
) : LinearLayout(context) {

    var skin: EgSkin
    val hintView: TextView
    var title: CharSequence
    var hint: CharSequence

    fun setDotColor(color: Int)
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | 构造传入 | 皮肤；赋值 `refresh()` | 换肤 |
| `title` | `CharSequence` | `""` | 组标题（16sp 加粗） | 换标题 |
| `hint` | `CharSequence` | `"展开"` | 右侧提示文字；空串隐藏 | 换“展开/收起”文案 |
| `hintView` | `TextView` | — | 右侧提示视图（只读暴露） | — |
| `setDotColor(color)` | `(Int) -> Unit` | — | 状态点颜色：组内有启用项就是强调色，否则灰 | 换点色 |

**回调**：无内置；点击 / 长按由外层 `EgSplitGroup` 或业务绑定。

**最小可运行示例**

```kotlin
val header = EgGroupRow(context, skin, "微信规则", hint = "展开").apply {
    setDotColor(skin.accent)
}
splitGroup.setHeader(header)
```

**注意事项**：最小高度 70dp，内边距 18/14/16/14；提示文字用强调色加粗。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`groupHeader()` 第 4988–5025 行）。

---

### 4.6 EgSplitGroup

**一句话定位**
一条会“从中间裂开”的组条。收起态只显示一条 70dp 高的玻璃组头；`expand()` 时组头淡出、高度收为 0，子卡各自作为独立玻璃卡向下铺开；`collapse()` 反着来。展开后不再保留组头，也不留展开/收起按钮。

**完整构造签名**

```kotlin
class EgSplitGroup @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    initialOpen: Boolean = false,
    private val headerHeightDp: Float = EgDimens.GROUP_HEADER_HEIGHT_DP
) : LinearLayout(context) {

    var skin: EgSkin
    val headerCard: EgGlassPanel
    val children: LinearLayout
    var isOpen: Boolean
        private set
    var onOpenChanged: ((Boolean) -> Unit)? = null
    val isAnimating: Boolean

    fun setHeader(view: View)
    @JvmOverloads
    fun addChild(view: View, gapDp: Float = EgDimens.ROW_GAP_DP)
    fun expand()
    fun collapse()
    fun toggle(open: Boolean, animate: Boolean = true)
    fun cancelAnimation()
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | 构造传入 | 皮肤；赋值同步给 `headerCard` | 换肤 |
| `headerCard` | `EgGlassPanel` | 内部创建 | 组头那块玻璃；要塞背景快照就设 `headerCard.backdrop` | — |
| `children` | `LinearLayout` | 内部创建，初始 GONE | 子卡容器：直接往里 `addView` 玻璃子卡 | — |
| `isOpen` | `Boolean` | `initialOpen`（`private set`） | 当前是否展开 | 只读 |
| `onOpenChanged` | `((Boolean) -> Unit)?` | `null` | 展开 / 收起完成（或开始）时回调真实状态 | — |
| `isAnimating` | `Boolean`（get） | — | 动画进行中；手上有动画时不要再触发第二次，否则高度打架 | — |
| `setHeader(view)` | `(View) -> Unit` | — | 设置组头内容；重复调用会替换 | 换组头 |
| `addChild(view, gapDp)` | `(View,Float) -> Unit` | `10f` | 往子容器加一条子卡，自动带底部间距（最后一条也会带，调用方自己决定） | 加子卡 |
| `expand()` | `() -> Unit` | — | 裂开：组头让位给子卡；已展开 / 动画中直接 return | — |
| `collapse()` | `() -> Unit` | — | 合上：子卡收回，组头长回来；已收起 / 动画中 return | — |
| `toggle(open, animate)` | `(Boolean,Boolean) -> Unit` | `animate=true` | 立即展开 / 收起；`animate=false` 不带动画，页面重建时用 | 同步展开态 |
| `cancelAnimation()` | `() -> Unit` | — | 打断进行中的动画（页面即将销毁 / 重建时调） | 清动画 |

**回调**：`onOpenChanged(Boolean)` 在 `expand()` / `collapse()` 开始时回调真实开闭状态；`toggle(open, animate=false)` 结束也会回调。

**最小可运行示例**

```kotlin
val group = EgSplitGroup(context, skin, initialOpen = false)
group.setHeader(EgGroupRow(context, skin, "微信规则"))
list.forEachIndexed { _, item ->
    group.addChild(EgGlassPanel(context, EgRadii.GROUP_DP).apply { addView(itemRow) })
}
group.onOpenChanged = { open -> rememberGroupOpen(key, open) }
```

**注意事项**
- **展开状态要记在页面字段里**：`initialOpen` 只在构造时生效；页面重建 / 数据刷新后用 `toggle(saved, animate=false)` 恢复，否则子项启停后整页重建会把组条收回。
- 子卡自己负责点击 / 长按，长条不提供滑动编辑；一条长条的层级只在“组”这一层。
- 动画中重复点组头会被 `isAnimating` 挡掉，不要在 `onOpenChanged` 里反向再调 `expand/collapse`。

**来源标注**：抽取自 AppReplacer 的 `SplitGroupView.kt`（整类）+ `HomeActivity.kt` 的 `applyGroupOpen()` 第 5031–5097 行、`ruleGroupCard()` 第 4818–4876 行。

---

### 4.7 EgSwipeRow

**一句话定位**
一条“左滑编辑”的手势壳：轻点 → 点按；长按 460ms → 只切换这一条；左滑过 36dp 松手 → 进编辑；右滑什么都不做、也不触发点击。不提供删除手势（删除是危险操作，只该出现在明确管理态）。

**完整构造签名**

```kotlin
class EgSwipeRow(context: Context) : FrameLayout(context) {

    var skin: EgSkin = EgSkin.of(false)
    var onTap: (() -> Unit)? = null
    var onLongPress: (() -> Unit)? = null
    var onEdit: (() -> Unit)? = null
    var editHintText: CharSequence = "编辑"
    var maxDragDp: Float = EgDimens.SWIPE_MAX_DP
    var commitDp: Float = EgDimens.SWIPE_COMMIT_DP

    fun bind(card: View)
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | `EgSkin.of(false)` | 皮肤；赋值把提示文字刷成强调色 | 换肤 |
| `onTap` | `(() -> Unit)?` | `null` | 轻点回调（未触发长按 / 拖动） | — |
| `onLongPress` | `(() -> Unit)?` | `null` | 长按 460ms 回调，只切换这一条，不动整组 | — |
| `onEdit` | `(() -> Unit)?` | `null` | 左滑松手且超过 `commitDp` 后触发 | — |
| `editHintText` | `CharSequence` | `"编辑"` | 左滑时从右侧浮现的提示文字 | 换提示文案 |
| `maxDragDp` | `Float` | `78f` | 左滑最大位移（dp） | 限制拖距 |
| `commitDp` | `Float` | `36f` | 松手判定的左滑阈值（dp） | 改“要编辑”的手感 |
| `bind(card)` | `(View) -> Unit` | — | 绑定被拖动的那张卡；重复调用替换旧卡 | 换被壳住的视图 |

**回调**：`onTap` 走 `performClick()`；`onLongPress` 走 `performLongClick()`（带触感）；`onEdit` 在 `ACTION_UP` 判定为超过阈值后触发。三者互斥：拖动后不再触发点击，长按后不再触发轻点。

**最小可运行示例**

```kotlin
val swipe = EgSwipeRow(context).apply {
    skin = skin
    editHintText = "编辑"
    onTap = { group.collapse() }
    onLongPress = { toggleItem(item) }
    onEdit = { openEditor(item) }
    bind(cardView)
}
```

**注意事项**
- 横向判定阈值：`abs(dx) > slop` 且 `abs(dx) > abs(dy) * 1.25f`，竖直滚动不会被截走。
- 右滑不承载动作，卡片 `translationX` 恒为 0，提示文字 alpha 0。
- 回弹 150ms；`bind` 前卡片先作为普通子视图，绑定时会从旧父容器移除再加入。

**来源标注**：抽取自 AppReplacer 的 `SwipeEditRow.kt`。

---

## 五、导航与过场

### 5.1 EgDock

**一句话定位**
底部悬浮导航：一条三格玻璃胶囊 + 右侧一颗星芒球。点格子切页；按住横向拖镜片跟手鼓起，松手吸附最近一格；点球触发主卡；长按球 520ms 胶囊被吸进球里，再吐出管理条；球可隐藏，胶囊随之右移居中。

**完整构造签名**

```kotlin
class EgDock(context: Context) : View(context) {

    var skin: EgSkin = EgSkin.of(true)
    var labels: List<String> = listOf("规则", "标记", "设置")
    var manageLabels: List<String> = listOf("全选", "取消选择", "删除")
    var index: Int = 0
    var manage: Boolean = false
    var ballHidden: Boolean = false
    var backdrop: Bitmap? = null

    var onSelect: ((Int) -> Unit)? = null
    var onBallTap: (() -> Unit)? = null
    var onManageToggle: ((Boolean) -> Unit)? = null
    var onManageAction: ((Int) -> Unit)? = null

    @JvmOverloads
    fun moveBarTo(centered: Boolean, duration: Long = 380L)
    @JvmOverloads
    fun revealBar(duration: Long = EgDurations.DOCK_SUCK_OUT_MS)
    fun resetBar()
    @JvmOverloads
    fun setManageAnimated(on: Boolean, notify: Boolean = true)
    fun ballCenterOnScreen(): PointF
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | `EgSkin.of(true)` | 皮肤；赋值清透镜缓存并 invalidate | 换肤 |
| `labels` | `List<String>` | `["规则","标记","设置"]` | 普通导航格子文字 | 换导航项 |
| `manageLabels` | `List<String>` | `["全选","取消选择","删除"]` | 长按球后管理条格子文字 | 换管理动作 |
| `index` | `Int` | `0` | 当前选中格；赋值带 260ms 镜片滑动 | 切选中格 |
| `manage` | `Boolean` | `false` | 是否处于管理条状态；true 时不画跟手镜片 | 切管理态 |
| `ballHidden` | `Boolean` | `false` | 隐藏星芒球（打开卡片时）；胶囊右移居中，球 220ms 淡出 | 藏球 / 露球 |
| `backdrop` | `Bitmap?` | `null` | 整屏模糊快照；Dock 自己裁块，**不要传已经裁好的** | 换背景 |
| `onSelect` | `((Int) -> Unit)?` | `null` | 普通态点格 / 松手吸附后回调格号 | — |
| `onBallTap` | `(() -> Unit)?` | `null` | 短按星芒球回调 | — |
| `onManageToggle` | `((Boolean) -> Unit)?` | `null` | 管理态切换回调，**传当前真实状态**；调用方只同步，不要自己取反（动画回调会把状态翻回去） | — |
| `onManageAction` | `((Int) -> Unit)?` | `null` | 管理条某一格被点，回调格号 | — |
| `moveBarTo(centered, duration)` | `(Boolean,Long) -> Unit` | `380L` | 只移动胶囊不动球；点开卡片、球隐藏时胶囊滑到正中 | 居中 / 归位 |
| `revealBar(duration)` | `(Long) -> Unit` | `620ms` | 从球里把胶囊吐出来；管理条靠这个换内容 | 吐出胶囊 |
| `resetBar()` | `() -> Unit` | — | 卡片被中途关掉时，把吃到一半的胶囊放回来（260ms） | 反悔放回 |
| `setManageAnimated(on, notify)` | `(Boolean,Boolean) -> Unit` | `notify=true` | 吞进去 → 换内容 → 吐出来；球始终原大小；`notify=false` 不发 `onManageToggle` | 切管理条 |
| `ballCenterOnScreen()` | `() -> PointF` | — | 星芒球的屏幕坐标中心，用来让卡片“从球里长出来” | 取锚点 |

**回调**：`onSelect(i)` / `onManageAction(i)` 回调格号；`onBallTap()` 无参；`onManageToggle(on)` 回调真实管理态。吸入中途松手会反悔，胶囊放回，不触发最终态回调。

**最小可运行示例**

```kotlin
val dock = EgDock(context).apply {
    skin = EgTheme.skin(context)
    labels = listOf("规则", "标记", "设置")
    onSelect = { i -> showPage(i) }
    onBallTap = { openTopCard() }
}
```

**注意事项**
- 命中测试必须横向在胶囊内、纵向在条高内；点两侧空白或底部留白返回 -1，不该切页（几何见 `EgDockGeometry`）。
- 拖动 / 吸入过程中主动退回渐变绘制，避免每帧重编着色器；静止时才用 AGSL 透镜（**只用于胶囊条**）。
- 管理栏是三个动作按钮，不出现跟手滑动的选择框。
- 长按判定 520ms，比普通长按宽松；`suck` 进行中不接第二次手势。
- **星芒球外观与 `EgStarGlassButton` 同源**：`drawBall` 直接调 `EgStarGlass.draw(..., size = DOCK_BALL_DP, dropShadow = false)`（冷灰透明玻璃球 + 暖白 → 银灰四芒星），不再给球单独裁 AGSL 背景透镜。
- **星芒球按压**与按钮共用 `EgStarPressState`：按住球 → 球 0.93 / 星 1.08 / 暗层 16%（弹簧，松手回弹）；点球成立 → `firePulse()` 星芒弹一下再回调 `onBallTap`；滑出球 / 长按进管理态 / 取消 → 松开按压不回弹脉冲。帧循环同样走 `Choreographer`，`onDetachedFromWindow` 移除回调。
- **管理态 tint 不变**：`manage = true` 时星芒 `glyphTint = skin.accent`（中心提亮 → 强调色 → 压暗）；胶囊镜片的强调 / 选中逻辑也原样保留。

**来源标注**：抽取自 AppReplacer 的 `DockView.kt`；星芒球绘制已替换为 `EgStarGlass`（与 `EgStarGlassButton` 同一套），按压弹簧与 `EgStarGlassButton` 共用 `EgStarPressState`。

---

### 5.2 EgDockGeometry（补充）

**一句话定位**
Dock 的纯几何计算：胶囊多宽、每格多宽、手指落在哪格、镜片该在哪。抽出来因为最容易出错，且全是不带 Android 的浮点运算，可直接单测。

**完整构造签名**

```kotlin
class EgDockGeometry(
    val stageWidth: Float,
    val sideMargin: Float = 22f,
    val ballDiameter: Float = 62f,
    val gap: Float = 12f,
    val itemCount: Int = 3,
    val centered: Boolean = false
) {
    val barWidth: Float
    val centerShiftPx: Float
    val barLeft: Float
    val barRight: Float
    val itemWidth: Float
    val ballLeft: Float

    fun cellAt(x: Float, y: Float, barHeight: Float): Int
    fun lensFractionAt(x: Float): Float
    fun hitBall(x: Float, y: Float, ballHeight: Float, slop: Float = 4f): Boolean
}
```

**属性与方法表**

| 成员 | 类型 | 含义 |
| --- | --- | --- |
| `barWidth` | `Float`（get） | 胶囊宽度：总宽减两侧边距、球、间隙，下限 0 |
| `centerShiftPx` | `Float`（get） | 居中位移量；`centered=false` 时为 0 |
| `barLeft` / `barRight` | `Float`（get） | 胶囊左 / 右边界（随居中位移走） |
| `itemWidth` | `Float`（get） | 每格宽度；`itemCount<=0` 为 0 |
| `ballLeft` | `Float`（get） | 球的左边界 |
| `cellAt(x,y,barHeight)` | `(Float,Float,Float) -> Int` | 命中测试：纵向超条高、横向出胶囊返回 -1；否则走 `EgMath.cellAt`（floor） |
| `lensFractionAt(x)` | `(Float) -> Float` | 手指坐标 → 镜片位置 0..itemCount-1 |
| `hitBall(x,y,ballHeight,slop)` | `(Float,Float,Float,Float) -> Boolean` | 手指是否落在星芒球上，`slop` 给一点容错（默认 4px） |

**回调**：无。

**最小可运行示例**

```kotlin
val g = EgDockGeometry(stageWidth = width.toFloat(), itemCount = labels.size)
val cell = g.cellAt(e.x, e.y, barH)          // -1 表示不该切页
```

**注意事项**
- 格子中心在边界坐标的 `i+0.5`，按下取格必须 floor 不能 round。
- 胶囊右移居中后，命中判定必须跟着位移走，否则点的位置和看到的格子错开。
- 胶囊两侧空白、底部留白都不该被 `coerceIn` 归到首格 / 末格。

**来源标注**：重写抽象（原私有几何在 `DockView.kt` 第 191–235 行）。

---

### 5.3 EgMorphView

**一句话定位**
球 → 卡片 / 卡片 → 球的全屏过场层。单独铺一层是因为画在 Dock 里会被底栏 86dp 高度裁掉，看起来像“先消失、再蹦出一张卡”；这一层铺最上面，才能真正从球本身膨胀出来。

**完整构造签名**

```kotlin
class EgMorphView(context: Context) : View(context) {

    var skin: EgSkin = EgSkin.of(true)

    fun expand(
        fromRect: RectF,
        toRect: RectF,
        fromRadiusPx: Float,
        toRadiusPx: Float,
        backdropBitmap: Bitmap?,
        onDone: () -> Unit
    )

    fun cancel()
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | `EgSkin.of(true)` | 皮肤；赋值 invalidate | 换过场配色 |
| `expand(fromRect,toRect,fromRadiusPx,toRadiusPx,backdropBitmap,onDone)` | 见签名 | — | 开始一次过场；`fromRect` 起点矩形（一般球外接方框，屏幕坐标），`toRect` 终点矩形（卡片最终位置） | 播 460ms 过场 |
| `cancel()` | `() -> Unit` | — | 打断当前过场，**不回调 onDone**；调用方可安全连着开下一张 | 中止 |

**回调**：`onDone()` 只在动画完整播完后回调；被 `cancel()` 打断不回调。

**最小可运行示例**

```kotlin
morph.expand(ballRect, cardRect, ballR, cardR, backdrop) {
    card.visibility = VISIBLE
}
// 切页 / 关闭时：
morph.cancel()
```

**注意事项**
- 只在 `0 < progress < 1` 时绘制，结束即 GONE，不吃触摸、不参与合成（`isClickable=false`，无障碍标记 NO）。
- 影子在后段才出现（t > 0.25），前段像个圆球。
- 框架牌堆默认走真实卡片的属性动画；这一层留给自定义过场用。

**来源标注**：抽取自 AppReplacer 的 `MorphView.kt`。

---

## 六、牌堆

### 6.1 EgCardDeck

**一句话定位**
牌堆：全屏容器，铺在页面之上、Dock 之下。往里 `push` 卡片：第一张从星芒球位置长出来；之后的卡从后层升上来；前卡可横着拖走（左 = 下一张，右 = 翻回上一张），松手按速度 + 位移吸附；点空白把整副牌收回球里，再点球 `restore()`。

**完整构造签名**

```kotlin
class EgCardDeck(context: Context) : FrameLayout(context) {

    var skin: EgSkin = EgSkin.of(true)
    var backdrop: Bitmap? = null
    var anchorProvider: (() -> PointF?)? = null
    var onEmpty: (() -> Unit)? = null
    var onCountChanged: ((Int) -> Unit)? = null
    var maxCardWidthDp: Float = 420f
    var cardHeightReserveDp: Float = 190f
    var cardAspect: Float = 1285f / 1660f
    var swipeLocked: Boolean = false

    val cards: List<View>
    val isShowing: Boolean
    val isCollapsed: Boolean

    fun cardSize(): Pair<Int, Int>
    fun refreshBackdrops(full: Bitmap? = backdrop)
    @JvmOverloads
    fun push(body: View, footer: View? = null, scrollBody: Boolean = true): EgGlassPanel
    fun closeTop()
    fun closeAll()
    fun collapseAll()
    fun restore()
    fun lockDeckWhileTouching(vararg targets: View)
    fun restack(animate: Boolean)
    fun anchorRect(radiusPx: Float): RectF
    fun topCardRect(): RectF?
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | `EgSkin.of(true)` | 皮肤；赋值同步舞台压暗色与各卡皮肤 | 换肤 |
| `backdrop` | `Bitmap?` | `null` | 当前页面整页模糊快照；设置后 `push` 时给每张卡裁块 | 换背景 |
| `anchorProvider` | `(() -> PointF?)?` | `null` | 卡片从哪儿长出来 / 收回到哪儿；一般返回 `dock.ballCenterOnScreen()` | 改成长锚点 |
| `onEmpty` | `(() -> Unit)?` | `null` | 牌堆被关闭干净时回调（球该重新露出来） | — |
| `onCountChanged` | `((Int) -> Unit)?` | `null` | 卡片数量变化，回调新数量 | — |
| `maxCardWidthDp` | `Float` | `420f` | 卡片最大宽度（dp） | 限宽 |
| `cardHeightReserveDp` | `Float` | `190f` | 留给上下的余量（dp） | 改高度推算 |
| `cardAspect` | `Float` | `1285f/1660f` | 卡片宽高比；所有卡同尺寸，牌堆才不会一张高一张矮 | 改卡形 |
| `swipeLocked` | `Boolean` | `false` | 横向滚动控件按下时临时锁住牌堆，避免拖类型条把整张卡拖走 | 锁 / 解 |
| `cards` | `List<View>`（get） | — | 当前牌堆里的卡（从底到顶） | 只读 |
| `isShowing` | `Boolean`（get） | — | 牌堆可见（未收进球里） | 只读 |
| `isCollapsed` | `Boolean`（get） | — | 牌堆已收进球里 | 只读 |
| `cardSize()` | `() -> Pair<Int,Int>` | — | 卡片尺寸：`width = min(89vw, maxCardWidth, (可用高度-reserve) * aspect)`，高度按 `cardAspect` 反推 | — |
| `refreshBackdrops(full)` | `(Bitmap?) -> Unit` | `backdrop` | 换页后把舞台背景与所有卡玻璃底刷新到新页面，否则卡里透出上一页内容 | 换背景 |
| `push(body, footer, scrollBody)` | `(View,View?,Boolean) -> EgGlassPanel` | `footer=null, scrollBody=true` | 推一张卡；`body` 正文（内部自己包 ScrollView），`footer` 底部悬浮按钮条，`scrollBody=false` 让头部固定、只有列表滚；返回刚推进的玻璃卡 | 入牌堆 |
| `closeTop()` | `() -> Unit` | — | 关闭最上面一张；只剩一张时走 `closeAll()` | 顶卡出堆 |
| `closeAll()` | `() -> Unit` | — | 整副牌关掉（真销毁，不是收进球）；清舞台并回调 `onEmpty` | 清空 |
| `collapseAll()` | `() -> Unit` | — | 点空白：所有卡缩回星芒球，球重新露出；卡片留着，可 `restore()` | 收起 |
| `restore()` | `() -> Unit` | — | 从球里把牌堆展开，卡片原样回来 | 展开 |
| `lockDeckWhileTouching(vararg targets)` | `(Array<out View>) -> Unit` | — | 让某个横向滚动控件按下时锁牌堆；返回 false，控件本身滚动 / 点击照常 | 绑锁 |
| `restack(animate)` | `(Boolean) -> Unit` | — | 重排：统一卡片尺寸，再按槽位重新落位 | 齐尺寸 / 复位 |
| `anchorRect(radiusPx)` | `(Float) -> RectF` | — | 把球外接方框转成 `EgMorphView.expand` 需要的起点矩形 | 供过场用 |
| `topCardRect()` | `() -> RectF?` | — | 顶卡的屏幕矩形；自定义过场用；空堆返回 null | 供过场用 |

**回调**：`onEmpty()` 无参；`onCountChanged(count)` 回调当前卡数。手势侧：左滑超过 0.24 位移（或甩速 > 900dp/s）翻下一张；右滑只在真有“上一张”可回时接管；松手不足阈值回位。

**最小可运行示例**

```kotlin
val deck = EgCardDeck(context).apply {
    anchorProvider = { dock.ballCenterOnScreen() }
    onEmpty = { dock.ballHidden = false }
}
val card = deck.push(body, footer = floatingBar)
deck.lockDeckWhileTouching(typeStrip)
```

**注意事项**
- 性能红线 1：拖动帧里**不要 `bringChildToFront`**，那会触发 requestLayout，30fps 都卡；层级只在卡片增删 / 换序时用 dirty 标志重排。
- 性能红线 2：拖动帧里不 cancel 卡片属性动画、不重建 Paint / Shader。
- 性能红线 3：玻璃背景一页只拍一次，所有卡共用；每张卡只裁自己那一块。
- 右滑只能翻回“刚刚被划走的卡”；框架内部只维护一级返回栈，多层导航栈需自行扩展（见 MIGRATION.md 第 4 节）。
- `push` 每次会清空返回栈；连续推入多张时第二张起从后层升起，不再从球长一遍。
- 舞台是一层压暗、模糊过的背景，避免卡片后面透出列表文字把牌堆边缘弄脏。

**来源标注**：重写抽象（原逻辑在 `HomeActivity.kt`：`ensureDeckStage()` 第 3985–4009 行、`pushCard()` 第 4011–4139 行、`DeckGesture` 第 4213–4336 行、`attachDeckLock()` 第 4349–4357 行、`renderDeck()` 第 4455–4543 行、`restackCards()` 第 4545–4567 行、`commitDeck()` 第 4569–4597 行、`settleDeck()` 第 4599–4657 行、`collapseAll()` 第 4660–4703 行、`restoreCards()` 第 4706–4735 行、`closeTop()` 第 4737 行起、`closeAll()` 第 4776 行起、`smartCardSize()` 第 3961–3978 行）。

---

### 6.2 EgCardHeader

**一句话定位**
卡片抬头：状态点 + 标题（可带副标题）+ 右上角关闭键。标题区右侧固定留 40dp 给关闭键，否则长标题会顶到那颗球。

**完整构造签名**

```kotlin
class EgCardHeader @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    subtitle: String? = null,
    onClose: (() -> Unit)? = null
) : FrameLayout(context) {

    var skin: EgSkin
    val titleView: TextView
    val subtitleView: TextView
    var title: CharSequence
    var subtitle: CharSequence?
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | 构造传入 | 皮肤；赋值刷标题 / 副标题 / 状态点 / 关闭键配色 | 换肤 |
| `title` | `CharSequence` | `""` | 卡片标题（17sp 加粗，单行省略） | 换标题 |
| `subtitle` | `CharSequence?` | `null` | 副标题（11.5sp，最多两行）；空串隐藏 | 显隐副文案 |
| `titleView` / `subtitleView` | `TextView` | — | 内部文本视图（只读暴露） | — |
| `onClose` | `(() -> Unit)?`（构造参数） | `null` | 关闭键点击回调；一般接 `deck.closeTop()` | 关卡 |

**回调**：关闭键 `EgCloseButton` 触发时转调 `onClose`。

**最小可运行示例**

```kotlin
val header = EgCardHeader(context, skin, "规则编辑", "微信 · 打开最近聊天") {
    deck.closeTop()
}
```

**注意事项**
- 关闭键固定 30×30dp，右上对齐；标题行右侧内边距 40dp。
- 状态点固定强调色 9dp；换肤时随 `skin` 一起刷。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`cardHeader()` 第 5796–5827 行）。

---

### 6.3 EgFloatingBar

**一句话定位**
卡片底部悬浮按钮条：靠右、药丸按钮、永远压在正文之上。放进 `EgCardDeck.push` 的 `footer` 参数里，正文会自动为它留出 76dp 空隙。

**完整构造签名**

```kotlin
class EgFloatingBar constructor(
    context: Context,
    skin: EgSkin
) : LinearLayout(context) {

    var skin: EgSkin

    fun addAccent(text: CharSequence, onClick: () -> Unit): EgAccentButton
    fun addGhost(text: CharSequence, onClick: () -> Unit): EgGhostButton
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | 构造传入 | 皮肤；赋值遍历已有按钮同步皮肤 | 换肤 |
| `addAccent(text, onClick)` | `(CharSequence,() -> Unit) -> EgAccentButton` | — | 加主按钮（透明玻璃底 + 强调色文字），返回按钮实例 | 加主操作 |
| `addGhost(text, onClick)` | `(CharSequence,() -> Unit) -> EgGhostButton` | — | 加次要按钮，返回按钮实例 | 加次操作 |

**回调**：按钮自身 `setOnClickListener` 由 `addAccent/addGhost` 内部绑定。

**最小可运行示例**

```kotlin
val bar = EgFloatingBar(context, skin).apply {
    addGhost("取消") { deck.closeTop() }
    addAccent("保存") { save() }
}
deck.push(body, footer = bar)
```

**注意事项**
- 布局横向、右对齐垂直居中；按钮左间距 10dp。
- 按钮加入后再改 `skin`，条会遍历子级同步给 `EgAccentButton` / `EgGhostButton`。
- 本类构造函数**没有 `@JvmOverloads`，`skin` 为必填**，没有默认皮肤。

**来源标注**：重写抽象（原 footer 行散落在 `HomeActivity.kt` 的 `confirmCard()` 第 5637–5652 行及各编辑卡底部按钮行）。

---

### 6.4 EgDeckPose / EgDeckPoseMath

**一句话定位**
牌堆里一张卡的位置与形态，以及“槽位 → 形态”的纯函数计算。纯函数结果，边界连续性可单测：slot=1 与 slot=2 两侧必须严丝合缝。

**完整构造签名**

```kotlin
data class EgDeckPose(
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val alpha: Float = 1f,
    val z: Float = 100f
)

object EgDeckPoseMath {
    const val LEAVE_RATIO: Float  // = EgGestures.DECK_LEAVE_RATIO

    fun pose(
        slot: Float,
        widthPx: Float,
        xStepPx: Float,
        yStepPx: Float,
        leavingRight: Boolean = false
    ): EgDeckPose
}
```

**属性与方法表**

| 成员 | 类型 | 含义 |
| --- | --- | --- |
| `EgDeckPose.x/y` | `Float` | 位移 px |
| `EgDeckPose.scale` | `Float` | 缩放 |
| `EgDeckPose.alpha` | `Float` | 透明度 |
| `EgDeckPose.z` | `Float` | 层级序 |
| `LEAVE_RATIO` | `Float` 常量 | 前卡被拖出画外时，位移是卡片宽度的多少倍（1.06） |
| `pose(slot,widthPx,xStepPx,yStepPx,leavingRight)` | `(Float,Float,Float,Float,Boolean) -> EgDeckPose` | 算槽位姿态；`slot` 相对前卡：-1..0 是前卡正在离场，0 前卡，1/2 后两层；`xStepPx` 层叠横向步长（dp(10)），`yStepPx` 纵向步长（dp(12) 绝对值），`leavingRight` 前卡往右离场 |

姿态规则（照参考稿 slotPosition 逐点抄，不要凭感觉改）：
- 前卡：0 / 0 / 0° / 1 / 1；
- 第二张：+10dp / -12dp / ×0.98 / α0.88；
- 第三张：+20dp / -24dp / ×0.96 / α0.72；
- 再往后统一回到前卡形态（已经看不见）；
- 槽位小于 0 表示前卡被横拖向左侧画外，反之用 `leavingRight`。

**回调**：无。

**最小可运行示例**

```kotlin
val pose: EgDeckPose = EgDeckPoseMath.pose(
    slot = 1f, widthPx = card.width.toFloat(),
    xStepPx = context.egDp(10f), yStepPx = context.egDp(12f)
)
```

**注意事项**
- 框架数据类**没有**原版 `DeckPose.rotationY` 字段（原 HomeActivity 第 4204–4211 行有 `rotationY`）；原生不再用大角度 rotateY，避免整张卡变梯形。
- 步长 px 由调用方用 `egDp` 换算传入，不要直接传 dp 数字。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`DeckPose` 数据类第 4204–4211 行、`deckPose()` 第 4396–4453 行）。

---

## 七、页面骨架

### 7.1 EgPage

**一句话定位**
一页内容：滚动容器 + 竖向内容列 + 页面抬头。只负责页面骨架：抬头是 32sp 大标题 + 右侧一行元信息（总数 / 已选），下面是自己 add 进来的玻璃卡；底部自动留 150dp，最后一条内容不会被 Dock 压住。

**完整构造签名**

```kotlin
class EgPage @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    meta: String = ""
) : ScrollView(context) {

    var skin: EgSkin
    val column: LinearLayout
    var topInsetPx: Int = 0
    var title: CharSequence
    var meta: CharSequence

    fun setHeader(title: CharSequence, meta: CharSequence = "")
    @JvmOverloads
    fun addCard(view: View, gapDp: Float = EgDimens.CARD_GAP_DP): View
    fun addSection(text: String, leftMarginDp: Float = EgDimens.PAGE_SIDE_DP)
    fun addGap(dp: Float)
    fun registerGlass(panel: EgGlassPanel)
    fun clearGlassRegistry()
    fun attachBackdrop(full: Bitmap?)
    fun captureBackdrop(): Bitmap?
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | 构造传入 | 皮肤；赋值换页面底色与标题 / 元信息色 | 换肤 |
| `column` | `LinearLayout` | 内部创建 | 竖向内容列，直接往里 `addView` 也行 | — |
| `topInsetPx` | `Int` | `0` | 顶部额外内边距（状态栏高度），由 `EgShell` 或页面自己设置 | 下移抬头 |
| `title` | `CharSequence` | `""` | 页面大标题 | 换标题 |
| `meta` | `CharSequence` | `""` | 右侧元信息；空串隐藏 | 换数量文案 |
| `setHeader(title, meta)` | `(CharSequence,CharSequence) -> Unit` | `meta=""` | 设置页面抬头；重复调用只改文字，不重建 | 换抬头 |
| `addCard(view, gapDp)` | `(View,Float) -> View` | `14f` | 加一张卡片，带底部间距；传入 `EgGlassPanel` 自动登记以便灌背景 | 加卡 |
| `addSection(text, leftMarginDp)` | `(String,Float) -> Unit` | `22f` | 加一个小标题段落 | 加分段 |
| `addGap(dp)` | `(Float) -> Unit` | — | 加一段竖直空白 | 加间距 |
| `registerGlass(panel)` | `(EgGlassPanel) -> Unit` | — | 登记一张玻璃卡，参与 `attachBackdrop` | 纳入背景灌入 |
| `clearGlassRegistry()` | `() -> Unit` | — | 清空登记表（整页重建前调，避免旧视图被持有） | 清登记 |
| `attachBackdrop(full)` | `(Bitmap?) -> Unit` | — | 把整页快照裁给每张已登记玻璃卡；传 null 不清（页面没准备好时别调） | 灌玻璃底 |
| `captureBackdrop()` | `() -> Bitmap?` | — | 拍这一页自己的快照；先把页面上玻璃卡 alpha 隐掉，避免把卡片内容拍进玻璃底 | 取背景 |

**回调**：无内置；点击 / 选择在子视图上绑定。

**最小可运行示例**

```kotlin
val page = EgPage(context, skin, "规则", "12 条 / 9 启用")
page.addCard(groupRow)
page.addCard(singleCard)
page.addSection("快捷方式")
```

**注意事项**
- 标题下不写描述——描述该进卡片，不该占页面。
- `attachBackdrop` 必须在布局完成后调用；坐标用页面自身尺寸换算，别用 displayMetrics。
- 整页重建前记得 `clearGlassRegistry()`，再 `addCard` 重新登记。
- ScrollView `isFillViewport=true`、`clipToPadding=false`、关闭 Overscroll。

**来源标注**：抽取自 AppReplacer 的 `HomeActivity.kt`（`pageShell()` 第 409–418 行、`header()` 第 424–446 行、`renderPageUnsafe()` 的页面装配第 337–397 行、`capturePageBackdrop()` 第 400–407 行）。

---

### 7.2 EgShell

**一句话定位**
整套骨架：页面 + 牌堆 + Dock 的一次性装配。层次自下而上：`content`（页面）→ `deck`（牌堆 / 舞台）→ `dock`（胶囊 + 星芒球）→ `morph`（过场层）。它负责三件容易写错的事：页只拍一次背景；切页不出现空白帧；球的隐现。

**完整构造签名**

```kotlin
class EgShell @JvmOverloads constructor(
    context: Context,
    skin: EgSkin = EgTheme.skin(context)
) : FrameLayout(context) {

    var skin: EgSkin
    val content: FrameLayout
    val deck: EgCardDeck
    val dock: EgDock
    val morph: EgMorphView

    var onBallTap: (() -> Unit)? = null
    var onPageChanged: ((Int) -> Unit)? = null
    var onDeckCountChanged: ((Int) -> Unit)? = null
    var topInsetPx: Int = 0
    val pageIndex: Int

    fun setPages(list: List<EgPage>)
    fun pageAt(i: Int): EgPage?
    @JvmOverloads
    fun showPage(i: Int, animate: Boolean = true)
    fun refreshCurrentPage(recreateOnSamePage: Boolean = false)
    fun refreshBackdrops()
    @JvmOverloads
    fun openCard(body: View, footer: View? = null, scrollBody: Boolean = true): EgGlassPanel
    fun collapseDeck()
    fun expandDeck()
    fun captureBackdrop(): Bitmap?
    fun dispose()
}
```

**属性与方法表**

| 成员 | 类型 | 默认值 | 含义 | 改了会怎样 |
| --- | --- | --- | --- | --- |
| `skin` | `EgSkin` | `EgTheme.skin(context)` | 皮肤；赋值下发到 dock / deck / morph / 所有页面 | 全局换肤 |
| `content` | `FrameLayout` | 内部创建 | 页面容器；切页动画只在这里发生 | — |
| `deck` | `EgCardDeck` | 内部创建 | 牌堆 | — |
| `dock` | `EgDock` | 内部创建 | 底部导航 | — |
| `morph` | `EgMorphView` | 内部创建 | 可选的球 → 卡过场层；牌堆自己已会做“从球长出来”的属性动画，这层留给自定义过场 | — |
| `onBallTap` | `(() -> Unit)?` | `null` | 点星芒球、且牌堆为空时回调——在这里 push 本页主卡 | — |
| `onPageChanged` | `((Int) -> Unit)?` | `null` | 切页完成回调 | — |
| `onDeckCountChanged` | `((Int) -> Unit)?` | `null` | 牌堆张数变化的**对外**通道（做角标、联动文案用） | — |
| `topInsetPx` | `Int` | `0` | 状态栏高度，页面抬头据此下移 | 全局下移 |
| `pageIndex` | `Int`（get） | `0` | 当前页序号 | 只读 |
| `setPages(list)` | `(List<EgPage>) -> Unit` | — | 设置页面列表；第一页立即显示 | 装配页面 |
| `pageAt(i)` | `(Int) -> EgPage?` | — | 取第 i 页，越界返回 null | 取页 |
| `showPage(i, animate)` | `(Int,Boolean) -> Unit` | `animate=true` | 切页；`animate=false` 用于首次进入或同页刷新 | 切页 |
| `refreshCurrentPage(recreateOnSamePage)` | `(Boolean) -> Unit` | `false` | 页面内容变了（开关、主题、数据刷新）但仍是同一页：直接刷新文字与背景；`true` 时整页重建 | 刷新 |
| `refreshBackdrops()` | `() -> Unit` | — | 立刻重拍一次背景（窗口尺寸变化后调） | 重拍背景 |
| `openCard(body, footer, scrollBody)` | `(View,View?,Boolean) -> EgGlassPanel` | `footer=null, scrollBody=true` | 打开一张卡：推进牌堆，同时把星芒球藏起来、胶囊居中；返回玻璃卡 | 开卡 |
| `collapseDeck()` | `() -> Unit` | — | 收起整副牌（卡片留着，可以再展开） | 收起 |
| `expandDeck()` | `() -> Unit` | — | 从球里重新展开牌堆 | 展开 |
| `captureBackdrop()` | `() -> Bitmap?` | — | 当前页面快照，给外部做自定义过场用 | 取快照 |
| `dispose()` | `() -> Unit` | — | 页面 / 浮层销毁前调，清掉排队的一次性任务、取消过场 | 释放 |

**回调**：`onBallTap()` 无参（牌堆空时）；`onPageChanged(i)` 回调页序号；`onDeckCountChanged(count)` 回调牌数。Dock 选中、牌堆空、数量变化在内部已接线：`deck.onEmpty` 露球复位，`deck.onCountChanged` 在归零时露球并顺带转发给 `onDeckCountChanged`，`dock.onSelect` 接 `showPage`。

> `EgShell` 内部占用了 `deck.onCountChanged`（球的显隐靠它）。**不要直接覆盖 `shell.deck.onCountChanged`**，否则球不会再消失；要拿牌数请用 `shell.onDeckCountChanged`。

**最小可运行示例**

```kotlin
val shell = EgShell(context)
shell.setPages(listOf(rulesPage, marksPage, settingsPage))
shell.dock.labels = listOf("规则", "标记", "设置")
shell.onBallTap = { shell.openCard(editorBody, footer = bar) }
setContentView(shell)
```

**注意事项**
- 切页后 280ms 拍一张页面快照，同时喂给 Dock 和所有玻璃卡，一屏十块玻璃也只有一次模糊成本。
- 切页动画：新页从侧边压进来、旧页只位移退出，不参与 alpha 动画，避免整页离屏图层掉帧。
- 球在卡片 `CARD_EXPAND_MS` 之后才淡出完，卡片就是从那个点长出来的；牌堆收起后球再出现。
- 业务页面销毁时务必调 `dispose()`，清 `EgAfterLayout` 排队任务。

**来源标注**：重写抽象（原逻辑在 `HomeActivity.kt`：`go()` 第 287–313 行、`renderPageUnsafe()` 第 337–397 行、`ballTapped()` 第 5658–5676 行、`ensurePageCard()` 第 5682–5702 行；舞台与牌堆细节见 `EgCardDeck` 来源标注）。

---

## 八、组件组合配方

### 配方 ① 一个设置页 = EgPage + 若干 EgRow

```kotlin
val page = EgPage(context, skin, "设置", "")

page.addCard(EgRow(context, skin, "网络权限", "已授予").apply {
    setDotColor(skin.accent)
    setTrailing("已开启", skin.accent)
    setOnClickListener { /* 跳转 */ }
})
page.addCard(EgToggleRow(context, skin, "后台运行", checked = true).apply {
    onChanged = { enabled -> store.setBackgroundEnabled(enabled) }
})
page.addCard(EgRow(context, skin, "清除缓存", "12.4 MB").apply {
    setTrailing("清理", skin.accent)
    setOnClickListener { clearCache() }
})
```

要点：页面只放抬头与卡片；每条设置是一条 `EgRow` / `EgToggleRow`，行高统一 52dp；间距交给 `addCard` 的 `gapDp`。

### 配方 ② 一条可分组的列表 = EgSplitGroup + EgGroupRow + EgChildRow 玻璃卡

```kotlin
val group = EgSplitGroup(context, skin, initialOpen = savedOpen)

group.setHeader(EgGroupRow(context, skin, "微信规则", hint = "展开").apply {
    setDotColor(skin.accent)
})

items.forEach { item ->
    val child = EgChildRow(context, skin, item.title, "→ ${item.target}").apply {
        setDotColor(if (item.enabled) skin.accent else skin.faint)
        setAction(if (item.enabled) "触发" else "禁用", skin.accent) { trigger(item) }
    }
    val card = EgGlassPanel(context, EgRadii.GROUP_DP, EgDimens.ROW_ELEVATION_DP).apply {
        addView(child)
    }
    group.addChild(card)
}

group.onOpenChanged = { open -> rememberGroupOpen(key, open) }
```

要点：组头用 `EgGroupRow`，子条是 `EgChildRow` 包一层 `EgGlassPanel`（24dp 圆角、2dp 阴影）；**展开态存进页面字段**，重建后用 `group.toggle(saved, animate = false)` 恢复；条身点击 / 长按 / 左滑按需外包 `EgSwipeRow`。

### 配方 ③ 一张编辑卡 = EgCardHeader + EgRow + EgFloatingBar 经 deck.push

```kotlin
val body = LinearLayout(context).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(context.egDpi(EgDimens.CARD_PADDING_DP), context.egDpi(EgDimens.CARD_HEADER_PADDING_DP),
        context.egDpi(EgDimens.CARD_PADDING_DP), 0)
    addView(EgCardHeader(context, skin, "规则编辑", "微信 · 打开最近聊天") { deck.closeTop() })
    addView(EgRow(context, skin, "触发条件", "前台最近 10 分钟"))
    addView(EgRow(context, skin, "目标动作", "打开最近聊天"))
}

val bar = EgFloatingBar(context, skin).apply {
    addGhost("取消") { deck.closeTop() }
    addAccent("保存") { saveRule() }
}

deck.push(body, footer = bar)
```

要点：`footer` 传 `EgFloatingBar` 后，正文自动预留 76dp；关闭键回调接 `deck.closeTop()`；搜索 / 筛选类卡片把 `scrollBody = false`，让头部固定、只有内部列表滚。

### 配方 ④ 整页骨架 = EgShell + 三页 + Dock

```kotlin
val shell = EgShell(context)

val rulesPage = EgPage(context, skin, "规则", rulesMeta())
val marksPage = EgPage(context, skin, "标记", marksMeta())
val settingsPage = EgPage(context, skin, "设置", "")
// ... 往各页 addCard

shell.setPages(listOf(rulesPage, marksPage, settingsPage))
shell.dock.labels = listOf("规则", "标记", "设置")
shell.onPageChanged = { i -> /* 刷新本页主卡 */ }
shell.onBallTap = { shell.openCard(buildEditorBody(), footer = buildBar()) }

shell.topInsetPx = statusBarHeight()
setContentView(shell)
```

要点：页面在 `setPages` 前组装好；Dock 标签、球点击、牌堆空回调由 `EgShell` 内部接线；换肤只需 `shell.skin = newSkin`；销毁前调 `shell.dispose()`。

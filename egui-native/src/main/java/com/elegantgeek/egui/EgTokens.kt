package com.elegantgeek.egui

/**
 * 全框架的尺寸 / 圆角 / 时长 / 字号唯一出处。
 *
 * 所有成分的构造函数默认值都从这里取，业务层要改风格只改这里（或用自己的常量显式覆盖），
 * 不要在组件里塞魔法数字。单位统一为：*_DP 为 dp，*_SP 为 sp，*_MS 为毫秒。
 */
object EgDimens {

    // ---- 页面 ----
    /** 页面左右安全边距。 */
    const val PAGE_SIDE_DP = 22f
    /** 页面底部留给悬浮 Dock 的空白，避免最后一条内容被 Dock 压住。 */
    const val PAGE_BOTTOM_DP = 150f
    /** 页面抬头距离顶部（状态栏之下）的留白。 */
    const val PAGE_HEADER_TOP_DP = 44f
    /** 卡片之间的竖直间距。 */
    const val CARD_GAP_DP = 14f
    /** 组内子条之间的竖直间距。 */
    const val ROW_GAP_DP = 10f

    // ---- 长条行 ----
    /** 设置行长条的固定高度。整卡所有行等高，有没有状态点都不改变外框。 */
    const val ROW_HEIGHT_DP = 52f
    /** 组头长条高度。 */
    const val GROUP_HEADER_HEIGHT_DP = 70f
    /** 组内子条（两行文字 + 右侧动作）的最小高度。 */
    const val CHILD_ROW_HEIGHT_DP = 72f
    /** 行内左侧状态点直径。 */
    const val DOT_SIZE_DP = 9f
    /** 行内左侧状态点与文字的间距。 */
    const val DOT_GAP_DP = 12f

    // ---- 玻璃卡 ----
    /** 大卡片默认阴影高度。 */
    const val CARD_ELEVATION_DP = 6f
    /** 组条 / 子条默认阴影高度。 */
    const val ROW_ELEVATION_DP = 2f

    // ---- Dock ----
    /** 底部胶囊条高度。 */
    const val DOCK_BAR_HEIGHT_DP = 62f
    /** 星芒球直径。 */
    const val DOCK_BALL_DP = 62f
    /** 胶囊与球之间的横向间隙。 */
    const val DOCK_GAP_DP = 12f
    /** Dock 左右安全边距。 */
    const val DOCK_SIDE_DP = 22f
    /** Dock 距离屏幕底部的留白。 */
    const val DOCK_BOTTOM_DP = 24f

    // ---- 星芒玻璃球（EgStarGlassButton / EgDock 球 / EgSparkle 共用） ----
    /** 星芒玻璃按钮默认边长。 */
    const val STAR_BUTTON_DP = 144f
    /** 星芒外接直径 / 控件边长（参考 runtime 的 0.615）：星芒不顶满球，四周留一圈玻璃。 */
    const val STAR_GLYPH_RATIO = 0.615f
    /** 球体半径 / 控件边长（参考 runtime 的 0.477）：四周留出落影的位置。 */
    const val STAR_BALL_RATIO = 0.477f
    /** 外缘描边宽度 / 控件边长（参考 runtime 的 0.010）。 */
    const val STAR_RIM_RATIO = 0.010f
    /** 外缘描边的最小宽度（dp）：小尺寸球按下限走，不让描边细到看不见。 */
    const val STAR_RIM_MIN_DP = 1.1f
    /**
     * 四芒星三次贝塞尔的控制系数 K（参考 runtime 的 0.275）。
     * 每段曲线从一根翼尖到下一根翼尖，两个控制点分别沿出发翼尖的轴线往里收 K × 外接半径。
     */
    const val STAR_BEZIER_K = 0.275f

    // ---- 卡片内部 ----
    /** 卡片正文内边距。 */
    const val CARD_PADDING_DP = 22f
    /** 卡片顶部标题区内边距。 */
    const val CARD_HEADER_PADDING_DP = 18f
    /** 卡片内小标题（段落分隔）的上边距。 */
    const val SECTION_LABEL_TOP_DP = 13f
    /** 卡片悬停底栏高度。 */
    const val CARD_FOOTER_HEIGHT_DP = 48f
    /** 正文为底栏预留的底部空隙，滚到末尾也不会钻到按钮底下。 */
    const val CARD_FOOTER_RESERVE_DP = 76f

    // ---- 滑动编辑 ----
    /** 左滑最大位移。 */
    const val SWIPE_MAX_DP = 78f
    /** 松手后判定为"要编辑"的左滑阈值。 */
    const val SWIPE_COMMIT_DP = 36f
    /** 左滑提示文字完全显形所需的位移。 */
    const val SWIPE_HINT_DP = 56f
}

/** 圆角。卡片 28，组条 24，行 16，胶囊按钮取高度一半。 */
object EgRadii {
    const val CARD_DP = 28f
    const val GROUP_DP = 24f
    const val ROW_DP = 16f
    const val PANEL_DP = 28f
    /** 药丸形：传 -1 给组件即表示"取高度一半"。 */
    const val PILL_DP = -1f
}

/** 动画时长。跟手感优先于观感，普通位移一律 240–300ms。 */
object EgDurations {
    const val PAGE_SWITCH_MS = 240L
    const val DECK_SETTLE_MS = 300L
    const val CARD_EXPAND_MS = 420L
    const val CARD_COLLAPSE_MS = 300L
    const val MORPH_MS = 460L
    const val DOCK_LENS_MS = 260L
    const val DOCK_SUCK_IN_MS = 440L
    const val DOCK_SUCK_OUT_MS = 620L
    const val DOCK_ABORT_MS = 260L
    const val DOCK_BALL_FADE_MS = 220L
    const val GROUP_SPLIT_OPEN_MS = 260L
    const val GROUP_SPLIT_CLOSE_MS = 240L
    const val SWIPE_RESET_MS = 150L
    const val TOGGLE_MS = 180L
    const val PRESS_DOWN_MS = 90L
    const val PRESS_UP_MS = 120L

    // ---- 星芒玻璃球按压（弹簧物理，不是"时长"，但同属交互节奏，集中放这里，别散落） ----
    /** 球体按压缩放倍率：按下时缩到 0.93，松手弹回 1。 */
    const val STAR_PRESS_SCALE = 0.93f
    /** 星芒按压缩放倍率：按下时放大到 1.08，和球体反向，形成"球缩星胀"的捏合感。 */
    const val STAR_PRESS_GLYPH_SCALE = 1.08f
    /** 按压暗层最大不透明度：按下时球内罩一层 16% 的黑。 */
    const val STAR_PRESS_DIM = 0.16f
    /** 禁用时整体透明度（45%）。 */
    const val STAR_DISABLED_ALPHA = 0.45f
    /** 球体缩放弹簧刚度（越小越软）。 */
    const val STAR_PRESS_STIFFNESS = 300f
    /** 球体缩放弹簧阻尼：阻尼比约 0.505，欠阻尼，松手有回弹。 */
    const val STAR_PRESS_DAMPING = 17.5f
    /** 星芒缩放弹簧刚度：比球体更硬，跟手更快。 */
    const val STAR_GLYPH_STIFFNESS = 460f
    /** 星芒缩放弹簧阻尼：阻尼比约 1.003，接近临界阻尼，不晃。 */
    const val STAR_GLYPH_DAMPING = 43f
    /** 按压暗层的一阶平滑时间常数（毫秒）：暗层不跟弹簧，直接指数逼近。 */
    const val STAR_DIM_TAU_MS = 55f
    /** 松手成功点击时星芒脉冲的衰减速率（每秒）。 */
    const val STAR_PULSE_DECAY_PER_S = 3.8f
    /** 松手脉冲对星芒尺寸的最大放大比例（pulse² 衰减）。 */
    const val STAR_PULSE_SCALE = 0.025f
}

/** 字体层级。字号是 sp，只有 DrawView 里的 Canvas 文本用 dp 换算后绘制。 */
object EgType {
    const val PAGE_TITLE_SP = 32f
    const val CARD_TITLE_SP = 17f
    const val GROUP_TITLE_SP = 16f
    const val ROW_TITLE_SP = 14.5f
    const val BODY_SP = 15f
    const val CAPTION_SP = 12.5f
    const val META_SP = 12f
    const val LABEL_SP = 11.5f
    const val SMALL_SP = 10.5f
    const val DOCK_LABEL_SP = 13.5f
}

/** 手势 / 命中判定的阈值。 */
object EgGestures {
    /** 长按判定时间。 */
    const val LONG_PRESS_MS = 460L
    /** Dock 球长按判定时间（比普通长按更宽松，避免误触）。 */
    const val DOCK_LONG_PRESS_MS = 520L
    /** 拖动离开页面时，卡片位移相对自身宽度的倍数。 */
    const val DECK_LEAVE_RATIO = 1.06f
}
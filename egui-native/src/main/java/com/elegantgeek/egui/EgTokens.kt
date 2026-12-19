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
    /** Dock 左右安全边距。 */
    const val DOCK_SIDE_DP = 22f
    /** Dock 距离屏幕底部的留白。 */
    const val DOCK_BOTTOM_DP = 24f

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
    const val GROUP_SPLIT_OPEN_MS = 260L
    const val GROUP_SPLIT_CLOSE_MS = 240L
    const val SWIPE_RESET_MS = 150L
    const val TOGGLE_MS = 180L
    const val PRESS_DOWN_MS = 90L
    const val PRESS_UP_MS = 120L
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
    /** 拖动离开页面时，卡片位移相对自身宽度的倍数。 */
    const val DECK_LEAVE_RATIO = 1.06f
}
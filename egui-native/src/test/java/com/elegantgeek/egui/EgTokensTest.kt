package com.elegantgeek.egui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * design token 的约束检查。
 * 这些断言不是"为了测试而测试"：它们锁死的是布局里最容易互相打架的几个数值关系，
 * 改 token 时如果破坏了层级关系，这里会先红。
 */
class EgTokensTest {

    @Test
    fun `行长条高矮关系正确`() {
        // 设置行是一条，组内子条是两行、所以比组头还高一点
        assertTrue(EgDimens.ROW_HEIGHT_DP < EgDimens.GROUP_HEADER_HEIGHT_DP)
        assertTrue(EgDimens.ROW_HEIGHT_DP < EgDimens.CHILD_ROW_HEIGHT_DP)
        assertTrue(EgDimens.CHILD_ROW_HEIGHT_DP - EgDimens.GROUP_HEADER_HEIGHT_DP < 8f)
    }

    @Test
    fun `页面底部留白足够避开 Dock`() {
        val dockTotal = EgDimens.DOCK_BAR_HEIGHT_DP + EgDimens.DOCK_BOTTOM_DP
        assertTrue(
            "页面底部留白必须大于 Dock 整体高度，否则最后一条会被压住",
            EgDimens.PAGE_BOTTOM_DP >= dockTotal
        )
    }

    @Test
    fun `卡片底栏预留容得下按钮`() {
        assertTrue(EgDimens.CARD_FOOTER_RESERVE_DP > EgDimens.CARD_FOOTER_HEIGHT_DP)
    }

    @Test
    fun `圆角从卡片到行逐级变小`() {
        assertTrue(EgRadii.CARD_DP > EgRadii.GROUP_DP)
        assertTrue(EgRadii.GROUP_DP > EgRadii.ROW_DP)
    }

    @Test
    fun `所有时长都是正数且量级合理`() {
        val all = listOf(
            EgDurations.PAGE_SWITCH_MS,
            EgDurations.DECK_SETTLE_MS,
            EgDurations.CARD_EXPAND_MS,
            EgDurations.CARD_COLLAPSE_MS,
            EgDurations.MORPH_MS,
            EgDurations.DOCK_LENS_MS,
            EgDurations.DOCK_SUCK_IN_MS,
            EgDurations.DOCK_SUCK_OUT_MS,
            EgDurations.DOCK_ABORT_MS,
            EgDurations.DOCK_BALL_FADE_MS,
            EgDurations.GROUP_SPLIT_OPEN_MS,
            EgDurations.GROUP_SPLIT_CLOSE_MS,
            EgDurations.SWIPE_RESET_MS,
            EgDurations.TOGGLE_MS,
            EgDurations.PRESS_DOWN_MS,
            EgDurations.PRESS_UP_MS
        )
        for (d in all) {
            assertTrue("时长必须为正: $d", d > 0)
            assertTrue("单段动画不应超过 700ms: $d", d <= 700)
        }
    }

    @Test
    fun `字号层级单调`() {
        assertTrue(EgType.PAGE_TITLE_SP > EgType.CARD_TITLE_SP)
        assertTrue(EgType.CARD_TITLE_SP > EgType.GROUP_TITLE_SP)
        assertTrue(EgType.GROUP_TITLE_SP > EgType.ROW_TITLE_SP)
        assertTrue(EgType.ROW_TITLE_SP > EgType.CAPTION_SP)
        assertTrue(EgType.CAPTION_SP > EgType.LABEL_SP)
        assertTrue(EgType.LABEL_SP > EgType.SMALL_SP)
    }

    @Test
    fun `滑动阈值关系正确`() {
        // 提示文字要比提交阈值更早显形，否则用户滑到一半什么都看不到
        assertTrue(EgDimens.SWIPE_HINT_DP > EgDimens.SWIPE_COMMIT_DP)
        assertTrue(EgDimens.SWIPE_MAX_DP > EgDimens.SWIPE_HINT_DP)
    }

    @Test
    fun `Dock 常量自洽`() {
        // 三格胶囊 + 球 + 间隙 + 两侧边距，在 360dp 窄屏上也要留得下
        val need = EgDimens.DOCK_SIDE_DP * 2 + EgDimens.DOCK_BALL_DP + EgDimens.DOCK_GAP_DP
        assertTrue("360dp 宽屏上胶囊至少要有 180dp", 360f - need >= 180f)
        assertEquals(62f, EgDimens.DOCK_BAR_HEIGHT_DP, 0f)
    }

    @Test
    fun `主题模式 fromKey 容错`() {
        assertEquals(EgThemeMode.LIGHT, EgThemeMode.fromKey("light"))
        assertEquals(EgThemeMode.DARK, EgThemeMode.fromKey("dark"))
        assertEquals(EgThemeMode.DARK, EgThemeMode.fromKey("night"))
        assertEquals(EgThemeMode.SYSTEM, EgThemeMode.fromKey("system"))
        assertEquals(EgThemeMode.SYSTEM, EgThemeMode.fromKey(null))
        assertEquals(EgThemeMode.SYSTEM, EgThemeMode.fromKey("???"))
    }

    @Test
    fun `星芒玻璃球 token 自洽`() {
        // 尺寸比例
        assertTrue(EgDimens.STAR_BUTTON_DP > EgDimens.DOCK_BALL_DP)
        assertTrue("星芒外接直径应小于控件边长的一半以上", EgDimens.STAR_GLYPH_RATIO in 0.4f..0.8f)
        assertTrue("球体直径必须小于控件边长（四周留落影）", EgDimens.STAR_BALL_RATIO * 2f < 1f)
        assertTrue(EgDimens.STAR_BALL_RATIO * 2f > 0.85f)
        assertTrue(EgDimens.STAR_RIM_RATIO > 0f)
        assertTrue(EgDimens.STAR_RIM_MIN_DP > 0f)
        assertTrue(EgDimens.STAR_BEZIER_K in 0.05f..0.6f)

        // 按压倍率：球缩小、星放大、暗层与禁用透明度都在 0..1
        assertTrue(EgDurations.STAR_PRESS_SCALE < 1f)
        assertTrue(EgDurations.STAR_PRESS_SCALE > 0.8f)
        assertTrue(EgDurations.STAR_PRESS_GLYPH_SCALE > 1f)
        assertTrue(EgDurations.STAR_PRESS_DIM > 0f && EgDurations.STAR_PRESS_DIM < 0.3f)
        assertTrue(EgDurations.STAR_DISABLED_ALPHA > 0f && EgDurations.STAR_DISABLED_ALPHA < 1f)
        assertTrue(EgDurations.STAR_DIM_TAU_MS > 0f)
        assertTrue(EgDurations.STAR_PULSE_DECAY_PER_S > 0f)
        assertTrue(EgDurations.STAR_PULSE_SCALE > 0f)

        // 弹簧：球体欠阻尼（回弹），星芒接近临界阻尼（不晃）
        val zetaOrb = EgDurations.STAR_PRESS_DAMPING / (2f * kotlin.math.sqrt(EgDurations.STAR_PRESS_STIFFNESS))
        val zetaGlyph = EgDurations.STAR_GLYPH_DAMPING / (2f * kotlin.math.sqrt(EgDurations.STAR_GLYPH_STIFFNESS))
        assertTrue("球体弹簧阻尼比应在 0.3..0.8（欠阻尼才会回弹）: $zetaOrb", zetaOrb in 0.3f..0.8f)
        assertTrue("星芒弹簧阻尼比应接近 1: $zetaGlyph", zetaGlyph in 0.95f..1.1f)
        assertTrue("星芒弹簧比球体弹簧硬（响应更快）",
            EgDurations.STAR_GLYPH_STIFFNESS > EgDurations.STAR_PRESS_STIFFNESS)
    }

    @Test
    fun `星芒比例按 0_615 与 0_477 锁死`() {
        assertEquals(0.615f, EgDimens.STAR_GLYPH_RATIO, 1e-4f)
        assertEquals(0.477f, EgDimens.STAR_BALL_RATIO, 1e-4f)
        assertEquals(0.275f, EgDimens.STAR_BEZIER_K, 1e-4f)
        assertEquals(0.93f, EgDurations.STAR_PRESS_SCALE, 1e-4f)
        assertEquals(1.08f, EgDurations.STAR_PRESS_GLYPH_SCALE, 1e-4f)
        assertEquals(0.16f, EgDurations.STAR_PRESS_DIM, 1e-4f)
        assertEquals(0.45f, EgDurations.STAR_DISABLED_ALPHA, 1e-4f)
    }
}

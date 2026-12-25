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
        // 三格胶囊 + 两侧边距，在 360dp 窄屏上也要留得下
        val need = EgDimens.DOCK_SIDE_DP * 2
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
}

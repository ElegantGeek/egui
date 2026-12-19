// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgDeckGeometry
import com.elegantgeek.egui.ext.EgDeckMode
import com.elegantgeek.egui.ext.EgDeckRect
import com.elegantgeek.egui.ext.EgDeckTouchConfig
import com.elegantgeek.egui.ext.EgDeckTouchRouter
import com.elegantgeek.egui.ext.EgDeckTouchZone
import com.elegantgeek.egui.ext.EgPopupDeckDebug
import com.elegantgeek.egui.ext.EgPopupDeckState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 宿主级触摸调度器（[EgDeckTouchRouter]）纯路由 / 状态机测试。
 *
 * 用合成 down → move* → up 坐标序列驱动状态机，先断言命中分类与仲裁决策，
 * 再断言回调驱动的状态路径；不启动 Compose 手势节点。
 *
 * 几何按 3x 密度估算：横条触控高 132px，满进度 570px，快速上拉 2700px/s，
 * 卡身关闭阈值 228px（76dp 地板），touchSlop 24px。
 */
class PopupDeckTouchRouterTest {

    private companion object {
        const val HOST_W = 1080f
        const val HOST_H = 2205f
        const val CARD_X = 34f
        const val CARD_Y = 500f
        const val CARD_W = 1012f
        const val CARD_H = 1000f
        const val HANDLE_H = 132f
        const val SLOOP_PX = 24f
        const val FULL_DRAG_PX = 570f
        const val FLING_PX = 2700f
        const val BODY_THRESHOLD_PX = 228f
        const val EDGE_STRIP_PX = 72f
        const val EDGE_BAND_PX = 90f
    }

    private val geometry = EgDeckGeometry(
        hostWidth = HOST_W,
        hostHeight = HOST_H,
        topCard = EgDeckRect(CARD_X, CARD_Y, CARD_W, CARD_H),
        handle = EgDeckRect(CARD_X, CARD_Y, CARD_W, HANDLE_H),
        toolbar = EgDeckRect(100f, 60f, 880f, 120f),
        edgeStripPx = EDGE_STRIP_PX,
        edgeBandPx = EDGE_BAND_PX,
    )

    private val config = EgDeckTouchConfig(
        touchSlopPx = SLOOP_PX,
        handleFullDragPx = FULL_DRAG_PX,
        handleFlingVelocityPx = FLING_PX,
        bodyThresholdPx = BODY_THRESHOLD_PX,
    )

    private fun EgPopupDeckState.pushThree() {
        push(title = "One", badge = "#1")
        push(title = "Two", badge = "#2")
        push(title = "Three", badge = "#3")
    }

    /** 把路由回调挂到真实状态对象上，与宿主接线方式保持一致。 */
    private fun wiredRouter(state: EgPopupDeckState): EgDeckTouchRouter {
        val router = EgDeckTouchRouter()
        router.onHandleRelease = { _, _, committed -> if (committed) state.expandTop() }
        router.onBodyRelease = { _, dismissed ->
            if (dismissed) state.topCard?.let { state.dismissCard(it.id) }
        }
        router.onBlankTap = { state.toggleHidden() }
        return router
    }

    @Test
    fun handlePull_overThreshold_expandsAndClassifiesHandle() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        val down = router.down(1L, 500f, CARD_Y + 40f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.HANDLE, down.zone)
        assertFalse(down.passive)
        assertTrue(down.consumeDown)
        assertFalse(down.allowBlankToggle)

        // 向上拖 200px（进度 ≈ 0.35，超过 0.30 承诺线）。
        router.move(1L, 500f, CARD_Y + 40f - 200f, geometry, config)
        val release = router.up(1L, 0f, geometry, config)

        assertTrue(release.committed)
        assertFalse(release.dismissed)
        assertFalse(release.blankToggle)
        assertTrue(deck.isExpanded)
        assertEquals(3, deck.count)
    }

    @Test
    fun handleFastFling_commitsExpandEvenWithLowProgress() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        router.down(1L, 500f, CARD_Y + 40f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 500f, CARD_Y + 20f, geometry, config)
        val release = router.up(1L, -(FLING_PX + 400f), geometry, config)

        assertTrue(release.committed)
        assertTrue(deck.isExpanded)
    }

    @Test
    fun handleTap_doesNotTriggerBlankToggleNorDismiss() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        val down = router.down(1L, 500f, CARD_Y + 40f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.HANDLE, down.zone)
        val release = router.up(1L, 0f, geometry, config)

        assertFalse(release.blankToggle)
        assertFalse(release.committed)
        assertFalse(deck.hidden)
        assertEquals(3, deck.count)
    }

    @Test
    fun blankTap_togglesHiddenAndRestoresOnSecondTap() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        val first = router.down(1L, 500f, 250f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.BLANK, first.zone)
        assertTrue(first.allowBlankToggle)
        val firstRelease = router.up(1L, 0f, geometry, config)
        assertTrue(firstRelease.blankToggle)
        assertTrue(deck.hidden)
        assertEquals(3, deck.count)

        // 再次点击空白恢复，不销毁卡片与顺序。
        val second = router.down(2L, 500f, 250f, EgDeckMode.HIDDEN, geometry, config)
        assertEquals(EgDeckTouchZone.BLANK, second.zone)
        val secondRelease = router.up(2L, 0f, geometry, config)
        assertTrue(secondRelease.blankToggle)
        assertFalse(deck.hidden)
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
    }

    @Test
    fun bodyAndToolbarTap_doNotTriggerBlankToggle() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        // 卡身点击。
        val bodyDown = router.down(1L, 500f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.BODY, bodyDown.zone)
        assertFalse(bodyDown.allowBlankToggle)
        val bodyRelease = router.up(1L, 0f, geometry, config)
        assertFalse(bodyRelease.blankToggle)
        assertFalse(deck.hidden)

        // 工具条点击：PASSIVE，按钮可点，不误触空白 toggle。
        val toolbarDown = router.down(2L, 500f, 100f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.TOOLBAR, toolbarDown.zone)
        assertTrue(toolbarDown.passive)
        assertFalse(toolbarDown.consumeDown)
        val toolbarRelease = router.up(2L, 0f, geometry, config)
        assertFalse(toolbarRelease.blankToggle)
        assertFalse(deck.hidden)
    }

    @Test
    fun bodyButtonTap_downNotConsumedAndNotDismissed() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        val down = router.down(1L, 500f, CARD_Y + 600f, EgDeckMode.STACK, geometry, config)
        // 卡身 down 不消费，保证卡内 TextButton 点击能收到。
        assertFalse(down.consumeDown)
        assertFalse(down.passive)

        // 位移在 slop 内抬起：既不关闭也不 toggle。
        router.move(1L, 505f, CARD_Y + 602f, geometry, config)
        val release = router.up(1L, 0f, geometry, config)
        assertFalse(release.dismissed)
        assertFalse(release.blankToggle)
        assertEquals(3, deck.count)
    }

    @Test
    fun bodySwipeUp_overThreshold_dismissesTopCard() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)
        val top = deck.topCard!!

        router.down(1L, 500f, CARD_Y + 600f, EgDeckMode.STACK, geometry, config)
        // 上滑 300px，超过 228px 阈值。
        router.move(1L, 500f, CARD_Y + 300f, geometry, config)
        val release = router.up(1L, -400f, geometry, config)

        assertTrue(release.dismissed)
        assertTrue(top.closing)
        assertEquals(2, deck.count)
        assertEquals("#2", deck.topCard?.badge)
    }

    @Test
    fun bodySwipeUp_underThreshold_snapsBackWithoutDismiss() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        router.down(1L, 500f, CARD_Y + 600f, EgDeckMode.STACK, geometry, config)
        // 上滑 120px，未达 228px 阈值。
        router.move(1L, 500f, CARD_Y + 480f, geometry, config)
        val release = router.up(1L, 0f, geometry, config)

        assertFalse(release.dismissed)
        assertEquals(3, deck.count)
        assertFalse(deck.topCard!!.closing)
    }

    @Test
    fun bodyHorizontalOrDownwardDrag_isNotClaimed() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        // 横向滑出 slop：不认领，不关闭。
        router.down(1L, 500f, CARD_Y + 600f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 560f, CARD_Y + 600f, geometry, config)
        val horizontal = router.up(1L, 0f, geometry, config)
        assertFalse(horizontal.dismissed)
        assertEquals(3, deck.count)

        // 向下滑出 slop：不认领。
        router.down(2L, 500f, CARD_Y + 600f, EgDeckMode.STACK, geometry, config)
        router.move(2L, 500f, CARD_Y + 660f, geometry, config)
        val downward = router.up(2L, 0f, geometry, config)
        assertFalse(downward.dismissed)
        assertEquals(3, deck.count)
    }

    @Test
    fun expandedAndEmptyModes_arePassive() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        val expandedDown = router.down(1L, 500f, CARD_Y + 600f, EgDeckMode.EXPANDED, geometry, config)
        assertTrue(expandedDown.passive)
        assertFalse(expandedDown.consumeDown)
        assertFalse(expandedDown.allowBlankToggle)
        val expandedRelease = router.up(1L, 0f, geometry, config)
        assertFalse(expandedRelease.blankToggle)
        assertFalse(expandedRelease.dismissed)

        val emptyDeck = EgPopupDeckState()
        val emptyRouter = wiredRouter(emptyDeck)
        val emptyDown = emptyRouter.down(1L, 500f, 120f, EgDeckMode.EMPTY, geometry, config)
        assertTrue(emptyDown.passive)
        assertFalse(emptyDown.consumeDown)
    }

    @Test
    fun reservedEdgeZone_classifiesEdgeButDegradesToBodyOrBlank() {
        // 左缘预留热区：分类为 EDGE_LEFT，本轮降级处理。
        assertEquals(EgDeckTouchZone.EDGE_LEFT, routerOnly().classify(80f, 120f, geometry))
        assertEquals(EgDeckTouchZone.EDGE_RIGHT, routerOnly().classify(HOST_W - 80f, 120f, geometry))

        // 卡外边缘点降级为 BLANK，抬手可 toggle。
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)
        val down = router.down(1L, 80f, 120f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.BLANK, down.zone)
        val release = router.up(1L, 0f, geometry, config)
        assertTrue(release.blankToggle)
    }

    @Test
    fun debug_emitsDownClassificationAndReleaseEvents() {
        EgPopupDeckDebug.reset()
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        router.down(1L, 500f, CARD_Y + 40f, EgDeckMode.STACK, geometry, config)
        router.up(1L, 0f, geometry, config)

        assertTrue(EgPopupDeckDebug.eventCount >= 2)
        assertTrue(EgPopupDeckDebug.lastEvent.startsWith("release"))
    }

    private fun routerOnly() = EgDeckTouchRouter()
}

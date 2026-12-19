// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgDeckGeometry
import com.elegantgeek.egui.ext.EgDeckMode
import com.elegantgeek.egui.ext.EgDeckRect
import com.elegantgeek.egui.ext.EgDeckTouchConfig
import com.elegantgeek.egui.ext.EgDeckTouchRouter
import com.elegantgeek.egui.ext.EgDeckTouchZone
import com.elegantgeek.egui.ext.EgEdgeSide
import com.elegantgeek.egui.ext.EgPopupDeckDebug
import com.elegantgeek.egui.ext.EgPopupDeckState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 宿主级触摸调度器（[EgDeckTouchRouter]）左右边缘横滑接入测试。
 *
 * 用合成 down → move* → up 坐标序列驱动纯状态机，覆盖：56dp 左右热区命中、
 * 手柄优先、右缘左滑 goNext / 左缘右滑 goPrevious 恢复、两端 BOUNDARY overscroll、
 * 边缘空白 tap toggle / 卡内边缘 tap 不 toggle、卡身上滑回退 body dismiss、
 * 反向 / 向下 / 小位移不认领、EXPANDED / HIDDEN 行为与调试打点。
 *
 * 几何按 3x 密度估算：触发带 56dp = 168px，touchSlop 24px，卡身关闭阈值 228px，
 * 边缘提交阈值 200px。
 */
class PopupDeckEdgeRouterTest {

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
        const val EDGE_BAND_PX = 168f
        const val EDGE_THRESHOLD_PX = 200f
    }

    private val geometry = EgDeckGeometry(
        hostWidth = HOST_W,
        hostHeight = HOST_H,
        topCard = EgDeckRect(CARD_X, CARD_Y, CARD_W, CARD_H),
        handle = EgDeckRect(CARD_X, CARD_Y, CARD_W, HANDLE_H),
        toolbar = EgDeckRect(100f, 60f, 880f, 120f),
        edgeStripPx = 0f,
        edgeBandPx = EDGE_BAND_PX,
    )

    private val config = EgDeckTouchConfig(
        touchSlopPx = SLOOP_PX,
        handleFullDragPx = FULL_DRAG_PX,
        handleFlingVelocityPx = FLING_PX,
        bodyThresholdPx = BODY_THRESHOLD_PX,
        edgeThresholdPx = EDGE_THRESHOLD_PX,
    )

    private fun EgPopupDeckState.pushThree() {
        push(title = "One", badge = "#1")
        push(title = "Two", badge = "#2")
        push(title = "Three", badge = "#3")
    }

    /** 把路由回调挂到真实状态对象上，与宿主接线方式保持一致。 */
    private fun wiredRouter(state: EgPopupDeckState): EgDeckTouchRouter {
        val router = EgDeckTouchRouter()
        router.onBodyRelease = { _, dismissed ->
            if (dismissed) state.topCard?.let { state.dismissCard(it.id) }
        }
        router.onBlankTap = { state.toggleHidden() }
        router.edgeCanNavigate = { dir -> if (dir < 0) state.canGoNext else state.canGoPrevious }
        router.onEdgeRelease = { _, _, dir, committed ->
            if (committed) {
                if (dir < 0) state.goNext() else state.goPrevious()
            }
        }
        return router
    }

    // ---- 热区命中 ----

    @Test
    fun leftBand_hitsEdgeLeft() {
        val router = EgDeckTouchRouter()
        for (x in listOf(0f, 80f, EDGE_BAND_PX - 1f)) {
            assertEquals("x=$x", EgDeckTouchZone.EDGE_LEFT, router.classify(x, 120f, geometry))
        }
    }

    @Test
    fun rightBand_hitsEdgeRight() {
        val router = EgDeckTouchRouter()
        for (x in listOf(HOST_W, HOST_W - 80f, HOST_W - EDGE_BAND_PX + 1f)) {
            assertEquals("x=$x", EgDeckTouchZone.EDGE_RIGHT, router.classify(x, 120f, geometry))
        }
    }

    @Test
    fun middleAndCardCenter_doNotHitEdge() {
        val router = EgDeckTouchRouter()
        // 屏幕中部空白。
        assertEquals(EgDeckTouchZone.BLANK, router.classify(HOST_W / 2, 120f, geometry))
        // 卡身中部。
        assertEquals(EgDeckTouchZone.BODY, router.classify(540f, CARD_Y + 500f, geometry))
    }

    @Test
    fun handleTakesPriorityOverEdge() {
        val router = EgDeckTouchRouter()
        // 左缘带内、落在横条触控区：必须判 HANDLE，不能被边缘热区抢走。
        assertEquals(EgDeckTouchZone.HANDLE, router.classify(80f, CARD_Y + 40f, geometry))
    }

    // ---- 右缘左滑 = 下一张 ----

    @Test
    fun rightEdgeLeftSwipe_overThreshold_commitsGoNext() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        // 先把顶卡暂存到前方，制造下一张目标。
        deck.goPrevious()
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertTrue(deck.canGoNext)

        val router = wiredRouter(deck)
        val down = router.down(1L, HOST_W - 40f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        // 卡内边缘带：决策区按卡身语义，不触发空白 toggle。
        assertEquals(EgDeckTouchZone.BODY, down.zone)
        assertFalse(down.consumeDown)
        assertFalse(down.passive)
        assertFalse(down.allowBlankToggle)

        // 左滑 260px，横向主导且匹配方向。
        router.move(1L, HOST_W - 300f, CARD_Y + 500f, geometry, config)
        assertTrue(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config)

        assertNotNull(release.edge)
        assertEquals(EgEdgeSide.RIGHT, release.edge!!.side)
        assertEquals(-1, release.edge!!.direction)
        assertTrue(release.edge!!.canNavigate)
        assertTrue(release.edge!!.committed)
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals(0, deck.forwardCount)
    }

    // ---- 左缘右滑 = 上一张，恢复已关闭卡片 ----

    @Test
    fun leftEdgeRightSwipe_overThreshold_restoresClosedCard() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.dismissTop()
        deck.dismissTop()
        assertEquals(listOf("#1"), deck.cards.map { it.badge })
        assertTrue(deck.canGoPrevious)

        val router = wiredRouter(deck)
        val down = router.down(1L, 40f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.BODY, down.zone)
        assertFalse(down.allowBlankToggle)

        // 右滑 260px。
        router.move(1L, 300f, CARD_Y + 500f, geometry, config)
        assertTrue(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config)

        assertNotNull(release.edge)
        assertEquals(EgEdgeSide.LEFT, release.edge!!.side)
        assertEquals(1, release.edge!!.direction)
        assertTrue(release.edge!!.canNavigate)
        assertTrue(release.edge!!.committed)
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals("#2", deck.topCard?.badge)
        assertEquals(1, deck.closedCount)
    }

    // ---- 两端 BOUNDARY：overscroll / 回弹路径，不提交 ----

    @Test
    fun latestEnd_boundary_overscrollDoesNotCommit() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        assertFalse(deck.canGoNext)

        val router = wiredRouter(deck)
        router.down(1L, HOST_W - 40f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        // 行程很大，但最新端无下一张。
        router.move(1L, HOST_W - 340f, CARD_Y + 500f, geometry, config)
        val release = router.up(1L, 0f, geometry, config)

        assertNotNull(release.edge)
        assertFalse(release.edge!!.canNavigate)
        assertFalse(release.edge!!.committed)
        assertEquals(3, deck.count)
    }

    @Test
    fun oldestEnd_boundary_overscrollDoesNotCommit() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.goPrevious()
        deck.goPrevious()
        assertEquals(listOf("#1"), deck.cards.map { it.badge })
        assertFalse(deck.canGoPrevious)

        val router = wiredRouter(deck)
        router.down(1L, 40f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 340f, CARD_Y + 500f, geometry, config)
        val release = router.up(1L, 0f, geometry, config)

        assertNotNull(release.edge)
        assertFalse(release.edge!!.canNavigate)
        assertFalse(release.edge!!.committed)
        assertEquals(1, deck.count)
    }

    // ---- 边缘带 tap 语义 ----

    @Test
    fun edgeBlankTap_togglesHidden() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        // 卡外左缘空白点按，位移 ≤ slop。
        val down = router.down(1L, 40f, 120f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.BLANK, down.zone)
        assertTrue(down.allowBlankToggle)
        val release = router.up(1L, 0f, geometry, config)

        assertTrue(release.blankToggle)
        assertTrue(deck.hidden)
        assertEquals(3, deck.count)
    }

    @Test
    fun edgeCardTap_doesNotToggle() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        // 卡内左缘点按：不触发空白 toggle。
        val down = router.down(1L, 80f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.BODY, down.zone)
        assertFalse(down.allowBlankToggle)
        val release = router.up(1L, 0f, geometry, config)

        assertFalse(release.blankToggle)
        assertFalse(deck.hidden)
        assertEquals(3, deck.count)
    }

    // ---- 边缘带卡身上滑：回退到 body dismiss ----

    @Test
    fun edgeInCardUpSwipe_fallsBackToBodyDismiss() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val top = deck.topCard!!
        val router = wiredRouter(deck)

        router.down(1L, 80f, CARD_Y + 600f, EgDeckMode.STACK, geometry, config)
        // 纵向主导向上 300px：必须交回卡身上滑关闭，不在边缘区变死区。
        router.move(1L, 80f, CARD_Y + 300f, geometry, config)
        val release = router.up(1L, -400f, geometry, config)

        assertTrue(release.dismissed)
        assertTrue(top.closing)
        assertEquals(2, deck.count)
        assertEquals("#2", deck.topCard?.badge)
    }

    // ---- 反向 / 向下 / 小位移：不认领、不消费 ----

    @Test
    fun reverseDirection_isNotClaimed() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        // 右缘却向右滑（反向），越出 slop 不认领、交回其它检测器。
        router.down(1L, HOST_W - 40f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, HOST_W + 30f, CARD_Y + 500f, geometry, config)
        assertFalse(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config)

        assertNull(release.edge)
        assertEquals(3, deck.count)
    }

    @Test
    fun downwardDrag_isNotClaimed() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        // 左缘向下滑出 slop：不认领。
        router.down(1L, 40f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 40f, CARD_Y + 580f, geometry, config)
        assertFalse(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config)

        assertFalse(release.dismissed)
        assertEquals(3, deck.count)
    }

    @Test
    fun smallMove_isNotClaimed() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        router.down(1L, HOST_W - 40f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, HOST_W - 48f, CARD_Y + 502f, geometry, config)
        assertFalse(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config)

        assertFalse(release.edge!!.committed)
        assertEquals(3, deck.count)
    }

    // ---- 展开 / 隐藏态 ----

    @Test
    fun expandedMode_isPassiveEdge() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        val down = router.down(1L, 40f, CARD_Y + 500f, EgDeckMode.EXPANDED, geometry, config)
        assertTrue(down.passive)
        assertFalse(down.consumeDown)
        val release = router.up(1L, 0f, geometry, config)
        assertFalse(release.blankToggle)
        assertFalse(release.dismissed)
    }

    @Test
    fun hiddenMode_blankTapStillToggles() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.toggleHidden()
        assertTrue(deck.hidden)

        val router = wiredRouter(deck)
        val down = router.down(1L, 40f, 120f, EgDeckMode.HIDDEN, geometry, config)
        assertEquals(EgDeckTouchZone.BLANK, down.zone)
        val release = router.up(1L, 0f, geometry, config)

        assertTrue(release.blankToggle)
        assertFalse(deck.hidden)
        assertEquals(3, deck.count)
    }

    // ---- 调试打点 ----

    @Test
    fun debug_emitsDownClaimEdgeAndReleaseEvents() {
        EgPopupDeckDebug.reset()
        val events = mutableListOf<String>()
        EgPopupDeckDebug.listener = { events.add(it) }

        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        router.down(1L, HOST_W - 40f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, HOST_W - 300f, CARD_Y + 500f, geometry, config)
        router.up(1L, 0f, geometry, config)

        assertTrue(events.any { it.startsWith("down") && it.contains("EDGE_RIGHT") })
        assertTrue(events.any { it.startsWith("claim-edge") && it.contains("s=RIGHT") })
        assertTrue(events.any { it.startsWith("release") && it.contains("c=") })
        assertTrue(EgPopupDeckDebug.lastEvent.startsWith("release"))

        EgPopupDeckDebug.listener = null
    }
}

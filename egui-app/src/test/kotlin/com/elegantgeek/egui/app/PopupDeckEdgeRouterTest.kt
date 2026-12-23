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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 宿主级触摸调度器（[EgDeckTouchRouter]）卡身横滑切卡仲裁测试。
 *
 * 横滑不依赖屏幕边缘热区：在顶卡身体任意位置（中心 / 靠左 / 靠右 / 横条以下靠上）
 * 横向滑动即切卡。左滑 dx<0 = 下一张(-1)，右滑 dx>0 = 上一张(+1)；两端无目标
 * 走 overscroll 回弹路径（canNavigate=false / committed=false）。
 *
 * 几何按 3x 密度估算：touchSlop 24px，卡身关闭阈值 228px，边缘提交阈值 200px。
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
        const val EDGE_THRESHOLD_PX = 200f
    }

    private val geometry = EgDeckGeometry(
        hostWidth = HOST_W,
        hostHeight = HOST_H,
        topCard = EgDeckRect(CARD_X, CARD_Y, CARD_W, CARD_H),
        handle = EgDeckRect(CARD_X, CARD_Y, CARD_W, HANDLE_H),
        toolbar = EgDeckRect(100f, 60f, 880f, 120f),
        edgeStripPx = 0f,
        edgeBandPx = 0f,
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
        router.onHandleRelease = { _, _, committed -> if (committed) state.expandTop() }
        router.onBodyRelease = { _, dismissed ->
            if (dismissed) state.topCard?.let { state.dismissCard(it.id) }
        }
        router.onBlankTap = { state.hide() }
        router.edgeCanNavigate = { dir -> if (dir < 0) state.canGoNext else state.canGoPrevious }
        router.onEdgeRelease = { _, dir, committed, _ ->
            if (committed) {
                if (dir < 0) state.goNext() else state.goPrevious()
            }
        }
        return router
    }

    // ---- 卡身任意位置横滑切卡 ----

    @Test
    fun cardCenter_leftSwipe_commitsGoNext() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        // 先把顶卡暂存到前方，制造下一张目标。
        deck.goPrevious()
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertTrue(deck.canGoNext)

        val router = wiredRouter(deck)
        val down = router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.BODY, down.zone)
        assertFalse(down.consumeDown)
        assertFalse(down.passive)

        // 卡中心左滑 260px，横向主导。
        router.move(1L, 280f, CARD_Y + 500f, geometry, config)
        assertTrue(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config)

        assertNotNull(release.edge)
        assertEquals(-1, release.edge!!.direction)
        assertTrue(release.edge!!.canNavigate)
        assertTrue(release.edge!!.committed)
        assertFalse(release.blankToggle)
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals(0, deck.forwardCount)
    }

    @Test
    fun cardCenter_rightSwipe_commitsGoPreviousRestoresClosed() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.dismissTop()
        deck.dismissTop()
        assertEquals(listOf("#1"), deck.cards.map { it.badge })
        assertTrue(deck.canGoPrevious)

        val router = wiredRouter(deck)
        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)

        // 卡中心右滑 260px。
        router.move(1L, 800f, CARD_Y + 500f, geometry, config)
        assertTrue(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config)

        assertNotNull(release.edge)
        assertEquals(1, release.edge!!.direction)
        assertTrue(release.edge!!.canNavigate)
        assertTrue(release.edge!!.committed)
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals("#2", deck.topCard?.badge)
        assertEquals(1, deck.closedCount)
    }

    @Test
    fun cardLeftRightAndUpperBody_allSwipeClaimable() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        assertFalse(deck.canGoNext)

        // 卡内靠左 / 靠右 / 横条以下靠上，左滑都应认领横滑（最新端无下一张，不提交）。
        for ((x, y) in listOf(
            80f to CARD_Y + 500f,
            1000f to CARD_Y + 500f,
            540f to CARD_Y + 180f,
        )) {
            val router = wiredRouter(deck)
            router.down(1L, x, y, EgDeckMode.STACK, geometry, config)
            router.move(1L, x - 260f, y, geometry, config)
            assertTrue("x=$x y=$y", router.isClaimed)
            val release = router.up(1L, 0f, geometry, config)
            assertNotNull(release.edge)
            assertFalse("x=$x y=$y", release.edge!!.committed)
        }
    }

    // ---- 两端 BOUNDARY：overscroll / 回弹路径，不提交 ----

    @Test
    fun latestEnd_boundary_overscrollDoesNotCommit() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        assertFalse(deck.canGoNext)

        val router = wiredRouter(deck)
        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        // 行程很大，但最新端无下一张。
        router.move(1L, 200f, CARD_Y + 500f, geometry, config)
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
        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 880f, CARD_Y + 500f, geometry, config)
        val release = router.up(1L, 0f, geometry, config)

        assertNotNull(release.edge)
        assertFalse(release.edge!!.canNavigate)
        assertFalse(release.edge!!.committed)
        assertEquals(1, deck.count)
    }

    // ---- 速度感知甩动提交：行程不足但方向正确的快速甩动也提交 ----

    @Test
    fun shortTravel_correctDirectionFling_commitsAndPropagatesVelocity() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.goPrevious() // cards [#1,#2]，存在下一张 #3。
        assertTrue(deck.canGoNext)

        val router = wiredRouter(deck)
        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        // 左滑仅 40px（未达 200px 行程阈值），但 x 轴快速甩动 -1500px/s。
        router.move(1L, 500f, CARD_Y + 500f, geometry, config)
        assertTrue(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config, velocityXPx = -1500f)

        assertNotNull(release.edge)
        assertEquals(-1, release.edge!!.direction)
        assertTrue(release.edge!!.committed)
        assertEquals(-1500f, release.edge!!.velocityXPx, 1e-4f)
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
    }

    @Test
    fun shortTravel_wrongDirectionFling_cancels() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.goPrevious()
        assertTrue(deck.canGoNext)

        val router = wiredRouter(deck)
        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        // 手势向左（认领 dir=-1），抬手速度却向右 +1500px/s：方向不一致，回弹。
        router.move(1L, 500f, CARD_Y + 500f, geometry, config)
        val release = router.up(1L, 0f, geometry, config, velocityXPx = 1500f)

        assertNotNull(release.edge)
        assertFalse(release.edge!!.committed)
        assertEquals(1500f, release.edge!!.velocityXPx, 1e-4f)
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
    }

    @Test
    fun shortTravel_slowFling_cancels() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.goPrevious()

        val router = wiredRouter(deck)
        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 500f, CARD_Y + 500f, geometry, config)
        // 速度仅 300px/s，未达甩动阈值，行程也不足：回弹。
        val release = router.up(1L, 0f, geometry, config, velocityXPx = -300f)

        assertNotNull(release.edge)
        assertFalse(release.edge!!.committed)
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
    }

    // ---- 卡身 tap / 纵向关闭 / 空白 toggle 仲裁 ----

    @Test
    fun bodyTap_doesNotDismissOrToggle() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        val down = router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.BODY, down.zone)
        val release = router.up(1L, 0f, geometry, config)

        assertFalse(release.dismissed)
        assertFalse(release.blankToggle)
        assertFalse(deck.hidden)
        assertEquals(3, deck.count)
    }

    @Test
    fun bodyUpSwipe_overThreshold_dismissesTopCard() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val top = deck.topCard!!
        val router = wiredRouter(deck)

        router.down(1L, 540f, CARD_Y + 600f, EgDeckMode.STACK, geometry, config)
        // 纵向主导向上 300px，超过 228px 阈值。
        router.move(1L, 540f, CARD_Y + 300f, geometry, config)
        val release = router.up(1L, -400f, geometry, config)

        assertTrue(release.dismissed)
        assertTrue(top.closing)
        assertEquals(2, deck.count)
        assertEquals("#2", deck.topCard?.badge)
    }

    @Test
    fun blankTap_stillTogglesHidden() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        val down = router.down(1L, 540f, 300f, EgDeckMode.STACK, geometry, config)
        assertEquals(EgDeckTouchZone.BLANK, down.zone)
        assertTrue(down.allowBlankToggle)
        val release = router.up(1L, 0f, geometry, config)

        assertTrue(release.blankToggle)
        assertTrue(deck.hidden)
        assertEquals(3, deck.count)
    }

    // ---- 横条：上拉展开保留；横向滑动转横滑 ----

    @Test
    fun handlePull_overThreshold_expands() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        router.down(1L, 540f, CARD_Y + 40f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 540f, CARD_Y + 40f - 200f, geometry, config)
        val release = router.up(1L, 0f, geometry, config)

        assertTrue(release.committed)
        assertFalse(release.dismissed)
        assertTrue(deck.isExpanded)
        assertEquals(3, deck.count)
    }

    @Test
    fun handleHorizontal_convertsToSwipe() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.goPrevious()
        assertTrue(deck.canGoNext)

        val router = wiredRouter(deck)
        router.down(1L, 540f, CARD_Y + 40f, EgDeckMode.STACK, geometry, config)
        // 横条上首次明显位移为横向：转横滑会话，不被横条吃掉。
        router.move(1L, 280f, CARD_Y + 40f, geometry, config)
        assertTrue(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config)

        assertNotNull(release.edge)
        assertEquals(-1, release.edge!!.direction)
        assertTrue(release.edge!!.committed)
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
    }

    // ---- 小位移 / 向下 / 被动态 ----

    @Test
    fun smallMove_isNotClaimed() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 532f, CARD_Y + 502f, geometry, config)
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

        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 540f, CARD_Y + 580f, geometry, config)
        assertFalse(router.isClaimed)
        val release = router.up(1L, 0f, geometry, config)

        assertFalse(release.dismissed)
        assertEquals(3, deck.count)
    }

    @Test
    fun expandedMode_isPassive() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        val down = router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.EXPANDED, geometry, config)
        assertTrue(down.passive)
        assertFalse(down.consumeDown)
        val release = router.up(1L, 0f, geometry, config)
        assertFalse(release.blankToggle)
        assertFalse(release.dismissed)
    }

    @Test
    fun hiddenMode_blankTapDoesNotToggleAndPushReopens() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.hide()
        assertTrue(deck.hidden)

        // 旧 HIDDEN 模式兼容分支：空白抬手只调用 hide()（幂等），不会把牌堆恢复显示。
        val router = wiredRouter(deck)
        val down = router.down(1L, 540f, 300f, EgDeckMode.HIDDEN, geometry, config)
        assertEquals(EgDeckTouchZone.BLANK, down.zone)
        val release = router.up(1L, 0f, geometry, config)
        assertTrue(release.blankToggle)
        assertTrue(deck.hidden)
        assertFalse(deck.isShowing)

        deck.push(title = "Four", badge = "#4")
        assertFalse(deck.hidden)
        assertTrue(deck.isShowing)
        assertEquals(4, deck.count)
    }

    @Test
    fun swipeReversesAcrossStart_switchesTargetDirection() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.goPrevious() // cards [#1,#2], forward [#3]，左右都有目标。
        assertTrue(deck.canGoPrevious)
        assertTrue(deck.canGoNext)

        val router = wiredRouter(deck)
        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        // 先向右拖 40px 认领 dir=+1，再反向越过起点 260px → 切到 dir=-1 并提交下一张。
        router.move(1L, 580f, CARD_Y + 500f, geometry, config)
        assertTrue(router.isClaimed)
        router.move(1L, 280f, CARD_Y + 500f, geometry, config)
        val release = router.up(1L, 0f, geometry, config)

        assertNotNull(release.edge)
        assertEquals(-1, release.edge!!.direction)
        assertTrue(release.edge!!.committed)
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
    }

    @Test
    fun velocityProjection_isPositiveAlongSwipeDirection() {
        assertEquals(1500f, com.elegantgeek.egui.ext.EgEdgeGesture.projectedVelocity(1500f, 1), 1e-4f)
        assertEquals(1500f, com.elegantgeek.egui.ext.EgEdgeGesture.projectedVelocity(-1500f, -1), 1e-4f)
        assertEquals(-1500f, com.elegantgeek.egui.ext.EgEdgeGesture.projectedVelocity(-1500f, 1), 1e-4f)
        assertEquals(0f, com.elegantgeek.egui.ext.EgEdgeGesture.projectedVelocity(1500f, 0), 1e-4f)
    }

    // ---- 调试打点 ----

    @Test
    fun debug_emitsDownClaimSwipeAndReleaseEvents() {
        EgPopupDeckDebug.reset()
        val events = mutableListOf<String>()
        EgPopupDeckDebug.listener = { events.add(it) }

        val deck = EgPopupDeckState()
        deck.pushThree()
        val router = wiredRouter(deck)

        router.down(1L, 540f, CARD_Y + 500f, EgDeckMode.STACK, geometry, config)
        router.move(1L, 280f, CARD_Y + 500f, geometry, config)
        router.up(1L, 0f, geometry, config)

        assertTrue(events.any { it.startsWith("down") && it.contains("BODY") })
        assertTrue(events.any { it.startsWith("claim-swipe") && it.contains("d=-1") })
        assertTrue(events.any { it.startsWith("release") && it.contains("c=") })
        assertTrue(EgPopupDeckDebug.lastEvent.startsWith("release"))

        EgPopupDeckDebug.listener = null
    }
}

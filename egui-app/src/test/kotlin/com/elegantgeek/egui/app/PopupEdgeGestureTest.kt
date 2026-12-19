// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgEdgeGesture
import com.elegantgeek.egui.ext.EgEdgeSide
import com.elegantgeek.egui.ext.EgPopupDeckState
import com.elegantgeek.egui.ext.EgPopupNavResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 牌堆左右边缘横滑手势的纯判定逻辑 + 历史状态路径测试。
 *
 * 几何取值与宿主手势检测器一致：屏宽 [WIDTH_PX]，最外侧系统返回带 [STRIP_PX]，
 * 内侧热区 [BAND_PX]。左缘右滑 = 上一张(+1)，右缘左滑 = 下一张(-1)。
 */
class PopupEdgeGestureTest {
    private companion object {
        const val WIDTH_PX = 400f
        const val STRIP_PX = 24f
        const val BAND_PX = 30f
    }

    private fun EgPopupDeckState.pushThree() {
        push(title = "One", badge = "#1")
        push(title = "Two", badge = "#2")
        push(title = "Three", badge = "#3")
    }

    // ---- 起手区域与方向判定 ----

    @Test
    fun classify_leftBand_isPreviousDirection() {
        for (x in listOf(24f, 30f, 53.9f)) {
            val hit = EgEdgeGesture.classify(x, WIDTH_PX, STRIP_PX, BAND_PX)
            assertEquals("x=$x", EgEdgeSide.LEFT, hit.side)
            assertEquals("x=$x", 1, hit.direction)
        }
    }

    @Test
    fun classify_rightBand_isNextDirection() {
        for (x in listOf(346.1f, 360f, 376f)) {
            val hit = EgEdgeGesture.classify(x, WIDTH_PX, STRIP_PX, BAND_PX)
            assertEquals("x=$x", EgEdgeSide.RIGHT, hit.side)
            assertEquals("x=$x", -1, hit.direction)
        }
    }

    @Test
    fun classify_systemStripMiddleAndFarEdge_areNone() {
        // 最外侧系统返回带内：不抢手势。
        assertEquals(EgEdgeSide.NONE, EgEdgeGesture.hitSide(0f, WIDTH_PX, STRIP_PX, BAND_PX))
        assertEquals(EgEdgeSide.NONE, EgEdgeGesture.hitSide(10f, WIDTH_PX, STRIP_PX, BAND_PX))
        assertEquals(EgEdgeSide.NONE, EgEdgeGesture.hitSide(14f, WIDTH_PX, STRIP_PX, BAND_PX))
        assertEquals(EgEdgeSide.NONE, EgEdgeGesture.hitSide(390f, WIDTH_PX, STRIP_PX, BAND_PX))
        // 屏幕中部：不抢手势。
        assertEquals(EgEdgeSide.NONE, EgEdgeGesture.hitSide(200f, WIDTH_PX, STRIP_PX, BAND_PX))
        val none = EgEdgeGesture.classify(200f, WIDTH_PX, STRIP_PX, BAND_PX)
        assertEquals(EgEdgeSide.NONE, none.side)
        assertEquals(0, none.direction)
    }

    @Test
    fun classify_bandBoundsAreHalfOpen() {
        // 左带起点闭区间，终点开区间；右带对称。
        assertEquals(EgEdgeSide.LEFT, EgEdgeGesture.hitSide(24f, WIDTH_PX, STRIP_PX, BAND_PX))
        assertEquals(EgEdgeSide.NONE, EgEdgeGesture.hitSide(54f, WIDTH_PX, STRIP_PX, BAND_PX))
        assertEquals(EgEdgeSide.NONE, EgEdgeGesture.hitSide(346f, WIDTH_PX, STRIP_PX, BAND_PX))
        assertEquals(EgEdgeSide.RIGHT, EgEdgeGesture.hitSide(376f, WIDTH_PX, STRIP_PX, BAND_PX))
    }

    @Test
    fun matchesDirection_sideAndSignMustAgree() {
        assertTrue(EgEdgeGesture.matchesDirection(EgEdgeSide.LEFT, 12f))
        assertFalse(EgEdgeGesture.matchesDirection(EgEdgeSide.LEFT, -12f))
        assertTrue(EgEdgeGesture.matchesDirection(EgEdgeSide.RIGHT, -12f))
        assertFalse(EgEdgeGesture.matchesDirection(EgEdgeSide.RIGHT, 12f))
        assertFalse(EgEdgeGesture.matchesDirection(EgEdgeSide.NONE, 12f))
        assertEquals(1, EgEdgeGesture.expectedDirection(EgEdgeSide.LEFT))
        assertEquals(-1, EgEdgeGesture.expectedDirection(EgEdgeSide.RIGHT))
        assertEquals(0, EgEdgeGesture.expectedDirection(EgEdgeSide.NONE))
    }

    // ---- 阈值 / 回弹决策 ----

    @Test
    fun thresholdPx_takesDpFloorOrWidthFraction() {
        // 屏宽 400，18% = 72px；88dp 地板换算为 120px 时取地板。
        assertEquals(120f, EgEdgeGesture.thresholdPx(120f, 400f, 0.18f), 0.01f)
        // 地板很小时取屏宽比例。
        assertEquals(72f, EgEdgeGesture.thresholdPx(10f, 400f, 0.18f), 0.01f)
    }

    @Test
    fun commit_requiresTargetAndThresholdTravel() {
        val threshold = 120f
        // 有目标且行程达标：提交切卡。
        assertTrue(EgEdgeGesture.commit(canNavigate = true, traveledPx = 120f, thresholdPx = threshold))
        assertTrue(EgEdgeGesture.commit(canNavigate = true, traveledPx = 160f, thresholdPx = threshold))
        // 有目标但行程不足：回弹。
        assertFalse(EgEdgeGesture.commit(canNavigate = true, traveledPx = 119.9f, thresholdPx = threshold))
        assertFalse(EgEdgeGesture.commit(canNavigate = true, traveledPx = 0f, thresholdPx = threshold))
        // 无目标（边界）：行程再大也不提交，走 overscroll 回弹。
        assertFalse(EgEdgeGesture.commit(canNavigate = false, traveledPx = 300f, thresholdPx = threshold))
    }

    @Test
    fun overscrollPx_isDampedAndClamped() {
        val max = 34f
        assertEquals(32f, EgEdgeGesture.overscrollPx(200f, max), 0.01f)
        assertEquals(max, EgEdgeGesture.overscrollPx(300f, max), 0.01f)
        assertEquals(-max, EgEdgeGesture.overscrollPx(-300f, max), 0.01f)
        assertEquals(0f, EgEdgeGesture.overscrollPx(0f, max), 0.01f)
    }

    // ---- 历史状态路径：右缘左滑 = 下一张 ----

    @Test
    fun rightEdgeLeftSwipe_goNext_parksAndRestoresForward() {
        val deck = EgPopupDeckState()
        deck.pushThree()

        // 最新端：没有下一张，右缘左滑应落在 BOUNDARY。
        assertFalse(deck.canGoNext)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())

        // 左缘右滑先把顶卡暂存到前方。
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals(1, deck.forwardCount)
        assertEquals("#3", deck.nextPreviewCard?.badge)

        // 右缘左滑：把暂存的下一张滑回来。
        assertTrue(deck.canGoNext)
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals(0, deck.forwardCount)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
    }

    // ---- 历史状态路径：左缘右滑 = 上一张，恢复被关闭的卡 ----

    @Test
    fun leftEdgeRightSwipe_goPrevious_restoresClosedHistoryInReverseOrder() {
        val deck = EgPopupDeckState()
        deck.pushThree()

        deck.dismissTop()
        deck.dismissTop()
        assertEquals(listOf("#1"), deck.cards.map { it.badge })
        assertEquals(2, deck.closedCount)
        assertEquals("#2", deck.previousPreviewCard?.badge)

        // 先拉回 #2，再拉回 #3（后进先出）。
        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals("#2", deck.topCard?.badge)
        assertEquals("#3", deck.previousPreviewCard?.badge)

        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals("#3", deck.topCard?.badge)
        assertEquals(0, deck.closedCount)
        assertTrue(deck.cards.none { it.closing })
    }

    // ---- 两端 BOUNDARY：overscroll 触发路径 ----

    @Test
    fun boundaryBothEnds_returnBoundaryForOverscroll() {
        val deck = EgPopupDeckState()
        deck.pushThree()

        // 最新端边界。
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())

        // 走到最旧端边界。
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(listOf("#1"), deck.cards.map { it.badge })
        assertFalse(deck.canGoPrevious)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious())

        // 前方历史按顺序恢复 #2、#3，再次回到最新端边界。
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
        assertNull(deck.nextPreviewCard)
    }
}

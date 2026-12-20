// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgEdgeGesture
import com.elegantgeek.egui.ext.EgPopupDeckState
import com.elegantgeek.egui.ext.EgPopupNavResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 卡身横滑切卡的纯决策逻辑 + 历史状态路径测试。
 *
 * 横滑方向由位移符号决定：左滑 dx<0 = 下一张(-1)，右滑 dx>0 = 上一张(+1)；
 * 阈值 / 提交 / overscroll 阻尼为纯函数，与 Compose 手势节点无关。
 */
class PopupEdgeGestureTest {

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
    fun commit_flingShortTravel_correctDirectionCommits() {
        val threshold = 120f
        // 行程不足（40px），但方向正确的快速甩动（+1 方向向右、速度为正）达到阈值：提交。
        assertTrue(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 40f,
                thresholdPx = threshold,
                velocityPx = 1200f,
                dir = 1,
            ),
        )
        assertTrue(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 40f,
                thresholdPx = threshold,
                velocityPx = -1200f,
                dir = -1,
            ),
        )
    }

    @Test
    fun commit_flingWrongDirection_cancels() {
        val threshold = 120f
        // 行程不足且速度方向与手势相反：回弹，不提交。
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 40f,
                thresholdPx = threshold,
                velocityPx = -1200f,
                dir = 1,
            ),
        )
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 40f,
                thresholdPx = threshold,
                velocityPx = 1200f,
                dir = -1,
            ),
        )
    }

    @Test
    fun commit_flingBelowSpeed_cancels() {
        val threshold = 120f
        // 行程不足，速度也未达甩动阈值：回弹。
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 40f,
                thresholdPx = threshold,
                velocityPx = 500f,
                dir = 1,
            ),
        )
    }

    @Test
    fun commit_noTarget_flingStillCancels() {
        // 无目标（边界）：速度再快也不提交。
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = false,
                traveledPx = 40f,
                thresholdPx = 120f,
                velocityPx = 2000f,
                dir = 1,
            ),
        )
    }

    @Test
    fun overscrollPx_isDampedAndClamped() {
        val max = 34f
        assertEquals(32f, EgEdgeGesture.overscrollPx(200f, max), 0.01f)
        assertEquals(max, EgEdgeGesture.overscrollPx(300f, max), 0.01f)
        assertEquals(-max, EgEdgeGesture.overscrollPx(-300f, max), 0.01f)
        assertEquals(0f, EgEdgeGesture.overscrollPx(0f, max), 0.01f)
    }

    // ---- 历史状态路径：左滑 = 下一张 ----

    @Test
    fun leftSwipe_goNext_parksAndRestoresForward() {
        val deck = EgPopupDeckState()
        deck.push(title = "One", badge = "#1")
        deck.push(title = "Two", badge = "#2")
        deck.push(title = "Three", badge = "#3")

        // 最新端：没有下一张，左滑应落在 BOUNDARY。
        assertFalse(deck.canGoNext)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())

        // 右滑先把顶卡暂存到前方。
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals(1, deck.forwardCount)
        assertEquals("#3", deck.nextPreviewCard?.badge)

        // 左滑：把暂存的下一张滑回来。
        assertTrue(deck.canGoNext)
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals(0, deck.forwardCount)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
    }

    // ---- 历史状态路径：右滑 = 上一张，恢复被关闭的卡 ----

    @Test
    fun rightSwipe_goPrevious_restoresClosedHistoryInReverseOrder() {
        val deck = EgPopupDeckState()
        deck.push(title = "One", badge = "#1")
        deck.push(title = "Two", badge = "#2")
        deck.push(title = "Three", badge = "#3")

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
        deck.push(title = "One", badge = "#1")
        deck.push(title = "Two", badge = "#2")
        deck.push(title = "Three", badge = "#3")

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

// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgExpandGesture
import com.elegantgeek.egui.ext.EgPopupDeckState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 横条「上拉展开为完整窗口」手势的纯逻辑 / 决策层测试。
 *
 * 不启动 Compose 节点：覆盖命中判定、进度跟随、松手阈值 / 快速上拉决策、
 * 展开态状态路径，以及「横条点击不触发遮罩空白 toggle」的路由规则。
 * 密度换算后的 px 常量按 3x 密度估算（190dp ≈ 570px，44dp ≈ 132px，900dp/s ≈ 2700px/s）。
 */
class PopupExpandGestureTest {

    private companion object {
        const val FULL_DRAG_PX = 570f
        const val HANDLE_HEIGHT_PX = 132f
        const val CARD_HEIGHT_PX = 1000f
        const val FLING_VELOCITY_PX = 2700f
        const val COMMIT_FRACTION = EgExpandGesture.CommitFraction
    }

    @Test
    fun handleZone_hitDetectsStripEdgesInclusive() {
        // 顶边与横条底边均在触控区内；区外（含负坐标）不算横条。
        assertTrue(EgExpandGesture.inHandleZone(0f, HANDLE_HEIGHT_PX))
        assertTrue(EgExpandGesture.inHandleZone(HANDLE_HEIGHT_PX, HANDLE_HEIGHT_PX))
        assertTrue(EgExpandGesture.inHandleZone(60f, HANDLE_HEIGHT_PX))

        assertFalse(EgExpandGesture.inHandleZone(-1f, HANDLE_HEIGHT_PX))
        assertFalse(EgExpandGesture.inHandleZone(HANDLE_HEIGHT_PX + 1f, HANDLE_HEIGHT_PX))
    }

    @Test
    fun progress_followsUpwardDragAndClampsToBounds() {
        // 向上拖（dy < 0）进度上升。
        assertEquals(0.1f, EgExpandGesture.progress(0f, -57f, FULL_DRAG_PX), 1e-6f)
        assertEquals(0.5f, EgExpandGesture.progress(0f, -285f, FULL_DRAG_PX), 1e-6f)

        // 满距离拖满进度；超出也裁剪到 1。
        assertEquals(1f, EgExpandGesture.progress(0f, -570f, FULL_DRAG_PX), 1e-6f)
        assertEquals(1f, EgExpandGesture.progress(0.8f, -570f, FULL_DRAG_PX), 1e-6f)

        // 向下拖（dy > 0）进度回落；低于 0 裁剪到 0。
        assertEquals(0.4f, EgExpandGesture.progress(0.5f, 57f, FULL_DRAG_PX), 1e-6f)
        assertEquals(0f, EgExpandGesture.progress(0.1f, 57f, FULL_DRAG_PX), 1e-6f)
        assertEquals(0f, EgExpandGesture.progress(0f, 570f, FULL_DRAG_PX), 1e-6f)
    }

    @Test
    fun shouldExpand_commitsOnFractionThreshold() {
        // 达到承诺比例，即使速度为零也展开。
        assertTrue(
            EgExpandGesture.shouldExpand(
                progress = COMMIT_FRACTION,
                velocityYPx = 0f,
                commitFraction = COMMIT_FRACTION,
                flingVelocityPx = FLING_VELOCITY_PX,
            ),
        )
        assertTrue(
            EgExpandGesture.shouldExpand(
                progress = 0.55f,
                velocityYPx = 0f,
                commitFraction = COMMIT_FRACTION,
                flingVelocityPx = FLING_VELOCITY_PX,
            ),
        )

        // 进度不足且速度平缓：回弹到牌堆态。
        assertFalse(
            EgExpandGesture.shouldExpand(
                progress = 0.10f,
                velocityYPx = 0f,
                commitFraction = COMMIT_FRACTION,
                flingVelocityPx = FLING_VELOCITY_PX,
            ),
        )
        assertFalse(
            EgExpandGesture.shouldExpand(
                progress = 0.10f,
                velocityYPx = -1000f,
                commitFraction = COMMIT_FRACTION,
                flingVelocityPx = FLING_VELOCITY_PX,
            ),
        )
        // 向下按的速度不会承诺展开。
        assertFalse(
            EgExpandGesture.shouldExpand(
                progress = 0.10f,
                velocityYPx = 600f,
                commitFraction = COMMIT_FRACTION,
                flingVelocityPx = FLING_VELOCITY_PX,
            ),
        )
    }

    @Test
    fun shouldExpand_commitsOnFastUpwardFlingEvenWithLowProgress() {
        // 快速向上甩（超过 fling 阈值，严格 >900dp/s）：进度不足也展开。
        assertFalse(
            EgExpandGesture.shouldExpand(
                progress = 0.10f,
                velocityYPx = -FLING_VELOCITY_PX,
                commitFraction = COMMIT_FRACTION,
                flingVelocityPx = FLING_VELOCITY_PX,
            ),
        )
        assertTrue(
            EgExpandGesture.shouldExpand(
                progress = 0.10f,
                velocityYPx = -(FLING_VELOCITY_PX + 1f),
                commitFraction = COMMIT_FRACTION,
                flingVelocityPx = FLING_VELOCITY_PX,
            ),
        )
        assertTrue(
            EgExpandGesture.shouldExpand(
                progress = 0f,
                velocityYPx = -3200f,
                commitFraction = COMMIT_FRACTION,
                flingVelocityPx = FLING_VELOCITY_PX,
            ),
        )
    }

    @Test
    fun routeHit_classifiesHandleBodyAndBackdrop() {
        // 横条区：HANDLE。
        assertEquals(
            EgExpandGesture.HitTarget.HANDLE,
            EgExpandGesture.routeHit(0f, CARD_HEIGHT_PX, HANDLE_HEIGHT_PX),
        )
        assertEquals(
            EgExpandGesture.HitTarget.HANDLE,
            EgExpandGesture.routeHit(HANDLE_HEIGHT_PX, CARD_HEIGHT_PX, HANDLE_HEIGHT_PX),
        )

        // 卡身：BODY。
        assertEquals(
            EgExpandGesture.HitTarget.BODY,
            EgExpandGesture.routeHit(HANDLE_HEIGHT_PX + 1f, CARD_HEIGHT_PX, HANDLE_HEIGHT_PX),
        )
        assertEquals(
            EgExpandGesture.HitTarget.BODY,
            EgExpandGesture.routeHit(CARD_HEIGHT_PX, CARD_HEIGHT_PX, HANDLE_HEIGHT_PX),
        )

        // 卡片之外：BACKDROP（遮罩空白）。
        assertEquals(
            EgExpandGesture.HitTarget.BACKDROP,
            EgExpandGesture.routeHit(-1f, CARD_HEIGHT_PX, HANDLE_HEIGHT_PX),
        )
        assertEquals(
            EgExpandGesture.HitTarget.BACKDROP,
            EgExpandGesture.routeHit(CARD_HEIGHT_PX + 1f, CARD_HEIGHT_PX, HANDLE_HEIGHT_PX),
        )
    }

    @Test
    fun handleTap_routeDoesNotReachBlankToggle() {
        val deck = EgPopupDeckState()
        deck.push(title = "One", badge = "#1")
        deck.push(title = "Two", badge = "#2")
        deck.push(title = "Three", badge = "#3")

        // 模拟组件接线：只有 BACKDROP 路由才调用 toggleHidden；横条点击只吞掉手势。
        val tappedY = 60f
        val target = EgExpandGesture.routeHit(tappedY, CARD_HEIGHT_PX, HANDLE_HEIGHT_PX)
        if (target == EgExpandGesture.HitTarget.BACKDROP) {
            deck.toggleHidden()
        }

        assertTrue(target == EgExpandGesture.HitTarget.HANDLE)
        assertFalse(deck.hidden)
        assertEquals(3, deck.count)
    }

    @Test
    fun expandTop_setsExpandedAndKeepsCards_backFirstCollapsesBeforeDismiss() {
        val deck = EgPopupDeckState()
        deck.push(title = "One", badge = "#1")
        deck.push(title = "Two", badge = "#2")
        deck.push(title = "Three", badge = "#3")

        assertFalse(deck.isExpanded)
        deck.expandTop()

        assertTrue(deck.isExpanded)
        assertEquals("#3", deck.expandedCard?.badge)
        assertEquals(3, deck.count)

        // 展开态返回键：先收起完整窗口，不销毁卡片。
        assertTrue(deck.handleBack())
        assertFalse(deck.isExpanded)
        assertEquals(3, deck.count)
        assertEquals("#3", deck.topCard?.badge)

        // 回到牌堆态后再返回：才关闭最上一张。
        assertTrue(deck.handleBack())
        assertEquals(2, deck.count)
        assertEquals("#2", deck.topCard?.badge)
        assertFalse(deck.isExpanded)
    }

    @Test
    fun expandTop_withoutCardOrWhileHiddenDoesNothing() {
        val deck = EgPopupDeckState()
        deck.expandTop()
        assertFalse(deck.isExpanded)

        deck.push(title = "One", badge = "#1")
        deck.toggleHidden()
        assertTrue(deck.hidden)
        deck.expandTop()
        assertFalse(deck.isExpanded)
    }
}

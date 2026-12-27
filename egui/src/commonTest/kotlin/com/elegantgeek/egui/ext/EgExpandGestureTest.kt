// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [EgExpandGesture] 展开进度 / 松手决策 / 触点路由纯函数单测。 */
class EgExpandGestureTest {

    private val fullDragPx = 200f
    private val cardHeightPx = 600f
    private val handleHeightPx = 44f
    private val commitFraction = EgExpandGesture.CommitFraction
    private val flingVelocityPx = 900f

    // ---- progress() ----

    @Test
    fun progressRisesOnUpDragAndFallsOnDownDrag() {
        assertEquals(0.2f, EgExpandGesture.progress(current = 0f, dragDyPx = -40f, fullDragPx = fullDragPx), 1e-6f)
        assertEquals(0.4f, EgExpandGesture.progress(current = 0.5f, dragDyPx = 20f, fullDragPx = fullDragPx), 1e-6f)
    }

    @Test
    fun progressClampedToZeroToOne() {
        assertEquals(1f, EgExpandGesture.progress(current = 0.9f, dragDyPx = -200f, fullDragPx = fullDragPx), 1e-6f)
        assertEquals(0f, EgExpandGesture.progress(current = 0.1f, dragDyPx = 200f, fullDragPx = fullDragPx), 1e-6f)
    }

    @Test
    fun progressDoesNotDivideByZeroWhenFullDragNonPositive() {
        // fullDragPx <= 0 兜底按 1px 处理，不抛除零；越界裁剪到 0..1
        assertEquals(1f, EgExpandGesture.progress(current = 0.5f, dragDyPx = -10f, fullDragPx = 0f), 1e-6f)
        assertEquals(0f, EgExpandGesture.progress(current = 0.5f, dragDyPx = 10f, fullDragPx = -5f), 1e-6f)
    }

    // ---- shouldExpand() ----

    @Test
    fun shouldExpandWhenProgressReachesFraction() {
        assertTrue(EgExpandGesture.shouldExpand(0.30f, 0f, commitFraction, flingVelocityPx))
        assertTrue(EgExpandGesture.shouldExpand(commitFraction, 0f, commitFraction, flingVelocityPx))
        assertFalse(EgExpandGesture.shouldExpand(0.29f, 0f, commitFraction, flingVelocityPx))
    }

    @Test
    fun shouldExpandOnFastUpwardFlingOnly() {
        assertTrue(EgExpandGesture.shouldExpand(0.1f, -1000f, commitFraction, flingVelocityPx))
        // 向下甩动不触发
        assertFalse(EgExpandGesture.shouldExpand(0.1f, 1000f, commitFraction, flingVelocityPx))
        // 速度恰好等于阈值：严格小于才触发
        assertFalse(EgExpandGesture.shouldExpand(0.1f, -900f, commitFraction, flingVelocityPx))
        assertTrue(EgExpandGesture.shouldExpand(0.1f, -901f, commitFraction, flingVelocityPx))
    }

    // ---- routeHit() ----

    @Test
    fun routeHitAssignsBackdropHandleBody() {
        assertEquals(EgExpandGesture.HitTarget.BACKDROP, EgExpandGesture.routeHit(-10f, cardHeightPx, handleHeightPx))
        assertEquals(EgExpandGesture.HitTarget.BACKDROP, EgExpandGesture.routeHit(610f, cardHeightPx, handleHeightPx))
        assertEquals(EgExpandGesture.HitTarget.HANDLE, EgExpandGesture.routeHit(0f, cardHeightPx, handleHeightPx))
        assertEquals(EgExpandGesture.HitTarget.HANDLE, EgExpandGesture.routeHit(handleHeightPx, cardHeightPx, handleHeightPx))
        assertEquals(EgExpandGesture.HitTarget.BODY, EgExpandGesture.routeHit(45f, cardHeightPx, handleHeightPx))
        assertEquals(EgExpandGesture.HitTarget.BODY, EgExpandGesture.routeHit(300f, cardHeightPx, handleHeightPx))
        // 卡片底边归属：恰好在 cardHeight 仍归 BODY（只有 > cardHeight 才是 BACKDROP）
        assertEquals(EgExpandGesture.HitTarget.BODY, EgExpandGesture.routeHit(cardHeightPx, cardHeightPx, handleHeightPx))
    }
}

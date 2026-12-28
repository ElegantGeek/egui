// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [EgExpandGesture] 跟手进度 / 位置阈值提交 / 触点路由纯函数单测。 */
class EgExpandGestureTest {

    private val commitDragPx = 216f
    private val followDragPx = 384f
    private val cardHeightPx = 600f
    private val handleHeightPx = 44f

    // ---- followProgress() ----

    @Test
    fun followProgressFollowsUpDragLinearly() {
        assertEquals(0.25f, EgExpandGesture.followProgress(96f, followDragPx), 1e-6f)
        assertEquals(0.5f, EgExpandGesture.followProgress(192f, followDragPx), 1e-6f)
        assertEquals(1f, EgExpandGesture.followProgress(followDragPx, followDragPx), 1e-6f)
    }

    @Test
    fun followProgressClampedToZeroOneAndDownDragIsZero() {
        assertEquals(0f, EgExpandGesture.followProgress(-80f, followDragPx), 1e-6f)
        assertEquals(0f, EgExpandGesture.followProgress(0f, followDragPx), 1e-6f)
        assertEquals(1f, EgExpandGesture.followProgress(followDragPx + 300f, followDragPx), 1e-6f)
    }

    @Test
    fun followProgressDoesNotDivideByZeroWhenFollowDragNonPositive() {
        assertEquals(1f, EgExpandGesture.followProgress(10f, 0f), 1e-6f)
        assertEquals(1f, EgExpandGesture.followProgress(10f, -5f), 1e-6f)
        assertEquals(0f, EgExpandGesture.followProgress(0f, 0f), 1e-6f)
    }

    // ---- shouldExpand()：只看松手瞬间的当前位移 ----

    @Test
    fun shouldExpandOnlyWhenCurrentDragReachesCommitDistance() {
        assertFalse(EgExpandGesture.shouldExpand(0f, commitDragPx))
        assertFalse(EgExpandGesture.shouldExpand(commitDragPx - 1f, commitDragPx))
        assertTrue(EgExpandGesture.shouldExpand(commitDragPx, commitDragPx))
        assertTrue(EgExpandGesture.shouldExpand(commitDragPx + 80f, commitDragPx))
    }

    @Test
    fun shouldExpandFalseWhenPulledPastThresholdThenReturnedInside() {
        // 拉出阈值再拉回阈值内：松手位置未达阈值 → 回弹，不提交
        assertFalse(EgExpandGesture.shouldExpand(commitDragPx - 40f, commitDragPx))
        assertEquals(minOf(1f, (commitDragPx + 100f) / followDragPx), EgExpandGesture.followProgress(commitDragPx + 100f, followDragPx), 1e-6f)
        assertEquals((commitDragPx - 40f) / followDragPx, EgExpandGesture.followProgress(commitDragPx - 40f, followDragPx), 1e-6f)
    }

    @Test
    fun shouldExpandGuardsNonPositiveCommitDrag() {
        assertFalse(EgExpandGesture.shouldExpand(-1f, commitDragPx))
        assertTrue(EgExpandGesture.shouldExpand(1f, 0f))
        assertTrue(EgExpandGesture.shouldExpand(1f, -10f))
    }

    // ---- dragScale()：整卡跟手轻微放大，与 lift 同源 ----

    @Test
    fun dragScaleIncreasesWithLiftAndClampsAtFollowDrag() {
        assertEquals(1f, EgExpandGesture.dragScale(0f, followDragPx), 1e-6f)
        assertEquals(1f, EgExpandGesture.dragScale(-30f, followDragPx), 1e-6f)
        val quarter = EgExpandGesture.dragScale(followDragPx * 0.25f, followDragPx)
        val half = EgExpandGesture.dragScale(followDragPx * 0.5f, followDragPx)
        assertEquals(1f + EgExpandGesture.DragScaleBoost * 0.25f, quarter, 1e-6f)
        assertEquals(1f + EgExpandGesture.DragScaleBoost * 0.5f, half, 1e-6f)
        assertTrue(half > quarter)
        assertEquals(1f + EgExpandGesture.DragScaleBoost, EgExpandGesture.dragScale(followDragPx, followDragPx), 1e-6f)
        assertEquals(1f + EgExpandGesture.DragScaleBoost, EgExpandGesture.dragScale(followDragPx * 3f, followDragPx), 1e-6f)
    }

    @Test
    fun dragScaleGuardsDegenerateFollowDrag() {
        assertEquals(1f, EgExpandGesture.dragScale(0f, 0f), 1e-6f)
        assertEquals(1f + EgExpandGesture.DragScaleBoost, EgExpandGesture.dragScale(10f, -5f), 1e-6f)
    }

    // ---- 常量 ----

    @Test
    fun gestureConstantsMatchWholeCardInteraction() {
        assertEquals(72f, EgExpandGesture.CommitDrag.value, 0.001f)
        assertEquals(128f, EgExpandGesture.FollowDrag.value, 0.001f)
        assertEquals(12f, EgExpandGesture.TapBounceLift.value, 0.001f)
        assertTrue(EgExpandGesture.FollowDrag > EgExpandGesture.CommitDrag)
        assertTrue(EgExpandGesture.TapBounceLift.value > 0f)
        assertTrue(EgExpandGesture.DragScaleBoost in 0.01f..0.05f)
        assertTrue(EgExpandGesture.CancelDampingRatio == 0.60f)
        assertTrue(EgExpandGesture.CancelStiffness == 280f)
        assertTrue(EgExpandGesture.BounceDampingRatio < EgExpandGesture.CancelDampingRatio)
        assertTrue(EgExpandGesture.ExpandDurationMs in 380..480)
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

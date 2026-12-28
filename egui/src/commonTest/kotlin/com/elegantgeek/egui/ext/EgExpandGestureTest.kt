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

    // ---- elasticTopLiftAt()：顶部流体拉伸 ----

    @Test
    fun elasticTopLiftPeaksAtHandleCenterAndFallsToZeroAtEdges() {
        val w = 1080f
        val r = 84f
        val lift = 200f
        // 中心精确等于拉伸量，lift<=0 恒为 0
        assertEquals(lift, EgExpandGesture.elasticTopLiftAt(w / 2f, w, r, lift), 1e-4f)
        assertEquals(0f, EgExpandGesture.elasticTopLiftAt(w / 2f, w, r, 0f), 1e-6f)
        assertEquals(0f, EgExpandGesture.elasticTopLiftAt(w / 2f, w, r, -10f), 1e-6f)
        // 左右对称，离开中心单调衰减并在钟形半宽外回到 0（贴回顶边）
        val near = EgExpandGesture.elasticTopLiftAt(w / 2f - 60f, w, r, lift)
        val mid = EgExpandGesture.elasticTopLiftAt(w / 2f - 140f, w, r, lift)
        val far = EgExpandGesture.elasticTopLiftAt(w / 2f - 400f, w, r, lift)
        assertEquals(near, EgExpandGesture.elasticTopLiftAt(w / 2f + 60f, w, r, lift), 1e-4f)
        assertTrue(near > mid && mid > far, "near=$near mid=$mid far=$far")
        assertEquals(0f, far, 1e-6f)
        // 拉得越高，钟形连带范围越宽（附近线条被一起带起）
        val spreadLow = EgExpandGesture.elasticTopLiftAt(w / 2f - 160f, w, r, 40f)
        val spreadHigh = EgExpandGesture.elasticTopLiftAt(w / 2f - 160f, w, r, 240f)
        assertTrue(spreadHigh > spreadLow, "spreadLow=$spreadLow spreadHigh=$spreadHigh")
    }

    @Test
    fun elasticTopLiftGuardsDegenerateCardWidthAndCorner() {
        assertEquals(50f, EgExpandGesture.elasticTopLiftAt(0.5f, 1f, 999f, 50f), 1e-4f)
        assertEquals(0f, EgExpandGesture.elasticTopLiftAt(0f, 100f, 50f, 30f), 1e-6f)
        assertEquals(0f, EgExpandGesture.elasticTopLiftAt(100f, 100f, 50f, 30f), 1e-6f)
    }

    // ---- 常量 ----

    @Test
    fun gestureConstantsMatchNewInteraction() {
        assertEquals(72f, EgExpandGesture.CommitDrag.value, 0.001f)
        assertEquals(128f, EgExpandGesture.FollowDrag.value, 0.001f)
        assertEquals(10f, EgExpandGesture.TapBounceLift.value, 0.001f)
        assertTrue(EgExpandGesture.FollowDrag > EgExpandGesture.CommitDrag)
        assertTrue(EgExpandGesture.TapBounceLift.value > 0f)
        assertTrue(EgExpandGesture.BounceDampingRatio < EgExpandGesture.CommitDampingRatio)
        assertTrue(EgExpandGesture.BounceScaleBoost in 0.01f..0.05f)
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

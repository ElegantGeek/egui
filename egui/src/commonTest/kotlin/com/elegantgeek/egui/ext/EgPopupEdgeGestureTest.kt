// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.math.abs

class EgPopupEdgeGestureTest {
    private fun maxOfRange(steps: Int, value: (Float) -> Float): Float {
        var m = Float.NEGATIVE_INFINITY
        for (i in 0..steps) m = maxOf(m, value(i / steps.toFloat()))
        return m
    }

    private fun minOfRange(steps: Int, value: (Float) -> Float): Float {
        var m = Float.POSITIVE_INFINITY
        for (i in 0..steps) m = minOf(m, value(i / steps.toFloat()))
        return m
    }

    @Test
    fun historySpringEaseHasSpringOvershootWithExactEndpoints() {
        assertEquals(0f, EgEdgeDrawPose.historySpringEase(0f), 1e-6f)
        assertEquals(1f, EgEdgeDrawPose.historySpringEase(1f), 1e-6f)
        val peak = maxOfRange(100) { EgEdgeDrawPose.historySpringEase(it) }
        assertTrue(peak > 1.03f && peak < 1.10f, "peak=$peak")
    }

    @Test
    fun historyXIsElasticAndOverShootsCenter() {
        val w = 1000f
        val c = 800f
        // m=(1000-800)/2=100, exitDist=900；dir=-1 从右侧屏外拉回：p=0 -> +900，p=1 -> 0
        assertEquals(900f, EgEdgeDrawPose.historyX(0f, -1, w, c), 0.01f)
        assertEquals(0f, EgEdgeDrawPose.historyX(1f, -1, w, c), 1e-4f)
        // 过冲阶段越过居中位到另一侧，再回弹到 0
        val over = EgEdgeDrawPose.historyX(0.65f, -1, w, c)
        assertTrue(over < 0f, "expected overshoot past center, got $over")
        val minX = minOfRange(100) { EgEdgeDrawPose.historyX(it, -1, w, c) }
        assertTrue(minX < -10f, "overshoot too small: $minX")
    }

    @Test
    fun historyScaleRotationAndYHaveBackOutBounce() {
        val hostH = 900f
        assertEquals(EgEdgeDrawPose.HistoryRestoreStartScale, EgEdgeDrawPose.historyScale(0f), 1e-6f)
        assertEquals(1f, EgEdgeDrawPose.historyScale(1f), 1e-6f)
        val scalePeak = maxOfRange(100) { EgEdgeDrawPose.historyScale(it) }
        assertTrue(scalePeak > 1f, "scale should overshoot 1, peak=$scalePeak")

        assertEquals(-2.2f, EgEdgeDrawPose.historyRotation(0f, 1), 1e-4f)
        assertEquals(2.2f, EgEdgeDrawPose.historyRotation(0f, -1), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.historyRotation(1f, -1), 1e-4f)
        assertTrue(EgEdgeDrawPose.historyRotation(0.65f, -1) < 0f, "rotation should rebound past 0")

        assertEquals(hostH * EgEdgeDrawPose.HistoryRestoreLiftRatio, EgEdgeDrawPose.historyY(0f, hostH), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.historyY(1f, hostH), 1e-4f)
        assertTrue(minOfRange(100) { EgEdgeDrawPose.historyY(it, hostH) } < 0f, "Y should lift with slight overshoot")

        assertEquals(0f, EgEdgeDrawPose.historyAlpha(0f), 1e-6f)
        assertTrue(EgEdgeDrawPose.historyAlpha(0.01f) == 1f)
    }

    @Test
    fun topAndBackgroundFeedbackAreSymmetricBetweenDirections() {
        val p = 0.5f
        // 顶卡缩放：p=0 为 1，p=1 为 1-TopScaleDrop，线性插值且随手势单调递减，与方向无关
        assertEquals(1f, EgEdgeDrawPose.topScale(0f), 1e-6f)
        assertEquals(1f - EgEdgeDrawPose.TopScaleDrop, EgEdgeDrawPose.topScale(1f), 1e-6f)
        assertEquals(1f - EgEdgeDrawPose.TopScaleDrop * p, EgEdgeDrawPose.topScale(p), 1e-6f)
        assertTrue(EgEdgeDrawPose.topScale(0.8f) < EgEdgeDrawPose.topScale(0.2f))
        assertEquals(1f - EgEdgeDrawPose.TopScaleDrop, EgEdgeDrawPose.topScale(2f), 1e-6f)

        assertEquals(EgEdgeDrawPose.topRotation(p, -1), -EgEdgeDrawPose.topRotation(p, 1), 1e-6f)

        // 顶卡下沉：p=0 为 0，p=1 为 TopSettleDp，线性插值且随手势单调递增，p>1 夹取
        assertEquals(0f, EgEdgeDrawPose.topY(0f), 1e-6f)
        assertEquals(EgEdgeDrawPose.TopSettleDp, EgEdgeDrawPose.topY(1f), 1e-6f)
        assertEquals(EgEdgeDrawPose.TopSettleDp * p, EgEdgeDrawPose.topY(p), 1e-6f)
        assertTrue(EgEdgeDrawPose.topY(0.8f) > EgEdgeDrawPose.topY(0.2f))
        assertEquals(EgEdgeDrawPose.TopSettleDp, EgEdgeDrawPose.topY(2f), 1e-6f)

        // HISTORY_RESTORE 不再把后台视差置零：左右滑走同一套背景跟手与衰减逻辑
        val parallaxHistory = EgEdgeDrawPose.backgroundParallaxX(
            topOffsetX = -300f,
            hasTarget = true,
            targetKind = EgEdgeTargetKind.HISTORY_RESTORE,
            maxOverscrollPx = 120f,
            progress = 0.5f,
        )
        val parallaxStack = EgEdgeDrawPose.backgroundParallaxX(
            topOffsetX = -300f,
            hasTarget = true,
            targetKind = EgEdgeTargetKind.STACK_PREVIOUS,
            maxOverscrollPx = 120f,
            progress = 0.5f,
        )
        assertEquals(parallaxStack, parallaxHistory, 1e-5f)
        assertTrue(abs(parallaxHistory) > 1f)
        assertEquals(0f, EgEdgeDrawPose.backgroundParallaxX(-300f, true, EgEdgeTargetKind.HISTORY_RESTORE, 120f, 1f), 1e-4f)
    }
}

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

    // 旧的屏外横移预览 API（横向 / 缩放 / 垂直 / 旋转 / 透明度等预览姿态函数与预览层常量）已整体删除：
    // 左滑拉回改为栈内 restore* 居中抬升姿态，不再从屏外整卡滑入。

    @Test
    fun historySpringEaseHasSpringOvershootWithExactEndpoints() {
        assertEquals(0f, EgEdgeDrawPose.historySpringEase(0f), 1e-6f)
        assertEquals(1f, EgEdgeDrawPose.historySpringEase(1f), 1e-6f)
        val peak = maxOfRange(100) { EgEdgeDrawPose.historySpringEase(it) }
        assertTrue(peak > 1.03f && peak < 1.10f, "peak=$peak")
        assertTrue(peak > 1f, "spring must overshoot above 1")
    }

    @Test
    fun restorePoseEndpointsMatchDepthBaselineAndTopPose() {
        for (depth in intArrayOf(1, 2)) {
            // 缩放：起点 == 深度基线，终点精确 1，中途带轻微过冲超过 1。
            assertEquals(EgEdgeDrawPose.depthScale(depth), EgEdgeDrawPose.restoreScale(0f, depth), 1e-4f)
            assertEquals(1f, EgEdgeDrawPose.restoreScale(1f, depth), 1e-4f)
            assertTrue(maxOfRange(100) { EgEdgeDrawPose.restoreScale(it, depth) } > 1f, "scale overshoot depth=$depth")

            // 下移（dp）：起点 == 深度基线，终点精确 0，过冲阶段短暂为负。
            assertEquals(EgEdgeDrawPose.depthY(depth), EgEdgeDrawPose.restoreY(0f, depth), 1e-4f)
            assertEquals(0f, EgEdgeDrawPose.restoreY(1f, depth), 1e-4f)
            assertTrue(minOfRange(100) { EgEdgeDrawPose.restoreY(it, depth) } < 0f, "Y overshoots below 0 depth=$depth")

            // 旋转（度）：起点 == 深度交错旋转，终点精确 0。
            assertEquals(EgEdgeDrawPose.depthRotation(depth), EgEdgeDrawPose.restoreRotation(0f, depth), 1e-4f)
            assertEquals(0f, EgEdgeDrawPose.restoreRotation(1f, depth), 1e-4f)

            // 水平交错位移（dp）：起点 == 深度交错，终点精确 0。
            assertEquals(EgEdgeDrawPose.depthStaggerX(depth), EgEdgeDrawPose.restoreX(0f, depth), 1e-4f)
            assertEquals(0f, EgEdgeDrawPose.restoreX(1f, depth), 1e-4f)

            // 压暗：起点 == 深度基线，终点精确 1（不压暗）。
            assertEquals(EgEdgeDrawPose.depthDim(depth), EgEdgeDrawPose.restoreDim(0f, depth), 1e-4f)
            assertEquals(1f, EgEdgeDrawPose.restoreDim(1f, depth), 1e-4f)

            // 阴影（dp）：起点 == 深度基线阴影，终点精确 26dp。
            assertEquals(EgEdgeDrawPose.depthShadow(depth), EgEdgeDrawPose.restoreShadow(0f, depth), 1e-4f)
            assertEquals(26f, EgEdgeDrawPose.restoreShadow(1f, depth), 1e-4f)

            // 压暗遮罩 alpha：起点 == depthTintAlpha，终点精确 0；全程 ≥0（过冲不产生负压暗）。
            assertEquals(EgEdgeDrawPose.depthTintAlpha(depth), EgEdgeDrawPose.restoreTintAlpha(0f, depth), 1e-4f)
            assertEquals(0f, EgEdgeDrawPose.restoreTintAlpha(1f, depth), 1e-4f)
            assertTrue(minOfRange(100) { EgEdgeDrawPose.restoreTintAlpha(it, depth) } >= -1e-6f, "tint alpha must stay >= 0 depth=$depth")
        }
    }

    @Test
    fun depthRotationAlternatesByParity() {
        // depth=1 奇数层正向倾斜，depth=2 偶数层反向倾斜，符号交错。
        assertEquals(1.7f, EgEdgeDrawPose.depthRotation(1), 1e-4f)
        assertEquals(-3.4f, EgEdgeDrawPose.depthRotation(2), 1e-4f)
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

        // 顶卡旋转：左右滑镜像对称，方向相反；dir=-1 为正、dir=1 为负。
        assertEquals(EgEdgeDrawPose.topRotation(p, -1), -EgEdgeDrawPose.topRotation(p, 1), 1e-6f)
        assertTrue(EgEdgeDrawPose.topRotation(p, -1) > 0f)
        assertTrue(EgEdgeDrawPose.topRotation(p, 1) < 0f)

        // 顶卡下沉：p=0 为 0，p=1 为 TopSettleDp，线性插值且随手势单调递增，p>1 夹取
        assertEquals(0f, EgEdgeDrawPose.topY(0f), 1e-6f)
        assertEquals(EgEdgeDrawPose.TopSettleDp, EgEdgeDrawPose.topY(1f), 1e-6f)
        assertEquals(EgEdgeDrawPose.TopSettleDp * p, EgEdgeDrawPose.topY(p), 1e-6f)
        assertTrue(EgEdgeDrawPose.topY(0.8f) > EgEdgeDrawPose.topY(0.2f))
        assertEquals(EgEdgeDrawPose.TopSettleDp, EgEdgeDrawPose.topY(2f), 1e-6f)

        // HISTORY_RESTORE 与 STACK_PREVIOUS 走同一套背景跟手与衰减逻辑，不再特殊置零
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

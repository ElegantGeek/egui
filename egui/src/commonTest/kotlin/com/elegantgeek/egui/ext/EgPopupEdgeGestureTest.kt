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

    // 左滑覆盖拉回（HISTORY_RESTORE）：拉回卡从屏外右侧按 historyX 等弹簧姿态滑入覆盖；
    // 顶卡原地完全冻结（topFollowFactor=0），不再有 restore* 居中抬升姿态函数。

    @Test
    fun historySpringEaseHasSpringOvershootWithExactEndpoints() {
        assertEquals(0f, EgEdgeDrawPose.historySpringEase(0f), 1e-6f)
        assertEquals(1f, EgEdgeDrawPose.historySpringEase(1f), 1e-6f)
        val peak = maxOfRange(100) { EgEdgeDrawPose.historySpringEase(it) }
        assertTrue(peak > 1.03f && peak < 1.10f, "peak=$peak")
        assertTrue(peak > 1f, "spring must overshoot above 1")
    }

    @Test
    fun historyCommitSpringIsSlowerAndSofterThanGenericEdgeCommit() {
        // 左滑拉回提交弹簧比右滑通用提交慢、阻尼更高，且初速度上限更低（减轻回弹抖动过快）
        assertTrue(EgEdgeDrawPose.HistoryCommitStiffness < EgEdgeGesture.CommitSpringStiffness)
        assertTrue(EgEdgeDrawPose.HistoryCommitDampingRatio >= EgEdgeGesture.CommitSpringDampingRatio)
        assertTrue(EgEdgeDrawPose.HistoryCommitMaxVelocityFactor < EgEdgeGesture.CommitMaxVelocityFactor)
        val peak = maxOfRange(200) { EgEdgeDrawPose.historySpringEase(it) }
        assertTrue(peak > 1.02f && peak < 1.07f, "peak=$peak")
    }

    @Test
    fun historyXEndpointsOffscreenCenterAndOvershoot() {
        val w = 1080f
        val c = 900f
        // m=(W-C)/2=90，exitDist=W-m=990。
        assertEquals(990f, EgEdgeDrawPose.historyX(0f, -1, w, c), 0.01f)
        assertEquals(0f, EgEdgeDrawPose.historyX(1f, -1, w, c), 0.01f)
        // 中途弹簧过冲越过居中位：dir=-1 时位移为负。
        assertTrue(EgEdgeDrawPose.historyX(0.65f, -1, w, c) < 0f, "overshoot past center")
        // dir=+1 镜像兼容：p=0 在左侧屏外。
        assertEquals(-990f, EgEdgeDrawPose.historyX(0f, 1, w, c), 0.01f)
        // p 越界夹取：-0.5 同 0、1.5 同 1。
        assertEquals(EgEdgeDrawPose.historyX(0f, -1, w, c), EgEdgeDrawPose.historyX(-0.5f, -1, w, c), 0.01f)
        assertEquals(EgEdgeDrawPose.historyX(1f, -1, w, c), EgEdgeDrawPose.historyX(1.5f, -1, w, c), 0.01f)
    }

    @Test
    fun historyScaleEndpointsAndSlightOvershoot() {
        assertEquals(EgEdgeDrawPose.HistoryRestoreStartScale, EgEdgeDrawPose.historyScale(0f), 1e-6f)
        assertEquals(1f, EgEdgeDrawPose.historyScale(1f), 1e-6f)
        assertTrue(maxOfRange(100) { EgEdgeDrawPose.historyScale(it) } > 1f, "scale slight overshoot")
    }

    @Test
    fun historyRotationEndpointsReverseOvershoot() {
        // p=0：dir=-1 起 +2.2°，dir=+1 起 -2.2°。
        assertEquals(2.2f, EgEdgeDrawPose.historyRotation(0f, -1), 1e-4f)
        assertEquals(-2.2f, EgEdgeDrawPose.historyRotation(0f, 1), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.historyRotation(1f, -1), 1e-4f)
        // 过冲回正：dir=-1 在 p≈0.65 为负（反向）。
        assertTrue(EgEdgeDrawPose.historyRotation(0.65f, -1) < 0f, "rotation reverse overshoot")
    }

    @Test
    fun historyYLiftEndpointsAndNegativeOvershoot() {
        val hostH = 800f
        assertEquals(hostH * EgEdgeDrawPose.HistoryRestoreLiftRatio, EgEdgeDrawPose.historyY(0f, hostH), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.historyY(1f, hostH), 1e-4f)
        assertTrue(minOfRange(100) { EgEdgeDrawPose.historyY(it, hostH) } < 0f, "Y negative overshoot")
    }

    @Test
    fun historyAlphaHiddenUntilPulledIn() {
        assertEquals(0f, EgEdgeDrawPose.historyAlpha(0f), 1e-6f)
        assertEquals(1f, EgEdgeDrawPose.historyAlpha(0.01f), 1e-6f)
        assertEquals(1f, EgEdgeDrawPose.historyAlpha(1f), 1e-6f)
    }

    @Test
    fun topFollowFactorFreezesHistoryRestoreTopCard() {
        assertEquals(0f, EgEdgeDrawPose.topFollowFactor(EgEdgeTargetKind.HISTORY_RESTORE), 1e-6f)
        assertEquals(1f, EgEdgeDrawPose.topFollowFactor(EgEdgeTargetKind.STACK_PREVIOUS), 1e-6f)
        assertEquals(1f, EgEdgeDrawPose.topFollowFactor(EgEdgeTargetKind.NONE), 1e-6f)
    }

    @Test
    fun rightSwipeTopCardStillFollowsGesture() {
        // 右滑 STACK_PREVIOUS / 边界：顶卡仍正常跟手。
        assertEquals(120f, EgEdgeDrawPose.topOffsetX(120f, true, 120f), 1e-6f)
        assertTrue(EgEdgeDrawPose.topScale(0.5f) < 1f)
        assertTrue(EgEdgeDrawPose.topY(0.5f) > 0f)
        assertTrue(EgEdgeDrawPose.topRotation(0.5f, 1) < 0f)
        assertTrue(EgEdgeDrawPose.topRotation(0.5f, -1) > 0f)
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

        // HISTORY_RESTORE 覆盖拉回：顶卡与后台卡都不动，视差恒为 0；STACK_PREVIOUS 仍轻量跟随。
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
        assertEquals(0f, parallaxHistory, 1e-6f)
        assertTrue(abs(parallaxStack) > 1f)
        assertEquals(0f, EgEdgeDrawPose.backgroundParallaxX(-300f, true, EgEdgeTargetKind.HISTORY_RESTORE, 120f, 1f), 1e-4f)
    }
}

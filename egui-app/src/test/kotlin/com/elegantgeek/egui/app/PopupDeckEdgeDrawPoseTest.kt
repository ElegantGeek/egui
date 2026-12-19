// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgEdgeDrawPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 横滑跟手派生姿态纯函数测试（[EgEdgeDrawPose]）。
 *
 * 这些值在宿主 `graphicsLayer {}` draw lambda 中读取，不参与 composition；
 * 回归保证拖动期间的栈层位移 / 拉伸 / 预览平移·透明度·缩放与 0.4.3 视觉一致，
 * 且边界 overscroll 被正确夹住、不会越界拉伸。
 */
class PopupDeckEdgeDrawPoseTest {

    private companion object {
        const val MAX_OVERSCROLL = 102f
        const val HOST_W = 1080f
    }

    // ---- 栈层位移 ----

    @Test
    fun stackOffsetX_withTarget_followsFingerAtThird() {
        assertEquals(34f, EgEdgeDrawPose.stackOffsetX(100f, true, MAX_OVERSCROLL), 1e-4f)
        assertEquals(-34f, EgEdgeDrawPose.stackOffsetX(-100f, true, MAX_OVERSCROLL), 1e-4f)
    }

    @Test
    fun stackOffsetX_boundary_dampedAndClamped() {
        // 无目标：行程按 0.16 阻尼折算并夹在 ±maxOverscroll。
        assertEquals(16f, EgEdgeDrawPose.stackOffsetX(100f, false, MAX_OVERSCROLL), 1e-4f)
        assertEquals(-16f, EgEdgeDrawPose.stackOffsetX(-100f, false, MAX_OVERSCROLL), 1e-4f)
        // 超大行程被夹住，不超过 max。
        assertEquals(MAX_OVERSCROLL, EgEdgeDrawPose.stackOffsetX(10_000f, false, MAX_OVERSCROLL), 1e-4f)
        assertEquals(-MAX_OVERSCROLL, EgEdgeDrawPose.stackOffsetX(-10_000f, false, MAX_OVERSCROLL), 1e-4f)
    }

    // ---- 边界拉伸 ----

    @Test
    fun stretchScaleX_withTarget_keptOne() {
        assertEquals(1f, EgEdgeDrawPose.stretchScaleX(100f, true, MAX_OVERSCROLL), 1e-4f)
        assertEquals(1f, EgEdgeDrawPose.stretchScaleX(-100f, true, MAX_OVERSCROLL), 1e-4f)
    }

    @Test
    fun stretchScaleX_boundary_growsWithinFiveAndHalfPercent() {
        val zero = EgEdgeDrawPose.stretchScaleX(0f, false, MAX_OVERSCROLL)
        assertEquals(1f, zero, 1e-4f)

        val max = EgEdgeDrawPose.stretchScaleX(MAX_OVERSCROLL, false, MAX_OVERSCROLL)
        assertEquals(1.055f, max, 1e-4f)

        val half = EgEdgeDrawPose.stretchScaleX(MAX_OVERSCROLL / 2f, false, MAX_OVERSCROLL)
        assertTrue("半程拉伸应在 1 与 1.055 之间", half in 1.0f..1.055f)
    }

    // ---- 预览层派生 ----

    @Test
    fun previewTranslationX_slidesInFromSideByFraction() {
        // enterSign = -1：fraction 0 时在屏外左侧，fraction 1 时归位。
        assertEquals(-HOST_W * 0.55f, EgEdgeDrawPose.previewTranslationX(0f, -1f, HOST_W), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.previewTranslationX(1f, -1f, HOST_W), 1e-4f)
        // enterSign = +1：屏外右侧滑入。
        assertEquals(HOST_W * 0.55f, EgEdgeDrawPose.previewTranslationX(0f, 1f, HOST_W), 1e-4f)
    }

    @Test
    fun previewAlpha_rampFromQuarterToFull() {
        assertEquals(0.25f, EgEdgeDrawPose.previewAlpha(0f), 1e-4f)
        assertEquals(1f, EgEdgeDrawPose.previewAlpha(1f), 1e-4f)
        assertEquals(0.625f, EgEdgeDrawPose.previewAlpha(0.5f), 1e-4f)
    }

    @Test
    fun previewScale_rampFromNinetyFourToFull() {
        assertEquals(0.94f, EgEdgeDrawPose.previewScale(0f), 1e-4f)
        assertEquals(1f, EgEdgeDrawPose.previewScale(1f), 1e-4f)
    }

    @Test
    fun previewValues_clampOutOfRangeFraction() {
        // 越界 fraction 被夹到 [0,1]，不产出越界透明度 / 缩放。
        assertEquals(0.25f, EgEdgeDrawPose.previewAlpha(-2f), 1e-4f)
        assertEquals(1f, EgEdgeDrawPose.previewAlpha(2f), 1e-4f)
        assertEquals(0.94f, EgEdgeDrawPose.previewScale(-2f), 1e-4f)
        assertEquals(1f, EgEdgeDrawPose.previewScale(2f), 1e-4f)
    }
}

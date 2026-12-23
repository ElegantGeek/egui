// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgPopupExpandScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 横条上拉展开「同一张卡片连续等比放大」姿态纯计算测试。
 *
 * 不启动 Compose 节点：覆盖 p=0 与原卡重合、p=1 覆盖宿主且保持原宽高比、
 * 0→1 单调递增、多种屏比例下的覆盖与等比，以及越界进度 / 非法尺寸裁剪。
 */
class PopupExpandScaleTest {

    private companion object {
        const val CORNER = 28f
        const val EPS = 1e-3f
    }

    @Test
    fun progressZero_matchesCardRectExactly() {
        // 卡片位于宿主偏右下，避免居中掩盖偏移问题。
        val pose = EgPopupExpandScale.pose(
            progress = 0f,
            cardX = 120f, cardY = 300f, cardW = 360f, cardH = 500f,
            hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
        )
        assertEquals(1f, pose.scale, EPS)
        assertEquals(120f, pose.left, EPS)
        assertEquals(300f, pose.top, EPS)
        assertEquals(360f, pose.scaledWidth, EPS)
        assertEquals(500f, pose.scaledHeight, EPS)
        assertEquals(CORNER, pose.cornerPx, EPS)
        // 中心与原卡中心一致。
        assertEquals(120f + 180f, pose.scaledCenterX, EPS)
        assertEquals(300f + 250f, pose.scaledCenterY, EPS)
    }

    @Test
    fun progressOne_coversHostAndKeepsAspectRatio() {
        val cardW = 360f
        val cardH = 500f
        val pose = EgPopupExpandScale.pose(
            progress = 1f,
            cardX = 120f, cardY = 300f, cardW = cardW, cardH = cardH,
            hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
        )
        assertTrue("宽必须覆盖宿主宽", pose.scaledWidth >= 1080f - EPS)
        assertTrue("高必须覆盖宿主高", pose.scaledHeight >= 2400f - EPS)
        // 宽高比与原卡一致：无任何非等比拉伸。
        val originalRatio = cardW / cardH
        val scaledRatio = pose.scaledWidth / pose.scaledHeight
        assertEquals(originalRatio, scaledRatio, EPS)
        // 满进度中心落到宿主中心。
        assertEquals(1080f / 2f, pose.scaledCenterX, EPS)
        assertEquals(2400f / 2f, pose.scaledCenterY, EPS)
        // 圆角收到 0。
        assertEquals(0f, pose.cornerPx, EPS)
    }

    @Test
    fun cornerRadius_scalesWithCardAndOnlyShrinksNearFullscreen() {
        val mid = EgPopupExpandScale.pose(
            progress = 0.5f,
            cardX = 120f, cardY = 300f, cardW = 360f, cardH = 500f,
            hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
        )
        // 中段仍保持圆形圆角：视觉圆角随整张卡片等比放大（圆角/卡片宽比例保持不变）。
        assertEquals("中段圆角随卡片等比放大", CORNER * mid.scale, mid.cornerPx, EPS)
        val nearEnd = EgPopupExpandScale.pose(
            progress = EgPopupExpandScale.CornerShrinkStart,
            cardX = 120f, cardY = 300f, cardW = 360f, cardH = 500f,
            hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
        )
        assertEquals("收圆角起点仍保留完整圆角", CORNER * nearEnd.scale, nearEnd.cornerPx, EPS)
        val shrinkMid = EgPopupExpandScale.pose(
            progress = 0.88f,
            cardX = 120f, cardY = 300f, cardW = 360f, cardH = 500f,
            hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
        )
        assertTrue("接近铺满时圆角收拢", shrinkMid.cornerPx > 0f && shrinkMid.cornerPx < CORNER * shrinkMid.scale)
        val end = EgPopupExpandScale.pose(
            progress = 1f,
            cardX = 120f, cardY = 300f, cardW = 360f, cardH = 500f,
            hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
        )
        assertEquals(0f, end.cornerPx, EPS)
    }

    @Test
    fun progression_isMonotonicIncreasing() {
        val samples = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        var prevScale = 0f
        var prevW = 0f
        var prevH = 0f
        for (p in samples) {
            val pose = EgPopupExpandScale.pose(
                progress = p,
                cardX = 120f, cardY = 300f, cardW = 360f, cardH = 500f,
                hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
            )
            assertTrue("scale 单调不减", pose.scale >= prevScale - EPS)
            assertTrue("宽单调不减", pose.scaledWidth >= prevW - EPS)
            assertTrue("高单调不减", pose.scaledHeight >= prevH - EPS)
            prevScale = pose.scale
            prevW = pose.scaledWidth
            prevH = pose.scaledHeight
        }
        assertTrue("满进度 scale > 1", prevScale > 1f)
    }

    @Test
    fun portraitAndTabletRatios_allCoverAndStayProportional() {
        val hosts = listOf(
            1080f to 2400f,
            1440f to 3120f,
            1280f to 800f, // 平板横屏比例
        )
        for ((hostW, hostH) in hosts) {
            val cardW = 380f
            val cardH = 560f
            val pose = EgPopupExpandScale.pose(
                progress = 1f,
                cardX = (hostW - cardW) / 2f,
                cardY = (hostH - cardH) / 2f,
                cardW = cardW, cardH = cardH,
                hostW = hostW, hostH = hostH, cornerPx = CORNER,
            )
            assertTrue("${hostW}x${hostH} 宽覆盖", pose.scaledWidth >= hostW - EPS)
            assertTrue("${hostW}x${hostH} 高覆盖", pose.scaledHeight >= hostH - EPS)
            assertEquals(
                "${hostW}x${hostH} 等比",
                cardW / cardH,
                pose.scaledWidth / pose.scaledHeight,
                EPS,
            )
        }
    }

    @Test
    fun outOfRangeProgress_isClamped() {
        val base = EgPopupExpandScale.pose(
            progress = 0.5f,
            cardX = 120f, cardY = 300f, cardW = 360f, cardH = 500f,
            hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
        )
        val over = EgPopupExpandScale.pose(
            progress = 1.5f,
            cardX = 120f, cardY = 300f, cardW = 360f, cardH = 500f,
            hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
        )
        val under = EgPopupExpandScale.pose(
            progress = -0.5f,
            cardX = 120f, cardY = 300f, cardW = 360f, cardH = 500f,
            hostW = 1080f, hostH = 2400f, cornerPx = CORNER,
        )
        assertEquals(1f, over.progress, EPS)
        assertEquals(0f, under.progress, EPS)
        // 越界裁剪后不应产生负宽高。
        assertTrue(over.scaledWidth > 0f && over.scaledHeight > 0f)
        assertTrue(under.scaledWidth > 0f && under.scaledHeight > 0f)
        assertFalse(base.scale < 1f)
    }

    @Test
    fun invalidDimensions_fallbackToSafeSizes() {
        val pose = EgPopupExpandScale.pose(
            progress = 1f,
            cardX = 0f, cardY = 0f, cardW = 0f, cardH = 0f,
            hostW = 0f, hostH = 0f, cornerPx = CORNER,
        )
        assertTrue("非法尺寸兜底为正值", pose.scaledWidth > 0f && pose.scaledHeight > 0f)
        assertTrue("非法宿主兜底为正值", pose.scale > 0f)
    }
}

// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgPopupExpandScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 展开交叉淡变曲线与全屏自适应布局规格的纯计算测试。
 *
 * 不启动 Compose 节点：覆盖两态 alpha 端点 / 阈值边界 / 单调性 / 重叠区间和值，
 * 以及全屏自适应布局的正常字号、留白扣减、正文可用高度、不限宽等规格。
 */
class PopupExpandAdaptiveTest {

    private companion object {
        const val EPS = 1e-3f
        const val CORNER = 28f
    }

    private fun scaled(p: Float): Float = EgPopupExpandScale.scaledContentAlpha(p)
    private fun adaptive(p: Float): Float = EgPopupExpandScale.adaptiveContentAlpha(p)

    @Test
    fun crossfade_atZero_scaledOpaqueAdaptiveHidden() {
        assertEquals(1f, scaled(0f), EPS)
        assertEquals(0f, adaptive(0f), EPS)
    }

    @Test
    fun crossfade_atOne_scaledGoneAdaptiveOpaque() {
        assertEquals(0f, scaled(1f), EPS)
        assertEquals(1f, adaptive(1f), EPS)
    }

    @Test
    fun crossfade_beforeFadeStart_keepsOriginalScaledCard() {
        for (p in listOf(0f, 0.2f, EgPopupExpandScale.FadeStart)) {
            assertEquals("p=$p 缩放态保持不透明", 1f, scaled(p), EPS)
            assertEquals("p=$p 自适应层隐藏", 0f, adaptive(p), EPS)
        }
    }

    @Test
    fun crossfade_afterFadeEnds_adaptiveFullyOpaqueScaledGone() {
        for (p in listOf(EgPopupExpandScale.AdaptiveFadeEnd, 0.85f, 1f)) {
            assertEquals("p=$p 自适应层完全不透明", 1f, adaptive(p), EPS)
        }
        for (p in listOf(EgPopupExpandScale.ScaledFadeEnd, 0.8f, 1f)) {
            assertEquals("p=$p 缩放态内容退场", 0f, scaled(p), EPS)
        }
    }

    @Test
    fun crossfade_rampIsMonotonic() {
        var prevScaled = 1f
        var prevAdaptive = 0f
        for (i in 0..20) {
            val p = i / 20f
            val s = scaled(p)
            val a = adaptive(p)
            assertTrue("缩放态非增", s <= prevScaled + EPS)
            assertTrue("自适应态非减", a >= prevAdaptive - EPS)
            prevScaled = s
            prevAdaptive = a
        }
    }

    @Test
    fun crossfade_overlapSumStaysNearOne() {
        // 重叠区间 [FadeStart, ScaledFadeEnd] 内两态 alpha 和接近 1，不出现整层抽空的空档。
        for (i in 0..10) {
            val p = EgPopupExpandScale.FadeStart +
                (EgPopupExpandScale.ScaledFadeEnd - EgPopupExpandScale.FadeStart) * i / 10f
            val sum = scaled(p) + adaptive(p)
            assertTrue("p=$p sum=$sum 不应低于 0.83", sum >= 0.83f - EPS)
            assertTrue("p=$p sum=$sum 不应超过 1.02", sum <= 1.02f + EPS)
        }
    }

    @Test
    fun layoutSpec_fullscreen_normalScaleInsetsAndReservedBars() {
        val spec = EgPopupExpandScale.layoutSpec(
            hostW = 1080f,
            hostH = 2400f,
            safeTopPx = 100f,
            safeBottomPx = 80f,
            sideInsetPx = 48f,
            headerReservedPx = 60f,
            bottomBarReservedPx = 90f,
            scrollEnabled = true,
        )
        // 自适应层绝不乘 pose.scale / coverScale：文字缩放恒为 1。
        assertEquals(1f, spec.textScale, EPS)
        assertEquals(1080f - 2f * 48f, spec.contentWidth, EPS)
        assertEquals(2400f - 100f - 80f - 60f - 90f, spec.bodyHeight, EPS)
        assertTrue("正文可用高度为正", spec.bodyHeight > 0f)
        // 全屏铺宽，不套用卡片 0.94 / 420dp 限宽。
        assertNull(spec.maxContentWidth)
        assertTrue(spec.scrollEnabled)
    }

    @Test
    fun layoutSpec_narrowLandscapeTablet_allConstraintsHold() {
        val hosts = listOf(
            Triple(360f, 640f, "narrow"),
            Triple(800f, 360f, "landscape"),
            Triple(1280f, 800f, "tablet"),
        )
        for ((w, h, name) in hosts) {
            val spec = EgPopupExpandScale.layoutSpec(
                hostW = w,
                hostH = h,
                safeTopPx = 40f,
                safeBottomPx = 36f,
                sideInsetPx = 32f,
                headerReservedPx = 56f,
                bottomBarReservedPx = 84f,
                scrollEnabled = true,
            )
            assertTrue("$name 内容宽度为正", spec.contentWidth > 0f)
            assertTrue("$name 正文高度为正", spec.bodyHeight > 0f)
            assertTrue("$name 不做卡片限宽", spec.maxContentWidth == null)
            assertEquals("$name 字号不放大", 1f, spec.textScale, EPS)
        }
    }

    @Test
    fun layoutSpec_contentWidthIndependentOfCardAndCoverScale() {
        // contentWidth 只取决于宿主宽与两侧留白，与卡片尺寸 / 覆盖缩放系数无关。
        val a = EgPopupExpandScale.layoutSpec(1080f, 2000f, 0f, 0f, 48f, 0f, 0f, false)
        val b = EgPopupExpandScale.layoutSpec(1080f, 1200f, 0f, 0f, 48f, 0f, 0f, false)
        assertEquals(a.contentWidth, b.contentWidth, EPS)
        assertEquals(1f, a.textScale, EPS)
        assertFalse(a.scrollEnabled)
    }

    @Test
    fun pose_aspectMismatch_coversBothAxesWithoutStretch() {
        val cardW = 360f
        val cardH = 500f
        val pose = EgPopupExpandScale.pose(
            progress = 1f,
            cardX = 0f, cardY = 0f, cardW = cardW, cardH = cardH,
            hostW = 1280f, hostH = 800f, cornerPx = CORNER,
        )
        assertTrue("宽覆盖宿主", pose.scaledWidth >= 1280f - EPS)
        assertTrue("高覆盖宿主", pose.scaledHeight >= 800f - EPS)
        // 宽高比与原卡一致：scaleX == scaleY，无非等比拉伸。
        assertEquals(cardW / cardH, pose.scaledWidth / pose.scaledHeight, EPS)
    }
}

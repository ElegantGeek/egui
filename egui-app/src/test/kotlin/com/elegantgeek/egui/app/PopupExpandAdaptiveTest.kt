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
 * 上滑展开两阶段淡变曲线与全屏自适应布局规格的纯计算测试。
 *
 * 阶段 1：旧卡文字随放大早期淡出（只剩圆角空卡表面继续等比放大到铺满）；
 * 阶段 2：放大完成后，正常字号页面内容再渐显，两阶段不重叠、不出现双字叠影。
 */
class PopupExpandAdaptiveTest {

    private companion object {
        const val EPS = 1e-3f
        const val CORNER = 28f
    }

    private fun scaled(p: Float): Float = EgPopupExpandScale.scaledContentAlpha(p)
    private fun adaptive(p: Float): Float = EgPopupExpandScale.adaptiveContentAlpha(p)

    @Test
    fun endpoints_zeroKeepsCardText_oneShowsPageContent() {
        assertEquals(1f, scaled(0f), EPS)
        assertEquals(0f, adaptive(0f), EPS)
        assertEquals(0f, scaled(1f), EPS)
        assertEquals(1f, adaptive(1f), EPS)
    }

    @Test
    fun oldText_fadesOutEarlyWhileCardScales() {
        for (p in listOf(0f, 0.02f, EgPopupExpandScale.FadeStart)) {
            assertEquals("p=$p 旧内容保持不透明", 1f, scaled(p), EPS)
        }
        val mid = (EgPopupExpandScale.FadeStart + EgPopupExpandScale.ScaledFadeEnd) / 2f
        val midAlpha = scaled(mid)
        assertTrue("淡出中段介于 0/1", midAlpha > 0f && midAlpha < 1f)
        for (p in listOf(EgPopupExpandScale.ScaledFadeEnd, 0.5f, 0.8f, 1f)) {
            assertEquals("p=$p 旧内容已淡出", 0f, scaled(p), EPS)
        }
    }

    @Test
    fun pageContent_appearsOnlyNearFullscreen() {
        for (p in listOf(0f, 0.3f, EgPopupExpandScale.ScaledFadeEnd, 0.7f, EgPopupExpandScale.AdaptiveFadeStart)) {
            assertEquals("p=$p 页面内容尚未出现", 0f, adaptive(p), EPS)
        }
        val mid = (EgPopupExpandScale.AdaptiveFadeStart + EgPopupExpandScale.AdaptiveFadeEnd) / 2f
        val midAlpha = adaptive(mid)
        assertTrue("淡入中段介于 0/1", midAlpha > 0f && midAlpha < 1f)
        assertEquals("铺满后页面内容完整", 1f, adaptive(1f), EPS)
    }

    @Test
    fun phases_neverOverlap_noDoubleTextGhost() {
        assertTrue(
            "旧文字必须完全淡出后才允许页面文字出现",
            EgPopupExpandScale.ScaledFadeEnd < EgPopupExpandScale.AdaptiveFadeStart,
        )
        for (i in 0..100) {
            val p = i / 100f
            val s = scaled(p)
            val a = adaptive(p)
            assertTrue("p=$p 两态文字不得同时可见", s * a <= EPS)
            assertTrue("alpha 在 0..1", s in 0f..1f && a in 0f..1f)
        }
    }

    @Test
    fun ramps_areMonotonic() {
        var prevScaled = 1f
        var prevAdaptive = 0f
        for (i in 0..100) {
            val p = i / 100f
            val s = scaled(p)
            val a = adaptive(p)
            assertTrue("缩放态旧文字非增", s <= prevScaled + EPS)
            assertTrue("页面内容非减", a >= prevAdaptive - EPS)
            prevScaled = s
            prevAdaptive = a
        }
    }

    @Test
    fun contentRiseAndScale_happenDuringPageReveal() {
        val hostH = 800f
        assertEquals(hostH * 0.03f, EgPopupExpandScale.adaptiveContentTranslateY(0f, hostH), EPS)
        assertEquals(0f, EgPopupExpandScale.adaptiveContentTranslateY(1f, hostH), EPS)
        assertEquals(0.985f, EgPopupExpandScale.adaptiveContentScale(0f), EPS)
        assertEquals(1f, EgPopupExpandScale.adaptiveContentScale(1f), EPS)
        assertEquals(0.985f, EgPopupExpandScale.adaptiveContentScale(EgPopupExpandScale.AdaptiveFadeStart), EPS)
        val midProgress = (EgPopupExpandScale.AdaptiveFadeStart + EgPopupExpandScale.AdaptiveFadeEnd) / 2f
        val mid = EgPopupExpandScale.adaptiveContentTranslateY(midProgress, hostH)
        assertTrue(mid > 0f && mid < hostH * 0.03f)
    }

    @Test
    fun layoutSpec_fullscreen_normalScaleInsetsAndNoReservedHeader() {
        val spec = EgPopupExpandScale.layoutSpec(
            hostW = 1080f,
            hostH = 2400f,
            safeTopPx = 100f,
            safeBottomPx = 80f,
            sideInsetPx = 48f,
            headerReservedPx = 0f,
            bottomBarReservedPx = 90f,
            scrollEnabled = true,
        )
        assertEquals(1f, spec.textScale, EPS)
        assertEquals(1080f - 2f * 48f, spec.contentWidth, EPS)
        assertEquals(2400f - 100f - 80f - 0f - 90f, spec.bodyHeight, EPS)
        assertTrue("正文可用高度为正", spec.bodyHeight > 0f)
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
                headerReservedPx = 0f,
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
        assertEquals(cardW / cardH, pose.scaledWidth / pose.scaledHeight, EPS)
    }
}

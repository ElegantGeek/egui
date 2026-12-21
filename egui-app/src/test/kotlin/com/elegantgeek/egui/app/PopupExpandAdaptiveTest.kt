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
 * 不启动 Compose 节点：覆盖两态 alpha 端点 / 阈值边界 / 单调性 / 分层淡入顺序，
 * 以及全屏自适应布局的正常字号、留白扣减、正文可用高度、不限宽、无收起行预留等规格。
 */
class PopupExpandAdaptiveTest {

    private companion object {
        const val EPS = 1e-3f
        const val CORNER = 28f
    }

    private fun scaled(p: Float): Float = EgPopupExpandScale.scaledContentAlpha(p)
    private fun adaptive(p: Float): Float = EgPopupExpandScale.adaptiveContentAlpha(p)
    private fun bg(p: Float): Float = EgPopupExpandScale.adaptiveBackgroundAlpha(p)

    @Test
    fun crossfade_atZero_scaledOpaqueAdaptiveHidden() {
        assertEquals(1f, scaled(0f), EPS)
        assertEquals(0f, adaptive(0f), EPS)
        assertEquals(0f, bg(0f), EPS)
    }

    @Test
    fun crossfade_atOne_scaledGoneAdaptiveOpaque() {
        assertEquals(0f, scaled(1f), EPS)
        assertEquals(1f, adaptive(1f), EPS)
        assertEquals(1f, bg(1f), EPS)
    }

    @Test
    fun crossfade_beforeFadeStart_keepsOriginalScaledCard() {
        // 交接区前仍完整显示缩放态内容；背景开始铺底但自适应内容尚未出现，不会双字叠影。
        for (p in listOf(0f, 0.2f, 0.35f, EgPopupExpandScale.FadeStart)) {
            assertEquals("p=$p 缩放态保持不透明", 1f, scaled(p), EPS)
            assertEquals("p=$p 自适应内容隐藏", 0f, adaptive(p), EPS)
        }
        for (p in listOf(0f, 0.2f, EgPopupExpandScale.AdaptiveBgStart)) {
            assertEquals("p=$p 全屏背景尚未盖底", 0f, bg(p), EPS)
        }
        assertEquals("交接起点背景已完全铺底", 1f, bg(EgPopupExpandScale.FadeStart), EPS)
    }

    @Test
    fun crossfade_midProgress_neverFallsIntoBlankGap() {
        // 任意进度下两态内容 alpha 互补，总和恒为 1：慢拖到任何位置都不会出现“旧内容没了、新内容没来”。
        for (i in 0..100) {
            val p = i / 100f
            assertEquals("p=$p 不得出现双低透明空窗", 1f, scaled(p) + adaptive(p), EPS)
            assertTrue("p=$p 可见内容不为 0", scaled(p) + adaptive(p) > 0.99f)
        }
    }

    @Test
    fun handoff_isComplementaryAndBackgroundLeads() {
        // 提前把旧内容拖到 1.8 倍会裁切；太晚又会产生空屏。交接区收窄在中前段，
        // 两态内容共用同一段 ramp 严格互补，且背景在交接开始前已完全铺底。
        assertTrue(EgPopupExpandScale.FadeStart >= 0.38f)
        assertTrue(EgPopupExpandScale.ScaledFadeEnd <= 0.65f)
        assertEquals(EgPopupExpandScale.FadeStart, EgPopupExpandScale.AdaptiveFadeStart, EPS)
        assertEquals(EgPopupExpandScale.ScaledFadeEnd, EgPopupExpandScale.AdaptiveFadeEnd, EPS)
        assertTrue(EgPopupExpandScale.AdaptiveBgStart < EgPopupExpandScale.AdaptiveBgEnd)
        assertTrue(EgPopupExpandScale.AdaptiveBgEnd <= EgPopupExpandScale.FadeStart + EPS)
        for (p in listOf(EgPopupExpandScale.AdaptiveBgEnd, EgPopupExpandScale.FadeStart, 0.62f, 1f)) {
            assertEquals("p=$p 背景完全不透明", 1f, bg(p), EPS)
        }
        for (p in listOf(EgPopupExpandScale.AdaptiveFadeStart, 0.49f)) {
            assertEquals("p=$p 自适应内容尚未淡入", 0f, adaptive(p), EPS)
        }
    }

    @Test
    fun crossfade_afterFadeEnds_adaptiveFullyOpaqueScaledGone() {
        for (p in listOf(EgPopupExpandScale.AdaptiveFadeEnd, 0.98f, 1f)) {
            assertEquals("p=$p 自适应内容完全不透明", 1f, adaptive(p), EPS)
        }
        for (p in listOf(EgPopupExpandScale.ScaledFadeEnd, 0.98f, 1f)) {
            assertEquals("p=$p 缩放态内容退场", 0f, scaled(p), EPS)
        }
    }

    @Test
    fun crossfade_rampIsMonotonic() {
        var prevScaled = 1f
        var prevAdaptive = 0f
        var prevBg = 0f
        for (i in 0..100) {
            val p = i / 100f
            val s = scaled(p)
            val a = adaptive(p)
            val b = bg(p)
            assertTrue("缩放态非增", s <= prevScaled + EPS)
            assertTrue("自适应态非减", a >= prevAdaptive - EPS)
            assertTrue("背景非减", b >= prevBg - EPS)
            prevScaled = s
            prevAdaptive = a
            prevBg = b
        }
    }

    @Test
    fun contentRiseAndScaleEndpoints() {
        // 淡入期间轻微上升 + 缩放：起点位移最大 / 缩放 0.98，终点回 0 / 1。
        val hostH = 800f
        assertEquals(hostH * 0.03f, EgPopupExpandScale.adaptiveContentTranslateY(0f, hostH), EPS)
        assertEquals(0f, EgPopupExpandScale.adaptiveContentTranslateY(1f, hostH), EPS)
        assertEquals(0.98f, EgPopupExpandScale.adaptiveContentScale(0f), EPS)
        assertEquals(1f, EgPopupExpandScale.adaptiveContentScale(1f), EPS)
        val midProgress = (EgPopupExpandScale.AdaptiveFadeStart + EgPopupExpandScale.AdaptiveFadeEnd) / 2f
        val mid = EgPopupExpandScale.adaptiveContentTranslateY(midProgress, hostH)
        assertTrue(mid > 0f && mid < hostH * 0.03f)
    }

    @Test
    fun stackToolbarAlpha_fadesOutEarlyAndReturnsOnCollapse() {
        assertEquals(1f, EgPopupExpandScale.stackToolbarAlpha(0f), EPS)
        assertEquals(0f, EgPopupExpandScale.stackToolbarAlpha(EgPopupExpandScale.ChromeFadeEnd), EPS)
        assertEquals(0f, EgPopupExpandScale.stackToolbarAlpha(0.8f), EPS)
        assertEquals(0f, EgPopupExpandScale.stackToolbarAlpha(1f), EPS)
        var prev = 1f
        for (i in 0..100) {
            val v = EgPopupExpandScale.stackToolbarAlpha(i / 100f)
            assertTrue(v <= prev + EPS)
            assertTrue(v in 0f..1f)
            prev = v
        }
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
        // 自适应层绝不乘 pose.scale / coverScale：文字缩放恒为 1。
        assertEquals(1f, spec.textScale, EPS)
        assertEquals(1080f - 2f * 48f, spec.contentWidth, EPS)
        // 全屏页不再预留收起行 / 顶部横条高度。
        assertEquals(2400f - 100f - 80f - 0f - 90f, spec.bodyHeight, EPS)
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

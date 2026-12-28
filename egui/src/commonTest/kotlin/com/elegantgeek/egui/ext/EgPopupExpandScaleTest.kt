// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.math.abs

class EgPopupExpandScaleTest {
    private val cardX = 50f
    private val cardY = 100f
    private val cardW = 400f
    private val cardH = 600f
    private val hostW = 500f
    private val hostH = 900f
    private val corner = 28f
    private val coverScale = maxOf(hostW / cardW, hostH / cardH) // 1.5

    private fun pose(p: Float) = EgPopupExpandScale.pose(
        progress = p,
        cardX = cardX,
        cardY = cardY,
        cardW = cardW,
        cardH = cardH,
        hostW = hostW,
        hostH = hostH,
        cornerPx = corner,
    )

    @Test
    fun endpointsStartAtCardAndEndCoveringHost() {
        val start = pose(0f)
        assertEquals(1f, start.scaleX, 1e-5f)
        assertEquals(1f, start.scaleY, 1e-5f)
        assertEquals(1f, start.scale, 1e-5f)
        assertEquals(cardW, start.scaledWidth, 1e-3f)
        assertEquals(cardH, start.scaledHeight, 1e-3f)
        assertEquals(cardX, start.left, 1e-3f)
        assertEquals(cardY, start.top, 1e-3f)
        assertEquals(corner, start.cornerPx, 1e-3f)

        val end = pose(1f)
        assertEquals(coverScale, end.scaleX, 1e-4f)
        assertEquals(coverScale, end.scaleY, 1e-4f)
        assertEquals(coverScale, end.scale, 1e-4f)
        assertEquals(cardW * coverScale, end.scaledWidth, 1e-2f)
        assertEquals(cardH * coverScale, end.scaledHeight, 1e-2f)
        assertTrue(end.scaledWidth >= hostW && end.scaledHeight >= hostH)
        assertEquals(hostW / 2f, end.scaledCenterX, 1e-3f)
        assertEquals(hostH / 2f, end.scaledCenterY, 1e-3f)
        assertTrue(end.left <= 0f && end.top <= 0f)
        assertEquals(0f, end.cornerPx, 1e-4f)
    }

    @Test
    fun scaleIsUniformAndMonotonicAtEveryProgress() {
        val samples = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        var prevScale = 1f
        for (p in samples) {
            val cur = pose(p)
            val expectedScale = 1f + (coverScale - 1f) * p
            assertEquals(expectedScale, cur.scale, 1e-4f)
            assertEquals(cur.scale, cur.scaleX, 1e-5f)
            assertEquals(cur.scale, cur.scaleY, 1e-5f)
            // 等比：宽高放大倍率相同
            assertEquals(cur.scaledHeight / cardH, cur.scaledWidth / cardW, 1e-4f)
            assertTrue(cur.scale >= prevScale - 1e-5f, "scale regressed at p=$p")
            prevScale = cur.scale
        }
    }

    @Test
    fun centerInterpolatesLinearlyBetweenCardAndHost() {
        val cardCenterX = cardX + cardW / 2f
        val cardCenterY = cardY + cardH / 2f
        val hostCenterX = hostW / 2f
        val hostCenterY = hostH / 2f
        for (p in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val cur = pose(p)
            assertEquals(cardCenterX + (hostCenterX - cardCenterX) * p, cur.scaledCenterX, 1e-3f)
            assertEquals(cardCenterY + (hostCenterY - cardCenterY) * p, cur.scaledCenterY, 1e-3f)
        }
    }

    @Test
    fun cornerRoundnessAndShrinkHelpers() {
        assertEquals(1f, EgPopupExpandScale.cornerRoundness(0f), 1e-6f)
        assertEquals(1f + EgPopupExpandScale.CornerRoundnessBoost,
            EgPopupExpandScale.cornerRoundness(EgPopupExpandScale.CornerShrinkStart), 1e-6f)
        assertEquals(1.30f, EgPopupExpandScale.cornerRoundness(EgPopupExpandScale.CornerShrinkStart), 1e-6f)

        assertEquals(0f, EgPopupExpandScale.cornerShrink(0f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.cornerShrink(EgPopupExpandScale.CornerShrinkStart), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.cornerShrink(1f), 1e-6f)
    }

    @Test
    fun cornerIsRoundedMidwayThenSmoothlyCollapsesToZero() {
        // 中段（p=0.5）圆角比原始卡更圆润。
        assertTrue(pose(0.5f).cornerPx > corner, "midway corner should be rounder")

        // [0, CornerShrinkStart]：圆角单调不减（缩放与圆润增益均递增）。
        val steps = 100
        var prev = pose(0f).cornerPx
        for (i in 1..steps) {
            val p = EgPopupExpandScale.CornerShrinkStart * i / steps
            val cur = pose(p).cornerPx
            assertTrue(cur >= prev - 1e-4f, "corner regressed before shrink start at p=$p")
            prev = cur
        }

        // [CornerShrinkStart, 1]：圆角单调递减到 0。
        prev = pose(EgPopupExpandScale.CornerShrinkStart).cornerPx
        for (i in 1..steps) {
            val p = EgPopupExpandScale.CornerShrinkStart +
                (1f - EgPopupExpandScale.CornerShrinkStart) * i / steps
            val cur = pose(p).cornerPx
            assertTrue(cur <= prev + 1e-4f, "corner rose during shrink at p=$p")
            prev = cur
        }
        assertEquals(0f, pose(1f).cornerPx, 1e-4f)
    }

    @Test
    fun progressIsClampedToZeroToOne() {
        assertEquals(pose(0f).scale, pose(-1f).scale, 1e-5f)
        assertEquals(pose(0f).cornerPx, pose(-1f).cornerPx, 1e-3f)
        assertEquals(pose(1f).scale, pose(2f).scale, 1e-5f)
        assertEquals(pose(1f).cornerPx, pose(2f).cornerPx, 1e-4f)
    }

    @Test
    fun contentAlphaAndLayoutSpecSmoke() {
        // 缩放态旧内容：起点不透明，终点淡出为 0。
        assertEquals(1f, EgPopupExpandScale.scaledContentAlpha(0f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.scaledContentAlpha(1f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.scaledContentAlpha(EgPopupExpandScale.ScaledFadeEnd), 1e-6f)

        // 展开中全屏内容提前渐显：与旧内容淡出交叉，旧内容归零时新内容已可见，不出现空白卡面。
        assertEquals(0f, EgPopupExpandScale.expandPageAlpha(0f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.expandPageAlpha(EgPopupExpandScale.ExpandPageFadeStart), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.expandPageAlpha(EgPopupExpandScale.ExpandPageFadeEnd), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.expandPageAlpha(1f), 1e-6f)
        assertTrue(EgPopupExpandScale.ExpandPageFadeStart < EgPopupExpandScale.ScaledFadeEnd)
        assertTrue(EgPopupExpandScale.expandPageAlpha(EgPopupExpandScale.ScaledFadeEnd) > 0.2f)
        var prevExpandAlpha = 0f
        for (i in 1..40) {
            val a = EgPopupExpandScale.expandPageAlpha(i / 40f)
            assertTrue(a >= prevExpandAlpha - 1e-6f)
            prevExpandAlpha = a
        }

        // 收起阶段方向性淡化：页面 p=1→1、p<=0.62 归零；卡内容 p>=0.64 为 0、p<=0.34 为 1。
        assertEquals(1f, EgPopupExpandScale.collapsePageAlpha(1f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.collapsePageAlpha(EgPopupExpandScale.CollapsePageFadeEnd), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.collapseCardAlpha(1f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.collapseCardAlpha(EgPopupExpandScale.CollapseCardFadeStart), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.collapseCardAlpha(EgPopupExpandScale.CollapseCardFadeEnd), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.collapseCardAlpha(0f), 1e-6f)
        assertTrue(EgPopupExpandScale.ExpandFrameComplete <= EgPopupExpandScale.BlendEnd + 1e-6f)

        // 展开方向性透明度：卡内容在略超原卡宽前淡完，全屏页面在铺满后才淡入（无叠影、无巨大裁切字）。
        assertEquals(1f, EgPopupExpandScale.openCardAlpha(0f), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.openCardAlpha(EgPopupExpandScale.OpenCardFadeStart), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.openCardAlpha(EgPopupExpandScale.OpenCardFadeEnd), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.openPageAlpha(0f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.openPageAlpha(EgPopupExpandScale.OpenPageFadeStart), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.openPageAlpha(1f), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.collapsePageAlpha(1f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.collapsePageAlpha(EgPopupExpandScale.CollapsePageFadeEnd), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.collapseCardAlpha(1f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.collapseCardAlpha(EgPopupExpandScale.CollapseCardFadeStart), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.collapseCardAlpha(0f), 1e-6f)
        assertTrue(EgPopupExpandScale.OpenCardFadeEnd < 0.25f)
        assertTrue(EgPopupExpandScale.OpenPageFadeStart >= EgPopupExpandScale.ExpandFrameComplete)
        assertTrue(EgPopupExpandScale.CollapsePageFadeEnd >= EgPopupExpandScale.CollapseShrinkStart)

        // 全屏自适应内容：reveal 0→0、1→1。
        assertEquals(0f, EgPopupExpandScale.pageContentAlpha(0f), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.pageContentAlpha(1f), 1e-6f)

        // 收起阶段页面内容：progress=1 为 1，progress=0 为 0。
        assertEquals(1f, EgPopupExpandScale.collapseReveal(1f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.collapseReveal(0f), 1e-6f)

        // 内容互补融合（0.26.x）：p<=BlendStart 全缩放态、p>=BlendEnd 全屏、全程单调且与缩放态互补和为 1。
        assertEquals(0f, EgPopupExpandScale.contentBlendAlpha(0f), 1e-6f)
        assertEquals(0f, EgPopupExpandScale.contentBlendAlpha(EgPopupExpandScale.BlendStart), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.contentBlendAlpha(EgPopupExpandScale.BlendEnd), 1e-6f)
        assertEquals(1f, EgPopupExpandScale.contentBlendAlpha(1f), 1e-6f)
        var prevBlend = 0f
        for (i in 1..60) {
            val b = EgPopupExpandScale.contentBlendAlpha(i / 60f)
            assertTrue(b >= prevBlend - 1e-6f)
            prevBlend = b
        }

        val spec = EgPopupExpandScale.layoutSpec(
            hostW = 500f, hostH = 900f,
            safeTopPx = 24f, safeBottomPx = 20f,
            sideInsetPx = 16f, headerReservedPx = 0f,
            bottomBarReservedPx = 64f, scrollEnabled = true,
        )
        assertEquals(1f, spec.textScale, 1e-6f)
        assertEquals(468f, spec.contentWidth, 1e-3f)
        assertTrue(spec.bodyHeight > 0f)
        assertTrue(spec.scrollEnabled)
        assertTrue(abs(EgPopupExpandScale.pageContentScale(0f) - 0.985f) < 1e-6f)
        assertEquals(1f, EgPopupExpandScale.pageContentScale(1f), 1e-6f)
    }
    @Test
    fun startPoseMatchesDraggedWholeCardAndConvergesToHostCover() {
        val startLift = 72f
        val startScale = 1.022f
        val start = EgPopupExpandScale.pose(
            progress = 0f,
            cardX = cardX, cardY = cardY, cardW = cardW, cardH = cardH,
            hostW = hostW, hostH = hostH, cornerPx = corner,
            startLiftPx = startLift, startScale = startScale,
        )
        // p=0 精确等于拖动最后一帧：整卡上移 startLift、缩放 startScale，中心 x 不变
        assertEquals(startScale, start.scale, 1e-5f)
        assertEquals(cardX + cardW / 2f, start.scaledCenterX, 1e-3f)
        assertEquals(cardY + cardH / 2f - startLift, start.scaledCenterY, 1e-3f)
        assertEquals(cardW * startScale, start.scaledWidth, 1e-3f)
        assertEquals(cardH * startScale, start.scaledHeight, 1e-3f)

        val end = EgPopupExpandScale.pose(
            progress = 1f,
            cardX = cardX, cardY = cardY, cardW = cardW, cardH = cardH,
            hostW = hostW, hostH = hostH, cornerPx = corner,
            startLiftPx = startLift, startScale = startScale,
        )
        assertEquals(pose(1f).scale, end.scale, 1e-5f)
        assertEquals(pose(1f).scaledCenterY, end.scaledCenterY, 1e-3f)
        assertEquals(0f, end.cornerPx, 1e-4f)

        // 中途比例单调且中心从抬升位置平滑走向宿主中心
        var prevCenterY = start.scaledCenterY
        var prevScale = start.scale
        for (i in 1..20) {
            val p = i / 20f
            val cur = EgPopupExpandScale.pose(
                progress = p,
                cardX = cardX, cardY = cardY, cardW = cardW, cardH = cardH,
                hostW = hostW, hostH = hostH, cornerPx = corner,
                startLiftPx = startLift, startScale = startScale,
            )
            val dPrev = kotlin.math.abs(prevCenterY - hostH / 2f)
            val dCur = kotlin.math.abs(cur.scaledCenterY - hostH / 2f)
            assertTrue(dCur <= dPrev + 1e-3f, "centerY moved away from host center at p=$p")
            assertTrue(cur.scale >= prevScale - 1e-5f, "scale regressed at p=$p")
            assertEquals(cur.scale, cur.scaleX, 1e-5f)
            assertEquals(cur.scale, cur.scaleY, 1e-5f)
            prevCenterY = cur.scaledCenterY
            prevScale = cur.scale
        }
    }

}

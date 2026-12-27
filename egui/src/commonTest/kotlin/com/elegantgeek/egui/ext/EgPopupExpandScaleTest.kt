// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.math.abs
import kotlin.math.sqrt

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
        assertEquals(cardW * coverScale, end.scaledWidth, 1e-2f)
        assertEquals(cardH * coverScale, end.scaledHeight, 1e-2f)
        assertTrue(end.scaledWidth >= hostW && end.scaledHeight >= hostH)
        assertEquals(hostW / 2f, end.scaledCenterX, 1e-3f)
        assertEquals(hostH / 2f, end.scaledCenterY, 1e-3f)
        assertEquals(0f, end.cornerPx, 1e-4f)
    }

    @Test
    fun heightGrowsFasterThanWidthAtEveryIntermediateProgress() {
        var prev = pose(0f)
        for (i in 1 until 20) {
            val p = i / 20f
            val cur = pose(p)
            val heightGrowth = cur.scaledHeight / cardH
            val widthGrowth = cur.scaledWidth / cardW
            assertTrue(heightGrowth > widthGrowth, "p=$p height=$heightGrowth width=$widthGrowth")
            assertTrue(cur.scaleY > cur.scaleX, "p=$p scaleY=${cur.scaleY} scaleX=${cur.scaleX}")
            // 宽高单调不倒退
            assertTrue(cur.scaledWidth >= prev.scaledWidth - 1e-3f, "width regressed at p=$p")
            assertTrue(cur.scaledHeight >= prev.scaledHeight - 1e-3f, "height regressed at p=$p")
            assertTrue(abs(cur.scale - sqrt(cur.scaleX * cur.scaleY)) < 1e-5f)
            prev = cur
        }
    }

    @Test
    fun progressIsClampedAndCollapseUsesSameCurve() {
        assertEquals(pose(0f), pose(-1f))
        assertEquals(pose(1f), pose(2f))
        val nearEnd = pose(0.999f)
        val end = pose(1f)
        assertTrue(abs(nearEnd.scaledHeight - end.scaledHeight) < 1f)
        assertTrue(abs(nearEnd.scaledWidth - end.scaledWidth) < 1f)
        // 收起只是进度反向：中间进度姿态严格介于原卡与铺满终点之间，宽高均单调放大
        val p = 0.3f
        val mid = pose(p)
        assertTrue(mid.scaleX > 1f && mid.scaleX < coverScale)
        assertTrue(mid.scaleY > 1f && mid.scaleY < coverScale)
        assertTrue(mid.scaledWidth > cardW && mid.scaledWidth < cardW * coverScale)
        assertTrue(mid.scaledHeight > cardH && mid.scaledHeight < cardH * coverScale)
    }
}

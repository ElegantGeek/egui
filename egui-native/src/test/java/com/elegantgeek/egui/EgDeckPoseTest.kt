package com.elegantgeek.egui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 牌堆姿态：重点是**槽位边界必须连续**。
 * 不连续的表现是"翻到第二张时整叠牌突然跳一下"，肉眼非常明显。
 */
class EgDeckPoseTest {

    private val w = 1000f
    private val xStep = 30f
    private val yStep = 40f
    private val eps = 1e-3f

    private fun pose(slot: Float, leavingRight: Boolean = false) =
        EgDeckPoseMath.pose(slot, w, xStep, yStep, leavingRight)

    @Test
    fun `前卡没有位移没有缩放`() {
        val p = pose(0f)
        assertEquals(0f, p.x, eps)
        assertEquals(0f, p.y, eps)
        assertEquals(1f, p.scale, eps)
        assertEquals(1f, p.alpha, eps)
        assertEquals(100f, p.z, eps)
    }

    @Test
    fun `第二张是十dp与负十二dp`() {
        val p = pose(1f)
        assertEquals(xStep, p.x, eps)
        assertEquals(-yStep, p.y, eps)
        assertEquals(0.98f, p.scale, eps)
        assertEquals(0.88f, p.alpha, eps)
        assertEquals(90f, p.z, eps)
    }

    @Test
    fun `第三张是二十dp与负二十四dp`() {
        val p = pose(2f)
        assertEquals(2 * xStep, p.x, eps)
        assertEquals(-2 * yStep, p.y, eps)
        assertEquals(0.96f, p.scale, eps)
        assertEquals(0.72f, p.alpha, eps)
        assertEquals(80f, p.z, eps)
    }

    @Test
    fun `slot 等于 1 处左右两端连续`() {
        val left = pose(0.9999f)
        val right = pose(1f)
        assertEquals(right.x, left.x, 0.01f)
        assertEquals(right.y, left.y, 0.01f)
        assertEquals(right.scale, left.scale, 1e-4f)
        assertEquals(right.alpha, left.alpha, 1e-4f)
        assertEquals(right.z, left.z, 0.01f)
    }

    @Test
    fun `slot 等于 2 处左右两端连续`() {
        val left = pose(1.9999f)
        val right = pose(2f)
        assertEquals(right.x, left.x, 0.01f)
        assertEquals(right.y, left.y, 0.01f)
        assertEquals(right.scale, left.scale, 1e-4f)
        assertEquals(right.alpha, left.alpha, 1e-4f)
        assertEquals(right.z, left.z, 0.01f)
    }

    @Test
    fun `再往后回到前卡形态`() {
        val far = pose(3f)
        assertEquals(0f, far.x, eps)
        assertEquals(0f, far.y, eps)
        assertEquals(1f, far.scale, eps)
        assertEquals(1f, far.alpha, eps)
    }

    @Test
    fun `左滑离场是整张卡宽往外走`() {
        val p = pose(-1f)
        assertEquals(-w * EgDeckPoseMath.LEAVE_RATIO, p.x, eps)
        assertEquals(1f - 0.09f, p.scale, eps)
        assertEquals(1f - 0.78f, p.alpha, eps)
        // 半程只走一半
        val half = pose(-0.5f)
        assertEquals(-w * EgDeckPoseMath.LEAVE_RATIO * 0.5f, half.x, eps)
    }

    @Test
    fun `右滑离场方向相反`() {
        val p = pose(0.5f, leavingRight = true)
        assertEquals(w * EgDeckPoseMath.LEAVE_RATIO * 0.5f, p.x, eps)
    }

    @Test
    fun `位移在 0 到 2 之间单调`() {
        // 只测 0..2：slot &gt;= 2 之后是"回到前卡形态"的复位区间，位移会回落到 0
        var lastX = -Float.MAX_VALUE
        var i = 0
        while (i <= 20) {
            val p = pose(i / 10f)
            assertTrue("槽位越大越靠右", p.x >= lastX - 1e-3f)
            lastX = p.x
            i++
        }
    }
}
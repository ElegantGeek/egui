package com.elegantgeek.egui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EgMathTest {

    private val eps = 1e-4f

    @Test
    fun `lerp 端点与中点`() {
        assertEquals(0f, EgMath.lerp(0f, 100f, 0f), eps)
        assertEquals(100f, EgMath.lerp(0f, 100f, 1f), eps)
        assertEquals(50f, EgMath.lerp(0f, 100f, 0.5f), eps)
    }

    @Test
    fun `lerp 越界会被夹住`() {
        assertEquals(0f, EgMath.lerp(0f, 100f, -3f), eps)
        assertEquals(100f, EgMath.lerp(0f, 100f, 4f), eps)
    }

    @Test
    fun `lerpInt 取整`() {
        assertEquals(33, EgMath.lerpInt(0, 100, 0.33f))
        assertEquals(100, EgMath.lerpInt(0, 100, 1f))
    }

    @Test
    fun `inverseLerp 反向定位`() {
        assertEquals(0.5f, EgMath.inverseLerp(10f, 20f, 15f), eps)
        assertEquals(0f, EgMath.inverseLerp(10f, 20f, 5f), eps)
        assertEquals(1f, EgMath.inverseLerp(10f, 20f, 25f), eps)
        // from == to 时不能除零
        assertEquals(0f, EgMath.inverseLerp(7f, 7f, 7f), eps)
    }

    @Test
    fun `cellFraction 格中心返回 i 加 0_5`() {
        // 左边界 100，每格 200：第 0 格中心 200，第 1 格中心 400
        assertEquals(0.5f, EgMath.cellFraction(200f, 100f, 200f), eps)
        assertEquals(1.5f, EgMath.cellFraction(400f, 100f, 200f), eps)
        assertEquals(0f, EgMath.cellFraction(100f, 100f, 200f), eps)
    }

    @Test
    fun `cellAt 用 floor 而不是 round`() {
        // 关键用例：手指在第 0 格中心（raw = 0.5），round 会错判成第 1 格
        assertEquals(0, EgMath.cellAt(200f, 100f, 200f, 3))
        // 第 1 格中心 raw = 1.5，round 会错判成第 2 格
        assertEquals(1, EgMath.cellAt(400f, 100f, 200f, 3))
        assertEquals(2, EgMath.cellAt(600f, 100f, 200f, 3))
    }

    @Test
    fun `cellAt 越界夹到首末格`() {
        assertEquals(0, EgMath.cellAt(-500f, 100f, 200f, 3))
        assertEquals(2, EgMath.cellAt(9999f, 100f, 200f, 3))
    }

    @Test
    fun `cellAt 单格与非法宽度`() {
        assertEquals(0, EgMath.cellAt(500f, 0f, 500f, 1))
        assertEquals(0, EgMath.cellAt(500f, 0f, 0f, 3))
    }

    @Test
    fun `lensFraction 扣掉半格并夹在 0 到 count减1`() {
        // 第 0 格中心 → 0；第 2 格中心 → 2
        assertEquals(0f, EgMath.lensFraction(200f, 100f, 200f, 3), eps)
        assertEquals(2f, EgMath.lensFraction(600f, 100f, 200f, 3), eps)
        // 越界不会跑到负值或超过末格
        assertEquals(0f, EgMath.lensFraction(-900f, 100f, 200f, 3), eps)
        assertEquals(2f, EgMath.lensFraction(9999f, 100f, 200f, 3), eps)
    }
}
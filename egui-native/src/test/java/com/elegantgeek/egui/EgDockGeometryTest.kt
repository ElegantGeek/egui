package com.elegantgeek.egui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Dock 几何：这里每一个断言都对应来源 App 里真实踩过的坑。
 * 下面统一用 1080 宽、dp=3 的换算举例：
 * side=66、ballD=186、gap=36 → 胶囊 726、每格 242、胶囊左边界 66、右边界 792。
 */
class EgDockGeometryTest {

    private fun geo(centered: Boolean = false, count: Int = 3) = EgDockGeometry(
        stageWidth = 1080f,
        sideMargin = 66f,
        ballDiameter = 186f,
        gap = 36f,
        itemCount = count,
        centered = centered
    )

    private val eps = 1e-3f

    @Test
    fun `胶囊宽度扣掉边距球与间隙`() {
        val g = geo()
        assertEquals(726f, g.barWidth, eps)
        assertEquals(726f / 3f, g.itemWidth, eps)
        assertEquals(66f, g.barLeft, eps)
        assertEquals(792f, g.barRight, eps)
        assertEquals(828f, g.ballLeft, eps)
    }

    @Test
    fun `球隐藏后胶囊右移居中`() {
        val g = geo(centered = true)
        // (1080 - 726) / 2 - 66 = 111
        assertEquals(111f, g.centerShiftPx, eps)
        assertEquals(177f, g.barLeft, eps)
        assertEquals(903f, g.barRight, eps)
    }

    @Test
    fun `命中判定跟着居中位移走`() {
        val normal = geo()
        val centered = geo(centered = true)
        // 居中后第一格左边界 177，普通态 66
        assertEquals(0, normal.cellAt(70f, 20f, 186f))
        assertEquals(-1, centered.cellAt(70f, 20f, 186f))
        assertEquals(0, centered.cellAt(180f, 20f, 186f))
    }

    @Test
    fun `格子内任意位置命中正确格`() {
        val g = geo()
        assertEquals(0, g.cellAt(66f, 20f, 186f))
        assertEquals(0, g.cellAt(66f + 241f, 20f, 186f))
        assertEquals(1, g.cellAt(66f + 242f, 20f, 186f))
        assertEquals(1, g.cellAt(66f + 242f + 120f, 20f, 186f))
        assertEquals(2, g.cellAt(66f + 242f * 2f, 20f, 186f))
        assertEquals(2, g.cellAt(792f, 20f, 186f))
    }

    @Test
    fun `胶囊两侧空白不接手势`() {
        val g = geo()
        assertEquals(-1, g.cellAt(65f, 20f, 186f))
        assertEquals(-1, g.cellAt(793f, 20f, 186f))
        assertEquals(-1, g.cellAt(900f, 20f, 186f))
    }

    @Test
    fun `底部留白与条外纵向也不接手势`() {
        val g = geo()
        assertEquals(-1, g.cellAt(100f, -1f, 186f))
        assertEquals(-1, g.cellAt(100f, 187f, 186f))
        assertEquals(-1, g.cellAt(100f, 220f, 186f))
    }

    @Test
    fun `镜片位置在格中心即为整数格`() {
        val g = geo()
        assertEquals(0f, g.lensFractionAt(66f + 121f), eps)
        assertEquals(1f, g.lensFractionAt(66f + 242f + 121f), eps)
        assertEquals(2f, g.lensFractionAt(66f + 242f * 2f + 121f), eps)
        // 夹到 0..2
        assertEquals(0f, g.lensFractionAt(-500f), eps)
        assertEquals(2f, g.lensFractionAt(5000f), eps)
    }

    @Test
    fun `球命中带容错`() {
        val g = geo()
        assertTrue(g.hitBall(830f, 20f, 186f))
        assertTrue(g.hitBall(824f, 20f, 186f, slop = 8f))
        assertFalse(g.hitBall(600f, 20f, 186f))
        assertFalse(g.hitBall(900f, 300f, 186f))
    }

    @Test
    fun `两格管理条也能正确分格`() {
        val g = geo(count = 2)
        assertEquals(363f, g.itemWidth, eps)
        assertEquals(0, g.cellAt(70f, 10f, 186f))
        assertEquals(1, g.cellAt(66f + 363f, 10f, 186f))
    }
}
package com.elegantgeek.egui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Dock 几何：这里每一个断言都对应来源 App 里真实踩过的坑。
 * 下面统一用 1080 宽、dp=3 的换算举例：side=66 → 胶囊 948、每格 316、左边界 66、右边界 1014。
 */
class EgDockGeometryTest {

    private fun geo(count: Int = 3) = EgDockGeometry(
        stageWidth = 1080f,
        sideMargin = 66f,
        itemCount = count
    )

    private val eps = 1e-3f

    @Test
    fun `胶囊宽度扣掉两侧边距`() {
        val g = geo()
        assertEquals(948f, g.barWidth, eps)
        assertEquals(948f / 3f, g.itemWidth, eps)
        assertEquals(66f, g.barLeft, eps)
        assertEquals(1014f, g.barRight, eps)
    }

    @Test
    fun `格子内任意位置命中正确格`() {
        val g = geo()
        assertEquals(0, g.cellAt(66f, 20f, 186f))
        assertEquals(0, g.cellAt(66f + 315f, 20f, 186f))
        assertEquals(1, g.cellAt(66f + 316f, 20f, 186f))
        assertEquals(1, g.cellAt(66f + 316f + 120f, 20f, 186f))
        assertEquals(2, g.cellAt(66f + 316f * 2f, 20f, 186f))
        assertEquals(2, g.cellAt(1014f, 20f, 186f))
    }

    @Test
    fun `胶囊两侧空白不接手势`() {
        val g = geo()
        assertEquals(-1, g.cellAt(65f, 20f, 186f))
        assertEquals(-1, g.cellAt(1015f, 20f, 186f))
        // 无球胶囊：原居中球位现在是正常的第三格命中区。
        assertEquals(2, g.cellAt(900f, 20f, 186f))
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
        assertEquals(0f, g.lensFractionAt(66f + 158f), eps)
        assertEquals(1f, g.lensFractionAt(66f + 316f + 158f), eps)
        assertEquals(2f, g.lensFractionAt(66f + 316f * 2f + 158f), eps)
        // 夹到 0..2
        assertEquals(0f, g.lensFractionAt(-500f), eps)
        assertEquals(2f, g.lensFractionAt(5000f), eps)
    }

    @Test
    fun `两格管理条也能正确分格`() {
        val g = geo(count = 2)
        assertEquals(474f, g.itemWidth, eps)
        assertEquals(0, g.cellAt(70f, 10f, 186f))
        assertEquals(1, g.cellAt(66f + 474f, 10f, 186f))
    }

    @Test
    fun `空格数不除零`() {
        val g = EgDockGeometry(stageWidth = 1080f, sideMargin = 66f, itemCount = 0)
        assertTrue(g.itemWidth == 0f)
    }
}

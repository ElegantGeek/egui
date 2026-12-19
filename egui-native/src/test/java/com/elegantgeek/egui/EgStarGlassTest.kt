package com.elegantgeek.egui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 星芒几何：四段三次贝塞尔的控制点（K = 0.275）与旋转对称。
 * EgStarGlass.starCubics 是纯函数（只吐 FloatArray），Path 构建留给 android.graphics，
 * 所以这里能在不带 Robolectric 的 JVM 单测里直接验证轮廓。
 */
class EgStarGlassTest {

    private val cx = 100f
    private val cy = 100f
    private val half = 50f

    @Test
    fun `四段三次贝塞尔共 32 个数`() {
        val c = EgStarGlass.starCubics(cx, cy, half)
        assertEquals(4 * 8, c.size)
    }

    @Test
    fun `四根翼尖落在上下左右四个轴上`() {
        val c = EgStarGlass.starCubics(cx, cy, half)
        // 每段的起点 = 一根翼尖
        assertEquals(cx, c[0], 0f);         assertEquals(cy - half, c[1], 0f)   // 上
        assertEquals(cx + half, c[8], 0f);  assertEquals(cy, c[9], 0f)          // 右
        assertEquals(cx, c[16], 0f);        assertEquals(cy + half, c[17], 0f)   // 下
        assertEquals(cx - half, c[24], 0f); assertEquals(cy, c[25], 0f)         // 左
        // 最后一段的终点回到上尖，路径闭合
        assertEquals(c[0], c[30], 0f);      assertEquals(c[1], c[31], 0f)
    }

    @Test
    fun `控制点按 K 沿翼尖轴线往中心收`() {
        val k = EgDimens.STAR_BEZIER_K
        val ctrl = half * k
        val c = EgStarGlass.starCubics(cx, cy, half)

        // 上尖 → 右尖：c1 在 y 轴上（cy - c），c2 在 x 轴上（cx + c）
        assertEquals(cx, c[2], 1e-4f);        assertEquals(cy - ctrl, c[3], 1e-4f)
        assertEquals(cx + ctrl, c[4], 1e-4f); assertEquals(cy, c[5], 1e-4f)
        // 右尖 → 下尖：c1 在 x 轴上，c2 在 y 轴上
        assertEquals(cx + ctrl, c[10], 1e-4f); assertEquals(cy, c[11], 1e-4f)
        assertEquals(cx, c[12], 1e-4f);        assertEquals(cy + ctrl, c[13], 1e-4f)
    }

    @Test
    fun `默认 K 就是 0_275`() {
        assertEquals(0.275f, EgDimens.STAR_BEZIER_K, 0f)
        val implicit = EgStarGlass.starCubics(cx, cy, half)
        val explicit = EgStarGlass.starCubics(cx, cy, half, 0.275f)
        for (i in implicit.indices) assertEquals(explicit[i], implicit[i], 0f)
    }

    @Test
    fun `四段关于圆心旋转对称`() {
        // 上尖 → 右尖 这一段顺时针转 90°：(dx, dy) → (-dy, dx)，应当等于 右尖 → 下尖 那一段
        val c = EgStarGlass.starCubics(cx, cy, half)
        for (seg in 0 until 3) {
            val a = seg * 8
            val b = (seg + 1) * 8
            // 每段的 4 个点：P0, C1, C2, P1
            for (p in 0 until 4) {
                val x = c[a + p * 2] - cx
                val y = c[a + p * 2 + 1] - cy
                val rx = cx - y
                val ry = cy + x
                assertEquals("段 $seg 点 $p 的 x 不满足旋转对称", rx, c[b + p * 2], 1e-3f)
                assertEquals("段 $seg 点 $p 的 y 不满足旋转对称", ry, c[b + p * 2 + 1], 1e-3f)
            }
        }
    }

    @Test
    fun `自定义 K 值生效且外接半径不被 K 改变`() {
        val c = EgStarGlass.starCubics(cx, cy, 40f, 0.5f)
        assertEquals(20f, c[3] - (cy - 40f), 1e-4f) // cy - 20 = (cy-40) + 20
        assertEquals(cx + 40f, c[6], 0f)
        assertEquals(cx - 40f, c[24], 0f)
    }

    @Test
    fun `星芒完整落在球体内`() {
        // 星芒外接半径 = GLYPH_RATIO / 2 × 控件边长；球半径 = BALL_RATIO × 控件边长
        val glyphHalfRatio = EgDimens.STAR_GLYPH_RATIO / 2f
        assertTrue("星芒尖端必须留在球内（还要给 1.08 按压放大留余量）",
            glyphHalfRatio * EgDurations.STAR_PRESS_GLYPH_SCALE < EgDimens.STAR_BALL_RATIO)
        assertTrue("星芒不该顶满整个控件：参考图约 0.615 边长", glyphHalfRatio < 0.5f)
    }
}
package com.elegantgeek.egui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 盒式模糊的像素核心：纯 IntArray，不依赖 Bitmap / Canvas，所以能在 JVM 上跑。
 */
class EgBlurTest {

    private fun solid(w: Int, h: Int, color: Int) = IntArray(w * h) { color }

    @Test
    fun `纯色模糊后仍是纯色`() {
        val w = 9
        val h = 9
        val color = 0xFF3366CC.toInt()
        val pix = solid(w, h, color)
        EgBlur.blurPixels(pix, w, h, radius = 2, passes = 3)
        for (c in pix) {
            assertEquals(EgColor.red(color), EgColor.red(c))
            assertEquals(EgColor.green(color), EgColor.green(c))
            assertEquals(EgColor.blue(color), EgColor.blue(c))
            assertEquals(255, EgColor.alpha(c))
        }
    }

    @Test
    fun `单点白会被摊开`() {
        val w = 7
        val h = 7
        val pix = solid(w, h, 0xFF000000.toInt())
        val center = (h / 2) * w + w / 2
        pix[center] = 0xFFFFFFFF.toInt()
        EgBlur.blurPixels(pix, w, h, radius = 1, passes = 1)
        // 中心不再是纯白，但仍是画面最亮的地方
        assertTrue(EgColor.red(pix[center]) in 1..254)
        val neighbor = center + 1
        assertTrue("邻居要被分到光", EgColor.red(pix[neighbor]) > 0)
        // 总亮度守恒（近似，浮点取整会有 1–2 的误差）
        val total = pix.sumOf { EgColor.red(it) }
        assertEquals(255.0, total.toDouble(), 12.0)
    }

    @Test
    fun `边缘不向内渗黑`() {
        // 全白图模糊后四角仍然应该是白的（clamp 采样，而不是补透明）
        val w = 5
        val h = 5
        val pix = solid(w, h, 0xFFFFFFFF.toInt())
        EgBlur.blurPixels(pix, w, h, radius = 2, passes = 2)
        assertEquals(255, EgColor.red(pix[0]))
        assertEquals(255, EgColor.red(pix[w * h - 1]))
    }

    @Test
    fun `半径为零或遍数为零时不做任何事`() {
        val pix = intArrayOf(1, 2, 3, 4)
        EgBlur.blurPixels(pix, 2, 2, radius = 0, passes = 3)
        assertEquals(listOf(1, 2, 3, 4), pix.toList())
        val pix2 = intArrayOf(1, 2, 3, 4)
        EgBlur.blurPixels(pix2, 2, 2, radius = 1, passes = 0)
        assertEquals(listOf(1, 2, 3, 4), pix2.toList())
    }

    @Test
    fun `非法尺寸不崩`() {
        val pix = intArrayOf(1, 2, 3, 4)
        EgBlur.blurPixels(pix, 0, 0, radius = 2)
        EgBlur.blurPixels(pix, 100, 100, radius = 2) // 数组比声明的小
        assertEquals(4, pix.size)
    }

    @Test
    fun `透明度也参与模糊`() {
        val w = 3
        val pix = intArrayOf(
            0x00FF0000, 0x00FF0000, 0x00FF0000,
            0xFFFF0000.toInt(), 0xFFFF0000.toInt(), 0xFFFF0000.toInt(),
            0xFFFF0000.toInt(), 0xFFFF0000.toInt(), 0xFFFF0000.toInt()
        )
        EgBlur.blurPixels(pix, w, 3, radius = 1, passes = 1)
        // 第一行被下方的实心红渗上来，alpha 不再是 0
        assertTrue(EgColor.alpha(pix[1]) > 0)
        assertTrue(EgColor.alpha(pix[1]) < 255)
    }
}
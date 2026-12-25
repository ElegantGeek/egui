package com.elegantgeek.egui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EgColorTest {

    @Test
    fun `通道拆分`() {
        val c = 0x11223344
        assertEquals(0x11, EgColor.alpha(c))
        assertEquals(0x22, EgColor.red(c))
        assertEquals(0x33, EgColor.green(c))
        assertEquals(0x44, EgColor.blue(c))
    }

    @Test
    fun `argb 打包与拆分可往返`() {
        val c = EgColor.argb(0x80, 0x12, 0x34, 0x56)
        assertEquals(0x80123456.toInt(), c)
        assertEquals(0x80, EgColor.alpha(c))
        assertEquals(0x12, EgColor.red(c))
        assertEquals(0x34, EgColor.green(c))
        assertEquals(0x56, EgColor.blue(c))
    }

    @Test
    fun `withAlpha 只改透明度`() {
        val c = EgColor.withAlpha(0xFF12A45C.toInt(), 0.10f)
        assertEquals(0x19, EgColor.alpha(c)) // 255 * 0.1 = 25.5，取整后 25
        assertEquals(0x12A45C, c and 0x00FFFFFF)
    }

    @Test
    fun `withAlpha 夹住越界比例`() {
        assertEquals(0, EgColor.alpha(EgColor.withAlpha(0xFF000000.toInt(), -1f)))
        assertEquals(255, EgColor.alpha(EgColor.withAlpha(0xFF000000.toInt(), 5f)))
    }

    @Test
    fun `mix 两端与中点`() {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        assertEquals(black, EgColor.mix(black, white, 0f))
        assertEquals(white, EgColor.mix(black, white, 1f))
        val mid = EgColor.mix(black, white, 0.5f)
        assertEquals(0x7F7F7F, mid and 0x00FFFFFF)
    }

    @Test
    fun `mix 也插值 alpha`() {
        val a = EgColor.argb(0, 255, 255, 255)
        val b = EgColor.argb(255, 255, 255, 255)
        assertEquals(127, EgColor.alpha(EgColor.mix(a, b, 0.5f)))
    }

    @Test
    fun `scale 保 alpha`() {
        val c = EgColor.scale(0xCC336699.toInt(), 0.5f)
        assertEquals(0xCC, EgColor.alpha(c))
        assertEquals(0x19, EgColor.red(c))   // 0x33 = 51 → 25
        assertEquals(0x33, EgColor.green(c)) // 0x66 = 102 → 51
        assertEquals(0x4C, EgColor.blue(c))  // 0x99 = 153 → 76
    }

    @Test
    fun `luminance 与 inkOn`() {
        assertTrue(EgColor.luminance(0xFFFFFFFF.toInt()) > 0.9f)
        assertTrue(EgColor.luminance(0xFF000000.toInt()) < 0.05f)
        // 白底配深字，黑底配白字
        assertEquals(0xFF0D0D0F.toInt(), EgColor.inkOn(0xFFFFFFFF.toInt()))
        assertEquals(0xFFFFFFFF.toInt(), EgColor.inkOn(0xFF000000.toInt()))
    }

    @Test
    fun `Skin 亮暗两套颜色与强调色`() {
        val light = EgSkin.of(false)
        val dark = EgSkin.of(true)
        assertEquals(EgSkin.ACCENT_LIGHT, light.accent)
        assertEquals(EgSkin.ACCENT_DARK, dark.accent)
        assertTrue(!light.night && dark.night)
        // 亮色底深字、暗色底浅字
        assertTrue(EgColor.luminance(light.ink) < 0.05f)
        assertTrue(EgColor.luminance(dark.ink) > 0.8f)
        // 可以自定义强调色
        val custom = EgSkin.of(false, 0xFF7A5CF0.toInt())
        assertEquals(0xFF7A5CF0.toInt(), custom.accent)
    }

    @Test
    fun `Skin 选中罩层是 10% 强调色`() {
        val light = EgSkin.of(false)
        assertEquals(0x19, EgColor.alpha(light.accentWash()))
        assertEquals(EgSkin.ACCENT_LIGHT and 0x00FFFFFF, light.accentWash() and 0x00FFFFFF)
    }
}
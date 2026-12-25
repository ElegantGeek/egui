package com.elegantgeek.egui

/**
 * 颜色运算。纯函数、只吃 Int，不依赖 android.graphics.Color，
 * 因此可以直接在 JVM 单测里跑。
 *
 * ARGB 打包顺序：`0xAARRGGBB`。
 */
object EgColor {

    fun alpha(color: Int): Int = (color ushr 24) and 0xFF

    fun red(color: Int): Int = (color ushr 16) and 0xFF

    fun green(color: Int): Int = (color ushr 8) and 0xFF

    fun blue(color: Int): Int = color and 0xFF

    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    /**
     * 按比例压 alpha。[fraction]=0.1 表示"原色但只有 10% 不透明度"，
     * 用来做选中罩层那类很淡的色块。
     */
    fun withAlpha(color: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        return argb((alpha(color) * f).toInt().coerceIn(0, 255), red(color), green(color), blue(color))
    }

    /** 两色线性插值，含 alpha。[t] 会被夹到 0..1。 */
    fun mix(from: Int, to: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val g = 1f - f
        return argb(
            (alpha(from) * g + alpha(to) * f).toInt().coerceIn(0, 255),
            (red(from) * g + red(to) * f).toInt().coerceIn(0, 255),
            (green(from) * g + green(to) * f).toInt().coerceIn(0, 255),
            (blue(from) * g + blue(to) * f).toInt().coerceIn(0, 255)
        )
    }

    /** 保留色相，把亮度拉到 [f] 倍（0..1 变暗，>1 上限 255）。 */
    fun scale(color: Int, f: Float): Int = argb(
        alpha(color),
        (red(color) * f).toInt().coerceIn(0, 255),
        (green(color) * f).toInt().coerceIn(0, 255),
        (blue(color) * f).toInt().coerceIn(0, 255)
    )

    /** 相对亮度（0..1），判断某个背景上该用深字还是浅字。 */
    fun luminance(color: Int): Float {
        fun channel(c: Int): Float {
            val s = c / 255f
            return if (s <= 0.03928f) s / 12.92f else Math.pow(((s + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        }
        return 0.2126f * channel(red(color)) + 0.7152f * channel(green(color)) + 0.0722f * channel(blue(color))
    }

    /** 给定背景，返回黑或白字里对比更强的一个。 */
    fun inkOn(background: Int): Int = if (luminance(background) > 0.45f) 0xFF0D0D0F.toInt() else 0xFFFFFFFF.toInt()
}
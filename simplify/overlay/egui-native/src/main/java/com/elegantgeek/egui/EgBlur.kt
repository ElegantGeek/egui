package com.elegantgeek.egui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint

/**
 * 零依赖模糊：把整屏快照压小，再做几遍盒式模糊，够玻璃用了。
 *
 * 为什么不用 RenderEffect / RenderNode：那套要 API 31+ 且对同一时刻的
 * 多个玻璃卡反复取帧代价更高；这里只要一张整屏缩略图，一次模糊，
 * 所有卡片从同一张图上裁，成本是"一次"而不是"每卡一次"。
 *
 * [blurPixels] 是纯 IntArray 运算，不碰 Bitmap，因此能在 JVM 单测里验证。
 */
object EgBlur {

    /** 默认降采样倍数：6 倍。1440px 宽 → 240px，模糊 6px 已经足够糊。 */
    const val DEFAULT_DOWNSCALE = 6

    /** 默认模糊半径（作用于降采样后的像素）。 */
    const val DEFAULT_RADIUS = 6

    /** 默认盒式模糊遍数。3 遍 ≈ 高斯，玻璃不会看出方块。 */
    const val DEFAULT_PASSES = 3

    /**
     * 对一张位图做盒式模糊 + 轻微降饱和。
     *
     * @param saturation 1f 表示不处理；0.94 是玻璃的默认值——只让颜色安静一点，
     *   不再整体提亮（提亮会把白底抬成死白，背景细节全丢）。
     * @return 新位图；src 不会被回收。失败返回 null。
     */
    fun of(
        src: Bitmap,
        radius: Int = DEFAULT_RADIUS,
        passes: Int = DEFAULT_PASSES,
        saturation: Float = 0.94f
    ): Bitmap? {
        if (src.width <= 0 || src.height <= 0) return null
        return runCatching {
            val w = src.width
            val h = src.height
            val work = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val pix = IntArray(w * h)
            src.getPixels(pix, 0, w, 0, 0, w, h)
            blurPixels(pix, w, h, radius, passes)
            work.setPixels(pix, 0, w, 0, 0, w, h)
            if (saturation >= 0.999f) {
                work
            } else {
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                c.drawBitmap(
                    work, 0f, 0f,
                    Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) }) }
                )
                work.recycle()
                out
            }
        }.getOrNull()
    }

    /**
     * 就地模糊一个 ARGB 像素数组。
     *
     * 半径 [radius] 是"每边取几个像素"，窗口宽度为 `2 * radius + 1`。
     * 边缘用 clamp 采样（而不是补透明），否则画面四周会向内渗黑。
     */
    fun blurPixels(pix: IntArray, w: Int, h: Int, radius: Int, passes: Int = 1) {
        if (w <= 0 || h <= 0 || pix.size < w * h) return
        val r = radius.coerceAtLeast(0)
        if (r == 0 || passes <= 0) return
        val tmp = IntArray(w * h)
        repeat(passes) {
            boxPass(pix, tmp, w, h, r, horizontal = true)
            boxPass(tmp, pix, w, h, r, horizontal = false)
        }
    }

    private fun boxPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val div = 2 * r + 1
        if (horizontal) {
            for (y in 0 until h) {
                val row = y * w
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                for (i in -r..r) {
                    val c = src[row + i.coerceIn(0, w - 1)]
                    sa += EgColor.alpha(c); sr += EgColor.red(c); sg += EgColor.green(c); sb += EgColor.blue(c)
                }
                for (x in 0 until w) {
                    dst[row + x] = EgColor.argb(sa / div, sr / div, sg / div, sb / div)
                    val add = src[row + (x + r + 1).coerceAtMost(w - 1)]
                    val rem = src[row + (x - r).coerceAtLeast(0)]
                    sa += EgColor.alpha(add) - EgColor.alpha(rem)
                    sr += EgColor.red(add) - EgColor.red(rem)
                    sg += EgColor.green(add) - EgColor.green(rem)
                    sb += EgColor.blue(add) - EgColor.blue(rem)
                }
            }
        } else {
            for (x in 0 until w) {
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                for (i in -r..r) {
                    val c = src[i.coerceIn(0, h - 1) * w + x]
                    sa += EgColor.alpha(c); sr += EgColor.red(c); sg += EgColor.green(c); sb += EgColor.blue(c)
                }
                for (y in 0 until h) {
                    dst[y * w + x] = EgColor.argb(sa / div, sr / div, sg / div, sb / div)
                    val add = src[(y + r + 1).coerceAtMost(h - 1) * w + x]
                    val rem = src[(y - r).coerceAtLeast(0) * w + x]
                    sa += EgColor.alpha(add) - EgColor.alpha(rem)
                    sr += EgColor.red(add) - EgColor.red(rem)
                    sg += EgColor.green(add) - EgColor.green(rem)
                    sb += EgColor.blue(add) - EgColor.blue(rem)
                }
            }
        }
    }
}
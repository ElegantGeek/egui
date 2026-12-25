package com.elegantgeek.egui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.view.View

/**
 * 玻璃要"透"就必须有背后的真实像素，而 View 自己画不出"背后的自己"。
 * 所以流程是：先拍一张页面快照 → 压小 → 模糊 → 每个玻璃块从这张图上裁自己那一块。
 *
 * 一次拍摄、全页复用，是这套玻璃能做到"多卡同时出现还不卡"的关键。
 * 千万不要每个卡片各自 `draw(Canvas)` 一次整屏。
 */
object EgBackdrop {

    /**
     * 拍一张 [view] 的快照并模糊。返回的位图尺寸是 `view / downscale`。
     *
     * 调用时机：布局完成之后（用 [EgAfterLayout] 或 `post`），否则宽高为 0 只能返回 null。
     * 页面里有玻璃卡时，先把自己的 alpha 设 0 再拍，否则会把卡片里的文字也拍进玻璃，
     * 变成一层洗不掉的脏灰。
     */
    fun capture(
        view: View,
        downscale: Int = EgBlur.DEFAULT_DOWNSCALE,
        radius: Int = EgBlur.DEFAULT_RADIUS,
        passes: Int = EgBlur.DEFAULT_PASSES,
        saturation: Float = 0.94f
    ): Bitmap? {
        val w = view.width
        val h = view.height
        if (w <= 0 || h <= 0) return null
        val scale = downscale.coerceAtLeast(1)
        return runCatching {
            val small = Bitmap.createBitmap(
                (w / scale).coerceAtLeast(1),
                (h / scale).coerceAtLeast(1),
                Bitmap.Config.ARGB_8888
            )
            val c = Canvas(small)
            c.scale(1f / scale, 1f / scale)
            view.draw(c)
            EgBlur.of(small, radius, passes, saturation)
        }.getOrNull()
    }

    /**
     * 从整页快照里裁一块（坐标是"页面坐标系"下的像素）。
     *
     * [stageW] / [stageH] 是拍快照时那个 View 的尺寸，用来把页面坐标换算到快照坐标。
     * 不要用 `displayMetrics` 代替：分屏、手势条、状态栏不同的窗口里它会错位。
     */
    fun crop(
        full: Bitmap?,
        left: Int,
        top: Int,
        w: Int,
        h: Int,
        stageW: Int,
        stageH: Int
    ): Bitmap? {
        if (full == null || w <= 0 || h <= 0 || stageW <= 0 || stageH <= 0) return null
        if (full.isRecycled) return null
        val sx = full.width.toFloat() / stageW
        val sy = full.height.toFloat() / stageH
        val r = Rect(
            (left * sx).toInt().coerceIn(0, full.width - 1),
            (top * sy).toInt().coerceIn(0, full.height - 1),
            ((left + w) * sx).toInt().coerceIn(1, full.width),
            ((top + h) * sy).toInt().coerceIn(1, full.height)
        )
        if (r.width() <= 0 || r.height() <= 0) return null
        return runCatching { Bitmap.createBitmap(full, r.left, r.top, r.width(), r.height()) }.getOrNull()
    }

    /**
     * 把一个 View 自己在屏幕上的位置，换算成它背后那一块快照。
     * 适合 Dock 这类"浮在页面之上、坐标只有屏幕坐标"的组件。
     */
    fun cropAtScreen(
        full: Bitmap?,
        view: View,
        localRect: RectF,
        screenW: Int,
        screenH: Int
    ): Bitmap? {
        if (full == null || screenW <= 0 || screenH <= 0) return null
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        val sx = full.width.toFloat() / screenW
        val sy = full.height.toFloat() / screenH
        val left = ((loc[0] + localRect.left) * sx).toInt().coerceIn(0, full.width - 1)
        val top = ((loc[1] + localRect.top) * sy).toInt().coerceIn(0, full.height - 1)
        val right = ((loc[0] + localRect.right) * sx).toInt().coerceIn(1, full.width)
        val bottom = ((loc[1] + localRect.bottom) * sy).toInt().coerceIn(1, full.height)
        if (right - left <= 0 || bottom - top <= 0) return null
        return runCatching { Bitmap.createBitmap(full, left, top, right - left, bottom - top) }.getOrNull()
    }
}
package com.elegantgeek.egui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

/**
 * 球 → 卡片 / 卡片 → 球的过场层。
 *
 * 为什么单独一层全屏 View：如果画在 Dock 里，会被底栏那 86dp 的高度裁掉，
 * 看起来就像"先消失、再蹦出一张卡"。这一层铺在最上面，才能真正从球本身膨胀出来。
 *
 * 三个约束：
 * - 只在 0 < progress < 1 时绘制，结束就 GONE，不吃触摸也不参与合成；
 * - 影子在后段才出现（t > 0.25），前段像个圆球；
 * - 被 [cancel] 打断时不回调 onDone，调用方可以安全地连着开下一张。
 *
 * ```kotlin
 * morph.expand(ballRect, cardRect, ballR, cardR, backdrop) { card.visibility = VISIBLE }
 * ```
 */
class EgMorphView(context: Context) : View(context) {

    var skin: EgSkin = EgSkin.of(true)
        set(v) {
            field = v
            invalidate()
        }

    private var progress = 0f
    private val from = RectF()
    private val target = RectF()
    private var fromRadius = 0f
    private var toRadius = 0f
    private var backdrop: Bitmap? = null
    private var animator: ValueAnimator? = null
    private var done: (() -> Unit)? = null
    private var cancelled = false

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val photo = Paint(Paint.FILTER_BITMAP_FLAG)

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        visibility = GONE
    }

    /**
     * 开始一次过场。
     *
     * @param fromRect 起点矩形（一般是星芒球的外接方框，屏幕坐标）。
     * @param toRect 终点矩形（卡片最终位置，屏幕坐标）。
     * @param onDone 动画完整播完才回调；被打断不回调。
     */
    fun expand(
        fromRect: RectF,
        toRect: RectF,
        fromRadiusPx: Float,
        toRadiusPx: Float,
        backdropBitmap: Bitmap?,
        onDone: () -> Unit
    ) {
        cancelled = false
        animator?.cancel()
        from.set(fromRect)
        target.set(toRect)
        fromRadius = fromRadiusPx
        toRadius = toRadiusPx
        backdrop = backdropBitmap
        done = onDone
        progress = 0f
        visibility = VISIBLE
        invalidate()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = EgDurations.MORPH_MS
            interpolator = EgEase.entrance()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    visibility = GONE
                    if (!cancelled) done?.invoke()
                }
            })
            start()
        }
    }

    /** 打断当前过场，不回调 onDone。 */
    fun cancel() {
        cancelled = true
        animator?.cancel()
        animator = null
        visibility = GONE
    }

    override fun onDraw(canvas: Canvas) {
        if (progress <= 0f || progress >= 1f) return
        val t = progress
        val rect = RectF(
            from.left + (target.left - from.left) * t,
            from.top + (target.top - from.top) * t,
            from.right + (target.right - from.right) * t,
            from.bottom + (target.bottom - from.bottom) * t
        )
        val radius = fromRadius * (1f - t) + toRadius * t

        // 影子后段才出来，前面像个圆球
        if (t > 0.25f) {
            shadow.color = if (skin.night) 0x55000000 else 0x2A000000
            shadow.setShadowLayer(context.egDp(26f) * t, 0f, context.egDp(12f) * t, shadow.color)
            canvas.drawRoundRect(rect, radius, radius, shadow)
            shadow.clearShadowLayer()
        }

        // 背后的模糊图，按当前矩形位置裁一块贴进去
        val bmp = backdrop
        if (bmp != null && !bmp.isRecycled) {
            val screenW = context.resources.displayMetrics.widthPixels
            val screenH = context.resources.displayMetrics.heightPixels
            val sx = bmp.width.toFloat() / screenW
            val sy = bmp.height.toFloat() / screenH
            val src = Rect(
                (rect.left * sx).toInt().coerceIn(0, bmp.width - 1),
                (rect.top * sy).toInt().coerceIn(0, bmp.height - 1),
                (rect.right * sx).toInt().coerceIn(1, bmp.width),
                (rect.bottom * sy).toInt().coerceIn(1, bmp.height)
            )
            val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(path)
            canvas.drawBitmap(bmp, src, rect, photo)
            canvas.restore()
        }

        fill.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            intArrayOf(skin.glassTop, EgColor.mix(skin.glassTop, skin.glassBottom, 0.42f), skin.glassBottom),
            floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, radius, radius, fill)
        fill.shader = null

        rim.color = skin.highlight
        rim.strokeWidth = context.egDp(1.2f)
        rim.style = Paint.Style.STROKE
        canvas.drawRoundRect(rect, radius, radius, rim)
        rim.style = Paint.Style.FILL

        // 顶边亮线
        val hp = Paint(Paint.ANTI_ALIAS_FLAG)
        hp.shader = LinearGradient(
            rect.left + radius, 0f, rect.right - radius, 0f,
            intArrayOf(Color.TRANSPARENT, skin.highlight, Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(rect.left + radius, rect.top, rect.right - radius, rect.top + context.egDp(1f), hp)
    }
}
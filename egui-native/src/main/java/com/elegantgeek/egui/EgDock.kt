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
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 底部悬浮导航：一条三格玻璃胶囊 + 右侧一颗星芒球。
 *
 * 交互（与来源 App 的 3.0 版本完全一致）：
 * - 点格子 → 切页；按住横向拖 → 镜片跟手鼓起，松手吸附到最近一格；
 * - 点星芒球 → [onBallTap]；
 * - 长按球 520ms → 胶囊被"吸"进球里，再从球里吐出管理条（[manageLabels]），
 *   管理条只响应点格，不跟手、不画选中镜片；
 * - 球可以隐藏（[ballHidden]），胶囊随之右移居中——打开卡片时用。
 *
 * 玻璃：胶囊和球各自从 [backdrop]（整屏模糊快照）里裁自己那一块做 AGSL 透镜；
 * 拖动 / 吸入过程中主动退回渐变，避免每帧重编着色器。
 *
 * ```kotlin
 * val dock = EgDock(context).apply {
 *     skin = EgTheme.skin(context)
 *     labels = listOf("规则", "标记", "设置")
 *     onSelect = { i -> showPage(i) }
 *     onBallTap = { openTopCard() }
 * }
 * frameLayout.addView(dock, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
 * ```
 */
class EgDock(context: Context) : View(context) {

    private val barH = context.egDp(EgDimens.DOCK_BAR_HEIGHT_DP)
    private val ballD = context.egDp(EgDimens.DOCK_BALL_DP)
    private val gap = context.egDp(EgDimens.DOCK_GAP_DP)
    private val side = context.egDp(EgDimens.DOCK_SIDE_DP)
    private val bottom = context.egDp(EgDimens.DOCK_BOTTOM_DP)

    var skin: EgSkin = EgSkin.of(true)
        set(v) {
            field = v
            clearLiquid()
            invalidate()
        }

    /** 普通导航的格子文字。 */
    var labels: List<String> = listOf("规则", "标记", "设置")
        set(v) {
            field = v
            invalidate()
        }

    /** 长按球后管理条的格子文字（通常是"全选 / 取消选择 / 删除"这类动作）。 */
    var manageLabels: List<String> = listOf("全选", "取消选择", "删除")
        set(v) {
            field = v
            invalidate()
        }

    /** 当前选中格。赋值会带一个 260ms 的镜片滑动。 */
    var index: Int = 0
        set(v) {
            field = v
            animateLens(v)
        }

    /** 是否处于管理条状态。 */
    var manage: Boolean = false
        set(v) {
            field = v
            invalidate()
        }

    /** 隐藏星芒球（打开卡片时），胶囊会右移居中。 */
    var ballHidden: Boolean = false
        set(v) {
            field = v
            moveBarTo(v)
            ballAlphaAnimator?.cancel()
            ballAlphaAnimator = ValueAnimator.ofFloat(ballAlpha, if (v) 0f else 1f).apply {
                duration = EgDurations.DOCK_BALL_FADE_MS
                addUpdateListener {
                    ballAlpha = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

    /** 整屏模糊快照。Dock 自己裁块，不要传"已经裁好的"。 */
    var backdrop: Bitmap? = null
        set(v) {
            field = v
            clearLiquid()
            invalidate()
        }

    var onSelect: ((Int) -> Unit)? = null

    var onBallTap: (() -> Unit)? = null

    /** 传当前真实状态，调用方只同步，不要自己取反——动画回调会把状态翻回去。 */
    var onManageToggle: ((Boolean) -> Unit)? = null

    /** 管理条某一格被点。 */
    var onManageAction: ((Int) -> Unit)? = null

    private var lens: Float = 0f
    private var lensAnimator: ValueAnimator? = null
    private var drag = false
    private var navDragging = false
    private var manageTap = false
    private var dragFraction = 0f
    private var tapTarget = 0
    private var downX = 0f
    private var downAt = 0L
    private var moved = false
    private var longFired = false
    private var inBall = false

    /** 和系统触控阈值一致，避免手指轻微抖动就把轻点误判成拖动。 */
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var suck = 0f
    private var suckAnimator: ValueAnimator? = null
    private var aborted = false
    private var inSuckIn = false

    private var centerShift = 0f
    private var shiftAnimator: ValueAnimator? = null
    private var ballAlpha = 1f
    private var ballAlphaAnimator: ValueAnimator? = null

    private var liquid: Shader? = null
    private var liquidSrc: Bitmap? = null
    private var liquidKey = ""
    private val liquidPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // 星芒球：外观走 EgStarGlass（和 EgStarGlassButton 同一套画法），按压走共享的弹簧状态
    private val ballPress = EgStarPressState()
    private var ballPressPosted = false
    private var ballPressLastNs = 0L
    private val ballPressFrame = Choreographer.FrameCallback { frameTimeNanos ->
        ballPressPosted = false
        val dt = if (ballPressLastNs == 0L) 0.016f else (frameTimeNanos - ballPressLastNs) / 1_000_000_000f
        ballPressLastNs = frameTimeNanos
        val moving = ballPress.tick(dt)
        invalidate()
        if (moving && isAttachedToWindow) postBallPressFrame() else ballPressLastNs = 0L
    }

    private val barRect = RectF()
    private val lensRect = RectF()
    private val ballRect = RectF()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hi = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG)
    private val barRim = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowRect = RectF()

    private val longPress = Runnable {
        if (!moved && inBall && !ballHidden) {
            longFired = true
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            // 长按把球按进管理态：按压态随即松开（不回弹脉冲，不是"点击"）
            releaseBallPress()
            setManageAnimated(!manage)
        }
    }

    init {
        isClickable = true
        setWillNotDraw(false)
    }

    // ---------- 几何 ----------

    private fun geometry(): EgDockGeometry = EgDockGeometry(
        stageWidth = width.toFloat(),
        sideMargin = side,
        ballDiameter = ballD,
        gap = gap,
        itemCount = itemCount(),
        centered = centerShift > 0.001f
    )

    private fun itemCount(): Int = (if (manage) manageLabels.size else labels.size).coerceAtLeast(1)

    private fun itemWidth(): Float = geometry().itemWidth

    private fun barLeft(): Float = geometry().barLeft

    private fun barRight(): Float = geometry().barRight

    private fun ballLeft(): Float = geometry().ballLeft

    private fun dp1(): Float = context.egDp(1f)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (barH + bottom).toInt())
    }

    /**
     * 只移动胶囊，不动球：点开卡片、球隐藏时胶囊往右滑到正中。
     */
    @JvmOverloads
    fun moveBarTo(centered: Boolean, duration: Long = 380L) {
        shiftAnimator?.cancel()
        shiftAnimator = ValueAnimator.ofFloat(centerShift, if (centered) 1f else 0f).apply {
            this.duration = duration
            interpolator = EgEase.decelerate()
            addUpdateListener {
                centerShift = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    // ---------- 绘制 ----------

    /** 手绘柔影：叠十层半透明圆角，不依赖软件层，拖动也不掉帧。 */
    private fun softShadow(canvas: Canvas, rect: RectF, radius: Float, blur: Float, color: Int, dy: Float) {
        val layers = 10
        val baseA = EgColor.alpha(color)
        for (i in layers downTo 1) {
            val f = i.toFloat() / layers
            val grow = blur * f
            shadowPaint.color = EgColor.argb(
                (baseA * (1f - f) * (1f - f) / 6f).toInt().coerceAtLeast(0),
                EgColor.red(color), EgColor.green(color), EgColor.blue(color)
            )
            shadowRect.set(rect.left - grow, rect.top - grow + dy, rect.right + grow, rect.bottom + grow + dy)
            canvas.drawRoundRect(shadowRect, radius + grow, radius + grow, shadowPaint)
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0) return
        val g = geometry()
        barRect.set(g.barLeft, 0f, g.barRight, barH)
        ballRect.set(g.ballLeft, 0f, g.ballLeft + ballD, ballD)

        drawBar(canvas)
        if (ballAlpha > 0.01f) {
            canvas.saveLayerAlpha(null, (ballAlpha * 255).toInt())
            drawBall(canvas)
            canvas.restore()
        }
    }

    /** 胶囊静止时用 AGSL 透镜；拖动 / 吸入过程中退回渐变，避免每帧重编着色器。 */
    private fun ensureLiquid(): Shader? {
        if (!EgLiquidGlass.isSupported) return null
        if (drag || suck > 0.01f) return null
        if (centerShift < 0.999f && centerShift > 0.001f) return null
        val bmp = backdrop ?: return null
        if (barWidth() <= 0f) return null
        val key = bmp.hashCode().toString() + "|" + barRect.left.toInt() + "|" + barWidth().toInt() +
            "|" + skin.hashCode() + "|" + manage
        if (liquid != null && liquidSrc === bmp && liquidKey == key) return liquid
        val local = EgBackdrop.cropAtScreen(
            bmp, this, barRect,
            resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels
        ) ?: return null
        val base = skin.glassTop
        val a = if (skin.night) 0.68f else 0.62f
        val tint = EgColor.argb(
            (EgColor.alpha(base) * a).toInt(),
            EgColor.red(base), EgColor.green(base), EgColor.blue(base)
        )
        val sh = EgLiquidGlass.build(
            local, barWidth(), barH, barH / 2f, tint,
            context.egDp(10f), context.egDp(0.8f)
        )
        if (sh != null) {
            liquid = sh
            liquidSrc = bmp
            liquidKey = key
        }
        return sh
    }

    private fun barWidth(): Float = (width - side * 2 - ballD - gap).coerceAtLeast(0f)

    private fun clearLiquid() {
        liquid = null
        liquidSrc = null
        liquidKey = ""
    }

    private fun drawBar(canvas: Canvas) {
        val r = barH / 2f
        // 吸入时胶囊从左往右被"吃掉"
        val cut = suck.coerceIn(0f, 1f) * 0.96f
        if (cut >= 0.96f) return
        val visibleLeft = barRect.left + barRect.width() * cut
        if (barRect.right - visibleLeft < dp1()) return

        val clip = Path().apply {
            addRoundRect(RectF(visibleLeft, barRect.top, barRect.right, barRect.bottom), r, r, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)

        softShadow(
            canvas, barRect, r, context.egDp(20f),
            if (skin.night) 0x66000000 else 0x33000000, context.egDp(10f)
        )

        val glass = ensureLiquid()
        if (glass != null) {
            liquidPaint.shader = glass
            canvas.drawRoundRect(barRect, r, r, liquidPaint)
            liquidPaint.shader = null
        } else {
            backdrop?.let { bmp ->
                val src = EgBackdrop.cropAtScreen(
                    bmp, this, barRect,
                    resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels
                )
                if (src != null) canvas.drawBitmap(src, null, barRect, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            fill.shader = LinearGradient(
                barRect.left, barRect.top, barRect.right, barRect.bottom,
                intArrayOf(skin.glassTop, EgColor.mix(skin.glassTop, skin.glassBottom, 0.42f), skin.glassBottom),
                floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(barRect, r, r, fill)
            fill.shader = null
        }

        // 顶部内侧一层很薄的湿光，底部内侧收一点暗
        val barGlow = Paint(Paint.ANTI_ALIAS_FLAG)
        barGlow.shader = LinearGradient(
            barRect.left, barRect.top, barRect.left, barRect.top + context.egDp(16f),
            intArrayOf(if (skin.night) 0x24FFFFFF else 0x2EFFFFFF, Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(barRect, r, r, barGlow)
        val barBottomShade = Paint(Paint.ANTI_ALIAS_FLAG)
        barBottomShade.shader = LinearGradient(
            barRect.left, barRect.bottom - context.egDp(14f), barRect.left, barRect.bottom,
            intArrayOf(Color.TRANSPARENT, if (skin.night) 0x1A000000 else 0x0E000000),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(barRect, r, r, barBottomShade)

        // 顶部一道高光
        hi.shader = LinearGradient(
            barRect.left + context.egDp(18f), 0f, barRect.right - context.egDp(18f), 0f,
            intArrayOf(Color.TRANSPARENT, skin.highlight, Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(
            barRect.left + context.egDp(18f), barRect.top,
            barRect.right - context.egDp(18f), barRect.top + context.egDp(1f), hi
        )
        hi.shader = null

        // 单圈渐变收边：左上亮、右下暗
        barRim.style = Paint.Style.STROKE
        barRim.strokeWidth = context.egDp(0.9f)
        barRim.shader = LinearGradient(
            barRect.left, barRect.top, barRect.right, barRect.bottom,
            if (skin.night) intArrayOf(0x44FFFFFF, 0x0AFFFFFF, 0x22000000)
            else intArrayOf(0x4DFFFFFF, 0x0EFFFFFF, 0x1A000000),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(barRect, r, r, barRim)
        barRim.shader = null
        barRim.style = Paint.Style.FILL

        drawLens(canvas)
        drawLabels(canvas)
        canvas.restore()
    }

    private fun drawLens(canvas: Canvas) {
        // 管理栏是三个动作按钮，不能出现会跟手滑动的"选择框"。
        if (manage) return
        val iw = itemWidth()
        if (iw <= 0f) return
        val f = if (drag) dragFraction else lens
        // 镜片收窄一点给标签留呼吸位；只有真正横向拖动时才轻微鼓起。
        val lensW = iw - iw * 0.16f + if (navDragging) context.egDp(6f) else 0f
        val lensH = barH - context.egDp(16f) + if (navDragging) context.egDp(5f) else 0f
        lensRect.set(
            barRect.left + f * iw + (iw - lensW) / 2f,
            (barH - lensH) / 2f,
            barRect.left + f * iw + (iw + lensW) / 2f,
            (barH + lensH) / 2f
        )
        // 镜片下面先铺一层很淡的柔影，让它真的浮在底条上；镜片本身保持清透。
        softShadow(
            canvas, lensRect, lensRect.height() / 2f, context.egDp(9f),
            if (skin.night) 0x33000000 else 0x0D000000, context.egDp(1f)
        )

        val lensPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        lensPaint.shader = LinearGradient(
            lensRect.left, lensRect.top, lensRect.left, lensRect.bottom,
            if (skin.night) intArrayOf(0x3AFFFFFF, 0x08FFFFFF)
            else intArrayOf(0x66FFFFFF, 0x1FFFFFFF),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(lensRect, lensRect.height() / 2f, lensRect.height() / 2f, lensPaint)

        val lensRim = Paint(Paint.ANTI_ALIAS_FLAG)
        lensRim.style = Paint.Style.STROKE
        lensRim.strokeWidth = context.egDp(0.8f)
        lensRim.shader = LinearGradient(
            lensRect.left, lensRect.top, lensRect.right, lensRect.bottom,
            if (skin.night) intArrayOf(0x8CFFFFFF.toInt(), 0x2AFFFFFF, 0x1A000000)
            else intArrayOf(0xD9FFFFFF.toInt(), 0x3DFFFFFF, 0x14000000),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(lensRect, lensRect.height() / 2f, lensRect.height() / 2f, lensRim)
        lensRim.shader = null
        lensRim.style = Paint.Style.FILL

        // 镜片顶部内侧一条短高光
        val lensTop = Paint(Paint.ANTI_ALIAS_FLAG)
        lensTop.shader = LinearGradient(
            lensRect.left + context.egDp(18f), 0f, lensRect.right - context.egDp(18f), 0f,
            intArrayOf(
                Color.TRANSPARENT,
                if (skin.night) 0x88FFFFFF.toInt() else 0xCCFFFFFF.toInt(),
                Color.TRANSPARENT
            ),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(
            lensRect.left + context.egDp(18f), lensRect.top + context.egDp(1.2f),
            lensRect.right - context.egDp(18f), lensRect.top + context.egDp(2.4f),
            lensTop
        )

        // 镜片底部内侧收一点暗
        val lensBottom = Paint(Paint.ANTI_ALIAS_FLAG)
        lensBottom.shader = LinearGradient(
            lensRect.left, lensRect.bottom - context.egDp(10f), lensRect.left, lensRect.bottom,
            intArrayOf(Color.TRANSPARENT, if (skin.night) 0x1A000000 else 0x0E000000),
            null, Shader.TileMode.CLAMP
        )
        canvas.save()
        canvas.clipPath(Path().apply {
            addRoundRect(lensRect, lensRect.height() / 2f, lensRect.height() / 2f, Path.Direction.CW)
        })
        canvas.drawRoundRect(lensRect, lensRect.height() / 2f, lensRect.height() / 2f, lensBottom)
        canvas.restore()

        // 液滴里的一点柔光，像光被玻璃聚了一下
        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        glow.shader = RadialGradient(
            lensRect.centerX(), lensRect.top + lensRect.height() * 0.28f, lensRect.width() * 0.72f,
            intArrayOf(if (skin.night) 0x38FFFFFF else 0x50FFFFFF, Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(lensRect, lensRect.height() / 2f, lensRect.height() / 2f, glow)
    }

    private fun drawLabels(canvas: Canvas) {
        val iw = itemWidth()
        if (iw <= 0f) return
        label.textSize = context.egDp(EgType.DOCK_LABEL_SP)
        label.isAntiAlias = true
        val list = if (manage) manageLabels else labels
        val f = if (drag) dragFraction else lens
        for (i in list.indices) {
            val cx = barRect.left + iw * (i + 0.5f)
            val on = !manage && abs(f - i) < 0.5f
            label.color = when {
                manage -> skin.ink
                on -> skin.ink
                else -> skin.soft
            }
            label.typeface = if (on) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            val tw = label.measureText(list[i])
            canvas.drawText(list[i], cx - tw / 2f, barH / 2f - (label.ascent() + label.descent()) / 2f, label)
        }
    }

    private fun drawBall(canvas: Canvas) {
        // 球与星芒统一走 EgStarGlass：冷灰玻璃球 + 暖白→银灰四芒星，和 EgStarGlassButton 逐层同源。
        // 管理态沿用旧约定：星芒染成强调色（tint），球的玻璃底不变。
        EgStarGlass.draw(
            context, canvas, ballRect.centerX(), ballRect.centerY(), ballD, skin,
            orbScale = ballPress.orbScale,
            glyphScale = ballPress.glyphScale,
            pressAlpha = ballPress.dim,
            glyphTint = if (manage) skin.accent else null,
            dropShadow = false
        )
    }

    // ---------- 交互 ----------

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val g = geometry()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // 吸 / 吐过程中不接第二次手势
                if (suck > 0.02f) return true
                drag = false
                downX = e.x
                downAt = SystemClock.uptimeMillis()
                moved = false
                longFired = false
                navDragging = false
                inBall = !ballHidden && g.hitBall(e.x, e.y, ballD, context.egDp(4f))
                manageTap = false
                if (inBall) {
                    ballPress.setPressed(true)
                    postBallPressFrame()
                    invalidate()
                    postDelayed(longPress, EgGestures.DOCK_LONG_PRESS_MS)
                } else if (manage) {
                    val cell = g.cellAt(e.x, e.y, barH)
                    manageTap = cell >= 0
                    if (cell >= 0) dragFraction = cell.toFloat()
                } else {
                    val cell = g.cellAt(e.x, e.y, barH)
                    drag = cell >= 0
                    if (cell >= 0) {
                        tapTarget = cell
                        dragFraction = cell.toFloat()
                        invalidate()
                    }
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (abs(e.x - downX) > touchSlop) {
                    moved = true
                    removeCallbacks(longPress)
                    if (manageTap) manageTap = false
                    if (drag) navDragging = true
                }
                if (drag && navDragging) {
                    dragFraction = geometry().lensFractionAt(e.x)
                    invalidate()
                }
                // 手指滑出球：按压态撤销；滑回来再恢复
                if (inBall && moved) {
                    val onBall = geometry().hitBall(e.x, e.y, ballD, context.egDp(4f))
                    if (ballPress.pressed != onBall) {
                        ballPress.setPressed(onBall)
                        postBallPressFrame()
                        invalidate()
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPress)
                val dt = SystemClock.uptimeMillis() - downAt
                val wasDragging = navDragging
                navDragging = false
                if (inBall) {
                    val opening = inSuckIn && suckAnimator?.isRunning == true && suck < 0.98f
                    if (opening) {
                        // 中途反悔：把吃到一半的胶囊放回来
                        aborted = true
                        suckAnimator?.cancel()
                        ValueAnimator.ofFloat(suck, 0f).apply {
                            duration = EgDurations.DOCK_ABORT_MS
                            addUpdateListener {
                                suck = it.animatedValue as Float
                                invalidate()
                            }
                            start()
                        }
                        releaseBallPress()
                        inBall = false
                        return true
                    }
                    if (!longFired && dt < EgGestures.DOCK_LONG_PRESS_MS && !moved && !ballHidden && suck < 0.05f) {
                        // 点击成立：松手脉冲（星芒弹一下）+ 回调
                        ballPress.setPressed(false)
                        ballPress.firePulse()
                        postBallPressFrame()
                        invalidate()
                        onBallTap?.invoke()
                    } else {
                        releaseBallPress()
                    }
                    inBall = false
                    return true
                }

                if (manageTap) {
                    manageTap = false
                    val cell = geometry().cellAt(e.x, e.y, barH)
                    if (!moved && dt < 700 && cell >= 0) onManageAction?.invoke(cell)
                    return true
                }

                if (drag) {
                    drag = false
                    val n = itemCount()
                    val target = (if (wasDragging) dragFraction.roundToInt() else tapTarget).coerceIn(0, n - 1)
                    lens = target.toFloat()
                    invalidate()
                    if (manage) {
                        onManageAction?.invoke(target)
                    } else {
                        index = target
                        onSelect?.invoke(target)
                    }
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPress)
                drag = false
                navDragging = false
                manageTap = false
                if (inBall || ballPress.pressed) {
                    inBall = false
                    releaseBallPress()
                }
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    private fun animateLens(target: Int) {
        lensAnimator?.cancel()
        lensAnimator = ValueAnimator.ofFloat(lens, target.toFloat()).apply {
            duration = EgDurations.DOCK_LENS_MS
            interpolator = EgEase.decelerate()
            addUpdateListener {
                lens = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    /** 从球里把胶囊吐出来；管理条靠这个换内容。 */
    @JvmOverloads
    fun revealBar(duration: Long = EgDurations.DOCK_SUCK_OUT_MS) {
        suckAnimator?.cancel()
        suckAnimator = ValueAnimator.ofFloat(suck, 0f).apply {
            this.duration = duration
            interpolator = EgEase.overshoot(1.1f)
            addUpdateListener {
                suck = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    /** 卡片被中途关掉时，把吃到一半的胶囊放回来。 */
    fun resetBar() {
        if (suck <= 0.01f) return
        revealBar(EgDurations.DOCK_ABORT_MS)
    }

    /** 吞进去 → 换内容 → 吐出来。球始终原大小。 */
    @JvmOverloads
    fun setManageAnimated(on: Boolean, notify: Boolean = true) {
        if (on == manage) return
        aborted = false
        inSuckIn = true
        suckAnimator?.cancel()
        suckAnimator = ValueAnimator.ofFloat(suck, 1f).apply {
            duration = EgDurations.DOCK_SUCK_IN_MS
            interpolator = EgEase.decelerate()
            addUpdateListener {
                suck = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    inSuckIn = false
                    if (aborted) return
                    manage = on
                    invalidate()
                    if (notify) onManageToggle?.invoke(on)
                    suckAnimator = ValueAnimator.ofFloat(1f, 0f).apply {
                        duration = EgDurations.DOCK_SUCK_OUT_MS
                        interpolator = EgEase.overshoot(1.0f)
                        addUpdateListener {
                            suck = it.animatedValue as Float
                            invalidate()
                        }
                        start()
                    }
                }
            })
            start()
        }
    }

    // ---------- 星芒球按压弹簧 ----------

    /** 球体按压态的帧循环：一次只排一帧，弹簧静止就停。 */
    private fun postBallPressFrame() {
        if (ballPressPosted) return
        ballPressPosted = true
        Choreographer.getInstance().postFrameCallback(ballPressFrame)
    }

    /** 松开按压（不回弹脉冲）：长按进管理态 / 滑出球 / 手势取消走这里。 */
    private fun releaseBallPress() {
        if (!ballPress.pressed && ballPress.isSettled) return
        ballPress.setPressed(false)
        postBallPressFrame()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        if (ballPressPosted) {
            Choreographer.getInstance().removeFrameCallback(ballPressFrame)
            ballPressPosted = false
            ballPressLastNs = 0L
        }
    }

    /** 星芒球的屏幕坐标中心，用来让卡片"从球里长出来"。 */
    fun ballCenterOnScreen(): PointF {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        return PointF(loc[0] + ballRect.centerX(), loc[1] + ballRect.centerY())
    }
}
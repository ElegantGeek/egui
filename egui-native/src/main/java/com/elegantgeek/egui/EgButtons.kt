package com.elegantgeek.egui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.TextView

/**
 * 主按钮。
 *
 * 规则只有一条：**透明液态玻璃底 + 强调色文字**。
 * 不填整块绿色，也不加绿色描边——玻璃的边界靠明暗折射，不靠线。
 */
class EgAccentButton(context: Context) : TextView(context) {

    var skin: EgSkin = EgSkin.of(false)
        set(value) {
            field = value
            invalidate()
        }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        textSize = EgType.BODY_SP
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(context.egDpi(26f), context.egDpi(13f), context.egDpi(26f), context.egDpi(13f))
        isClickable = true
        isFocusable = true
        elevation = 0f
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        fill.reset()
        fill.isAntiAlias = true
        fill.color = skin.accentButtonFill
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, fill)
        setTextColor(skin.accent)
        super.onDraw(canvas)
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else 0.42f
    }
}

/** 次要按钮：比主按钮更淡的一层填充，文字同样用强调色。 */
class EgGhostButton(context: Context) : TextView(context) {

    var skin: EgSkin = EgSkin.of(false)
        set(value) {
            field = value
            invalidate()
        }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        textSize = 13f
        gravity = Gravity.CENTER
        setPadding(context.egDpi(18f), context.egDpi(10f), context.egDpi(18f), context.egDpi(10f))
        isClickable = true
        isFocusable = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        setTextColor(skin.accent)
        fill.reset()
        fill.isAntiAlias = true
        fill.color = skin.ghostButtonFill
        val r = height / 2f
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, fill)
        super.onDraw(canvas)
    }
}

/**
 * 右上角关闭键：中性透明玻璃球。
 * 故意不带红黄绿，也不跟主题抢颜色——它只是"关掉这张卡"。
 *
 * 直径建议 30dp（[EgDimens.DOT_SIZE_DP] 不是它，卡片标题区用的是 30dp）。
 */
class EgCloseButton @JvmOverloads constructor(
    context: Context,
    skin: EgSkin = EgSkin.of(true),
    private val onTap: () -> Unit = {}
) : View(context) {

    var skin: EgSkin = skin
        set(value) {
            field = value
            invalidate()
        }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "关闭"
        setWillNotDraw(false)
    }

    private fun dp(v: Float) = context.egDp(v)

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f - dp(1f)
        if (r <= 0f) return

        val neutral = if (skin.night) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()

        fill.reset()
        fill.isAntiAlias = true
        fill.shader = RadialGradient(
            cx - r * 0.34f, cy - r * 0.55f, r * 1.28f,
            intArrayOf(
                EgColor.argb(if (skin.night) 0x20 else 0x12, EgColor.red(neutral), EgColor.green(neutral), EgColor.blue(neutral)),
                EgColor.argb(if (skin.night) 0x0A else 0x06, EgColor.red(neutral), EgColor.green(neutral), EgColor.blue(neutral)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, fill)

        rim.reset()
        rim.isAntiAlias = true
        rim.style = Paint.Style.STROKE
        rim.strokeWidth = dp(0.8f)
        rim.color = EgColor.argb(if (skin.night) 0x38 else 0x22, EgColor.red(neutral), EgColor.green(neutral), EgColor.blue(neutral))
        canvas.drawCircle(cx, cy, r - dp(0.4f), rim)

        // 顶边一弧很轻的高光，玻璃才有厚度
        rim.color = EgColor.argb(if (skin.night) 0x24 else 0x13, EgColor.red(neutral), EgColor.green(neutral), EgColor.blue(neutral))
        rim.strokeWidth = dp(1.2f)
        canvas.drawArc(
            cx - r + dp(2f), cy - r + dp(2f),
            cx + r - dp(2f), cy + r - dp(2f),
            198f, 74f, false, rim
        )

        val x = r * 0.27f
        glyph.reset()
        glyph.isAntiAlias = true
        glyph.style = Paint.Style.STROKE
        glyph.strokeWidth = dp(1.15f)
        glyph.strokeCap = Paint.Cap.ROUND
        glyph.color = EgColor.argb(
            if (skin.night) 0xD6 else 0xAC,
            EgColor.red(neutral), EgColor.green(neutral), EgColor.blue(neutral)
        )
        canvas.drawLine(cx - x, cy - x, cx + x, cy + x, glyph)
        canvas.drawLine(cx + x, cy - x, cx - x, cy + x, glyph)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animate().scaleX(0.92f).scaleY(0.92f).alpha(0.72f)
                    .setDuration(EgDurations.PRESS_DOWN_MS).start()
            }
            MotionEvent.ACTION_UP -> {
                animate().scaleX(1f).scaleY(1f).alpha(1f)
                    .setDuration(EgDurations.PRESS_UP_MS).start()
                if (event.x >= 0f && event.x <= width && event.y >= 0f && event.y <= height) {
                    performClick()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                animate().scaleX(1f).scaleY(1f).alpha(1f)
                    .setDuration(EgDurations.PRESS_UP_MS).start()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        onTap()
        return true
    }
}

/**
 * 自绘小开关：46×28，开是强调色，关是浅灰。
 *
 * 为什么不用 SwitchCompat：厂商主题会给系统开关改色、改尺寸，
 * 在一套只有一种强调色的界面里会立刻跳出来。
 */
class EgToggle(context: Context) : View(context) {

    var skin: EgSkin = EgSkin.of(false)
        set(value) {
            field = value
            invalidate()
        }

    var checked: Boolean = false
        private set

    var onChange: ((Boolean) -> Unit)? = null

    private var pos = 0f
    private var anim: android.animation.ValueAnimator? = null
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        setWillNotDraw(false)
        isClickable = true
    }

    fun setChecked(v: Boolean, animate: Boolean = false) {
        if (checked == v && !animate) {
            invalidate()
            return
        }
        checked = v
        anim?.cancel()
        if (animate) {
            anim = android.animation.ValueAnimator.ofFloat(pos, if (v) 1f else 0f).apply {
                duration = EgDurations.TOGGLE_MS
                addUpdateListener {
                    pos = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else {
            pos = if (v) 1f else 0f
            invalidate()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(context.egDpi(46f), context.egDpi(28f))
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val r = h / 2f
        track.reset()
        track.isAntiAlias = true
        track.color = if (checked) skin.accent else if (skin.night) 0x33FFFFFF else 0xFFE4E5EA.toInt()
        canvas.drawRoundRect(0f, 0f, width.toFloat(), h, r, r, track)

        val knobR = r - context.egDp(3f)
        val x = knobR + context.egDp(3f) + (width - 2f * (knobR + context.egDp(3f))) * pos
        knob.color = if (skin.night) 0xFFF2F2F4.toInt() else 0xFFFFFFFF.toInt()
        canvas.drawCircle(x, h / 2f, knobR, knob)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_UP -> {
                if (isPressed) {
                    isPressed = false
                    setChecked(!checked, true)
                    onChange?.invoke(checked)
                }
                return true
            }
            MotionEvent.ACTION_DOWN -> {
                isPressed = true
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                return true
            }
        }
        return super.onTouchEvent(e)
    }
}

/**
 * 星芒（四芒星）。
 *
 * 新外观与 [EgStarGlassButton] / [EgDock] 球里的星芒是同一份画法（委托给 [EgStarGlass.drawStar]）：
 * 四段三次贝塞尔（K = 0.275）、暖白中心 → 银灰翼尖的径向渐变、暖白柔光晕、中心亮核。
 * 以前那版「两段二次曲线 + 线性渐变」的 [path] 仍然保留，老调用方不用改。
 *
 * 框架本身不带任何位图 / PNG。
 */
object EgSparkle {

    /**
     * 画一颗星芒。
     *
     * @param radius 外接半径（px）：翼尖到中心的距离。独占控件时星芒外接直径 = 控件边长 ×
     *   [EgDimens.STAR_GLYPH_RATIO]，所以传 `min(width, height) / 2 * STAR_GLYPH_RATIO`。
     * @param tint 非空时整颗星芒染成该色的三段渐变（Dock 管理态用强调色）。
     */
    fun draw(
        context: Context,
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        skin: EgSkin,
        tint: Int? = null
    ) {
        EgStarGlass.drawStar(canvas, cx, cy, radius, skin, activePress = false, tint = tint)
    }

    /** 新的四芒星路径：四段三次贝塞尔，K = [EgDimens.STAR_BEZIER_K]（0.275）。 */
    @JvmOverloads
    fun starPath(cx: Float, cy: Float, half: Float, k: Float = EgDimens.STAR_BEZIER_K): Path =
        EgStarGlass.starPath(cx, cy, half, k)

    /**
     * 旧的短厚型星芒路径（四段二次曲线）。[waist] 越小尖越细，0.18 接近旧参考图的短厚型。
     * 新代码请用 [starPath]；这个保留只为不破坏老调用方。
     */
    fun path(cx: Float, cy: Float, r: Float, waist: Float = 0.18f): Path {
        val k = waist.coerceIn(0.02f, 0.6f) * r
        val p = Path()
        p.moveTo(cx, cy - r)
        p.quadTo(cx + k, cy - k, cx + r, cy)
        p.quadTo(cx + k, cy + k, cx, cy + r)
        p.quadTo(cx - k, cy + k, cx - r, cy)
        p.quadTo(cx - k, cy - k, cx, cy - r)
        p.close()
        return p
    }
}

/** 一像素的横向分隔，浅到几乎只是"气口"。 */
fun egDivider(context: Context, skin: EgSkin, sideMarginDp: Float = 0f): View = View(context).apply {
    layoutParams = android.widget.LinearLayout.LayoutParams(
        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
        context.egDpi(0.6f)
    ).apply {
        leftMargin = context.egDpi(sideMarginDp)
        rightMargin = context.egDpi(sideMarginDp)
    }
    setBackgroundColor(skin.hair)
}

/** 圆形状态点（启用 / 选中 / 未启用）。 */
fun egDot(context: Context, color: Int, sizeDp: Float = EgDimens.DOT_SIZE_DP): View = View(context).apply {
    background = android.graphics.drawable.GradientDrawable().apply {
        shape = android.graphics.drawable.GradientDrawable.OVAL
        setColor(color)
    }
    layoutParams = android.widget.LinearLayout.LayoutParams(context.egDpi(sizeDp), context.egDpi(sizeDp))
}

/** 带圆角的实底。 */
fun egRoundBackground(context: Context, color: Int, radiusDp: Float): android.graphics.drawable.Drawable =
    android.graphics.drawable.GradientDrawable().apply {
        cornerRadius = context.egDp(radiusDp)
        setColor(color)
    }

/** 管理态选中：不画勾选框，只罩一层 10% 的强调色。 */
fun egSelectionWash(context: Context, skin: EgSkin, radiusDp: Float = EgRadii.GROUP_DP): android.graphics.drawable.Drawable =
    egRoundBackground(context, skin.accentWash(0.10f), radiusDp)

/** 极淡的行底色，用于设置行长条。 */
fun egRowBackground(context: Context, skin: EgSkin, radiusDp: Float = EgRadii.ROW_DP): android.graphics.drawable.Drawable =
    egRoundBackground(context, skin.rowFill, radiusDp)
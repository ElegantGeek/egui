package com.elegantgeek.egui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout

/**
 * 一块玻璃。整个框架的视觉基石：所有卡片、长条、组条都是它。
 *
 * 三层叠加，顺序不能换：
 * 1. **实体底**：近不透明的渐变，防止底下的页面文字直接透上来变成"半透明纸"。
 * 2. **背景模糊片**：从整页快照里裁出的自己的那一块，裁进圆角里，
 *    否则矩形边会露出来，看起来像"玻璃里又套了一块白玻璃"。
 * 3. **透镜**：API 33+ 用 [EgLiquidGlass] 的 AGSL 做折射 + 色散，编不出来退回渐变。
 *
 * 没有 [backdrop] 时自动退化成"实体渐变玻璃"，不会崩，只是没那么透。
 *
 * ```kotlin
 * val card = EgGlassPanel(context).apply {
 *     skin = EgTheme.skin(context)
 *     addView(row)
 * }
 * ```
 */
class EgGlassPanel @JvmOverloads constructor(
    context: Context,
    /** 圆角（dp）。卡片 28，组条 / 子条 24。 */
    private val radiusDp: Float = EgRadii.CARD_DP,
    /** 阴影高度（dp）。卡片 6，长条 2。 */
    elevationDp: Float = EgDimens.CARD_ELEVATION_DP
) : FrameLayout(context) {

    var skin: EgSkin = EgSkin.of(true)
        set(value) {
            field = value
            liquid = null
            shaderNight = null
            invalidate()
        }

    /** 是否画顶边高光与内侧柔光。密集小条可以关掉省绘制。 */
    var highlight: Boolean = true

    /** 额外色偏。内层小条用它压一层带透明度的底色。 */
    var tint: Int? = null
        set(value) {
            field = value
            liquid = null
            invalidate()
        }

    /**
     * 自己背后那一块模糊快照。改变后着色器会失效重建。
     * 由 [EgCardDeck] / [EgShell] 自动灌入；手写页面自己算坐标裁好塞进来。
     */
    var backdrop: Bitmap? = null
        set(value) {
            field = value
            liquid = null
            liquidSrc = null
            invalidate()
        }

    /** 内容太多时别让卡片顶出屏幕，超出交给里面的 ScrollView。 */
    var maxHeightPx: Int = Int.MAX_VALUE

    /**
     * 牌堆手势接口：卡片根布局先判断"这一下是不是横向拖整张牌"，是就截住事件。
     * 这样手指落在输入框 / 标签 / 按钮上也能拖动整张卡，竖直滚动仍由内部 ScrollView 处理。
     */
    var touchInterceptor: ((MotionEvent) -> Boolean)? = null

    /** 已经进入拖动后的事件流。 */
    var touchHandler: ((MotionEvent) -> Boolean)? = null

    private val rect = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hi = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clipPath = Path()

    // 渐变 / 画笔只随尺寸与主题变化，绝不能在 onDraw 里 new：
    // 拖动和缩放时每秒几十帧，新建 Paint + Shader 会直接把主线程拖到掉帧。
    private val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val liquidPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var baseShader: Shader? = null
    private var hiShader: Shader? = null
    private var glowShader: Shader? = null
    private var leftShader: Shader? = null
    private var bottomShader: Shader? = null
    private var shaderW = -1
    private var shaderH = -1
    private var shaderNight: Boolean? = null

    private var liquid: Shader? = null
    private var liquidSrc: Bitmap? = null
    private var liquidW = 0f
    private var liquidH = 0f

    init {
        setWillNotDraw(false)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, context.egDp(radiusDp))
            }
        }
        elevation = context.egDp(elevationDp)
        clipToOutline = false
        // 系统默认 elevation 阴影又硬又黑，长条玻璃会像贴了一层脏边。
        // 只留一点朝下的 spot shadow，把四周 ambient 收掉。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            outlineAmbientShadowColor = Color.TRANSPARENT
            outlineSpotShadowColor = 0x14000000
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (touchInterceptor?.invoke(ev) == true) return true
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (touchHandler?.invoke(ev) == true) return true
        return super.onTouchEvent(ev)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (measuredHeight > maxHeightPx) {
            setMeasuredDimension(measuredWidth, maxHeightPx)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        shaderW = -1
        ensureShaders()
        ensureLiquid()
    }

    /**
     * 先把 AGSL 透镜编好，别等第一次显形时才编译——那一帧会闪一下。
     * 牌堆在卡片入场动画之前调它。
     */
    fun ensureLiquid() {
        val bmp = backdrop
        if (bmp == null || width <= 0 || height <= 0) {
            liquid = null
            liquidSrc = null
            return
        }
        if (liquid != null && liquidSrc === bmp &&
            liquidW == width.toFloat() && liquidH == height.toFloat()
        ) return

        val t = tint
        val base = t ?: skin.solidTop
        // 玻璃要有实体感，但不能是 88% 不透明的白板：
        // 白天留 81%、夜间 75% 的底色，剩下交给背后已经模糊的页面。
        // 内层小条（tint 带透明度）保留 tint 的真实强度，最低兜到 12%。
        val a = if (t != null) {
            EgColor.alpha(t).coerceIn(0x1F, 0xB8)
        } else if (skin.night) 0xBC else 0xC4
        val tintColor = EgColor.argb(a, EgColor.red(base), EgColor.green(base), EgColor.blue(base))
        liquid = EgLiquidGlass.build(
            bmp, width.toFloat(), height.toFloat(), context.egDp(radiusDp),
            tintColor, context.egDp(EgLiquidGlass.DEFAULT_REFRACTION_DP), context.egDp(EgLiquidGlass.DEFAULT_DISPERSION_DP)
        )
        liquidSrc = bmp
        liquidW = width.toFloat()
        liquidH = height.toFloat()
    }

    private fun ensureShaders() {
        if (shaderW == width && shaderH == height && shaderNight == skin.night) return
        shaderW = width
        shaderH = height
        shaderNight = skin.night
        val w = width.toFloat()
        val h = height.toFloat()
        val baseTop = skin.solidTop
        val baseBottom = skin.solidBottom
        baseShader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(baseTop, EgColor.mix(baseTop, baseBottom, 0.46f), baseBottom),
            floatArrayOf(0f, 0.46f, 1f), Shader.TileMode.CLAMP
        )
        val hl = context.egDp(18f)
        hiShader = LinearGradient(
            hl, 0f, w - hl, 0f,
            intArrayOf(Color.TRANSPARENT, EgColor.withAlpha(skin.highlight, 0.72f), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        glowShader = RadialGradient(
            w * 0.24f, -h * 0.08f, maxOf(w, h) * 0.62f,
            intArrayOf(if (skin.night) 0x08FFFFFF else 0x0AFFFFFF, Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        leftShader = LinearGradient(
            0f, 0f, context.egDp(42f), 0f,
            intArrayOf(if (skin.night) 0x08FFFFFF else 0x09FFFFFF, Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        bottomShader = LinearGradient(
            0f, h - context.egDp(28f), 0f, h,
            intArrayOf(Color.TRANSPARENT, if (skin.night) 0x0A000000 else 0x06000000),
            null, Shader.TileMode.CLAMP
        )
        backdropPaint.alpha = if (skin.night) 0x34 else 0x40
    }

    override fun onDraw(canvas: Canvas) {
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        val r = context.egDp(radiusDp)
        clipPath.reset()
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW)

        ensureShaders()
        // 1. 实体底
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = baseShader
        canvas.drawRoundRect(rect, r, r, paint)
        paint.shader = null

        // 2. 背景模糊片，裁进圆角
        backdrop?.let { bmp ->
            if (!bmp.isRecycled) {
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawBitmap(bmp, null, rect, backdropPaint)
                tint?.let { color ->
                    tintPaint.color = color
                    canvas.drawRect(rect, tintPaint)
                }
                canvas.restore()
            }
        }

        // 3. 透镜；没有背景就走实体渐变（已在第 1 步画过）
        ensureLiquid()
        val sh = liquid
        if (sh != null) {
            liquidPaint.reset()
            liquidPaint.isAntiAlias = true
            runCatching {
                liquidPaint.shader = sh
                canvas.drawRoundRect(rect, r, r, liquidPaint)
                liquidPaint.shader = null
            }.onFailure {
                liquidPaint.shader = null
            }
        } else if (tint != null && backdrop == null) {
            // 没有背景时 tint 只做薄薄一层色偏，不用大块半透明覆盖。
            paint.reset()
            paint.isAntiAlias = true
            paint.color = tint ?: Color.TRANSPARENT
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawRect(rect, paint)
            canvas.restore()
        }

        if (highlight) {
            canvas.save()
            canvas.clipPath(clipPath)
            // 顶边一道很细的折射高光，不画成粗白线
            val m = context.egDp(18f)
            hi.reset()
            hi.isAntiAlias = true
            hi.shader = hiShader
            canvas.drawRect(m, 0f, width - m, context.egDp(1f), hi)
            hi.shader = null

            // 左上柔光：只留一层很轻的湿润感
            glowPaint.shader = glowShader
            canvas.drawRoundRect(rect, r, r, glowPaint)
            glowPaint.shader = null

            // 左侧极淡的冷暖转折，玻璃不像一张纸
            leftPaint.shader = leftShader
            canvas.drawRect(0f, 0f, context.egDp(42f), height.toFloat(), leftPaint)
            leftPaint.shader = null

            // 底边内侧压暗，做出厚度
            bottomPaint.shader = bottomShader
            canvas.drawRoundRect(rect, r, r, bottomPaint)
            bottomPaint.shader = null
            canvas.restore()
        }
    }
}
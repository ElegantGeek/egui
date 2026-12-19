package com.elegantgeek.egui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.view.Choreographer
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration

/**
 * 星芒玻璃按钮：一颗冷灰透明玻璃球，球心一颗暖白 → 银灰的四芒星。
 *
 * 外观全部由 [EgStarGlass] 用代码画出来（径向 / 线性 / 扫描渐变），没有任何位图资源。
 * 交互：
 * - 按下：球体缩到 0.93、星芒放大到 1.08、球内罩一层 16% 的暗层，三者都走弹簧（球是欠阻尼，松手会回弹）；
 * - 抬起（仍在按钮内）：弹簧回位 + 星芒脉冲一下（1 + pulse² × 0.025），然后走标准的 `performClick()`，
 *   所以 `setOnClickListener` / 无障碍 / 键盘（Space / Enter / DPAD_CENTER）都照常工作；
 * - 手指滑出按钮：按压态撤销，滑回来恢复，抬起不触发点击；
 * - 禁用（`isEnabled = false`）：整体 45% 透明度，不响应触摸与键盘。
 *
 * ```kotlin
 * val star = EgStarGlassButton(context, skin).apply {
 *     diameterDp = EgDimens.STAR_BUTTON_DP
 *     setOnClickListener { openSomething() }
 * }
 * parent.addView(star)
 * ```
 *
 * 尺寸切换只改 [diameterDp]（默认从 [EgDimens.STAR_BUTTON_DP] 取），
 * 也可以直接给 LayoutParams 定死宽高 —— `onMeasure` 会尊重父容器的 EXACTLY 约束。
 */
class EgStarGlassButton @JvmOverloads constructor(
    context: Context,
    skin: EgSkin = EgSkin.of(false)
) : View(context) {

    /** 皮肤。赋值只重绘，不丢按压 / 弹簧状态。 */
    var skin: EgSkin = skin
        set(value) {
            field = value
            invalidate()
        }

    /** 按钮边长（dp）。默认 [EgDimens.STAR_BUTTON_DP]；改它会 requestLayout。 */
    var diameterDp: Float = EgDimens.STAR_BUTTON_DP
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
            invalidate()
        }

    /**
     * 星芒染色。null = 暖白中心 → 银灰翼尖（默认外观）；
     * 非空 = 以此色生成"中心提亮 → 本色 → 压暗"的三段渐变（给品牌色 / 管理态用）。
     */
    var glyphTint: Int? = null
        set(value) {
            field = value
            invalidate()
        }

    /**
     * 静态按压预览：null = 正常响应触摸；true = 永远画成按压态；false = 永远画成默认态。
     * 给设计对照 / 截图用，不参与手势，也不起帧循环。
     */
    var forcedPressed: Boolean? = null
        set(value) {
            if (field == value) return
            field = value
            if (value != null) {
                touching = false
                press.reset()
                stopFrames()
            }
            invalidate()
        }

    /** 按压态变化回调（按下 true / 抬起或滑出 false）。点击请用 `setOnClickListener`。 */
    var onPressChanged: ((Boolean) -> Unit)? = null

    /** 当前球体缩放（1 = 静止，0.93 = 按到底）。给调试读数用。 */
    val orbScaleNow: Float get() = press.orbScale

    /** 当前星芒缩放（1 = 静止，1.08 = 按到底；不含松手脉冲）。 */
    val glyphScaleNow: Float get() = press.glyphScale

    /** 当前按压暗层不透明度（0 .. 0.16）。 */
    val dimNow: Float get() = press.dim

    /** 最近一次 `onDraw` 的耗时（纳秒），给 demo 的性能读数用。 */
    var lastDrawNanos: Long = 0L
        private set

    private val press = EgStarPressState()
    private var touching = false
    private var ready = false
    private var framePosted = false
    private var lastFrameNs = 0L
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private val frameCallback = Choreographer.FrameCallback { frameTimeNanos ->
        framePosted = false
        val dt = if (lastFrameNs == 0L) DEFAULT_FRAME_S else (frameTimeNanos - lastFrameNs) / 1_000_000_000f
        lastFrameNs = frameTimeNanos
        val moving = press.tick(dt)
        invalidate()
        if (moving && isAttachedToWindow) postFrame() else lastFrameNs = 0L
    }

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "星芒玻璃按钮"
        ready = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val want = context.egDpi(diameterDp)
        setMeasuredDimension(resolveSize(want, widthMeasureSpec), resolveSize(want, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val size = minOf(width, height).toFloat()
        if (size <= 0f) return
        val t0 = System.nanoTime()
        val cx = width / 2f
        val cy = height / 2f
        val forced = forcedPressed
        val enabled = isEnabled

        var orb = press.orbScale
        var glyph = press.glyphScale * press.pulseScale
        var dim = press.dim
        if (forced != null) {
            orb = if (forced) EgDurations.STAR_PRESS_SCALE else 1f
            glyph = if (forced) EgDurations.STAR_PRESS_GLYPH_SCALE else 1f
            dim = if (forced) EgDurations.STAR_PRESS_DIM else 0f
        }
        // 禁用：外观锁死在静止态，整体 45% 透明度（参考 runtime 的 globalAlpha）
        if (!enabled) {
            orb = 1f
            glyph = 1f
            dim = 0f
        }

        val layer = if (!enabled) {
            canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), (EgDurations.STAR_DISABLED_ALPHA * 255f).toInt())
        } else -1

        EgStarGlass.draw(
            context, canvas, cx, cy, size, skin,
            orbScale = orb,
            glyphScale = glyph,
            pressAlpha = dim,
            glyphTint = glyphTint
        )

        if (layer >= 0) canvas.restoreToCount(layer)
        lastDrawNanos = System.nanoTime() - t0
    }

    // ---------- 触摸 / 键盘 / 无障碍 ----------

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (forcedPressed != null || !isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touching = true
                setPressVisual(true)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (touching) {
                    val inside = event.x >= -touchSlop && event.x <= width + touchSlop &&
                        event.y >= -touchSlop && event.y <= height + touchSlop
                    setPressVisual(inside)
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                val fire = touching && press.pressed
                touching = false
                setPressVisual(false)
                if (fire) {
                    press.firePulse()
                    startFrames()
                    performClick()
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                touching = false
                setPressVisual(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (forcedPressed == null && isEnabled && isConfirmKey(keyCode)) {
            if (event?.repeatCount == 0) {
                touching = true
                setPressVisual(true)
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (forcedPressed == null && isEnabled && isConfirmKey(keyCode) && touching) {
            touching = false
            setPressVisual(false)
            press.firePulse()
            startFrames()
            performClick()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        if (!gainFocus && touching) {
            touching = false
            setPressVisual(false)
        }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        // 父类构造期间（ready 还是 false）也可能调到 setEnabled，这时什么都不做
        if (!ready) return
        if (!enabled) {
            touching = false
            press.reset()
            stopFrames()
        }
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!press.isSettled) startFrames()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopFrames()
    }

    // ---------- 内部 ----------

    private fun setPressVisual(on: Boolean) {
        if (press.pressed == on) return
        press.setPressed(on)
        onPressChanged?.invoke(on)
        invalidate()
        startFrames()
    }

    private fun isConfirmKey(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_SPACE

    private fun startFrames() {
        if (framePosted) return
        framePosted = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun postFrame() {
        framePosted = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun stopFrames() {
        if (!framePosted) return
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        framePosted = false
        lastFrameNs = 0L
    }

    private companion object {
        /** 首帧没有上一帧时间戳时用的默认帧间隔（约 60Hz）。 */
        const val DEFAULT_FRAME_S = 0.016f
    }
}
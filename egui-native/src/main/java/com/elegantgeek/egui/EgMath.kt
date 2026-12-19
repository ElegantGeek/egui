package com.elegantgeek.egui

import android.view.animation.DecelerateInterpolator
import android.view.animation.Interpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator

/** 数值插值。纯函数，单测直接覆盖。 */
object EgMath {

    /** 线性插值。t 不在 0..1 时按端点处理。 */
    fun lerp(from: Float, to: Float, t: Float): Float {
        val f = t.coerceIn(0f, 1f)
        return from + (to - from) * f
    }

    fun lerpInt(from: Int, to: Int, t: Float): Int = (lerp(from.toFloat(), to.toFloat(), t)).toInt()

    /** 反向插值：给一个值在 [from, to] 里的位置，返回 0..1。from == to 时返回 0。 */
    fun inverseLerp(from: Float, to: Float, value: Float): Float {
        if (to == from) return 0f
        return ((value - from) / (to - from)).coerceIn(0f, 1f)
    }

    /**
     * 把连续位移换算成"第几格"的连续值（0 = 第一格左边界，1 = 第二格左边界…）。
     * 手指落在第 i 格中心时返回 i + 0.5。
     */
    fun cellFraction(x: Float, left: Float, itemWidth: Float): Float {
        if (itemWidth <= 0f) return 0f
        return (x - left) / itemWidth
    }

    /**
     * 按下位置属于哪一格。
     *
     * 用 floor 而不是 round：格子中心在边界坐标的 `i + 0.5`，
     * round 会把第 1 格中心吸到第 2 格，表现为"点左边跳到右边"。
     */
    fun cellAt(x: Float, left: Float, itemWidth: Float, count: Int): Int {
        if (count <= 1 || itemWidth <= 0f) return 0
        val raw = cellFraction(x, left, itemWidth)
        return kotlin.math.floor(raw).toInt().coerceIn(0, count - 1)
    }

    /**
     * 镜片中心位置：手指在格中心时 rawFraction = i + 0.5，减 0.5 才是镜片的 f = i。
     * 结果夹在 0..count-1。
     */
    fun lensFraction(x: Float, left: Float, itemWidth: Float, count: Int): Float {
        if (count <= 1 || itemWidth <= 0f) return 0f
        val raw = cellFraction(x, left, itemWidth) - 0.5f
        return raw.coerceIn(0f, (count - 1).toFloat())
    }
}

/**
 * 缓动器工厂。每个组件不要各自 `new PathInterpolator`，统一从这里拿，
 * 一是曲线一致，二是拖动帧里可复用同一个实例。
 */
object EgEase {

    /** 通用位移：起步快、收尾稳。牌堆回位、组条展开都用它。 */
    fun standard(): Interpolator = PathInterpolator(0.22f, 0.82f, 0.16f, 1f)

    /** 进出场：明显的"先冲后停"，用于页面切换、卡片成长。 */
    fun entrance(): Interpolator = PathInterpolator(0.18f, 0.9f, 0.1f, 1f)

    /** 组条分裂 / 合并。 */
    fun split(): Interpolator = PathInterpolator(0.2f, 0.9f, 0.1f, 1f)

    /** 常规减速，镜片跟手、位移动画。 */
    fun decelerate(): Interpolator = DecelerateInterpolator()

    /** 轻微回弹，用于"从球里吐出来"这类有物理感的动作。 */
    fun overshoot(tension: Float = 1.1f): Interpolator = OvershootInterpolator(tension)
}
/**
 * 二阶阻尼弹簧。纯 Kotlin，不碰 Android 类，单测可直接跑。
 *
 * 积分写法与参考前端 runtime 完全一致（显式欧拉）：
 * ```
 * v += (-k * (x - target) - d * v) * dt
 * x += v * dt
 * ```
 * `dt` 夹在 1..32ms：掉帧时不会一步跨飞，静止时也不会因为 dt=0 卡死。
 * 阻尼比 ζ = d / (2 * sqrt(k))：小于 1 会回弹，等于 1 是临界阻尼（最快归位不晃）。
 */
class EgSpring(initial: Float, val stiffness: Float, val damping: Float) {

    var value: Float = initial
        private set
    var target: Float = initial
        private set
    var velocity: Float = 0f
        private set

    fun setTarget(v: Float) {
        target = v
    }

    /** 推进 [dtSeconds] 秒（内部夹到 1..32ms）。 */
    fun step(dtSeconds: Float) {
        val h = dtSeconds.coerceIn(MIN_DT, MAX_DT)
        val force = -stiffness * (value - target)
        val damp = -damping * velocity
        velocity += (force + damp) * h
        value += velocity * h
        if (kotlin.math.abs(velocity) < SNAP_V && kotlin.math.abs(value - target) < SNAP_X) {
            value = target
            velocity = 0f
        }
    }

    fun isSettled(): Boolean =
        kotlin.math.abs(velocity) < SNAP_V && kotlin.math.abs(value - target) < SNAP_X

    /** 立刻停在目标值（禁用 / 取消时用，避免残留半截动画）。 */
    fun snap() {
        value = target
        velocity = 0f
    }

    companion object {
        /** 单帧 dt 下限（秒）。 */
        const val MIN_DT = 0.001f
        /** 单帧 dt 上限（秒）：约两帧 60Hz，掉帧保护。 */
        const val MAX_DT = 0.032f
        /** 位置收敛阈值：小于它认为到位。 */
        const val SNAP_X = 0.0004f
        /** 速度收敛阈值。 */
        const val SNAP_V = 0.0004f
    }
}

/**
 * 星芒玻璃球的按压物理：球体缩放 / 星芒缩放 / 按压暗层 / 松手脉冲。
 *
 * 按钮（[EgStarGlassButton]）和 Dock 球（[EgDock]）共用这一份状态，
 * 所以两处的手感是同一套数，不会"按钮好看、球发木"。
 *
 * 纯 Kotlin：不碰 Choreographer / View，调用方自己驱动 [tick]。
 */
class EgStarPressState {

    /** 球体缩放弹簧：1 ↔ 0.93，欠阻尼（松手回弹）。 */
    val orb = EgSpring(1f, EgDurations.STAR_PRESS_STIFFNESS, EgDurations.STAR_PRESS_DAMPING)

    /** 星芒缩放弹簧：1 ↔ 1.08，接近临界阻尼（跟手但不晃）。 */
    val glyph = EgSpring(1f, EgDurations.STAR_GLYPH_STIFFNESS, EgDurations.STAR_GLYPH_DAMPING)

    /** 按压暗层不透明度：0 .. 0.16，指数平滑。 */
    var dim: Float = 0f
        private set

    /** 松手脉冲：1 → 0，驱动星芒"弹一下"（1 + pulse² × 0.025）。 */
    var pulse: Float = 0f
        private set

    /** 当前是否处于按下态。 */
    var pressed: Boolean = false
        private set

    /** 按下 / 抬起。抬起走弹簧回位；按下走向 0.93 / 1.08 / 0.16。 */
    fun setPressed(value: Boolean) {
        if (pressed == value) return
        pressed = value
        orb.setTarget(if (value) EgDurations.STAR_PRESS_SCALE else 1f)
        glyph.setTarget(if (value) EgDurations.STAR_PRESS_GLYPH_SCALE else 1f)
    }

    /** 松手并成功触发点击：星芒脉冲一下。 */
    fun firePulse() {
        pulse = 1f
    }

    /** 立刻回到静止态（禁用 / 取消）：弹簧直接归位，不回弹。 */
    fun reset() {
        pressed = false
        orb.setTarget(1f)
        glyph.setTarget(1f)
        orb.snap()
        glyph.snap()
        dim = 0f
        pulse = 0f
    }

    /** 球体当前缩放（1 = 静止，0.93 = 按到底）。 */
    val orbScale: Float get() = orb.value

    /** 星芒当前缩放（1 = 静止，1.08 = 按到底）。 */
    val glyphScale: Float get() = glyph.value

    /** 脉冲对星芒尺寸的额外放大：1 + pulse² × [EgDurations.STAR_PULSE_SCALE]。 */
    val pulseScale: Float get() = 1f + pulse * pulse * EgDurations.STAR_PULSE_SCALE

    /** 是否已经静止（调用方可以停掉帧循环）。脉冲未衰减完、暗层没到位都算在动。 */
    val isSettled: Boolean
        get() {
            val targetDim = if (pressed) EgDurations.STAR_PRESS_DIM else 0f
            return orb.isSettled() && glyph.isSettled() && pulse == 0f &&
                kotlin.math.abs(dim - targetDim) < DIM_EPS
        }

    /**
     * 推进一帧。[dtSeconds] 为秒（内部夹到 1..32ms）。
     * @return 是否还在动 —— false 时调用方可以停掉帧循环。
     */
    fun tick(dtSeconds: Float): Boolean {
        val h = dtSeconds.coerceIn(EgSpring.MIN_DT, EgSpring.MAX_DT)
        val targetDim = if (pressed) EgDurations.STAR_PRESS_DIM else 0f
        val tau = (EgDurations.STAR_DIM_TAU_MS / 1000f).coerceAtLeast(0.001f)
        val k = 1f - kotlin.math.exp(-h / tau).toFloat()
        dim += (targetDim - dim) * k
        orb.step(h)
        glyph.step(h)
        if (pulse > 0f) {
            pulse = (pulse - h * EgDurations.STAR_PULSE_DECAY_PER_S).coerceAtLeast(0f)
            if (pulse < 0.001f) pulse = 0f
        }
        if (pulse == 0f && kotlin.math.abs(dim - targetDim) < DIM_EPS) dim = targetDim
        return !isSettled
    }

    private companion object {
        /** 暗层收敛阈值：低于它直接把暗层钉到目标值。 */
        const val DIM_EPS = 0.0006f
    }
}

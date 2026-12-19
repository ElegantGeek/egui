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

    /** 轻微回弹，用于"从胶囊里吐出来"这类有物理感的动作。 */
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

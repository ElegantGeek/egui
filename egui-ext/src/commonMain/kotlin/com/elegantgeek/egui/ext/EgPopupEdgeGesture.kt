// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// 牌堆左右边缘横滑手势的纯判定逻辑（不依赖 Compose 状态，便于 JVM 单测）。

package com.elegantgeek.egui.ext

/** 边缘手势起手侧。 */
enum class EgEdgeSide { LEFT, RIGHT, NONE }

/** 一次边缘起手的判定结果：[side] 为 [EgEdgeSide.NONE] 时 [direction] 为 0。 */
data class EgEdgeHit(
    val side: EgEdgeSide,
    /** +1 = 上一张（左缘右滑），-1 = 下一张（右缘左滑），0 = 非边缘。 */
    val direction: Int,
)

/**
 * 牌堆横滑切卡手势的几何 / 决策纯函数。
 *
 * 触发面是顶卡身体任意位置（而非屏幕边缘热区）：由 [EgDeckTouchRouter] 在 move
 * 阶段按主轴仲裁，方向由 dx 符号推断（右滑 dx>0 = 上一张 +1，左滑 dx<0 = 下一张 -1）。
 * 下方带 *侧别* 的旧边缘带判定函数仅作保留，宿主不再调用、不决定能否横滑。
 */
object EgEdgeGesture {
    /** 旧版屏幕边缘热区宽度（dp）；保留字段，当前不参与触发判定。 */
    const val BandDp: Float = 56f

    /** 边界 overscroll 最大拉伸距离（dp）。 */
    const val OverscrollDp: Float = 34f

    /** 切卡松手阈值：取 [minDp] 与屏宽 [widthFraction] 的较大值。 */
    fun thresholdPx(minDp: Float, widthPx: Float, widthFraction: Float): Float =
        maxOf(minDp, widthPx.coerceAtLeast(1f) * widthFraction)

    /** 旧版：判定 [xPx] 落在哪一侧热区；当前未被调度器调用。 */
    fun hitSide(xPx: Float, widthPx: Float, bandPx: Float): EgEdgeSide {
        val w = widthPx.coerceAtLeast(1f)
        val band = bandPx.coerceAtLeast(0f)
        if (xPx < band) return EgEdgeSide.LEFT
        if (xPx > w - band) return EgEdgeSide.RIGHT
        return EgEdgeSide.NONE
    }

    /** 旧版：侧别 → 语义方向；当前未被调度器调用。 */
    fun expectedDirection(side: EgEdgeSide): Int = when (side) {
        EgEdgeSide.LEFT -> 1
        EgEdgeSide.RIGHT -> -1
        EgEdgeSide.NONE -> 0
    }

    /** 旧版：完整侧别判定；当前未被调度器调用。 */
    fun classify(xPx: Float, widthPx: Float, bandPx: Float): EgEdgeHit {
        val side = hitSide(xPx, widthPx, bandPx)
        return EgEdgeHit(side, expectedDirection(side))
    }

    /** 旧版：位移是否与侧别方向一致；当前未被调度器调用。 */
    fun matchesDirection(side: EgEdgeSide, dxPx: Float): Boolean = when (side) {
        EgEdgeSide.LEFT -> dxPx > 0f
        EgEdgeSide.RIGHT -> dxPx < 0f
        EgEdgeSide.NONE -> false
    }

    /**
     * 松手决策：存在可切换目标且行程达到阈值才提交切卡；否则回弹。
     */
    fun commit(canNavigate: Boolean, traveledPx: Float, thresholdPx: Float): Boolean =
        canNavigate && traveledPx >= thresholdPx

    /** 边界 overscroll 行程：按阻尼系数折算并夹在 [maxPx] 内。 */
    fun overscrollPx(traveledPx: Float, maxPx: Float, damping: Float = 0.16f): Float =
        (traveledPx * damping).coerceIn(-maxPx, maxPx)
}

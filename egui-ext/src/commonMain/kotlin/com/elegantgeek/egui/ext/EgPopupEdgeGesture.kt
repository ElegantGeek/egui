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
 * 牌堆边缘横滑手势的几何 / 决策纯函数。
 *
 * 坐标约定：[xPx] 为指针相对宿主左侧的像素位置；[widthPx] 为宿主宽度。
 *
 * 可触发带为最外侧 [BandDp] dp（左缘 `0..BandDp`，右缘 `width-BandDp..width`）。
 * 最外侧约 20–32dp 可能被系统全面屏返回带抢占，但内侧区间必须稳定命中；
 * 分类不在外侧预留死区，事件一旦到达调度器即按边缘带判定。
 */
object EgEdgeGesture {
    /** 牌堆边缘触发热区宽度（dp，从屏幕边缘向内）。 */
    const val BandDp: Float = 56f

    /** 边界 overscroll 最大拉伸距离（dp）。 */
    const val OverscrollDp: Float = 34f

    /** 切卡松手阈值：取 [minDp] 与屏宽 [widthFraction] 的较大值。 */
    fun thresholdPx(minDp: Float, widthPx: Float, widthFraction: Float): Float =
        maxOf(minDp, widthPx.coerceAtLeast(1f) * widthFraction)

    /** 判定 [xPx] 落在哪一侧热区；屏幕中部返回 [EgEdgeSide.NONE]。 */
    fun hitSide(xPx: Float, widthPx: Float, bandPx: Float): EgEdgeSide {
        val w = widthPx.coerceAtLeast(1f)
        val band = bandPx.coerceAtLeast(0f)
        if (xPx < band) return EgEdgeSide.LEFT
        if (xPx > w - band) return EgEdgeSide.RIGHT
        return EgEdgeSide.NONE
    }

    /** 侧别 → 语义方向：左缘右滑 = 上一张(+1)；右缘左滑 = 下一张(-1)。 */
    fun expectedDirection(side: EgEdgeSide): Int = when (side) {
        EgEdgeSide.LEFT -> 1
        EgEdgeSide.RIGHT -> -1
        EgEdgeSide.NONE -> 0
    }

    /** 完整判定：侧别 + 语义方向。 */
    fun classify(xPx: Float, widthPx: Float, bandPx: Float): EgEdgeHit {
        val side = hitSide(xPx, widthPx, bandPx)
        return EgEdgeHit(side, expectedDirection(side))
    }

    /**
     * 横滑位移 [dxPx]（带符号，右正左负）是否与该侧语义方向一致。
     * 反向滑动不认领，交还卡片正文 / 导航等其它检测器。
     */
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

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
 * 最外侧 [SystemGestureStripDp] 保留给系统全面屏手势返回带，其后 [BandDp] 为牌堆可认领的触发热区。
 */
object EgEdgeGesture {
    /** 系统手势返回带宽度（dp，最外侧保留）：该区域内起手优先被系统返回占用。 */
    const val SystemGestureStripDp: Float = 24f

    /** 牌堆边缘触发热区宽度（dp，位于系统返回带之内侧）。 */
    const val BandDp: Float = 30f

    /** 边界 overscroll 最大拉伸距离（dp）。 */
    const val OverscrollDp: Float = 34f

    /** 切卡松手阈值：取 [minDp] 与屏宽 [widthFraction] 的较大值。 */
    fun thresholdPx(minDp: Float, widthPx: Float, widthFraction: Float): Float =
        maxOf(minDp, widthPx.coerceAtLeast(1f) * widthFraction)

    /** 判定 [xPx] 落在哪一侧热区；系统返回带内与屏幕中部均返回 [EgEdgeSide.NONE]。 */
    fun hitSide(xPx: Float, widthPx: Float, stripPx: Float, bandPx: Float): EgEdgeSide {
        val w = widthPx.coerceAtLeast(1f)
        val strip = stripPx.coerceAtLeast(0f)
        val band = bandPx.coerceAtLeast(0f)
        if (xPx < strip || xPx > w - strip) return EgEdgeSide.NONE
        if (xPx < strip + band) return EgEdgeSide.LEFT
        if (xPx > w - strip - band) return EgEdgeSide.RIGHT
        return EgEdgeSide.NONE
    }

    /** 侧别 → 语义方向：左缘右滑 = 上一张(+1)；右缘左滑 = 下一张(-1)。 */
    fun expectedDirection(side: EgEdgeSide): Int = when (side) {
        EgEdgeSide.LEFT -> 1
        EgEdgeSide.RIGHT -> -1
        EgEdgeSide.NONE -> 0
    }

    /** 完整判定：侧别 + 语义方向。 */
    fun classify(xPx: Float, widthPx: Float, stripPx: Float, bandPx: Float): EgEdgeHit {
        val side = hitSide(xPx, widthPx, stripPx, bandPx)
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

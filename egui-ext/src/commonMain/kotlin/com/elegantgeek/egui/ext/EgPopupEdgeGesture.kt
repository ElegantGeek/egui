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

/**
 * 横滑跟手派生姿态的纯计算（栈层位移 / 拉伸 / 预览层平移·透明度·缩放）。
 *
 * 这些值在宿主 `graphicsLayer {}` draw lambda 中读取，不参与 composition 计算；
 * 抽出为纯函数便于 JVM 单测覆盖，且保证拖动期间派生结果与 0.4.3 视觉一致。
 */
object EgEdgeDrawPose {
    /** 有目标时栈层轻跟手（0.34 倍行程）；无目标时按阻尼 overscroll 夹住。 */
    fun stackOffsetX(signedPx: Float, hasTarget: Boolean, maxOverscrollPx: Float): Float =
        if (hasTarget) signedPx * 0.34f
        else EgEdgeGesture.overscrollPx(signedPx, maxOverscrollPx)

    /** 边界无目标时的轻微横向拉伸；有目标 / 未拖动返回 1f。 */
    fun stretchScaleX(offsetX: Float, hasTarget: Boolean, maxOverscrollPx: Float): Float {
        if (hasTarget) return 1f
        val max = maxOverscrollPx.coerceAtLeast(1f)
        return 1f + (abs(offsetX) / max) * 0.055f
    }

    /** 预览卡跟手平移：从屏外一侧滑入，[fraction] 0..1。 */
    fun previewTranslationX(fraction: Float, enterSign: Float, hostWidth: Float): Float =
        enterSign * (1f - fraction) * hostWidth.coerceAtLeast(1f) * 0.55f

    /** 预览卡跟手透明度：0.25 → 1。 */
    fun previewAlpha(fraction: Float): Float = 0.25f + 0.75f * fraction.coerceIn(0f, 1f)

    /** 预览卡跟手缩放：0.94 → 1。 */
    fun previewScale(fraction: Float): Float = 0.94f + 0.06f * fraction.coerceIn(0f, 1f)
}

private fun abs(value: Float): Float = if (value < 0f) -value else value

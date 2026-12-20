// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 顶部横条「上拉展开为完整窗口」手势的纯决策规则。
 *
 * 与 Compose 手势节点解耦：阈值、进度与命中判定都收在这里，便于 JVM 单测覆盖。
 *
 * 坐标系约定：
 * - 拖动增量 `dy` 为手指在 y 轴上的位移（px），向上拖为负值；
 * - 进度 `0` = 牌堆态，`1` = 完整窗口态；
 * - 速度 `velocityY` 单位 px/s，向上为负方向。
 */
object EgExpandGesture {
    /** 满进度所需的上拉距离（px 由宿主按当前密度换算）。 */
    val FullDrag: Dp = 190.dp

    /** 松手时达到该进度比例即承诺展开。 */
    const val CommitFraction: Float = 0.30f

    /** 快速上拉的最小速度（dp/s；向上速度低于该值的负值即承诺展开）。 */
    val FlingVelocity: Dp = 900.dp

    /** 横条触控区高度（视觉横条居中于此区域内，满足最小触控目标）。 */
    val HandleTouchHeight: Dp = 44.dp

    /** 视觉横条尺寸。 */
    val HandleVisualWidth: Dp = 36.dp
    val HandleVisualHeight: Dp = 4.dp

    /** 触点归属区域：横条起手 / 卡身 / 遮罩空白。 */
    enum class HitTarget {
        /** 顶部横条：负责上拉展开，点击在此吞掉，不触发遮罩空白 toggle。 */
        HANDLE,

        /** 卡片身体：负责上滑关闭。 */
        BODY,

        /** 卡片之外的遮罩：点击收起 / 恢复整副牌堆。 */
        BACKDROP,
    }

    /** 触点纵向坐标 `y`（相对卡片顶边，px）是否落在横条触控区内。 */
    fun inHandleZone(y: Float, handleHeightPx: Float): Boolean =
        y >= 0f && y <= handleHeightPx

    /**
     * 按本次拖动增量更新进度：向上拖（dy < 0）进度上升，向下拖回落；裁剪到 [0, 1]。
     *
     * @param current 当前进度。
     * @param dragDyPx 本次拖动的 y 轴增量（px）。
     * @param fullDragPx 满进度上拉距离（px）。
     */
    fun progress(current: Float, dragDyPx: Float, fullDragPx: Float): Float {
        val safeFull = fullDragPx.coerceAtLeast(1f)
        return (current - dragDyPx / safeFull).coerceIn(0f, 1f)
    }

    /**
     * 松手承诺决策：进度达标，或快速向上甩（速度小于负向 fling 阈值）即展开。
     *
     * @param progress 当前进度，0..1。
     * @param velocityYPx 抬手时 y 轴速度（px/s），向上为负。
     * @param commitFraction 进度承诺阈值。
     * @param flingVelocityPx 快速上拉速度阈值（px/s，正值表示幅值）。
     */
    fun shouldExpand(
        progress: Float,
        velocityYPx: Float,
        commitFraction: Float = CommitFraction,
        flingVelocityPx: Float,
    ): Boolean = progress >= commitFraction || velocityYPx < -flingVelocityPx

    /**
     * 命中路由：横条区域内归 [HitTarget.HANDLE]，卡片身体归 [HitTarget.BODY]，
     * 卡片之外归 [HitTarget.BACKDROP]。横条上的点击不会落到遮罩空白 toggle。
     */
    fun routeHit(
        y: Float,
        cardHeightPx: Float,
        handleHeightPx: Float,
    ): HitTarget = when {
        y < 0f || y > cardHeightPx -> HitTarget.BACKDROP
        y <= handleHeightPx -> HitTarget.HANDLE
        else -> HitTarget.BODY
    }
}

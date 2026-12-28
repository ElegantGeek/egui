// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 顶部横条交互的纯决策规则：轻触 / 短拉 Q 弹回位、按住整卡跟手上下位移、
 * 松手瞬间当前向上行程越过阈值后丝滑等比展开为完整活动页。
 *
 * 与 Compose 手势节点解耦：阈值、跟手进度、整卡跟手缩放与命中判定都收在这里，便于 JVM 单测覆盖。
 *
 * 坐标系约定：
 * - 拖动行程 `dragUpPx` 为相对按下点的向上位移（px，非负）；
 * - 跟手阶段移动的是整张卡片（整卡上移 + 轻微放大），不再做顶部局部流体拉伸变形；
 * - 不按松手速度提交：拉出阈值后再拉回阈值内，松手同样回弹；
 * - 速度只用于回弹弹簧的初速度。
 */
object EgExpandGesture {
    /** 松手时当前向上行程达到该距离即提交展开为完整窗口。 */
    val CommitDrag: Dp = 72.dp

    /** 整卡跟随手指上移的参考行程（达到该距离后视觉跟手到顶，仅用于归一化拖动进度）。 */
    val FollowDrag: Dp = 128.dp

    /** 轻触 / 未拉出阈值松手时整卡被托起的回弹幅度。 */
    val TapBounceLift: Dp = 12.dp

    /** 整卡跟手阶段的轻微放大增量：`1 + DragScaleBoost * progress`（0 → 0.022）。 */
    const val DragScaleBoost: Float = 0.022f

    /** 短拉 / 拉出再拉回取消时的弹簧阻尼比（与左右滑未过阈值回弹一致）。 */
    const val CancelDampingRatio: Float = 0.60f

    /** 短拉 / 拉出再拉回取消时的弹簧刚度（与左右滑未过阈值回弹一致）。 */
    const val CancelStiffness: Float = 280f

    /** 轻触 Q 弹回位的弹簧阻尼比（低阻尼产生一次柔和过冲）。 */
    const val BounceDampingRatio: Float = 0.46f

    /** 轻触 Q 弹回位的弹簧刚度。 */
    const val BounceStiffness: Float = 330f

    /** 提交后整卡等比放大铺满宿主的平滑时长（ms，CubicBezier(0.4, 0, 0.2, 1) 缓和加速/减速）。 */
    const val ExpandDurationMs: Int = 420

    /** 横条触控区高度（视觉横条居中于此区域内，满足最小触控目标）。 */
    val HandleTouchHeight: Dp = 44.dp

    /** 视觉横条尺寸。 */
    val HandleVisualWidth: Dp = 36.dp
    val HandleVisualHeight: Dp = 4.dp

    /** 触点归属区域：横条起手 / 卡身 / 遮罩空白。 */
    enum class HitTarget {
        /** 顶部横条：负责轻触回弹 / 按住上拉展开，点击在此吞掉，不触发遮罩空白 toggle。 */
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
     * 横条拖动进度（0..1）：`dragUpPx / followDragPx`，向下拖动 / 越界均裁剪。
     *
     * @param dragUpPx 相对按下点的向上位移（px，负值按 0 处理）。
     * @param followDragPx 跟手参考行程（px，<=0 按 1px 兜底）。
     */
    fun followProgress(dragUpPx: Float, followDragPx: Float): Float {
        val safeFollow = followDragPx.coerceAtLeast(1f)
        return (dragUpPx.coerceAtLeast(0f) / safeFollow).coerceIn(0f, 1f)
    }

    /**
     * 整卡跟手阶段的缩放：`1 + DragScaleBoost * followProgress(liftPx, followDragPx)`。
     * 拖动、轻触回弹、松手取消与提交首帧共用同一函数，保证姿态连续。
     */
    fun dragScale(liftPx: Float, followDragPx: Float): Float =
        1f + DragScaleBoost * followProgress(liftPx, followDragPx)

    /**
     * 松手提交决策：只看松手瞬间的当前向上行程是否达到阈值；
     * 拉出阈值后再拉回阈值内、或快速短甩未拉出阈值，都不提交（松手回弹）。
     */
    fun shouldExpand(dragUpPx: Float, commitDragPx: Float): Boolean =
        dragUpPx >= commitDragPx.coerceAtLeast(1f)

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

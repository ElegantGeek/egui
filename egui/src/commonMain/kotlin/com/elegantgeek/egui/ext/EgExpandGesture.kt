// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 顶部横条交互的纯决策规则：轻触 / 短拉回弹、按住上拉跟手、当前上行行程越过阈值后松手展开。
 *
 * 与 Compose 手势节点解耦：阈值、跟手进度与命中判定都收在这里，便于 JVM 单测覆盖。
 *
 * 坐标系约定：
 * - 拖动行程 `dragUpPx` 为相对按下点的向上位移（px，非负）；
 * - 不按松手速度提交：拉出阈值后再拉回阈值内，松手同样回弹；
 * - 速度只用于回弹 / 展开弹簧的初速度。
 */
object EgExpandGesture {
    /** 松手时当前向上行程达到该距离即提交展开为完整窗口。 */
    val CommitDrag: Dp = 72.dp

    /** 顶卡跟随手指上移的参考行程（达到该距离后视觉跟手到顶，仅用于归一化拖动进度）。 */
    val FollowDrag: Dp = 128.dp

    /** 轻触 / 未拉出阈值松手时的回弹抬升幅度。 */
    val TapBounceLift: Dp = 10.dp

    /** 回弹弹簧阻尼比（低阻尼，过冲回摆形成 Q 弹感）。 */
    const val BounceDampingRatio: Float = 0.42f

    /** 回弹弹簧刚度。 */
    const val BounceStiffness: Float = 420f

    /** 提交展开的缩放弹簧阻尼比。 */
    const val CommitDampingRatio: Float = 0.72f

    /** 提交展开的缩放弹簧刚度。 */
    const val CommitStiffness: Float = 220f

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

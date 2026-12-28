// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 卡身向上滑动「滑动排队」的纯规则：
 * - 阈值按顶卡高度比例取较长行程（像实体卡牌一样要拉出可见比例才切到下一张）；
 * - 拖动期间整卡 1:1 跟手向上、轻微缩小，背景下一张卡随进度抬升接替；
 * - 松手只按当前向上行程是否达到阈值决定是否排队切卡，不看甩速；
 * - 松手未过阈值 / 只有一张活跃卡时统一用与左右滑一致的低阻尼弹簧 Q 弹回位。
 */
object EgQueueSwipe {
    /** 队列切换阈值的最小行程（dp）；实际阈值取 `max(该值, 顶卡高度 × ThresholdHeightRatio)`。 */
    val ThresholdMin: Dp = 112.dp

    /** 队列切换阈值相对顶卡高度的较长比例（0.38 卡高，像抽走一张实体卡牌）。 */
    const val ThresholdHeightRatio: Float = 0.38f

    /** 拖动期间顶卡轻微缩小比例（p=1 时 1 - TopScaleDrop）。 */
    const val TopScaleDrop: Float = 0.025f

    /** 背景下一张卡跟随抬升的视差系数（相对顶卡位移）。 */
    const val ParallaxFactor: Float = 0.16f

    /** 取消回位弹簧阻尼比（与左右滑未过阈值回弹一致）。 */
    const val CancelDampingRatio: Float = 0.60f

    /** 取消回位弹簧刚度。 */
    const val CancelStiffness: Float = 280f

    /** 提交后顶卡向上滑出屏幕的时长（ms）。 */
    const val ExitDurationMs: Int = 190

    /** 阈值 px：较长的牌堆滑动比例（最少 [ThresholdMin]，随卡片高度 0.38 增长）。 */
    fun thresholdPx(cardHeightPx: Float, minThresholdPx: Float): Float =
        maxOf(minThresholdPx.coerceAtLeast(1f), cardHeightPx.coerceAtLeast(1f) * ThresholdHeightRatio)

    /** 向上拖动归一化进度（0..1）：`dragUpPx / thresholdPx`，负值按 0 裁剪。 */
    fun progress(dragUpPx: Float, thresholdPx: Float): Float =
        (dragUpPx.coerceAtLeast(0f) / thresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)

    /** 顶卡拖动缩放：随进度轻微缩小（1 - TopScaleDrop × progress）。 */
    fun topScale(progress: Float): Float =
        1f - TopScaleDrop * progress.coerceIn(0f, 1f)

    /** 背景下一张卡的接替进度：与顶卡行程同源，0 = depth1 原位，1 = 顶卡姿态。 */
    fun nextLiftProgress(dragUpPx: Float, thresholdPx: Float): Float =
        progress(dragUpPx, thresholdPx)

    /** 是否达到队列切换阈值（只看松手瞬间当前位置，不看速度）。 */
    fun shouldCommit(dragUpPx: Float, thresholdPx: Float): Boolean =
        dragUpPx >= thresholdPx.coerceAtLeast(1f)
}

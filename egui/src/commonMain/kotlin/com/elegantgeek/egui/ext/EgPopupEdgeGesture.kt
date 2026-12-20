// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// 牌堆横滑切卡手势的纯判定逻辑（不依赖 Compose 状态，便于 JVM 单测）。

package com.elegantgeek.egui.ext

/**
 * 牌堆横滑切卡手势的几何 / 决策纯函数。
 *
 * 触发面是顶卡身体任意位置：由 [EgDeckTouchRouter] 在 move 阶段按主轴仲裁，
 * 方向由 dx 符号推断（右滑 dx>0 = 上一张 +1，左滑 dx<0 = 下一张 -1）。
 */
object EgEdgeGesture {
    /** 边界 overscroll 最大拉伸距离（dp）。 */
    const val OverscrollDp: Float = 34f

    /** 方向正确的快速甩动提交阈值（px/s）：行程未达距离阈值时，速度足够快且方向一致也提交。 */
    const val FlingVelocityPx: Float = 900f

    /** 切卡松手阈值：取 [minDp] 与屏宽 [widthFraction] 的较大值。 */
    fun thresholdPx(minDp: Float, widthPx: Float, widthFraction: Float): Float =
        maxOf(minDp, widthPx.coerceAtLeast(1f) * widthFraction)

    /**
     * 松手决策：存在可切换目标，且行程达标 **或** 方向正确的快速甩动达到速度阈值，才提交切卡；否则回弹。
     *
     * @param velocityPx 沿 x 轴的抬手速度（px/s，带符号）。
     * @param dir 语义方向（+1 上一张 / -1 下一张），用于校验速度方向是否一致。
     * @param flingVelocityPx 甩动速度阈值（px/s）；<=0 时不启用速度提交。
     */
    fun commit(
        canNavigate: Boolean,
        traveledPx: Float,
        thresholdPx: Float,
        velocityPx: Float = 0f,
        dir: Int = 0,
        flingVelocityPx: Float = FlingVelocityPx,
    ): Boolean {
        if (!canNavigate) return false
        if (traveledPx >= thresholdPx) return true
        if (flingVelocityPx <= 0f) return false
        val directionCorrect = (dir > 0 && velocityPx > 0f) || (dir < 0 && velocityPx < 0f)
        return directionCorrect && abs(velocityPx) >= flingVelocityPx
    }

    /** 边界 overscroll 行程：按阻尼系数折算并夹在 [maxPx] 内。 */
    fun overscrollPx(traveledPx: Float, maxPx: Float, damping: Float = 0.16f): Float =
        (traveledPx * damping).coerceIn(-maxPx, maxPx)
}

/** 横滑目标来源类型，决定后卡 / 恢复卡的连续抬升姿态。 */
enum class EdgeTargetKind {
    /** 无目标（边界 overscroll）。 */
    NONE,

    /** 上一张来自栈内后卡：从深度姿态原地连续抬升到顶卡姿态，不从屏外平推。 */
    STACK_PREVIOUS,

    /** 下一张 / 历史恢复：来自 forward / closed 历史，带缩放 / 透明度 / 侧移的深度出现过渡。 */
    HISTORY_RESTORE,
}

/**
 * 横滑连续姿态纯计算（顶卡 / 目标卡 / 后台视差）。
 *
 * 两种目标分别走独立的姿态插值：
 * - [EdgeTargetKind.STACK_PREVIOUS]：后卡按进度从其栈内深度姿态（缩放 <1、下移、旋转、压暗、阴影、交错位移）
 *   连续抬升到顶卡姿态；`p=0` 与栈内隐藏前完全一致，`p=1` 与顶卡姿态完全一致，端点无跳变。
 * - [EdgeTargetKind.HISTORY_RESTORE]：恢复卡从略小 / 偏下 / 半透明 / 侧方的深度出现位连续升到顶卡。
 *
 * 顶卡随手横移并带克制的旋转 / 缩放 / 下沉避让；后台其余卡仅做轻量视差。
 * 所有值在宿主 `graphicsLayer {}` draw lambda 中读取，不参与 composition 计算。
 */
object EgEdgeDrawPose {
    /** 后台其余卡相对顶卡的视差系数：轻微跟随，不做假拉伸。 */
    const val ParallaxRatio: Float = 0.12f

    /** 顶卡跟手时的最大缩放下降量（克制）。 */
    const val TopScaleDrop: Float = 0.03f

    /** 顶卡跟手时的最大旋转角（度，克制）。 */
    const val TopRotationDeg: Float = 2.5f

    /** 顶卡跟手时的最大下沉避让量（dp）。 */
    const val TopSettleDp: Float = 10f

    // ---- 栈内深度基线（与 EgPopupCardItem 的深度下沉常量保持单一来源）----

    /** 第 [depth] 层的基线缩放（顶卡 depth=0 为 1）。 */
    fun depthScale(depth: Int): Float = 1f - depth.coerceIn(0, 4) * 0.065f

    /** 第 [depth] 层的基线下移（dp）。 */
    fun depthY(depth: Int): Float = depth.coerceIn(0, 4) * 24f

    /** 第 [depth] 层的基线旋转角（度），奇偶层左右交错。 */
    fun depthRotation(depth: Int): Float {
        val d = depth.coerceIn(0, 4)
        return if (d % 2 == 0) -1.7f * d else 1.7f * d
    }

    /** 第 [depth] 层的基线压暗系数（1 为不压暗）。 */
    fun depthDim(depth: Int): Float = (1f - depth.coerceIn(0, 4) * 0.12f).coerceAtLeast(0.48f)

    /** 第 [depth] 层的基线阴影高度（dp）。 */
    fun depthShadow(depth: Int): Float = (26 - depth.coerceIn(0, 4) * 5).coerceAtLeast(8).toFloat()

    /** 第 [depth] 层的基线水平交错位移（dp）。 */
    fun depthStaggerX(depth: Int): Float {
        val d = depth.coerceIn(0, 4)
        return if (d % 2 == 0) -5f * d else 5f * d
    }

    /** 进度缓动：easeOutCubic，抬升 / 到位先快后稳。 */
    fun easeOut(p: Float): Float {
        val t = p.coerceIn(0f, 1f)
        return 1f - (1f - t) * (1f - t) * (1f - t)
    }

    /** 进度归一化：行程占屏宽比例，0..1。 */
    fun progress(signedPx: Float, hostWidth: Float): Float =
        (abs(signedPx) / hostWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)

    /**
     * 顶卡横向位移 px。
     * - 有目标：1:1 跟手（[signedPx] 已带符号）；
     * - 无目标（边界）：按阻尼 overscroll 折算并夹住。
     */
    fun topOffsetX(signedPx: Float, hasTarget: Boolean, maxOverscrollPx: Float): Float =
        if (hasTarget) signedPx
        else EgEdgeGesture.overscrollPx(signedPx, maxOverscrollPx)

    /** 后台其余卡的视差位移 px：轻量跟随顶卡；边界时同样按阻尼折算。 */
    fun backgroundOffsetX(topOffsetX: Float, hasTarget: Boolean, maxOverscrollPx: Float): Float =
        if (hasTarget) topOffsetX * ParallaxRatio
        else EgEdgeGesture.overscrollPx(topOffsetX, maxOverscrollPx) * ParallaxRatio

    /** 顶卡跟手缩放：行程占屏宽越大缩得越小，下限 1 - [TopScaleDrop]。 */
    fun topScale(p: Float): Float = 1f - TopScaleDrop * p.coerceIn(0f, 1f)

    /** 顶卡跟手旋转（度），方向随手势；静止回到 0。 */
    fun topRotation(p: Float, dir: Int): Float = -dir * TopRotationDeg * p.coerceIn(0f, 1f)

    /** 顶卡跟手下沉避让（dp）：随手势轻微下沉，静止回到 0。 */
    fun topY(p: Float): Float = TopSettleDp * p.coerceIn(0f, 1f)

    // ---- 栈内后卡原地抬升（STACK_PREVIOUS）----

    /** 后卡抬升缩放：从深度基线缩放到 1。 */
    fun targetScale(p: Float, depth: Int): Float =
        lerp(depthScale(depth), 1f, easeOut(p))

    /** 后卡抬升下移（dp）：从深度基线回到 0。 */
    fun targetY(p: Float, depth: Int): Float =
        lerp(depthY(depth), 0f, easeOut(p))

    /** 后卡抬升旋转（度）：从深度交错旋转回到 0。 */
    fun targetRotation(p: Float, depth: Int): Float =
        lerp(depthRotation(depth), 0f, easeOut(p))

    /** 后卡抬升压暗：从深度基线压暗回到 1（不压暗）。 */
    fun targetDim(p: Float, depth: Int): Float =
        lerp(depthDim(depth), 1f, easeOut(p))

    /** 后卡抬升阴影（dp）：从深度基线阴影回到顶卡 26dp。 */
    fun targetShadow(p: Float, depth: Int): Float =
        lerp(depthShadow(depth), 26f, easeOut(p))

    /** 后卡抬升水平位移（dp）：先收回深度交错，再随手势轻微向侧避让。 */
    fun targetX(p: Float, depth: Int, dir: Int): Float =
        lerp(depthStaggerX(depth), dir * 4f * p.coerceIn(0f, 1f), easeOut(p))

    /** 栈内后卡全程不透明：本来就在牌堆里可见，不做淡入。 */
    fun targetAlpha(): Float = 1f

    /**
     * 栈内后卡压暗遮罩 alpha（draw-phase black overlay）：
     * p=0 与深度基线压暗一致，p=1 精确回到 0（与顶卡一致，提交同帧无跳变）。
     */
    fun targetTintAlpha(p: Float, depth: Int): Float =
        (1f - targetDim(p, depth)) * 0.06f

    // ---- 历史恢复卡出现过渡（HISTORY_RESTORE）----

    /** 恢复卡出现缩放：0.86 → 1。 */
    fun historyScale(p: Float): Float = 0.86f + 0.14f * easeOut(p)

    /** 恢复卡出现下移（px）：从屏高 6% 偏下回到 0。 */
    fun historyY(p: Float, hostHeight: Float): Float =
        (1f - easeOut(p)) * hostHeight.coerceAtLeast(1f) * 0.06f

    /** 恢复卡出现透明度：0 → 1。 */
    fun historyAlpha(p: Float): Float = easeOut(p)

    /** 恢复卡出现侧移（px）：从与顶卡退场相反的屏外一侧滑入到 0。 */
    fun historyX(p: Float, dir: Int, hostWidth: Float): Float =
        -dir * hostWidth.coerceAtLeast(1f) * (1f - easeOut(p))

    /** 恢复卡出现旋转（度）：随手势轻微旋转回正。 */
    fun historyRotation(p: Float, dir: Int): Float =
        -dir * 2f * (1f - easeOut(p))

    /** 提交切卡时顶卡滑出屏外的目标行程：完整屏宽。 */
    fun commitTravel(hostWidth: Float): Float = hostWidth.coerceAtLeast(1f)

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

private fun abs(value: Float): Float = if (value < 0f) -value else value

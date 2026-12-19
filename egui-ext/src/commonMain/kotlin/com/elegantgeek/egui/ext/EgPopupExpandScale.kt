// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 横条上拉展开：同一张卡片连续等比放大到铺满宿主平面的纯计算姿态。

package com.elegantgeek.egui.ext

/**
 * 一张卡片在展开进度 `0..1` 下的几何姿态（宿主局部坐标，px）。
 *
 * - `scaleX == scaleY`：宽高等比放大，不做任何非等比拉伸；
 * - 卡片中心从原卡中心线性插值到宿主中心；
 * - 圆角随进度从 `cornerPx` 收到 0。
 */
data class EgExpandPose(
    /** 归一化进度，已裁剪到 [0, 1]。 */
    val progress: Float,
    /** 等比缩放系数，`1f` 为原卡尺寸。 */
    val scale: Float,
    /** 放大后视觉中心 x（宿主局部 px）。 */
    val scaledCenterX: Float,
    /** 放大后视觉中心 y（宿主局部 px）。 */
    val scaledCenterY: Float,
    /** 放大后视觉宽度 = cardW * scale。 */
    val scaledWidth: Float,
    /** 放大后视觉高度 = cardH * scale。 */
    val scaledHeight: Float,
    /** 当前视觉圆角半径（px，未除以缩放系数；由宿主按需换算到图层局部坐标）。 */
    val cornerPx: Float,
    /** 放大后视觉矩形左上角 x。 */
    val left: Float,
    /** 放大后视觉矩形左上角 y。 */
    val top: Float,
)

/**
 * 展开姿态纯计算：输入进度与卡片 / 宿主几何，输出连续等比放大后的摆放姿态。
 *
 * 坐标系约定：卡片矩形 `(cardX, cardY, cardW, cardH)` 与宿主宽高均为宿主局部 px。
 */
object EgPopupExpandScale {
    /** 进度达到该阈值后认为接近全屏：启用正文滚动 / 按钮交互，显示「收起」按钮。 */
    const val InteractiveThreshold: Float = 0.92f

    /**
     * 计算某一进度下的展开姿态。
     *
     * @param progress 展开进度 0..1（越界自动裁剪）。
     * @param cardX 卡片左上角 x（宿主局部 px）。
     * @param cardY 卡片左上角 y（宿主局部 px）。
     * @param cardW 卡片宽度 px（<=0 按 1 兜底）。
     * @param cardH 卡片高度 px（<=0 按 1 兜底）。
     * @param hostW 宿主宽度 px（<=0 按 1 兜底）。
     * @param hostH 宿主高度 px（<=0 按 1 兜底）。
     * @param cornerPx 卡片原始圆角半径 px。
     */
    fun pose(
        progress: Float,
        cardX: Float,
        cardY: Float,
        cardW: Float,
        cardH: Float,
        hostW: Float,
        hostH: Float,
        cornerPx: Float,
    ): EgExpandPose {
        val p = progress.coerceIn(0f, 1f)
        val cw = cardW.coerceAtLeast(1f)
        val ch = cardH.coerceAtLeast(1f)
        val hw = hostW.coerceAtLeast(1f)
        val hh = hostH.coerceAtLeast(1f)

        val cardCenterX = cardX + cw / 2f
        val cardCenterY = cardY + ch / 2f
        val hostCenterX = hw / 2f
        val hostCenterY = hh / 2f

        // 保证宽、高同时覆盖宿主：取两个方向覆盖比的较大值；scaleX == scaleY。
        val coverScale = maxOf(hw / cw, hh / ch)
        val scale = 1f + (coverScale - 1f) * p

        val centerX = cardCenterX + (hostCenterX - cardCenterX) * p
        val centerY = cardCenterY + (hostCenterY - cardCenterY) * p

        val scaledWidth = cw * scale
        val scaledHeight = ch * scale
        val corner = cornerPx.coerceAtLeast(0f) * (1f - p)

        return EgExpandPose(
            progress = p,
            scale = scale,
            scaledCenterX = centerX,
            scaledCenterY = centerY,
            scaledWidth = scaledWidth,
            scaledHeight = scaledHeight,
            cornerPx = corner,
            left = centerX - scaledWidth / 2f,
            top = centerY - scaledHeight / 2f,
        )
    }
}

// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 横条上拉展开：同一张卡片连续等比放大到铺满宿主平面的纯计算姿态，
// 以及缩放态 / 自适应全屏态交叉淡变与全屏布局规格的纯函数。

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
 * 展开姿态纯计算 + 交叉淡变曲线 + 全屏自适应布局规格。
 *
 * 坐标系约定：卡片矩形 `(cardX, cardY, cardW, cardH)` 与宿主宽高均为宿主局部 px。
 */
object EgPopupExpandScale {
    /** 进度达到该阈值且已提交后才启用正文滚动 / 按钮交互（接近全屏）。 */
    const val AdaptiveInteractiveThreshold: Float = 0.97f

    /**
     * 缩放态旧内容与全屏自适应内容的交接起点。
     *
     * 卡片等比放大到约 1.3 倍、内容仍基本完整落在屏内时开始交接，既不在 0.40..0.60
     * 留下双低透明度的空屏平台，也不把旧字号内容拖到 1.8 倍再裁切；
     * 交接区两态 alpha 严格互补，任意进度下可见内容总和恒为 1。
     */
    const val FadeStart: Float = 0.50f

    /** 缩放态内容淡出终点：此后被放大的旧字号内容不再可见。 */
    const val ScaledFadeEnd: Float = 0.62f

    /** 全屏自适应背景开始铺满的进度（背景先于内容完成铺底，且绘制在缩放外框之下）。 */
    const val AdaptiveBgStart: Float = 0.38f

    /** 全屏自适应背景完全不透明的进度（早于内容交接起点，避免新内容悬在卡片外）。 */
    const val AdaptiveBgEnd: Float = 0.50f

    /** 全屏自适应内容开始上升 / 淡入的进度（与旧内容淡出严格互补，避免空窗与长时间双字叠影）。 */
    const val AdaptiveFadeStart: Float = 0.50f

    /** 自适应层内容淡入终点：此后全屏自适应内容完全不透明。 */
    const val AdaptiveFadeEnd: Float = 0.62f

    /** 展开 / 收起时底层工具条的淡出终点进度：优先让工具条退场，避免被放大卡片半透明盖出残影。 */
    const val ChromeFadeEnd: Float = 0.32f

    /**
     * 缩放态（随外框等比放大的旧卡内容）透明度。
     *
     * - `progress <= FadeStart`：1，保持与牌堆态一致；
     * - `FadeStart .. ScaledFadeEnd`：线性 1 → 0；
     * - `progress >= ScaledFadeEnd`：0，旧放大字号内容彻底退场。
     */
    fun scaledContentAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val t = ((p - FadeStart) / (ScaledFadeEnd - FadeStart)).coerceIn(0f, 1f)
        return 1f - t
    }

    /**
     * 全屏自适应背景透明度：先于内容铺满，背景位于缩放外框之下，只填补外框以外的区域，
     * 不覆盖 / 不洗掉仍在显示的缩放态内容。
     */
    fun adaptiveBackgroundAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return ((p - AdaptiveBgStart) / (AdaptiveBgEnd - AdaptiveBgStart)).coerceIn(0f, 1f)
    }

    /**
     * 全屏自适应层（正常字号、重排布局）内容透明度。
     *
     * - `progress <= AdaptiveFadeStart`：0，不可见；
     * - `AdaptiveFadeStart .. AdaptiveFadeEnd`：线性 0 → 1；
     * - `progress >= AdaptiveFadeEnd`：1，完全不透明。
     */
    fun adaptiveContentAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return ((p - AdaptiveFadeStart) / (AdaptiveFadeEnd - AdaptiveFadeStart)).coerceIn(0f, 1f)
    }

    /**
     * 底层牌堆工具条透明度：展开一开始就平滑退场，收起时随进度回到 1。
     *
     * 工具条位于放大层之下；若保持不透明会被半透明全屏背景盖成残影，或与卡片形态不匹配。
     */
    fun stackToolbarAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val t = (p / ChromeFadeEnd).coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        return 1f - eased
    }

    /** 自适应内容淡入期间的轻微上升位移 px（自下而上进入），终点回到 0。 */
    fun adaptiveContentTranslateY(progress: Float, hostHeight: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val ramp = ((p - AdaptiveFadeStart) / (AdaptiveFadeEnd - AdaptiveFadeStart)).coerceIn(0f, 1f)
        return (1f - ramp) * hostHeight.coerceAtLeast(1f) * 0.03f
    }

    /** 自适应内容淡入期间的轻微缩放：0.98 → 1。 */
    fun adaptiveContentScale(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val ramp = ((p - AdaptiveFadeStart) / (AdaptiveFadeEnd - AdaptiveFadeStart)).coerceIn(0f, 1f)
        return 0.98f + 0.02f * ramp
    }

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

    /**
     * 全屏自适应布局规格（纯数据，供 Compose 布局与 JVM 单测共同引用）。
     *
     * 自适应层不参与外框等比放大：字号恒为正常 token 字号（[textScale] = 1f），
     * 宽度按宿主宽度扣两侧安全留白，正文区域在扣掉顶部区 / 底部按钮条后取剩余高度滚动。
     */
    data class EgExpandLayoutSpec(
        val hostW: Float,
        val hostH: Float,
        /** 自适应层文字 / 内容缩放系数，恒为 `1f`，绝不乘 pose.scale / coverScale。 */
        val textScale: Float,
        /** 两侧安全留白 px。 */
        val sideInsetPx: Float,
        /** 顶部安全留白 px（状态栏 / 顶部工具区）。 */
        val topInsetPx: Float,
        /** 底部安全留白 px（导航栏 / IME）。 */
        val bottomInsetPx: Float,
        /** 顶部保留区高度 px（全屏页不预留收起行 / 横条，恒为 0；字段保留兼容旧调用）。 */
        val headerReservedPx: Float,
        /** 底部按钮条保留高度 px。 */
        val bottomBarReservedPx: Float,
        /** 内容可用宽度 = hostW - 2*sideInsetPx。 */
        val contentWidth: Float,
        /** 正文可用高度 = hostH - top - bottom - header - bottomBar。 */
        val bodyHeight: Float,
        /** 内容最大宽度限制；`null` 表示全屏铺宽，不套用卡片 0.94 / 420dp 限宽。 */
        val maxContentWidth: Float?,
        /** 正文是否允许滚动（接近全屏且已提交时启用）。 */
        val scrollEnabled: Boolean,
    )

    /**
     * 依据宿主尺寸与安全留白推导全屏自适应布局规格。
     *
     * @param hostW 宿主宽度 px。
     * @param hostH 宿主高度 px。
     * @param safeTopPx 顶部系统留白 px（状态栏）。
     * @param safeBottomPx 底部系统留白 px（导航栏 / IME）。
     * @param sideInsetPx 两侧内容留白 px。
     * @param headerReservedPx 顶部收起行 / 横条视觉占用 px。
     * @param bottomBarReservedPx 底部 Cancel / Confirm 按钮条占用 px。
     * @param scrollEnabled 正文是否可滚动。
     */
    fun layoutSpec(
        hostW: Float,
        hostH: Float,
        safeTopPx: Float,
        safeBottomPx: Float,
        sideInsetPx: Float,
        headerReservedPx: Float,
        bottomBarReservedPx: Float,
        scrollEnabled: Boolean,
    ): EgExpandLayoutSpec {
        val hw = hostW.coerceAtLeast(1f)
        val hh = hostH.coerceAtLeast(1f)
        val side = sideInsetPx.coerceAtLeast(0f)
        val top = safeTopPx.coerceAtLeast(0f)
        val bottom = safeBottomPx.coerceAtLeast(0f)
        val header = headerReservedPx.coerceAtLeast(0f)
        val bar = bottomBarReservedPx.coerceAtLeast(0f)
        val contentWidth = (hw - 2f * side).coerceAtLeast(1f)
        val bodyHeight = (hh - top - bottom - header - bar).coerceAtLeast(1f)
        return EgExpandLayoutSpec(
            hostW = hw,
            hostH = hh,
            textScale = 1f,
            sideInsetPx = side,
            topInsetPx = top,
            bottomInsetPx = bottom,
            headerReservedPx = header,
            bottomBarReservedPx = bar,
            contentWidth = contentWidth,
            bodyHeight = bodyHeight,
            maxContentWidth = null,
            scrollEnabled = scrollEnabled,
        )
    }
}

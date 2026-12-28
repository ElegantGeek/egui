// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 横条上拉展开：等比放大的纯计算姿态（scaleX 与 scaleY 恒相等），
// 以及缩放态 / 自适应全屏态交叉淡变与全屏布局规格的纯函数。

package com.elegantgeek.egui.ext

/**
 * 一张卡片在展开进度 `0..1` 下的几何姿态（宿主局部坐标，px）。
 *
 * - 等比放大：`scaleX` 与 `scaleY` 恒相等，按线性进度从 1 插值到覆盖宿主的 `coverScale`，
 *   `p=0` 是原卡尺寸，`p=1` 两向都到达覆盖宿主的 `coverScale`；
 * - 卡片中心从原卡中心线性插值到宿主中心；
 * - 圆角在放大前期随缩放放大并更圆润，推迟到 [EgPopupExpandScale.CornerShrinkStart] 之后才平滑收 0；
 * - 支持传入提交瞬间的整卡起始抬升 [startLiftPx] 与轻微放大 [startScale]：`p=0` 精确等于拖动中的整卡姿态，
 *   随进度平滑汇入等比放大与居中轨迹，避免松手挂载展开层时先跳回原位再放大。
 */
data class EgExpandPose(
    /** 归一化进度，已裁剪到 [0, 1]。 */
    val progress: Float,
    /** 等比缩放系数（与 scaleX / scaleY 相等），`1f` 为原卡尺寸。 */
    val scale: Float,
    /** 宽度缩放系数（与 scaleY 恒相等），`1f` 为原卡宽度。 */
    val scaleX: Float,
    /** 高度缩放系数（与 scaleX 恒相等），`1f` 为原卡高度。 */
    val scaleY: Float,
    /** 放大后视觉中心 x（宿主局部 px）。 */
    val scaledCenterX: Float,
    /** 放大后视觉中心 y（宿主局部 px）。 */
    val scaledCenterY: Float,
    /** 放大后视觉宽度 = cardW * scaleX。 */
    val scaledWidth: Float,
    /** 放大后视觉高度 = cardH * scaleY。 */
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
     * 缩放态旧内容开始淡出的进度：卡片刚起步就快速淡出，避免旧字号文字被横向放大裁切后露出半截。
     */
    const val FadeStart: Float = 0.02f

    /** 缩放态旧内容淡出终点：旧卡文字迅速退场，与新全屏内容的渐显区间重叠，避免中间空屏。 */
    const val ScaledFadeEnd: Float = 0.16f

    /**
     * 展开过程中全屏内容开始渐显的进度：与旧内容淡出几乎同时起步，新内容在扩大中的圆角卡片窗口里淡入，
     * 与旧内容交叉过渡（旧 0.02→0.16 退场、新 0.02→0.42 进场），不出现空白卡面停留。
     */
    const val ExpandPageFadeStart: Float = 0.02f

    /** 展开过程中全屏内容渐显完成的进度（此后全屏页内容已完全可见，不再等铺满后的独立 reveal）。 */
    const val ExpandPageFadeEnd: Float = 0.42f

    /** 页面内容渐显时长（放大铺满完成后单独触发，不在放大进度中提前出现）。 */
    const val PageRevealDurationMs: Int = 260

    /** 页面内容渐显进度达到该值后，正文滚动与底部按钮才可交互。 */
    const val PageRevealInteractiveThreshold: Float = 0.90f

    /**
     * 内容融合进度（缩放态卡内容 ⇄ 全屏正常字号页面）：`progress >= BlendEnd` 全屏页面完全可见，
     * `progress <= BlendStart` 缩放态内容完全可见；中间 smoothstep 互补交叉，缩放与收起严格镜像，
     * 不出现中间空白卡面，也避免旧字号文字在超大倍率下被裁切。
     */
    const val BlendStart: Float = 0.52f
    const val BlendEnd: Float = 0.92f

    /**
     * 外框在归一化弹簧进度到该值时就已铺满宿主：之后弹簧过冲 / 回摆不再缩放外框（避免边缘露出底页闪一下），
     * 只由全屏内容的轻微放大回落表现 Q 弹落定。
     */
    const val ExpandFrameComplete: Float = 0.92f

    /** 展开阶段缩放态卡内容淡出区间：卡片放大到略超原宽前就淡完，避免出现放大的裁切文字。 */
    const val OpenCardFadeStart: Float = 0.05f
    const val OpenCardFadeEnd: Float = 0.17f

    /** 展开阶段全屏页面淡入区间：外框已铺满宿主（ExpandFrameComplete=0.92）后才开始淡入，杜绝双层文字叠影 / 空闪。 */
    const val OpenPageFadeStart: Float = 0.92f
    const val OpenPageFadeEnd: Float = 1.0f

    /** 收起阶段全屏页面的淡出区间（进度下降方向：>=Start 全显，<=End 全隐）；外框在 >=CollapseShrinkStart 期间保持满屏。 */
    const val CollapsePageFadeStart: Float = 0.90f
    const val CollapsePageFadeEnd: Float = 0.72f

    /** 收起阶段外框保持满屏的进度阈值：页面先淡完，进度降到该值以下外框才开始缩回原卡。 */
    const val CollapseShrinkStart: Float = 0.72f

    /** 收起阶段缩放态卡内容的淡入区间（进度下降方向：>=Start 隐藏，<=End 全显）：只在接近原卡大小时才出现，避免巨大裁切字。 */
    const val CollapseCardFadeStart: Float = 0.14f
    const val CollapseCardFadeEnd: Float = 0.04f

    /** 绿色 + 放大：Miuix folmeSpring 弹簧参数（damping / response，轻微过冲 Q 弹）。 */
    const val ExpandSpringDamping: Float = 0.74f
    const val ExpandSpringResponse: Float = 0.36f

    /** 收起 / 返回 / 关闭展开卡：稍高阻尼的柔和 spring。 */
    const val CollapseSpringDamping: Float = 0.92f
    const val CollapseSpringResponse: Float = 0.58f

    /** 圆角开始向 0 收拢的进度：之前保持随卡片等比缩放并更圆润的圆角形态，接近铺满时才收成直角。 */
    const val CornerShrinkStart: Float = 0.82f

    /** 圆角圆润增益：收拢前圆角半径在缩放基础上额外放大的比例（1 + boost），轮廓更柔和。 */
    const val CornerRoundnessBoost: Float = 0.30f

    /**
     * 圆角圆润系数：p=0 为 1，随进度 smoothstep 升到 [CornerRoundnessBoost] 对应的 1.30，
     * 在开始收拢前保持轮廓圆润柔和。
     */
    fun cornerRoundness(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return 1f + CornerRoundnessBoost * smoothstep((p / CornerShrinkStart).coerceIn(0f, 1f))
    }

    /**
     * 圆角收拢系数：p ≤ [CornerShrinkStart] 为 0（不收拢）；之后按二次方曲线平滑升到 1，p=1 精确为 0 圆角。
     */
    fun cornerShrink(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        if (p <= CornerShrinkStart) return 0f
        val t = (p - CornerShrinkStart) / (1f - CornerShrinkStart)
        return 1f - (1f - t) * (1f - t)
    }

    /**
     * 缩放态（随外框等比拉大的旧卡内容）透明度。
     *
     * - `progress <= FadeStart`：1，保持与牌堆态一致；
     * - `FadeStart .. ScaledFadeEnd`：smoothstep 1 → 0；
     * - `progress >= ScaledFadeEnd`：0，旧内容淡出，只剩圆角空卡继续放大。
     */
    fun scaledContentAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val t = ((p - FadeStart) / (ScaledFadeEnd - FadeStart)).coerceIn(0f, 1f)
        return 1f - smoothstep(t)
    }

    /**
     * 展开过程中全屏自适应内容的渐显透明度（0..1）：
     * - `progress <= ExpandPageFadeStart`：0，首帧仍保持整卡原样（与拖动最后一帧连续）；
     * - `ExpandPageFadeStart .. ExpandPageFadeEnd`：smoothstep 0 → 1，在扩大中的卡片圆角窗口内淡入，
     *   与旧内容淡出区间重叠，消除放大中段的空白卡面停留；
     * - `progress >= ExpandPageFadeEnd`：1，全屏内容已完整显示。
     */
    fun expandPageAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val t = ((p - ExpandPageFadeStart) / (ExpandPageFadeEnd - ExpandPageFadeStart)).coerceIn(0f, 1f)
        return smoothstep(t)
    }

    /**
     * 缩放态卡内容与全屏页面的互补融合系数（0 = 缩放态卡内容，1 = 全屏正常字号页面）。
     * 展开与收起共用同一函数：展开正向、收起反向，缩放态 alpha = 1 - 返回值，全屏页 alpha = 返回值，
     * 任意进度两者透明度之和恒为 1（同底色交叉融合，无空白帧）。
     */
    fun contentBlendAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val t = ((p - BlendStart) / (BlendEnd - BlendStart)).coerceIn(0f, 1f)
        return smoothstep(t)
    }

    /** 展开时缩放态卡内容的透明度：p<=0.05 全显，0.17 起为 0（外框继续以纯表面等比放大，不出现巨大裁切文字）。 */
    fun openCardAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val t = ((p - OpenCardFadeStart) / (OpenCardFadeEnd - OpenCardFadeStart)).coerceIn(0f, 1f)
        return 1f - smoothstep(t)
    }

    /** 展开时全屏页面的透明度：p<=0.92（外框刚好铺满宿主）为 0，0.92→1.0 淡入到 1。 */
    fun openPageAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val t = ((p - OpenPageFadeStart) / (OpenPageFadeEnd - OpenPageFadeStart)).coerceIn(0f, 1f)
        return smoothstep(t)
    }

    /**
     * 收起时全屏页面的透明度：p>=0.90 全显，降到 0.72 前淡出为 0（外框在 p>=CollapseShrinkStart 保持满屏）。
     * 先让页面淡化消失，再缩外框，最后接近原卡大小才淡入卡内容（见 [collapseCardAlpha]）。
     */
    fun collapsePageAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val t = ((p - CollapsePageFadeEnd) / (CollapsePageFadeStart - CollapsePageFadeEnd)).coerceIn(0f, 1f)
        return smoothstep(t)
    }

    /** 收起时缩放态卡内容的透明度：p>=0.14 为 0，<=0.04 为 1；只在外框几乎缩回原卡大小时出现，避免巨大裁切字。 */
    fun collapseCardAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val t = ((CollapseCardFadeStart - p) / (CollapseCardFadeStart - CollapseCardFadeEnd)).coerceIn(0f, 1f)
        return smoothstep(t)
    }

    /**
     * 全屏自适应层（正常字号、重排布局）内容透明度，输入为独立的页面渐显进度 `reveal`（0..1）。
     * 放大铺满完成后才从 0 开始渐显，避免缩放到一半就把正常字号页面文字叠出来。
     */
    fun pageContentAlpha(reveal: Float): Float {
        val r = reveal.coerceIn(0f, 1f)
        return smoothstep(r)
    }

    /** 页面内容淡入期间的轻微上升位移 px（自下而上进入），终点回到 0。 */
    fun pageContentTranslateY(reveal: Float, hostHeight: Float): Float {
        val ramp = smoothstep(reveal.coerceIn(0f, 1f))
        return (1f - ramp) * hostHeight.coerceAtLeast(1f) * 0.03f
    }

    /**
     * 收起阶段全屏页面内容的淡出起点进度：`progress >= CollapseRevealStart` 时页面内容仍按
     * [collapseReveal] 从 1 开始随进度回落，`progress <= CollapseRevealStart` 已完全淡出。
     * 与展开方向的 [ScaledFadeEnd]（0.16）和 [ExpandPageFadeEnd]（0.42）区分：收起时旧卡内容可在低进度淡回。
     */
    const val CollapseRevealStart: Float = 0.55f

    /**
     * 收起阶段全屏自适应页面内容的透明度（由展开进度 `progress` 反推，不再用独立 reveal 动画）。
     *
     * - `progress >= 1`：1，与展开态完全渐显（reveal = 1）对齐，收起第一帧不跳变；
     * - `1 → CollapseRevealStart`：smoothstep 1 → 0，页面文字随卡片开始缩小而平滑淡出，不再瞬间消失一片空白；
     * - `progress <= CollapseRevealStart`：0，随后缩放态旧卡内容按 [scaledContentAlpha] 在 0.16 → 0.02 淡回。
     */
    fun collapseReveal(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val span = (1f - CollapseRevealStart).coerceAtLeast(1e-4f)
        return smoothstep(((p - CollapseRevealStart) / span).coerceIn(0f, 1f))
    }

    /** 页面内容淡入期间的轻微缩放：0.985 → 1。 */
    fun pageContentScale(reveal: Float): Float {
        val ramp = smoothstep(reveal.coerceIn(0f, 1f))
        return 0.985f + 0.015f * ramp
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
     * @param startLiftPx 提交瞬间卡片已向上抬升的距离 px（正值向上，默认 0）。
     * @param startScale 提交瞬间卡片已有的整卡缩放（默认 1，夹在 1..coverScale）。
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
        startLiftPx: Float = 0f,
        startScale: Float = 1f,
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

        // 目标为覆盖宿主：两向终点都用 coverScale；等比线性插值，宽度与高度同步放大。
        // 提交瞬间的整卡起始抬升 / 轻微放大随进度线性收敛：p=0 与拖动中的整卡姿态严格同值，p=1 归入满屏姿态。
        val coverScale = maxOf(hw / cw, hh / ch)
        val startS = startScale.coerceIn(1f, coverScale.coerceAtLeast(1f))
        val scale = 1f + (coverScale - 1f) * p + (startS - 1f) * (1f - p)
        val scaleX = scale
        val scaleY = scale

        val lift = startLiftPx.coerceAtLeast(0f)
        val startCenterY = cardCenterY - lift
        val centerX = cardCenterX + (hostCenterX - cardCenterX) * p
        val centerY = startCenterY + (hostCenterY - startCenterY) * p

        val scaledWidth = cw * scaleX
        val scaledHeight = ch * scaleY
        // 圆角：放大前期随等比缩放放大并叠加圆润增益（轮廓更柔和），推迟到 CornerShrinkStart 之后
        // 才按二次方曲线平滑收 0；p=0 与原卡圆角一致，p=1 精确为 0（全屏方形，铺满无裁切）。
        val corner = cornerPx.coerceAtLeast(0f) * scale * cornerRoundness(p) * (1f - cornerShrink(p))

        return EgExpandPose(
            progress = p,
            scale = scale,
            scaleX = scaleX,
            scaleY = scaleY,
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
     * 自适应层不参与外框拉伸：字号恒为正常 token 字号（[textScale] = 1f），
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

private fun smoothstep(t: Float): Float = t * t * (3f - 2f * t)

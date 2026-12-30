// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 牌堆卡片共享表面：栈层顶卡 / 后台卡 / 边缘目标卡复用同一套 Miuix Card、圆角、阴影、
 * 宽度 / 高度约束、顶部 macOS 交通灯窗口栏与正文排版，避免两套卡面视觉不一致。
 */
@Composable
internal fun EgPopupCardSurface(
    card: EgPopupCard,
    interactive: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    /** 红 × 关闭：永久关闭该卡（仅顶卡可点）。 */
    onClose: (() -> Unit)? = null,
    /** 黄 − 最小化：隐藏整副牌堆并保留数据（仅顶卡可点）。 */
    onMinimize: (() -> Unit)? = null,
    /** 绿 + 放大：复用程序化展开层铺满整屏（仅顶卡可点）。 */
    onExpand: (() -> Unit)? = null,
    /** 当前是否活动窗口（顶卡彩色，背景堆叠卡置灰）。 */
    controlsActive: Boolean = true,
    /** 交通灯是否可点击（背景卡 / 预览卡置灰不可点）。 */
    controlsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    cardColor: Color = MiuixTheme.colorScheme.surfaceContainer,
    elevation: Dp = 26.dp,
    /** draw-phase 整卡压暗遮罩 alpha 回调；绘制在内容之后，同时压暗背景、文字与按钮。 */
    tintAlpha: (() -> Float)? = null,
    /** draw-phase 阴影高度回调（px）；非 null 时静态 `.shadow` 传 0dp，阴影由本图层连续驱动。 */
    shadowElevationPx: (() -> Float)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(EgTokens.PopupCorner)
    val shadowModifier = if (shadowElevationPx != null) {
        // 目标卡连续阴影：静态 shadow 置 0 避免重影，高度在 graphicsLayer draw phase 读取。
        Modifier.graphicsLayer {
            shadowElevation = shadowElevationPx.invoke()
            this.shape = shape
            ambientShadowColor = colors.windowDimming.copy(alpha = 0.22f)
            spotShadowColor = colors.windowDimming.copy(alpha = 0.30f)
        }
    } else {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = colors.windowDimming.copy(alpha = 0.22f),
            spotColor = colors.windowDimming.copy(alpha = 0.30f),
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 420.dp)
            .aspectRatio(EgTokens.PopupCardAspectRatio),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .then(shadowModifier),
            cornerRadius = EgTokens.PopupCorner,
            insideMargin = PaddingValues(0.dp),
            colors = CardDefaults.defaultColors(color = cardColor),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (tintAlpha != null) {
                            Modifier.clip(shape).drawWithContent {
                                drawContent()
                                // 叠在内容之后：深度压暗要同时压暗文字 / 按钮，否则只是背景变暗、整卡仍显亮。
                                drawRect(Color.Black.copy(alpha = tintAlpha().coerceIn(0f, 1f)))
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                // 顶部 macOS 窗口栏（1:1 复刻）：左侧红 × / 黄 − / 绿 + 三色交通灯；无小横条与 44dp 留白。
                EgPopupTrafficLights(
                    active = controlsActive,
                    enabled = controlsEnabled,
                    onClose = onClose,
                    onMinimize = onMinimize,
                    onExpand = onExpand,
                )
                EgPopupCardContent(
                    card = card,
                    expanded = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    onCancel = onCancel,
                    onConfirm = onConfirm,
                    interactive = interactive,
                )
            }
        }
    }
}

/** macOS 窗口交通灯按钮符号（红 × / 黄 − / 绿 +）。 */
private enum class EgTrafficLightGlyph { Close, Minimize, Expand }

/**
 * 牌堆卡片顶部 macOS 窗口栏（1:1 复刻 macOS 交通灯）：
 * 左对齐三个 16dp 圆点（红 #FF5F57 / 黄 #FEBC2E / 绿 #28C840），触控盒子 28dp、窗口栏 42dp；
 * 活动顶卡彩色可点，背景卡 / 预览卡置灰不可点（macOS 非活动窗口语义）。
 */
@Composable
internal fun EgPopupTrafficLights(
    active: Boolean,
    enabled: Boolean,
    onClose: (() -> Unit)?,
    onMinimize: (() -> Unit)?,
    onExpand: (() -> Unit)?,
) {
    val isEnglish = LocalEgLanguage.current == EgLanguage.English
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(EgTokens.PopupWindowBarHeight)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EgTrafficLightButton(
            color = Color(0xFFFF5F57),
            active = active,
            enabled = enabled && onClose != null,
            description = if (isEnglish) "Close card" else "关闭卡片",
            glyph = EgTrafficLightGlyph.Close,
            onClick = onClose ?: {},
        )
        EgTrafficLightButton(
            color = Color(0xFFFEBC2E),
            active = active,
            enabled = enabled && onMinimize != null,
            description = if (isEnglish) "Minimize" else "最小化",
            glyph = EgTrafficLightGlyph.Minimize,
            onClick = onMinimize ?: {},
        )
        EgTrafficLightButton(
            color = Color(0xFF28C840),
            active = active,
            enabled = enabled && onExpand != null,
            description = if (isEnglish) "Expand" else "放大",
            glyph = EgTrafficLightGlyph.Expand,
            onClick = onExpand ?: {},
        )
    }
}

@Composable
private fun EgTrafficLightButton(
    color: Color,
    active: Boolean,
    enabled: Boolean,
    description: String,
    glyph: EgTrafficLightGlyph,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val dotColor = if (active) color else EgTrafficLightInactiveColor
    val glyphColor = if (active) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.22f)
    val clickModifier = if (enabled) {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .size(EgTokens.PopupTrafficLightHitSize)
            .then(clickModifier)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(EgTokens.PopupTrafficLightSize)) {
            val radius = size.minDimension / 2f
            drawCircle(color = dotColor, radius = radius, center = center)
            drawCircle(
                color = Color.Black.copy(alpha = 0.14f),
                radius = radius,
                center = center,
                style = Stroke(width = 0.7.dp.toPx()),
            )
            val stroke = 1.3.dp.toPx()
            val a = radius * 0.40f
            when (glyph) {
                EgTrafficLightGlyph.Close -> {
                    drawLine(
                        color = glyphColor,
                        start = Offset(center.x - a, center.y - a),
                        end = Offset(center.x + a, center.y + a),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = glyphColor,
                        start = Offset(center.x + a, center.y - a),
                        end = Offset(center.x - a, center.y + a),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
                EgTrafficLightGlyph.Minimize -> {
                    drawLine(
                        color = glyphColor,
                        start = Offset(center.x - a, center.y),
                        end = Offset(center.x + a, center.y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
                EgTrafficLightGlyph.Expand -> {
                    drawLine(
                        color = glyphColor,
                        start = Offset(center.x - a, center.y),
                        end = Offset(center.x + a, center.y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = glyphColor,
                        start = Offset(center.x, center.y - a),
                        end = Offset(center.x, center.y + a),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/** macOS 非活动窗口交通灯统一灰色。 */
private val EgTrafficLightInactiveColor = Color(0xFFC8C8CC)

/**
 * 牌堆卡片内的一行：状态点 + 标题（可带副标题）+ 右侧状态文字。
 * 基于 Miuix 原生 [BasicComponent]，颜色与字号层级全部取自 Miuix 主题。
 */
@Composable
private fun EgPopupRow(row: EgCardRow) {
    val colors = MiuixTheme.colorScheme
    BasicComponent(
        modifier = Modifier.heightIn(min = 52.dp),
        title = row.title,
        summary = row.subtitle,
        startAction = {
            Box(
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(8.dp)
                    .background(row.dotColor ?: colors.primary, CircleShape),
            )
        },
        endActions = if (row.status != null) {
            {
                Text(
                    text = row.status,
                    modifier = Modifier.padding(end = 12.dp),
                    color = row.statusColor ?: colors.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote2,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            null
        },
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        onClick = null,
    )
}

/**
 * 卡片正文主体（标题 / 副标题 / 行列表 / Cancel & Confirm），供普通卡片、展开窗口和边缘目标卡复用。
 * 顶部不再有任何右上角圆形清除/关闭按钮。
 */
@Composable
internal fun EgPopupCardContent(
    card: EgPopupCard,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    interactive: Boolean = true,
) {
    val colors = MiuixTheme.colorScheme
    val language = LocalEgLanguage.current
    val cancelLabel = card.cancelText.ifBlank { EgStrings.cancel(language) }
    val confirmLabel = card.confirmText.ifBlank { EgStrings.confirm(language) }
    Column(modifier = modifier) {
        // 抬头：标题 / 徽标 / 副标题（无关闭按钮）。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = if (expanded) 4.dp else 2.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f).padding(top = 2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!card.badge.isNullOrBlank()) {
                        Text(
                            text = card.badge,
                            modifier = Modifier
                                .background(colors.primary.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            color = colors.primary,
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = card.title,
                        color = colors.onSurface,
                        style = MiuixTheme.textStyles.headline1,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (!card.subtitle.isNullOrBlank()) {
                    Text(
                        text = card.subtitle,
                        modifier = Modifier.padding(top = 4.dp),
                        color = colors.onBackgroundVariant,
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(1.dp)
                .background(colors.dividerLine),
        )
        // 可滚动正文行：牌堆态与展开态均可上下滑动滚动卡片内容（上滑不再关闭 / 移动整张卡片）；
        // 仅交互受限（展开过渡 / 拉回预览）时禁用滚动。
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), enabled = interactive)
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            card.rows.forEachIndexed { i, row ->
                if (i > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(1.dp)
                            .background(colors.dividerLine.copy(alpha = 0.6f)),
                    )
                }
                EgPopupRow(row)
            }
        }
        // 底部悬浮药丸按钮条 Cancel / Confirm。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp)
                .shadow(14.dp, RoundedCornerShape(28.dp), ambientColor = colors.primary.copy(alpha = 0.18f), spotColor = colors.windowDimming.copy(alpha = 0.28f))
                .background(colors.secondaryContainer, RoundedCornerShape(28.dp))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val cancelColors = if (interactive) {
                ButtonDefaults.textButtonColors(
                    color = colors.secondaryContainer,
                    textColor = colors.onBackgroundVariant,
                )
            } else {
                // 预览 / 展开过渡中只禁用点击，不套 disabled 配色：此时画面主体就是这张卡，
                // 发灰会让用户误以为底部操作不可用。
                ButtonDefaults.textButtonColors(
                    color = colors.secondaryContainer,
                    textColor = colors.onBackgroundVariant,
                    disabledColor = colors.secondaryContainer,
                    disabledTextColor = colors.onBackgroundVariant,
                )
            }
            val confirmColors = if (interactive) {
                ButtonDefaults.textButtonColorsPrimary()
            } else {
                ButtonDefaults.textButtonColorsPrimary(
                    disabledColor = colors.primary,
                    disabledTextColor = colors.onPrimary,
                )
            }
            TextButton(
                text = cancelLabel,
                onClick = onCancel,
                enabled = interactive,
                modifier = Modifier.weight(1f).height(EgTokens.PopupButtonHeight),
                cornerRadius = 24.dp,
                colors = cancelColors,
            )
            TextButton(
                text = confirmLabel,
                onClick = onConfirm,
                enabled = interactive,
                modifier = Modifier.weight(1f).height(EgTokens.PopupButtonHeight),
                cornerRadius = 24.dp,
                colors = confirmColors,
            )
        }
    }
}

/**
 * 展开层：外层框架随进度等比放大（scaleX 与 scaleY 恒相等，线性插值到 coverScale，
 * 中心插值、圆角在 0.82 前随缩放放大并更圆润，之后平滑收 0、不透明 `surfaceContainer`）。阶段：
 * 1) 放大初期旧卡文字淡出，只留圆角空卡表面继续等比拉大铺满；
 * 2) 放大完成后，正常字号的全屏页面内容按独立 reveal 进度（[EgPopupExpandScale.pageContentAlpha]）
 *    自下而上渐显，不与缩放进度混用。自适应层不乘 `pose.scaleX` / `pose.scaleY`，字号恒为 Miuix 主题正常字号；
 * 展开态不提供收起按钮，返回键由宿主 `handleBack` 先收起回牌堆。
 */
@Composable
internal fun EgPopupExpandLayer(
    card: EgPopupCard,
    cardRect: EgDeckRect,
    hostWidthPx: Float,
    hostHeightPx: Float,
    progress: () -> Float,
    collapsing: Boolean,
    interactive: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current

    // 进度与两态 alpha 全部在 draw lambda 内按需读取，pointer move 只失效图层绘制，不重组内容。
    val localW = cardRect.w.coerceAtLeast(1f)
    val localH = cardRect.h.coerceAtLeast(1f)
    val cornerBasePx = with(density) { EgTokens.PopupCorner.toPx() }
    val poseAt: () -> EgExpandPose = {
        // 外框在归一化弹簧进度 ExpandFrameComplete 时已铺满宿主；之后锁定满屏，防止弹簧回摆把外框缩回 1px 露出底页闪屏。
        val rawP = progress()
        val frameP = if (collapsing) {
            (rawP / EgPopupExpandScale.CollapseShrinkStart).coerceIn(0f, 1f)
        } else {
            (rawP / EgPopupExpandScale.ExpandFrameComplete).coerceIn(0f, 1f)
        }
        EgPopupExpandScale.pose(
            progress = frameP,
            cardX = cardRect.x,
            cardY = cardRect.y,
            cardW = localW,
            cardH = localH,
            hostW = hostWidthPx,
            hostH = hostHeightPx,
            cornerPx = cornerBasePx,
        )
    }

    Box(modifier = Modifier.fillMaxSize().zIndex(400f)) {
        // 不再铺全屏背景层：缩放全程就是这一张不透明圆角卡片本身，卡片外的暗遮罩保留可见，
        // 圆角不会被方形底色提前“补平”；到 p=1 等比铺满宿主后自然成为整页。

        // 外层等比展开框架：固定布局尺寸为原卡，offset 静态定位到原卡左上角；
        // 缩放、中心平移、圆角收拢全在 graphicsLayer draw lambda 中按进度求值。
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(cardRect.x.roundToInt(), cardRect.y.roundToInt())
                }
                .size(with(density) { localW.toDp() }, with(density) { localH.toDp() })
                .graphicsLayer {
                    val pose = poseAt()
                    val baseCenterX = cardRect.x + localW / 2f
                    val baseCenterY = cardRect.y + localH / 2f
                    translationX = pose.scaledCenterX - baseCenterX
                    translationY = pose.scaledCenterY - baseCenterY
                    scaleX = pose.scaleX
                    scaleY = pose.scaleY
                    val localCorner = with(density) {
                        (pose.cornerPx / pose.scale.coerceAtLeast(1f)).coerceAtLeast(0f).toDp()
                    }
                    shape = RoundedCornerShape(localCorner)
                    clip = true
                }
                .background(colors.surfaceContainer),
        ) {
            // 缩放态内容：与栈层顶卡同构（42dp 窗口栏 + 交通灯 + 卡内容），p=0 与顶卡逐像素对齐；
            // p=0..0.52 完整显示并随框架等比拉大，0.52..0.92 与全屏页面互补融合，透明度和恒为 1 无空白帧。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = progress()
                        alpha = if (collapsing) {
                            EgPopupExpandScale.collapseCardAlpha(p)
                        } else {
                            EgPopupExpandScale.openCardAlpha(p)
                        }
                    },
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    EgPopupTrafficLights(
                        active = true,
                        enabled = false,
                        onClose = null,
                        onMinimize = null,
                        onExpand = null,
                    )
                    EgPopupCardContent(
                        card = card,
                        expanded = false,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        onCancel = onCancel,
                        onConfirm = onConfirm,
                        interactive = false,
                    )
                }
            }
        }

        // 全屏自适应内容：正常字号、安全留白、正文 weight(1f) 滚动、底部按钮固定；不参与框架缩放。
        // 展开 / 收起期间按当前扩展卡片的圆角矩形裁剪；0.52..0.92 与缩放态卡内容互补融合：
        // 展开时在卡片放大到约 80–95% 时换成正常字号页面，收起时先淡出页面再露回卡内容，无空白卡面。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    val pose = poseAt()
                    val clipRect = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = pose.left,
                                top = pose.top,
                                right = pose.left + pose.scaledWidth,
                                bottom = pose.top + pose.scaledHeight,
                                cornerRadius = CornerRadius(pose.cornerPx, pose.cornerPx),
                            ),
                        )
                    }
                    clipPath(clipRect) { this@drawWithContent.drawContent() }
                }
                .graphicsLayer {
                    val raw = progress()
                    val r = if (collapsing) {
                        EgPopupExpandScale.collapsePageAlpha(raw)
                    } else {
                        EgPopupExpandScale.openPageAlpha(raw)
                    }
                    alpha = r
                    translationY = EgPopupExpandScale.pageContentTranslateY(r, hostHeightPx)
                    // 展开弹簧过冲到 p>1 时给全屏内容一个极轻的放大回落（~1–2%），带来 MIUIx 式 Q 弹落定感。
                    val overshoot = if (collapsing) 0f else ((raw - 1f) * 0.7f).coerceIn(0f, 0.05f)
                    val s = EgPopupExpandScale.pageContentScale(r) * (1f + overshoot)
                    scaleX = s
                    scaleY = s
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 正常字号内容容器：标题 / 副标题 / badge 正常换行，正文滚动，底部 Cancel/Confirm 固定可达；
                // 不套卡片 0.94 / 420dp 限宽，不加收起按钮或多余装饰。
                EgPopupCardContent(
                    card = card,
                    expanded = true,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onCancel = onCancel,
                    onConfirm = onConfirm,
                    interactive = interactive,
                )
            }
        }

        // 过渡期输入拦截（0.6.8）：拖起 / 松手回弹 / 收起动画期间展开层仍挂载盖在牌堆上但不可交互，
        // 这里消费全部指针事件，避免点击穿透到下方牌堆顶卡的 Cancel / Confirm 按钮再次触发 dismiss。
        if (!interactive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).consume()
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    },
            )
        }
    }
}

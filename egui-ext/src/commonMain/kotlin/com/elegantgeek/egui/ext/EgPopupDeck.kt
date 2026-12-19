// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 弹出式卡片（牌堆）—— Compose + Miuix 版，参考上传版 DeckPage / EgCardDeck / EgCardHeader / EgFloatingBar 的理念。

package com.elegantgeek.egui.ext

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Clear
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 弹出卡片正文的一行：状态点 + 标题 + 副标题 + 右侧状态。 */
data class EgCardRow(
    val title: String,
    val subtitle: String? = null,
    val status: String? = null,
    val dotColor: Color? = null,
    val statusColor: Color? = null,
)

/** 一张弹出卡片（由 [EgPopupDeckState.push] 创建）。 */
@Stable
class EgPopupCard internal constructor(
    val id: Long,
    val title: String,
    val subtitle: String?,
    val rows: List<EgCardRow>,
    val badge: String? = null,
    val cancelText: String,
    val confirmText: String,
    val onCancel: () -> Unit,
    val onConfirm: () -> Unit,
) {
    var closing by mutableStateOf(false)
        internal set
}

/** 弹出卡片牌堆状态：可连续 push 叠多张，按序关闭 / 全部关闭 / 顶卡移到底部。 */
@Stable
class EgPopupDeckState {
    private val _cards = mutableStateListOf<EgPopupCard>()
    val cards: List<EgPopupCard> get() = _cards
    val count: Int get() = _cards.size
    val isShowing: Boolean get() = _cards.isNotEmpty()
    /** 当前最上层且尚未进入收起动画的卡片。 */
    val topCard: EgPopupCard? get() = _cards.lastOrNull { !it.closing } ?: _cards.lastOrNull()
    /** 由演示页注册：点击浮层工具条的「再叠一张」时调用（Compose 状态，注册后工具条立即刷新）。 */
    var addCardAction: (() -> Unit)? by mutableStateOf(null)
    private var nextId = 1L

    fun push(
        title: String,
        subtitle: String? = null,
        rows: List<EgCardRow> = emptyList(),
        badge: String? = null,
        cancelText: String = "Cancel",
        confirmText: String = "Confirm",
        onCancel: () -> Unit = {},
        onConfirm: () -> Unit = {},
    ): EgPopupCard {
        val card = EgPopupCard(nextId++, title, subtitle, rows, badge, cancelText, confirmText, onCancel, onConfirm)
        _cards.add(card)
        return card
    }

    /** 关闭最上面一张（带收起动画）。 */
    fun dismissTop() {
        _cards.lastOrNull { !it.closing }?.closing = true
    }

    /** 关闭/收起整副牌（仅由「全部关闭」按钮或显式操作触发，不会由点空白触发）。 */
    fun clear() {
        _cards.forEach { it.closing = true }
    }

    /** 立刻清空（不带动画）。 */
    fun clearImmediately() {
        _cards.clear()
    }

    /** 右滑切换：把最上面的卡移到牌堆底部，露出下一张。 */
    fun moveTopToBottom() {
        if (_cards.size > 1) {
            val top = _cards.removeAt(_cards.lastIndex)
            _cards.add(0, top)
        }
    }

    /** 当前牌堆张数（含正在收起动画中的卡片）。 */
    val totalForLabel: Int get() = _cards.size

    internal fun remove(id: Long) {
        _cards.removeAll { it.id == id }
    }
}

/** 浮层工具条与关闭按钮的本地化文案（由 app 层按当前语言传入）。 */
data class EgPopupDeckStrings(
    val add: String = "Stack another",
    val closeTop: String = "Close top",
    val closeAll: String = "Close all",
    val close: String = "Close",
    val countLabel: (topBadge: String?, topTitle: String?, total: Int) -> String = { badge, title, total ->
        val top = badge ?: title?.takeIf { it.isNotBlank() } ?: "#$total"
        "Deck $total · top $top"
    },
)

/** 全局牌堆状态槽位：由应用根提供，任意页面可 push 卡片。 */
val LocalEgPopupDeck = staticCompositionLocalOf<EgPopupDeckState?> { null }

/** 记住一个牌堆状态。 */
@Composable
fun rememberEgPopupDeckState(): EgPopupDeckState = remember { EgPopupDeckState() }

/**
 * 牌堆宿主：铺满父容器。遮罩 +（可选）Miuix textureBlur 背景模糊，居中绘制卡片堆叠。
 *
 * 交互：
 * - 顶卡左滑超过 26% 宽 → 关闭最上卡片；
 * - 顶卡右滑超过 26% 宽 → 多张时切换（顶卡移到底部），仅一张时关闭；
 * - 点遮罩 → 全部收起；
 * - 右上角 × / Cancel / Confirm → 关闭最上卡片并触发回调。
 */
@Composable
fun EgPopupDeckHost(
    state: EgPopupDeckState,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    strings: EgPopupDeckStrings = EgPopupDeckStrings(),
) {
    val palette = LocalEgPalette.current
    AnimatedVisibility(
        visible = state.isShowing,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(EgTokens.POPUP_EXIT_MS)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // 遮罩 + 背景模糊：吸收空白处点击，但绝不关闭牌堆（关闭必须由用户点 X / Cancel / Confirm / 滑动或工具条按钮）。
            if (backdrop != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .textureBlur(
                            backdrop = backdrop,
                            shape = RectangleShape,
                            blurRadius = 26f,
                            colors = BlurDefaults.blurColors(
                                blendColors = listOf(
                                    BlendColorEntry(
                                        color = Color.Black.copy(alpha = if (palette.night) 0.52f else 0.30f),
                                    ),
                                ),
                            ),
                        )
                        .pointerInput(Unit) { detectTapGestures { } },
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = if (palette.night) 0.66f else 0.44f),
                                    Color.Black.copy(alpha = if (palette.night) 0.78f else 0.56f),
                                ),
                            ),
                        )
                        .pointerInput(Unit) { detectTapGestures { } },
                )
            }
            // 牌堆：活卡（未进入收起动画）按索引从底到顶叠放；zIndex 显式保证顶卡在最前景。
            val liveCards = state.cards.filter { !it.closing }
            Box(
                modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 112.dp, bottom = 72.dp),
                contentAlignment = Alignment.Center,
            ) {
                state.cards.forEachIndexed { index, card ->
                    key(card.id) {
                        val liveIndex = liveCards.indexOf(card)
                        val depth = if (liveIndex >= 0) (liveCards.lastIndex - liveIndex).coerceAtLeast(0) else 0
                        EgPopupCardItem(
                            card = card,
                            depth = depth,
                            isTop = liveIndex >= 0 && liveIndex == liveCards.lastIndex,
                            stackSize = liveCards.size,
                            state = state,
                            strings = strings,
                        )
                    }
                }
            }
            // 顶部悬浮工具条：张数/顶卡序号 + 再叠一张 / 关闭最上 / 全部关闭
            DeckToolbar(
                state = state,
                strings = strings,
                onAddCard = state.addCardAction,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun DeckToolbar(
    state: EgPopupDeckState,
    strings: EgPopupDeckStrings,
    onAddCard: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEgPalette.current
    val colors = MiuixTheme.colorScheme
    val top = state.topCard
    val total = state.cards.size
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = strings.countLabel(top?.badge, top?.title, total),
            modifier = Modifier
                .shadow(8.dp, RoundedCornerShape(18.dp))
                .background(colors.surfaceContainer.copy(alpha = 0.94f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            color = colors.onSurface,
            fontSize = EgTokens.Label,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier
                .shadow(12.dp, RoundedCornerShape(26.dp))
                .background(colors.surfaceContainer.copy(alpha = 0.92f), RoundedCornerShape(26.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onAddCard != null) {
                DeckToolbarButton(
                    text = strings.add,
                    primary = true,
                    onClick = onAddCard,
                )
            }
            DeckToolbarButton(
                text = strings.closeTop,
                primary = false,
                enabled = total > 0,
                onClick = { state.dismissTop() },
            )
            DeckToolbarButton(
                text = strings.closeAll,
                primary = false,
                enabled = total > 0,
                onClick = { state.clear() },
            )
        }
    }
}

@Composable
private fun DeckToolbarButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val palette = LocalEgPalette.current
    TextButton(
        text = text,
        onClick = onClick,
        modifier = Modifier.height(36.dp),
        enabled = enabled,
        minHeight = 36.dp,
        minWidth = 0.dp,
        cornerRadius = 18.dp,
        colors = if (primary) {
            ButtonDefaults.textButtonColorsPrimary()
        } else {
            ButtonDefaults.textButtonColors(
                color = palette.ghostButtonFill,
                textColor = palette.accent,
            )
        },
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
    )
}

@Composable
private fun EgPopupCardItem(
    card: EgPopupCard,
    depth: Int,
    isTop: Boolean,
    stackSize: Int,
    state: EgPopupDeckState,
    strings: EgPopupDeckStrings,
) {
    val palette = LocalEgPalette.current
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var appeared by remember(card.id) { mutableStateOf(false) }
    LaunchedEffect(card.id) { appeared = true }
    LaunchedEffect(card.closing) {
        if (card.closing) {
            delay(EgTokens.POPUP_EXIT_MS.toLong())
            state.remove(card.id)
        }
    }

    val clampedDepth = depth.coerceAtMost(4)
    // 沉到后台：缩放 1 → 0.935 → 0.87 → 0.805 → 0.74，下移 24dp/层，左右交错 5dp/层，压暗 12%/层
    val sinkSpec = spring<Float>(dampingRatio = 0.62f, stiffness = 240f)
    val depthScale by animateFloatAsState(
        targetValue = if (card.closing) 0.88f else (1f - clampedDepth * 0.065f),
        animationSpec = sinkSpec,
        label = "egui-card-depth-scale",
    )
    val depthOffset by animateDpAsState(
        targetValue = if (card.closing) 36.dp else (clampedDepth * 24).dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 240f),
        label = "egui-card-depth-offset",
    )
    val depthOffsetX by animateDpAsState(
        targetValue = if (card.closing) 0.dp else if (depth % 2 == 0) (-clampedDepth * 5).dp else (clampedDepth * 5).dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 240f),
        label = "egui-card-depth-x",
    )
    val depthDim by animateFloatAsState(
        targetValue = if (card.closing) 0.25f else (1f - clampedDepth * 0.12f).coerceAtLeast(0.48f),
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "egui-card-depth-dim",
    )
    val depthShadow by animateDpAsState(
        targetValue = if (card.closing) 4.dp else (26 - clampedDepth * 5).coerceAtLeast(8).dp,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "egui-card-depth-shadow",
    )
    val depthRotationTarget = when {
        card.closing -> 0f
        isTop -> 0f
        depth % 2 == 0 -> -1.7f * clampedDepth
        else -> 1.7f * clampedDepth
    }
    val depthRotation by animateFloatAsState(
        targetValue = depthRotationTarget,
        animationSpec = sinkSpec,
        label = "egui-card-depth-rotation",
    )
    val enterProgress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 300f),
        label = "egui-card-enter",
    )
    val alpha by animateFloatAsState(
        targetValue = if (appeared && !card.closing) 1f else 0f,
        animationSpec = tween(if (card.closing) EgTokens.POPUP_EXIT_MS else 220),
        label = "egui-card-alpha",
    )
    val enterScale = 0.82f + 0.18f * enterProgress
    val enterTranslationY = (1f - enterProgress) * with(density) { 84.dp.toPx() }

    // 顶卡横滑
    var dragX by remember(card.id) { mutableFloatStateOf(0f) }
    val settle = remember(card.id) { Animatable(0f) }
    var cardWidthPx by remember(card.id) { mutableFloatStateOf(0f) }
    val currentX = dragX + settle.value
    val dismissThreshold = cardWidthPx * 0.26f

    LaunchedEffect(isTop) {
        if (!isTop) {
            dragX = 0f
            settle.snapTo(0f)
        }
    }

    val dragModifier = if (isTop && !card.closing) {
        Modifier.pointerInput(card.id, stackSize) {
            detectDragGestures(
                onDrag = { change, dragAmount ->
                    change.consume()
                    dragX += dragAmount.x
                },
                onDragEnd = {
                    val x = dragX + settle.value
                    val w = cardWidthPx.coerceAtLeast(1f)
                    scope.launch {
                        when {
                            x <= -dismissThreshold -> {
                                settle.animateTo(-w * 1.25f - dragX, tween(EgTokens.POPUP_EXIT_MS))
                                state.remove(card.id)
                            }
                            x >= dismissThreshold && stackSize > 1 -> {
                                // 右滑切换：顶卡滑出后移到牌堆底部，露出下一张
                                settle.animateTo(w * 0.34f - dragX, tween(110))
                                state.moveTopToBottom()
                                dragX = 0f
                                settle.snapTo(0f)
                            }
                            else -> {
                                settle.animateTo(-dragX, spring(dampingRatio = 0.62f, stiffness = 420f))
                                dragX = 0f
                                settle.snapTo(0f)
                            }
                        }
                    }
                },
                onDragCancel = {
                    scope.launch {
                        settle.animateTo(-dragX, spring(dampingRatio = 0.62f, stiffness = 420f))
                        dragX = 0f
                        settle.snapTo(0f)
                    }
                },
            )
        }
    } else {
        Modifier
    }

    val widthFraction = if (cardWidthPx > 0f) (currentX / cardWidthPx).coerceIn(-1f, 1f) else 0f

    val shape = RoundedCornerShape(EgTokens.PopupCorner)
    Card(
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 420.dp)
            .heightIn(max = 590.dp)
            .onSizeChanged { cardWidthPx = it.width.toFloat() }
            .zIndex(if (isTop) 100f else (50f - depth).coerceAtLeast(1f))
            .shadow(
                elevation = depthShadow,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (palette.night) 0.55f else 0.22f),
                spotColor = Color.Black.copy(alpha = if (palette.night) 0.70f else 0.30f),
            )
            .graphicsLayer {
                translationX = (if (isTop) currentX else 0f) + with(density) { depthOffsetX.toPx() }
                translationY = with(density) { depthOffset.toPx() } + if (isTop) enterTranslationY else 0f
                rotationZ = if (isTop) widthFraction * 7f else depthRotation
                scaleX = depthScale * enterScale
                scaleY = depthScale * enterScale
                this.alpha = alpha * depthDim
            }
            .then(dragModifier)
            .pointerInput(card.id) { detectTapGestures { } },
        cornerRadius = EgTokens.PopupCorner,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = colors.surfaceContainer),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 顶部小把手
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .background(palette.faint.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
                )
            }
            // 抬头：标题 / 副标题 / 右上角关闭
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(top = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!card.badge.isNullOrBlank()) {
                            Text(
                                text = card.badge,
                                modifier = Modifier
                                    .background(palette.accent.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                color = palette.accent,
                                fontSize = EgTokens.Caption,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = card.title,
                            color = colors.onSurface,
                            fontSize = EgTokens.CardTitle,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (!card.subtitle.isNullOrBlank()) {
                        Text(
                            text = card.subtitle,
                            modifier = Modifier.padding(top = 4.dp),
                            color = palette.soft,
                            fontSize = EgTokens.Caption,
                        )
                    }
                }
                IconButton(
                    onClick = { card.closing = true },
                    modifier = Modifier.size(40.dp),
                    backgroundColor = palette.ghostButtonFill,
                    cornerRadius = 20.dp,
                    minHeight = 40.dp,
                    minWidth = 40.dp,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Clear.toImageVector(),
                        contentDescription = strings.close,
                        modifier = Modifier.size(16.dp),
                        tint = palette.soft,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(1.dp)
                    .background(palette.hair),
            )
            // 可滚动正文行
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                card.rows.forEachIndexed { i, row ->
                    if (i > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(1.dp)
                                .background(palette.hair.copy(alpha = 0.6f)),
                        )
                    }
                    EgSettingRow(
                        title = row.title,
                        subtitle = row.subtitle,
                        status = row.status,
                        dotColor = row.dotColor ?: palette.accent,
                        statusColor = row.statusColor,
                        onClick = null,
                    )
                }
            }
            // 底部悬浮药丸按钮条 Cancel / Confirm
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp)
                    .shadow(14.dp, RoundedCornerShape(28.dp), ambientColor = palette.accent.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.28f))
                    .background(palette.ghostButtonFill, RoundedCornerShape(28.dp))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = card.cancelText,
                    onClick = {
                        card.onCancel()
                        card.closing = true
                    },
                    modifier = Modifier.weight(1f).height(EgTokens.PopupButtonHeight),
                    cornerRadius = 24.dp,
                    colors = ButtonDefaults.textButtonColors(
                        color = palette.ghostButtonFill,
                        textColor = palette.soft,
                    ),
                )
                TextButton(
                    text = card.confirmText,
                    onClick = {
                        card.onConfirm()
                        card.closing = true
                    },
                    modifier = Modifier.weight(1f).height(EgTokens.PopupButtonHeight),
                    cornerRadius = 24.dp,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 弹出式卡片（牌堆）—— Compose + Miuix 版。

package com.elegantgeek.egui.ext

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
import kotlin.math.abs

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
    /** 正在播放退出动画（关闭 / 被上一张操作暂存）。 */
    var closing by mutableStateOf(false)
        internal set
    /** 进入方向：0 = 默认从下方弹入，-1 = 从左侧拉回，+1 = 从右侧滑入。 */
    var enterFrom by mutableStateOf(0)
        internal set
    /** 退出方向：+1 = 向右侧滑出（左边缘右滑切到上一张时暂存当前卡），0 = 普通退出。 */
    var exitToSide by mutableStateOf(0)
        internal set
}

/** 左右边缘浏览历史的切换结果。 */
enum class EgPopupNavResult {
    /** 没有可切换的卡片，触发边界 overscroll 回弹。 */
    BOUNDARY,

    /** 正常切到下一张 / 上一张（含将当前顶卡暂存到前方）。 */
    MOVED,

    /** 从历史中把已划走/返回关闭的卡片拉回来。 */
    RESTORED,
}

/**
 * 弹出卡片牌堆状态。
 *
 * 维护三层历史：
 * - `cards`：当前牌堆（底 → 顶）；
 * - `closed`：被关闭/划走/返回关闭的卡片，供左边缘右滑拉回；
 * - `forward`：左边缘右滑看上一张时暂存到前方的卡片，供右边缘左滑切回下一张。
 */
@Stable
class EgPopupDeckState {
    private val _cards = mutableStateListOf<EgPopupCard>()
    private val _leaving = mutableStateListOf<EgPopupCard>()
    private val _closed = mutableStateListOf<EgPopupCard>()
    private val _forward = mutableStateListOf<EgPopupCard>()

    /** 当前仍在牌堆中的卡片（底 → 顶，不包含正在退场的历史卡片）。 */
    val cards: List<EgPopupCard> get() = _cards
    val count: Int get() = _cards.size
    val isShowing: Boolean get() = _cards.isNotEmpty() || _leaving.isNotEmpty()
    /** 当前最上层卡片。 */
    val topCard: EgPopupCard? get() = _cards.lastOrNull()
    val closedCount: Int get() = _closed.size
    val forwardCount: Int get() = _forward.size
    val canGoNext: Boolean get() = _forward.isNotEmpty()
    val canGoPrevious: Boolean get() = _closed.isNotEmpty() || _cards.size > 1

    /** 正在播放退场动画的卡片（关闭中的卡 + 被暂存到前方的卡），供宿主继续绘制。 */
    internal val leavingCards: List<EgPopupCard> get() = _leaving

    /** 由演示页注册：点击浮层工具条的「再叠一张」时调用。 */
    var addCardAction: (() -> Unit)? by mutableStateOf(null)

    /** 点击空白是否已收起整副牌堆（数据与顺序保留）。 */
    var hidden by mutableStateOf(false)
        private set

    /** 顶部小横条上拉后是否处于完整窗口态。 */
    var expanded by mutableStateOf(false)
        private set
    val isExpanded: Boolean get() = expanded
    private var expandedCardId: Long? by mutableStateOf(null)

    /** 当前展开/正在上拉展开的卡片（收起动画期间仍可取得同一张卡）。 */
    val expandedCard: EgPopupCard?
        get() = expandedCardId?.let { id ->
            _cards.firstOrNull { it.id == id }
                ?: _leaving.firstOrNull { it.id == id }
                ?: _closed.firstOrNull { it.id == id }
        } ?: _cards.lastOrNull()

    /** 返回键是否应由牌堆消费：展开态先收起，普通态只关闭最上层一张。 */
    val canHandleBack: Boolean get() = expanded || _cards.isNotEmpty()

    private var nextId = 1L

    fun push(
        title: String,
        subtitle: String? = null,
        rows: List<EgCardRow> = emptyList(),
        badge: String? = null,
        cancelText: String = "",
        confirmText: String = "",
        onCancel: () -> Unit = {},
        onConfirm: () -> Unit = {},
    ): EgPopupCard {
        val card = EgPopupCard(nextId++, title, subtitle, rows, badge, cancelText, confirmText, onCancel, onConfirm)
        _cards.add(card)
        hidden = false
        expanded = false
        expandedCardId = null
        return card
    }

    /** 关闭最上面一张（返回键 / 上滑 / 工具条 / 卡片按钮）。只动顶卡，其内容进入可恢复历史。 */
    fun dismissTop() {
        _cards.lastOrNull()?.let { dismissCard(it.id) }
    }

    /** 关闭指定卡片（仅当前牌堆中的卡有效），保留在关闭历史中。 */
    fun dismissCard(id: Long) {
        val card = _cards.firstOrNull { it.id == id } ?: return
        _cards.remove(card)
        card.closing = true
        card.exitToSide = 0
        _leaving.add(card)
        _closed.add(card)
        if (card.id == expandedCardId) expanded = false
        if (_cards.isEmpty()) hidden = false
    }

    /** 显式「全部关闭」：所有卡片退场且清空历史（与点空白隐藏不同，不保留数据）。 */
    fun clear() {
        val active = _cards.toList()
        _cards.clear()
        active.forEach {
            it.closing = true
            it.exitToSide = 0
            _leaving.add(it)
        }
        _closed.clear()
        _forward.clear()
        hidden = false
        expanded = false
        expandedCardId = null
    }

    /** 立刻清空（不带动画）。 */
    fun clearImmediately() {
        _cards.clear()
        _leaving.clear()
        _closed.clear()
        _forward.clear()
        hidden = false
        expanded = false
        expandedCardId = null
    }

    /** 点击空白：收起整副牌堆；再次点击恢复原卡片内容与顺序。不销毁任何数据。 */
    fun toggleHidden() {
        if (expanded) return
        if (_cards.isEmpty()) return
        hidden = !hidden
    }

    /** 横条上拉满足阈值：展开为完整窗口。 */
    fun expandTop() {
        val top = _cards.lastOrNull() ?: return
        if (hidden) return
        expandedCardId = top.id
        expanded = true
    }

    /** 收起完整窗口回到牌堆。 */
    fun collapseExpanded() {
        expanded = false
    }

    /** 返回键：展开态先收起窗口；否则只关闭最上卡片；没有可关闭卡片时交还系统。 */
    fun handleBack(): Boolean {
        if (expanded) {
            collapseExpanded()
            return true
        }
        val top = _cards.lastOrNull() ?: return false
        dismissCard(top.id)
        return true
    }

    /** 左边缘向右滑：展示上一张；优先把上一张被划走/返回关闭的卡片拉回来。 */
    fun goPrevious(): EgPopupNavResult {
        val closed = _closed.lastOrNull()
        if (closed != null) {
            _closed.removeAt(_closed.lastIndex)
            _leaving.removeAll { it.id == closed.id }
            closed.closing = false
            closed.exitToSide = 0
            closed.enterFrom = -1
            _cards.add(closed)
            hidden = false
            return EgPopupNavResult.RESTORED
        }
        if (_cards.size > 1) {
            val top = _cards.removeAt(_cards.lastIndex)
            top.enterFrom = 0
            top.closing = true
            top.exitToSide = 1
            _forward.add(top)
            _leaving.add(top)
            return EgPopupNavResult.MOVED
        }
        return EgPopupNavResult.BOUNDARY
    }

    /** 右边缘向左滑：展示下一张（把之前暂存到前方的卡片滑回来）。 */
    fun goNext(): EgPopupNavResult {
        val card = _forward.lastOrNull() ?: return EgPopupNavResult.BOUNDARY
        _forward.removeAt(_forward.lastIndex)
        _leaving.removeAll { it.id == card.id }
        card.closing = false
        card.exitToSide = 0
        card.enterFrom = 1
        _cards.add(card)
        hidden = false
        return EgPopupNavResult.MOVED
    }

    /** 下一次左滑（右边缘向左）会展示的卡片预览。 */
    val nextPreviewCard: EgPopupCard? get() = _forward.lastOrNull()

    /** 下一次右滑（左边缘向右）会展示/拉回的卡片预览。 */
    val previousPreviewCard: EgPopupCard?
        get() = _closed.lastOrNull() ?: if (_cards.size > 1) _cards[_cards.lastIndex - 1] else null

    /** 退场动画结束后由宿主调用。 */
    internal fun finishLeaving(id: Long) {
        _leaving.removeAll { it.id == id }
        if (_cards.isEmpty() && _leaving.isEmpty()) {
            hidden = false
            expanded = false
            expandedCardId = null
        }
    }

    /** 当前牌堆张数（含正在退场中的卡片）。 */
    val totalForLabel: Int get() = _cards.size + _leaving.size
}

/** 浮层工具条、展开窗口与隐藏提示的本地化文案（由 app 层按当前语言传入）。 */
data class EgPopupDeckStrings(
    val add: String = "",
    val closeTop: String = "",
    val closeAll: String = "",
    val collapse: String = "",
    val hiddenHint: String = "",
    val countLabel: (topBadge: String?, topTitle: String?, total: Int) -> String = { badge, _, total ->
        badge ?: "#$total"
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
 * - 顶卡右上角不再有清除按钮；
 * - 顶部小横条上拉：跟随手势展开为完整窗口；松手超过 30% 或快速上拉（>900dp/s）完全展开；
 * - 展开态：正文正常滚动，返回键或「收起」按钮收起；
 * - 返回键：只关闭最上层一张（dismissTop），无卡片时交还系统；
 * - 点空白：收起整副牌堆 / 再次点击把同一批卡片按原顺序恢复（不销毁数据）；
 * - 除横条外的卡片区域上滑：关闭当前顶卡（位移 + 淡出 + 下一张浮回）；
 * - 屏幕左右边缘起手横滑：右边缘向左 = 下一张，左边缘向右 = 上一张（可拉回被划走/返回关闭的卡）；
 *   滑到两端时做阻尼拉伸与弹性回弹 overscroll。
 */
@Composable
fun EgPopupDeckHost(
    state: EgPopupDeckState,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    strings: EgPopupDeckStrings = EgPopupDeckStrings(),
) {
    val palette = LocalEgPalette.current
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var hostWidthPx by remember { mutableFloatStateOf(1f) }
    var hostHeightPx by remember { mutableFloatStateOf(1f) }

    // ---- 顶部横条上拉展开 ----
    val expandAnim = remember { Animatable(0f) }
    var handDragging by remember { mutableStateOf(false) }
    var handProgress by remember { mutableFloatStateOf(0f) }
    val expandThresholdPx = with(density) { EgExpandGesture.FullDrag.toPx() }
    val expandCommitFraction = EgExpandGesture.CommitFraction
    val expandFlingVelocity = with(density) { EgExpandGesture.FlingVelocity.toPx() }
    val displayExpandProgress = when {
        handDragging -> handProgress
        state.expanded -> 1f
        else -> expandAnim.value
    }

    LaunchedEffect(state.expanded) {
        if (state.expanded) {
            if (!handDragging) expandAnim.snapTo(1f)
        } else if (!handDragging) {
            if (expandAnim.value > 0f) {
                expandAnim.animateTo(0f, tween(EgTokens.POPUP_EXIT_MS))
            }
        }
    }

    // ---- 左右边缘浏览历史手势 ----
    var edgeDragging by remember { mutableStateOf(false) }
    var edgeDragDirection by remember { mutableIntStateOf(0) } // +1 上一张（右滑），-1 下一张（左滑）
    var edgeDragPx by remember { mutableFloatStateOf(0f) } // 正数=手指移动距离
    val edgeSettle = remember { Animatable(0f) }
    var edgeJob by remember { mutableStateOf<Job?>(null) }
    val edgeThresholdPx = EgEdgeGesture.thresholdPx(with(density) { 88.dp.toPx() }, hostWidthPx, 0.18f)
    val edgeStripPx = with(density) { EgEdgeGesture.SystemGestureStripDp.dp.toPx() }
    val edgeBandPx = with(density) { EgEdgeGesture.BandDp.dp.toPx() }
    val edgeMaxOverscrollPx = with(density) { EgEdgeGesture.OverscrollDp.dp.toPx() }

    val startEdgeGesture: (Int) -> Unit = { dir ->
        edgeJob?.cancel()
        edgeJob = null
        edgeDragDirection = dir
        edgeDragPx = 0f
        edgeDragging = true
    }

    val finishEdgeGesture: () -> Unit = finish@{
        if (!edgeDragging) return@finish
        val dir = edgeDragDirection
        val traveled = edgeDragPx
        val canNavigate = if (dir < 0) state.canGoNext else state.canGoPrevious
        val commit = EgEdgeGesture.commit(canNavigate, traveled, edgeThresholdPx)
        edgeDragging = false
        edgeJob = scope.launch {
            edgeSettle.snapTo(traveled)
            if (commit) {
                edgeSettle.animateTo(hostWidthPx * 0.35f, tween(110))
                if (dir < 0) state.goNext() else state.goPrevious()
                edgeSettle.snapTo(0f)
            } else {
                edgeSettle.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = if (canNavigate) 0.62f else 0.38f, stiffness = 280f),
                )
            }
            edgeDragPx = 0f
            edgeDragDirection = 0
        }
    }

    val cancelEdgeGesture: () -> Unit = {
        if (edgeDragging) {
            edgeDragging = false
            val traveled = edgeDragPx
            edgeJob?.cancel()
            edgeJob = scope.launch {
                edgeSettle.snapTo(traveled)
                edgeSettle.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 300f))
            }
            edgeDragPx = 0f
            edgeDragDirection = 0
        }
    }

    val edgeSignedPx = (if (edgeDragging) edgeDragPx else edgeSettle.value) * edgeDragDirection
    val edgeHasTarget = edgeDragDirection != 0 &&
        if (edgeDragDirection < 0) state.canGoNext else state.canGoPrevious
    val stackEdgeOffsetX = if (edgeHasTarget) {
        edgeSignedPx * 0.34f
    } else {
        (edgeSignedPx * 0.16f).coerceIn(-edgeMaxOverscrollPx, edgeMaxOverscrollPx)
    }
    val edgeStretchScaleX = if (edgeDragDirection != 0 && !edgeHasTarget) {
        1f + (abs(stackEdgeOffsetX) / edgeMaxOverscrollPx.coerceAtLeast(1f)) * 0.055f
    } else {
        1f
    }

    // ---- 横条拖动回调 ----
    val onExpandDragStart: () -> Unit = {
        if (!state.expanded) {
            edgeJob?.cancel()
            handDragging = true
            handProgress = 0f
        }
    }
    val onExpandDragBy: (Float) -> Unit = { dy ->
        if (handDragging) {
            handProgress = EgExpandGesture.progress(handProgress, dy, expandThresholdPx)
        }
    }
    val onExpandRelease: (Float) -> Unit = { velocityY ->
        if (handDragging) {
            val success = EgExpandGesture.shouldExpand(
                progress = handProgress,
                velocityYPx = velocityY,
                commitFraction = expandCommitFraction,
                flingVelocityPx = expandFlingVelocity,
            )
            val start = handProgress
            handDragging = false
            scope.launch {
                expandAnim.snapTo(start)
                if (success) {
                    // 先提交展开态，再补升起过渡，避免动画期间状态未落定导致全屏层不显示。
                    state.expandTop()
                    expandAnim.animateTo(1f, tween(220))
                } else {
                    expandAnim.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 300f))
                }
            }
        }
    }
    val onExpandCancel: () -> Unit = {
        if (handDragging) {
            val start = handProgress
            handDragging = false
            scope.launch {
                expandAnim.snapTo(start)
                expandAnim.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 300f))
            }
        }
    }

    // 卡身上滑关闭：展开进度一旦抬起即禁用，避免与横条上拉展开抢手势。
    val bodyGesturesEnabled = !state.expanded && !state.hidden && displayExpandProgress < 0.02f && !edgeDragging
    // 横条上拉展开：自身拖动期间必须保持附着——不能跟着展开进度抬高就卸下 pointerInput，
    // 否则手势中途被取消、进度回零，表现为「横条拖不动」。
    val handleGesturesEnabled = !state.expanded && !state.hidden && !edgeDragging
    val edgeGesturesEnabled = state.isShowing && !state.hidden && !state.expanded && displayExpandProgress < 0.02f

    // 宿主级边缘横滑：在 Main pass 抢先认领两侧热区内的语义方向横滑，避免被下方导航返回手势抢走；
    // 热区内不命中语义方向（反向 / 跨轴）时不消费，交还卡片正文上滑、横条上拉与点击。
    val edgeHostGestureModifier = if (edgeGesturesEnabled) {
        Modifier.pointerInput(edgeGesturesEnabled) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val hit = EgEdgeGesture.classify(down.position.x, hostWidthPx, edgeStripPx, edgeBandPx)
                if (hit.side == EgEdgeSide.NONE) return@awaitEachGesture
                val slop = viewConfiguration.touchSlop
                val startX = down.position.x
                var claimed = false
                var traveled = 0f
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                    val multiPointer = event.changes.any { it.id != down.id && it.pressed }
                    if (multiPointer) {
                        if (claimed) cancelEdgeGesture()
                        return@awaitEachGesture
                    }
                    if (!change.pressed) {
                        if (claimed) finishEdgeGesture()
                        return@awaitEachGesture
                    }
                    if (!claimed && change.isConsumed) return@awaitEachGesture
                    val dx = change.positionChange().x
                    if (!claimed) {
                        val totalDx = change.position.x - startX
                        if (!EgEdgeGesture.matchesDirection(hit.side, totalDx)) {
                            if (abs(totalDx) > slop) return@awaitEachGesture
                            continue
                        }
                        if (abs(totalDx) <= slop) continue
                        claimed = true
                        startEdgeGesture(hit.direction)
                    }
                    change.consume()
                    traveled += if (hit.direction > 0) dx else -dx
                    edgeDragPx = traveled.coerceAtLeast(0f)
                }
            }
        }
    } else {
        Modifier
    }

    AnimatedVisibility(
        visible = state.isShowing,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(EgTokens.POPUP_EXIT_MS)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(edgeHostGestureModifier)
                .onSizeChanged {
                    hostWidthPx = it.width.toFloat().coerceAtLeast(1f)
                    hostHeightPx = it.height.toFloat().coerceAtLeast(1f)
                },
        ) {
            // 退场计时：关闭或暂存的卡片在动画结束后从 leaving 列表移除（数据仍在历史列表中）。
            state.leavingCards.forEach { card ->
                key(card.id) {
                    LaunchedEffect(card.id) {
                        delay(EgTokens.POPUP_EXIT_MS.toLong())
                        state.finishLeaving(card.id)
                    }
                }
            }

            // 遮罩 + 背景模糊：点空白切换整副牌堆的隐藏 / 恢复，不销毁数据。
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
                        .pointerInput(Unit) { detectTapGestures { state.toggleHidden() } },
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
                        .pointerInput(Unit) { detectTapGestures { state.toggleHidden() } },
                )
            }

            if (state.hidden && strings.hiddenHint.isNotBlank()) {
                Text(
                    text = strings.hiddenHint,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .zIndex(5f)
                        .shadow(8.dp, RoundedCornerShape(18.dp))
                        .background(colors.surfaceContainer.copy(alpha = 0.94f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    color = colors.onSurface,
                    fontSize = EgTokens.Label,
                    fontWeight = FontWeight.Bold,
                )
            }

            // 牌堆 + 工具条：隐藏时淡出/下滑，恢复时淡入/上滑。
            AnimatedVisibility(
                visible = !state.hidden,
                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 5 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 5 },
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val expandLiftPx = with(density) { 34.dp.toPx() } * displayExpandProgress
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .graphicsLayer {
                                translationX = stackEdgeOffsetX
                                translationY = -expandLiftPx
                                val baseScale = 1f - displayExpandProgress * 0.06f
                                scaleX = baseScale * (1f + displayExpandProgress * 0.03f) * edgeStretchScaleX
                                scaleY = baseScale * (1f + displayExpandProgress * 0.03f)
                                alpha = (1f - displayExpandProgress * 0.88f).coerceIn(0f, 1f)
                            }
                            .padding(start = 14.dp, end = 14.dp, top = 112.dp, bottom = 72.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val renderCards = state.cards + state.leavingCards
                        renderCards.forEach { card ->
                            key(card.id) {
                                val liveIndex = state.cards.indexOf(card)
                                val isLeaving = liveIndex < 0
                                val depth = if (isLeaving) 0 else (state.cards.lastIndex - liveIndex).coerceAtLeast(0)
                                val isTop = !isLeaving && liveIndex == state.cards.lastIndex
                                EgPopupCardItem(
                                    card = card,
                                    depth = depth,
                                    isTop = isTop,
                                    isLeaving = isLeaving,
                                    state = state,
                                    bodyGesturesEnabled = bodyGesturesEnabled,
                                    handleGesturesEnabled = handleGesturesEnabled,
                                    onExpandDragStart = onExpandDragStart,
                                    onExpandDragBy = onExpandDragBy,
                                    onExpandRelease = onExpandRelease,
                                    onExpandCancel = onExpandCancel,
                                )
                            }
                        }
                    }

                    // 边缘拖动时跟随手指滑入的目标卡片预览。
                    if (edgeDragging && edgeHasTarget) {
                        val preview = if (edgeDragDirection < 0) state.nextPreviewCard else state.previousPreviewCard
                        if (preview != null) {
                            val fraction = (edgeDragPx / (edgeThresholdPx * 1.4f)).coerceIn(0f, 1f)
                            val enterSign = -edgeDragDirection.toFloat()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(90f)
                                    .graphicsLayer {
                                        translationX = enterSign * (1f - fraction) * hostWidthPx * 0.55f
                                        alpha = 0.25f + 0.75f * fraction
                                        scaleX = 0.94f + 0.06f * fraction
                                        scaleY = 0.94f + 0.06f * fraction
                                    }
                                    .padding(start = 14.dp, end = 14.dp, top = 112.dp, bottom = 72.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                EgPopupCardPreview(preview)
                            }
                        }
                    }

                    DeckToolbar(
                        state = state,
                        strings = strings,
                        onAddCard = state.addCardAction,
                        modifier = Modifier.align(Alignment.TopCenter).zIndex(110f),
                    )
                }
            }

            // 完整窗口层：跟随横条上拉进度升起；展开后可滚动正文、可收起/返回。
            val expandedCard = state.expandedCard
            if (expandedCard != null && (state.expanded || displayExpandProgress > 0.001f)) {
                EgPopupExpandedLayer(
                    card = expandedCard,
                    progress = if (state.expanded) 1f else displayExpandProgress,
                    hostHeightPx = hostHeightPx,
                    strings = strings,
                    onCollapse = { state.collapseExpanded() },
                    onCancel = {
                        expandedCard.onCancel()
                        state.dismissCard(expandedCard.id)
                    },
                    onConfirm = {
                        expandedCard.onConfirm()
                        state.dismissCard(expandedCard.id)
                    },
                )
            }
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
    isLeaving: Boolean,
    state: EgPopupDeckState,
    bodyGesturesEnabled: Boolean,
    handleGesturesEnabled: Boolean,
    onExpandDragStart: () -> Unit,
    onExpandDragBy: (Float) -> Unit,
    onExpandRelease: (Float) -> Unit,
    onExpandCancel: () -> Unit,
) {
    val palette = LocalEgPalette.current
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var appeared by remember(card.id) { mutableStateOf(false) }
    LaunchedEffect(card.id) { appeared = true }

    val clampedDepth = depth.coerceAtMost(4)
    // 沉到后台：缩放 1 → 0.935 → 0.87 → 0.805 → 0.74，下移 24dp/层，左右交错 5dp/层，压暗 12%/层。
    val sinkSpec = spring<Float>(dampingRatio = 0.62f, stiffness = 240f)
    val depthScale by animateFloatAsState(
        targetValue = if (card.closing) 0.88f else (1f - clampedDepth * 0.065f),
        animationSpec = sinkSpec,
        label = "egui-card-depth-scale",
    )
    val depthOffset by animateDpAsState(
        targetValue = if (card.closing) 0.dp else (clampedDepth * 24).dp,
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
    val enterTranslationY = if (card.enterFrom == 0) (1f - enterProgress) * with(density) { 84.dp.toPx() } else 0f

    var cardWidthPx by remember(card.id) { mutableFloatStateOf(0f) }
    var cardHeightPx by remember(card.id) { mutableFloatStateOf(1f) }

    val enterTranslationX = if (card.enterFrom != 0) {
        (1f - enterProgress) * card.enterFrom * cardWidthPx * 0.42f
    } else {
        0f
    }

    // 顶卡（除横条外区域）上滑关闭：位移跟随手指、淡出，松手过阈值后继续上滑并关闭。
    var dragUpPx by remember(card.id) { mutableFloatStateOf(0f) }
    val settleUp = remember(card.id) { Animatable(0f) }
    val swipeUpThresholdPx = with(density) { 76.dp.toPx() }
    val upOffsetPx = -dragUpPx + settleUp.value

    val bodyDragModifier = if (bodyGesturesEnabled && isTop && !card.closing && !isLeaving) {
        Modifier.pointerInput(card.id) {
            detectVerticalDragGestures(
                onDragStart = { },
                onVerticalDrag = { change, dragAmount ->
                    if (dragAmount < 0f || dragUpPx > 0f) {
                        change.consume()
                        dragUpPx = (dragUpPx - dragAmount).coerceAtLeast(0f)
                    }
                },
                onDragEnd = {
                    val threshold = maxOf(swipeUpThresholdPx, cardHeightPx * 0.12f)
                    if (dragUpPx >= threshold) {
                        val h = cardHeightPx.coerceAtLeast(1f)
                        scope.launch {
                            settleUp.animateTo(dragUpPx - h * 1.15f, tween(EgTokens.POPUP_EXIT_MS))
                        }
                        state.dismissCard(card.id)
                    } else if (dragUpPx > 0f) {
                        scope.launch {
                            settleUp.animateTo(dragUpPx, spring(dampingRatio = 0.62f, stiffness = 420f))
                            dragUpPx = 0f
                            settleUp.snapTo(0f)
                        }
                    }
                },
                onDragCancel = {
                    if (dragUpPx > 0f) {
                        scope.launch {
                            settleUp.animateTo(dragUpPx, spring(dampingRatio = 0.62f, stiffness = 420f))
                            dragUpPx = 0f
                            settleUp.snapTo(0f)
                        }
                    }
                },
            )
        }
    } else {
        Modifier
    }

    // 顶部小横条上拉展开（与卡身上滑关闭按触点区域隔离）。
    val handleDragModifier = if (handleGesturesEnabled && isTop && !card.closing && !isLeaving) {
        Modifier.pointerInput(card.id) {
            val velocityTracker = VelocityTracker()
            detectDragGestures(
                onDragStart = {
                    velocityTracker.resetTracking()
                    onExpandDragStart()
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    velocityTracker.addPointerInputChange(change)
                    onExpandDragBy(dragAmount.y)
                },
                onDragEnd = {
                    onExpandRelease(velocityTracker.calculateVelocity().y)
                },
                onDragCancel = { onExpandCancel() },
            )
        }
        // 横条上的点按在此吞掉，避免泄漏到遮罩的空白收起 toggle。
        .pointerInput(card.id) { detectTapGestures { } }
    } else {
        Modifier
    }

    val sideExitX by animateFloatAsState(
        targetValue = if (card.exitToSide != 0) card.exitToSide * cardWidthPx * 0.55f else 0f,
        animationSpec = tween(EgTokens.POPUP_EXIT_MS),
        label = "egui-card-side-exit",
    )
    val upFadeFraction = (-upOffsetPx / cardHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)

    val shape = RoundedCornerShape(EgTokens.PopupCorner)
    Card(
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 420.dp)
            .heightIn(max = 590.dp)
            .onSizeChanged {
                cardWidthPx = it.width.toFloat()
                cardHeightPx = it.height.toFloat().coerceAtLeast(1f)
            }
            .zIndex(
                when {
                    isLeaving -> 120f
                    isTop -> 100f
                    else -> (50f - depth).coerceAtLeast(1f)
                },
            )
            .shadow(
                elevation = depthShadow,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (palette.night) 0.55f else 0.22f),
                spotColor = Color.Black.copy(alpha = if (palette.night) 0.70f else 0.30f),
            )
            .graphicsLayer {
                translationX = with(density) { depthOffsetX.toPx() } + enterTranslationX + sideExitX
                translationY = with(density) { depthOffset.toPx() } + enterTranslationY + upOffsetPx
                rotationZ = if (isTop) 0f else depthRotation
                scaleX = depthScale * enterScale
                scaleY = depthScale * enterScale
                this.alpha = alpha * depthDim * (1f - upFadeFraction * 0.7f)
            }
            .pointerInput(card.id) { detectTapGestures { } },
        cornerRadius = EgTokens.PopupCorner,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = colors.surfaceContainer),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 顶部小横条：只负责上拉展开。触控区按最小触控目标放大，视觉横条居中。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(EgExpandGesture.HandleTouchHeight)
                    .then(handleDragModifier),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = EgExpandGesture.HandleVisualWidth, height = EgExpandGesture.HandleVisualHeight)
                        .background(palette.faint.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
                )
            }
            EgPopupCardContent(
                card = card,
                expanded = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .then(bodyDragModifier),
                onCancel = {
                    card.onCancel()
                    state.dismissCard(card.id)
                },
                onConfirm = {
                    card.onConfirm()
                    state.dismissCard(card.id)
                },
            )
        }
    }
}

/**
 * 卡片正文主体（标题 / 副标题 / 行列表 / Cancel & Confirm），供普通卡片、展开窗口和边缘预览复用。
 * 顶部不再有任何右上角圆形清除/关闭按钮。
 */
@Composable
private fun EgPopupCardContent(
    card: EgPopupCard,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    interactive: Boolean = true,
) {
    val palette = LocalEgPalette.current
    val colors = MiuixTheme.colorScheme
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
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(1.dp)
                .background(palette.hair),
        )
        // 可滚动正文行：普通卡片关闭滚动以把上滑留给关闭手势；展开窗口正常滚动。
        Column(
            modifier = Modifier
                .then(if (expanded) Modifier.weight(1f) else Modifier.weight(1f, fill = false))
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), enabled = expanded && interactive)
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
        // 底部悬浮药丸按钮条 Cancel / Confirm。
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
                onClick = onCancel,
                enabled = interactive,
                modifier = Modifier.weight(1f).height(EgTokens.PopupButtonHeight),
                cornerRadius = 24.dp,
                colors = ButtonDefaults.textButtonColors(
                    color = palette.ghostButtonFill,
                    textColor = palette.soft,
                ),
            )
            TextButton(
                text = card.confirmText,
                onClick = onConfirm,
                enabled = interactive,
                modifier = Modifier.weight(1f).height(EgTokens.PopupButtonHeight),
                cornerRadius = 24.dp,
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

@Composable
private fun EgPopupCardPreview(card: EgPopupCard) {
    val colors = MiuixTheme.colorScheme
    val palette = LocalEgPalette.current
    Card(
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 420.dp)
            .heightIn(max = 590.dp)
            .pointerInput(Unit) { detectTapGestures { } },
        cornerRadius = EgTokens.PopupCorner,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = colors.surfaceContainer),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(30.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .background(palette.faint.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
                )
            }
            EgPopupCardContent(
                card = card,
                expanded = false,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                onCancel = {},
                onConfirm = {},
                interactive = false,
            )
        }
    }
}

@Composable
private fun EgPopupExpandedLayer(
    card: EgPopupCard,
    progress: Float,
    hostHeightPx: Float,
    strings: EgPopupDeckStrings,
    onCollapse: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalEgPalette.current
    val colors = MiuixTheme.colorScheme
    val clamped = progress.coerceIn(0f, 1f)
    val topShape = RoundedCornerShape(
        topStart = EgTokens.PopupCorner,
        topEnd = EgTokens.PopupCorner,
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(400f)
            .graphicsLayer {
                translationY = (1f - clamped) * hostHeightPx * 0.55f
                alpha = clamped
                scaleX = 0.92f + 0.08f * clamped
                scaleY = 0.92f + 0.08f * clamped
            }
            .clip(topShape)
            .background(colors.surfaceContainer)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    text = strings.collapse,
                    onClick = onCollapse,
                    modifier = Modifier.height(36.dp),
                    minHeight = 36.dp,
                    minWidth = 0.dp,
                    cornerRadius = 18.dp,
                    colors = ButtonDefaults.textButtonColors(
                        color = palette.ghostButtonFill,
                        textColor = palette.accent,
                    ),
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                )
                Spacer(modifier = Modifier.weight(1f))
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
            }
            EgPopupCardContent(
                card = card,
                expanded = true,
                modifier = Modifier.fillMaxWidth().weight(1f),
                onCancel = onCancel,
                onConfirm = onConfirm,
            )
        }
    }
}

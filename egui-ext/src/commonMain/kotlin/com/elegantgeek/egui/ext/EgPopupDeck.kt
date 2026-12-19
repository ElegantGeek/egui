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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    /** 最近一次是否由历史恢复：恢复卡直接以不透明 / 就位位移出现，不再走 0→1 淡入。 */
    internal var restored by mutableStateOf(false)

    /** 恢复代次：每次历史恢复 +1，驱动条目动画状态按新代次重建，避免残留旧视觉值。 */
    internal var restoreGeneration by mutableIntStateOf(0)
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

/** 一条退场动画旁路记录：卡片 + 单调递增代次 token。旧 token 的计时器晚到不得改动新状态。 */
internal data class LeaveRecord(val card: EgPopupCard, val token: Long)

/**
 * 横滑跟手值的 draw-phase 容器。
 *
 * 字段为快照状态，但只在 pointer 回调 / 协程中写入，只在 `graphicsLayer {}` 等 draw lambda 中读取；
 * composition 不读取这些字段，因此每个 pointer move 只失效对应图层的绘制，
 * 不会触发 Host / 卡片列表 / 预览 / 工具条 / 遮罩重组。
 */
internal class EdgeDragHolder {
    /** 当前是否处于横滑会话（认领后至松手回弹 / 过渡动画结束前）。 */
    var active by mutableStateOf(false)
        internal set

    /** 语义方向：+1 上一张（右滑），-1 下一张（左滑），0 无。 */
    var direction by mutableIntStateOf(0)
        internal set

    /** 沿语义方向投影的行程（非负 px），拖动期由手指驱动。 */
    var dragPx by mutableFloatStateOf(0f)
        internal set

    /** 松手回弹 / 滑出过渡动画值；拖动期由手指行程接管。 */
    val settle = Animatable(0f)

    /** 带符号行程：拖动读手指行程，回弹 / 过渡读 settle 动画值。 */
    fun signedPx(): Float =
        (if (active) dragPx else settle.value) * direction
}

/**
 * 普通可变持有器：composition 写入最新几何 / 配置，手势协程读取；
 * 不经快照状态，避免在 composition 中写 snapshot state 触发 invalidate / 额外重组循环。
 */
internal class PlainHolder<T>(initial: T) {
    var current: T = initial
}

/**
 * 横条上拉展开的 draw-phase 容器。
 *
 * `active` 只在认领 / 抬手两个翻牌点切换（粗粒度重组）；`handProgress` 跟随每个 pointer move，
 * 只在 `graphicsLayer {}` / alpha draw lambda 中读取，避免拖动每帧重组 Host / 卡片列表 / 模糊子树。
 * 展开动画值 [anim] 为 Animatable，其 value 同样只在绘制 lambda 与动画协程中读取。
 */
internal class ExpandHolder {
    /** 当前是否处于横条上拉会话（认领后至抬手结束）。 */
    var active by mutableStateOf(false)
        internal set

    /** 手指驱动的展开进度（0..1），拖动期由手势回调写入。 */
    var handProgress by mutableFloatStateOf(0f)
        internal set

    /** 松手后的展开 / 回弹动画值。 */
    val anim = Animatable(0f)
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
    private val _leaving = mutableStateListOf<LeaveRecord>()
    private val _closed = mutableStateListOf<EgPopupCard>()
    private val _forward = mutableStateListOf<EgPopupCard>()

    /** 退场记录代次令牌，每次进入退场旁路单调递增。 */
    private var leaveToken = 0L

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
    val leavingCards: List<EgPopupCard> get() = _leaving.map { it.card }

    /** 关闭历史卡片（供左缘右滑拉回），只读。 */
    val closedCards: List<EgPopupCard> get() = _closed

    /** 前方暂存卡片（供右缘左滑滑回），只读。 */
    val forwardCards: List<EgPopupCard> get() = _forward

    /** 退场旁路记录（卡片 + 代次 token），宿主计时器据此绑定代次。 */
    internal val leavingRecords: List<LeaveRecord> get() = _leaving

    /** 该卡当前是否处于退场旁路。 */
    fun isLeaving(id: Long): Boolean = _leaving.any { it.card.id == id }

    /** 该卡退场记录的代次 token；不在退场旁路时返回 null。 */
    fun leavingTokenFor(id: Long): Long? = _leaving.firstOrNull { it.card.id == id }?.token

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
                ?: _leaving.firstOrNull { it.card.id == id }?.card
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
        card.restored = false
        card.restoreGeneration = 0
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
        // 新代次进入退场旁路：旧计时器持有的旧 token 将被 finishLeaving 拒绝。
        parkLeaving(card, exitToSide = 0)
        _closed.add(card)
        if (card.id == expandedCardId) expanded = false
        if (_cards.isEmpty()) hidden = false
    }

    /** 显式「全部关闭」：所有卡片退场且清空历史（与点空白隐藏不同，不保留数据）。 */
    fun clear() {
        val active = _cards.toList()
        _cards.clear()
        active.forEach { parkLeaving(it, exitToSide = 0) }
        _closed.clear()
        _forward.clear()
        hidden = false
        expanded = false
        expandedCardId = null
    }

    /** 立刻清空（不带动画）。 */
    fun clearImmediately() {
        leaveToken++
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

    /** 返回键：展开态先收起窗口；否则只关闭最上层一张；没有可关闭卡片时交还系统。 */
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
            restoreActive(closed, enterFrom = -1)
            return EgPopupNavResult.RESTORED
        }
        if (_cards.size > 1) {
            val top = _cards.removeAt(_cards.lastIndex)
            parkLeaving(top, exitToSide = 1)
            _forward.add(top)
            return EgPopupNavResult.MOVED
        }
        return EgPopupNavResult.BOUNDARY
    }

    /** 右边缘向左滑：展示下一张（把之前暂存到前方的卡片滑回来）。 */
    fun goNext(): EgPopupNavResult {
        val card = _forward.lastOrNull() ?: return EgPopupNavResult.BOUNDARY
        _forward.removeAt(_forward.lastIndex)
        restoreActive(card, enterFrom = 1)
        return EgPopupNavResult.MOVED
    }

    /** 下一次左滑（右边缘向左）会展示的卡片预览。 */
    val nextPreviewCard: EgPopupCard? get() = _forward.lastOrNull()

    /** 下一次右滑（左边缘向右）会展示/拉回的卡片预览。 */
    val previousPreviewCard: EgPopupCard?
        get() = _closed.lastOrNull() ?: if (_cards.size > 1) _cards[_cards.lastIndex - 1] else null

    /**
     * 退场动画结束后由宿主计时器调用。仅当记录仍在且 token 代次匹配、卡片未恢复为 active 时，
     * 才从退场旁路移除；旧代次计时器晚到直接忽略，绝不改动恢复后的卡片。
     */
    fun finishLeaving(id: Long, token: Long) {
        val index = _leaving.indexOfFirst { it.card.id == id }
        if (index < 0) return
        val record = _leaving[index]
        if (record.token != token) return
        if (_cards.any { it.id == id }) return // 防御：已恢复为 active，不动
        _leaving.removeAt(index)
        if (_cards.isEmpty() && _leaving.isEmpty()) {
            hidden = false
            expanded = false
            expandedCardId = null
        }
    }

    /** 横滑认领时调用：把候选目标从退场旁路摘下并复位视觉状态，避免预览与退场副本叠影。 */
    internal fun releaseEdgeTarget(dir: Int) {
        val target = if (dir < 0) {
            _forward.lastOrNull()
        } else {
            _closed.lastOrNull() ?: _cards.getOrNull(_cards.lastIndex - 1)
        } ?: return
        invalidateLeaving(target.id)
        target.closing = false
        target.exitToSide = 0
    }

    /** 当前牌堆张数（含正在退场中的卡片）。 */
    val totalForLabel: Int get() = _cards.size + _leaving.size

    // ---- 内部归属维护 ----

    /** 失效某卡全部退场记录（恢复 / 重新退场前调用）：旧代次计时器将被拒绝。 */
    private fun invalidateLeaving(id: Long) {
        _leaving.removeAll { it.card.id == id }
    }

    /** 以新代次把卡片放入退场旁路，并写入退出视觉标记。 */
    private fun parkLeaving(card: EgPopupCard, exitToSide: Int) {
        invalidateLeaving(card.id)
        card.closing = true
        card.exitToSide = exitToSide
        card.restored = false
        val token = ++leaveToken
        _leaving.add(LeaveRecord(card, token))
    }

    /** 从历史恢复为 active：摘退场旁路、复位退出/进入视觉标记，代次 +1 驱动条目动画重建。 */
    private fun restoreActive(card: EgPopupCard, enterFrom: Int) {
        invalidateLeaving(card.id)
        card.closing = false
        card.exitToSide = 0
        card.enterFrom = enterFrom
        card.restored = true
        card.restoreGeneration++
        _cards.add(card)
        hidden = false
    }

    /**
     * 不变量校验（测试 / 调试用）：
     * - `cards` / `closed` / `forward` 两两互斥，每张卡只归属其一；
     * - `cards` 与退场旁路不重叠；
     * - 渲染集合（cards + leaving）id 唯一，无重复 key / 重复绘制。
     */
    fun checkInvariants() {
        val cardIds = _cards.map { it.id }.toSet()
        val closedIds = _closed.map { it.id }.toSet()
        val forwardIds = _forward.map { it.id }.toSet()
        if (cardIds.intersect(closedIds).isNotEmpty()) error("popup-deck: card/closed overlap")
        if (cardIds.intersect(forwardIds).isNotEmpty()) error("popup-deck: card/forward overlap")
        if (closedIds.intersect(forwardIds).isNotEmpty()) error("popup-deck: closed/forward overlap")
        val leavingIds = _leaving.map { it.card.id }.toSet()
        if (cardIds.intersect(leavingIds).isNotEmpty()) error("popup-deck: card/leaving overlap")
        if (_cards.size != cardIds.size) error("popup-deck: duplicate card id")
        val renderIds = (_cards + _leaving.map { it.card }).map { it.id }
        if (renderIds.distinct().size != renderIds.size) error("popup-deck: duplicate render id")
    }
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
 * 触摸事件统一由最外层铺满 Box 上的单一宿主级调度器（[EgDeckTouchRouter]）在
 * [PointerEventPass.Initial] pass 仲裁，子节点不再挂任何局部 drag / tap 检测器：
 * - 顶部横条上拉：跟随手势展开为完整窗口；松手超过 30% 或快速上拉（>900dp/s）完全展开；
 * - 展开态：正文正常滚动，返回键或「收起」按钮收起；调度器 PASSIVE；
 * - 点空白：收起整副牌堆 / 再次点击把同一批卡片按原顺序恢复（不销毁数据）；
 * - 除横条外的卡片区域上滑：关闭当前顶卡（位移 + 淡出 + 下一张浮回）；
 * - 卡身横滑：右滑看上一张 / 恢复已关闭卡片，左滑看下一张；
 *   两端无目标时阻尼 overscroll 回弹；卡身上滑交回卡身关闭，空白 tap 仍 toggle。
 */
@Composable
fun EgPopupDeckHost(
    state: EgPopupDeckState,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    strings: EgPopupDeckStrings = EgPopupDeckStrings(),
) {
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val viewConfiguration = LocalViewConfiguration.current

    // ---- 单一宿主调度器与几何快照 ----
    val router = remember { EgDeckTouchRouter() }
    var hostCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var hostWidthPx by remember { mutableFloatStateOf(1f) }
    var hostHeightPx by remember { mutableFloatStateOf(1f) }
    // 子组件 onGloballyPositioned 记录 root 坐标；构建 geometry 时再换算到宿主局部坐标。
    var topCardRect by remember { mutableStateOf<EgDeckRect?>(null) }
    var handleRect by remember { mutableStateOf<EgDeckRect?>(null) }
    var toolbarRect by remember { mutableStateOf<EgDeckRect?>(null) }
    val hostOrigin = hostCoords?.positionInRoot() ?: Offset.Zero
    fun rootToHost(rect: EgDeckRect?): EgDeckRect? = rect?.let {
        EgDeckRect(it.x - hostOrigin.x, it.y - hostOrigin.y, it.w, it.h)
    }

    // 横滑切卡由卡身 move 主轴仲裁，不设边缘热区：带宽保持 0。
    val edgeStripPx = 0f
    val edgeBandPx = 0f

    val geometry = EgDeckGeometry(
        hostWidth = hostWidthPx,
        hostHeight = hostHeightPx,
        topCard = rootToHost(topCardRect),
        handle = rootToHost(handleRect),
        toolbar = rootToHost(toolbarRect),
        edgeStripPx = edgeStripPx,
        edgeBandPx = edgeBandPx,
    )
    // 几何快照写入普通持有器：不在 composition 写 snapshot state，手势协程读取最新值。
    val geometryHolder = remember { PlainHolder(geometry) }
    geometryHolder.current = geometry

    // ---- 顶部横条上拉展开 ----
    // 跟手进度下沉到 draw-phase 容器：pointer move 只写 holder 字段，不重组 Host / 卡片列表 / 模糊子树。
    val expandHolder = remember { ExpandHolder() }
    val expandAnim = expandHolder.anim
    val expandThresholdPx = with(density) { EgExpandGesture.FullDrag.toPx() }
    val expandCommitFraction = EgExpandGesture.CommitFraction
    val expandFlingVelocity = with(density) { EgExpandGesture.FlingVelocity.toPx() }
    // 进度只在 draw lambda / 动画协程中读取（pointer move 不重组 Host）；
    // 这里只暴露一个延迟读取函数，并只在「是否展开可见 / 是否可交互」翻牌点触发重组。
    val expandProgress = { if (expandHolder.active) expandHolder.handProgress else expandAnim.value }
    // 仅已提交且接近全屏时，自适应层正文滚动 / 按钮才可交互；拖动未提交期间不误触。
    val interactive by remember {
        derivedStateOf {
            state.expanded && expandProgress() >= EgPopupExpandScale.AdaptiveInteractiveThreshold
        }
    }
    val expansionVisible = state.expanded || expandHolder.active || expandAnim.value > 0.001f

    LaunchedEffect(state.expanded) {
        if (state.expanded) {
            // 程序化直接展开（非拖动提交）：动画起点接近 0 时直接就位满屏；
            // 拖动提交的平滑放大由 onHandleRelease 协程 animateTo(1f) 负责，这里不抢先 snapTo(1) 取消它。
            if (!expandHolder.active && expandAnim.value < 0.01f) {
                expandAnim.snapTo(1f)
            }
        } else if (!expandHolder.active) {
            if (expandAnim.value > 0f) {
                expandAnim.animateTo(0f, tween(EgTokens.POPUP_EXIT_MS))
            }
        }
    }

    // ---- 卡身上滑关闭（位移 / 回弹动画由宿主维护，传给顶卡）----
    val bodySettle = remember { Animatable(0f) }
    var bodyDragUpPx by remember { mutableFloatStateOf(0f) }
    var bodyActive by remember { mutableStateOf(false) }
    var bodyDragCardId by remember { mutableStateOf<Long?>(null) }
    val bodyThresholdPx = maxOf(
        with(density) { 76.dp.toPx() },
        (topCardRect?.h ?: 1f) * 0.12f,
    )

    // ---- 左右边缘横滑切卡（拖动位移 / 回弹 / overscroll 由 draw-phase 容器维护）----
    // 跟手值只在 pointer 回调 / 协程写入，只在 graphicsLayer draw lambda 读取；
    // composition 不读取，pointer move 不重组 Host / 卡片列表 / 预览 / 工具条 / 遮罩。
    val edgeHolder = remember { EdgeDragHolder() }
    var edgeJob by remember { mutableStateOf<Job?>(null) }
    // 横滑会话代次：每次认领 +1，旧回弹/提交协程凭代次校验，不能在新手势后再次 commit 切卡。
    var edgeGeneration by remember { mutableIntStateOf(0) }
    val edgeThresholdPx = EgEdgeGesture.thresholdPx(
        with(density) { 88.dp.toPx() },
        hostWidthPx,
        0.18f,
    )
    val edgeMaxOverscrollPx = with(density) { EgEdgeGesture.OverscrollDp.dp.toPx() }

    val config = EgDeckTouchConfig(
        touchSlopPx = viewConfiguration.touchSlop,
        handleFullDragPx = expandThresholdPx,
        handleCommitFraction = expandCommitFraction,
        handleFlingVelocityPx = expandFlingVelocity,
        bodyThresholdPx = bodyThresholdPx,
        edgeThresholdPx = edgeThresholdPx,
    )
    val configHolder = remember { PlainHolder(config) }
    configHolder.current = config

    /** 取消旧横滑协程并失效旧代次，清掉残留的拖动方向 / 行程，避免新旧状态混合。 */
    fun cancelEdgeGesture() {
        edgeJob?.cancel()
        edgeJob = null
        edgeGeneration++
        edgeHolder.active = false
        edgeHolder.direction = 0
        edgeHolder.dragPx = 0f
    }

    // 调度器回调 → 状态 / 动画接线。
    router.onHandleClaim = {
        cancelEdgeGesture()
        if (!state.expanded) {
            expandHolder.active = true
            expandHolder.handProgress = 0f
        }
    }
    router.onHandleProgress = { expandHolder.handProgress = it }
    router.onHandleRelease = { progress, velocityY, committed ->
        val start = progress
        expandHolder.active = false
        scope.launch {
            expandAnim.snapTo(start)
            if (committed) {
                // 先提交展开态，再补升起过渡，避免动画期间状态未落定导致全屏层不显示。
                state.expandTop()
                expandAnim.animateTo(1f, tween(220))
            } else {
                expandAnim.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 300f))
            }
        }
        // 单次抬手打点：不在每个 move 上刷屏。
        EgPopupDeckDebug.emit("handle-release", "p=$start c=$committed")
    }
    router.onBodyClaim = {
        cancelEdgeGesture()
        bodyActive = true
        bodyDragUpPx = 0f
        bodyDragCardId = state.topCard?.id
    }
    router.onBodyDrag = { bodyDragUpPx = it }
    router.onBodyRelease = { dragUp, dismissed ->
        val top = state.topCard
        val draggingId = bodyDragCardId
        if (dismissed && top != null) {
            val h = (topCardRect?.h ?: 1f).coerceAtLeast(1f)
            // 与 0.4.0 一致：立即进入 leaving，同时继续把卡片向上加速滑出屏幕。
            state.dismissCard(top.id)
            scope.launch {
                bodySettle.snapTo(dragUp)
                bodyDragUpPx = 0f
                bodyActive = false
                bodySettle.animateTo(h * 1.15f, tween(EgTokens.POPUP_EXIT_MS))
                if (bodyDragCardId == draggingId) bodyDragCardId = null
                bodySettle.snapTo(0f)
            }
        } else if (dragUp > 0f) {
            scope.launch {
                bodySettle.snapTo(dragUp)
                bodyDragUpPx = 0f
                bodyActive = false
                bodySettle.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 420f))
                if (bodyDragCardId == draggingId) bodyDragCardId = null
                bodySettle.snapTo(0f)
            }
        } else {
            bodyActive = false
            bodyDragUpPx = 0f
            if (bodyDragCardId == draggingId) bodyDragCardId = null
        }
    }
    router.onBlankTap = { state.toggleHidden() }

    router.edgeCanNavigate = { dir -> if (dir < 0) state.canGoNext else state.canGoPrevious }
    router.onEdgeClaim = { dir ->
        cancelEdgeGesture()
        // 摘下候选目标的退场旁路并复位视觉标记，避免预览层与退场副本同卡叠绘。
        state.releaseEdgeTarget(dir)
        edgeHolder.direction = dir
        edgeHolder.dragPx = 0f
        edgeHolder.active = true
    }
    router.onEdgeDrag = { traveled, _ -> edgeHolder.dragPx = traveled.coerceAtLeast(0f) }
    router.onEdgeRelease = { traveled, dir, committed ->
        edgeHolder.active = false
        edgeJob?.cancel()
        edgeJob = null
        val generation = edgeGeneration
        edgeJob = scope.launch {
            edgeHolder.settle.snapTo(traveled)
            if (committed) {
                // 先滑出过渡，再提交切卡，最后 snap 回零位；代次不符则旧协程不得提交。
                edgeHolder.settle.animateTo(hostWidthPx * 0.35f, tween(110))
                if (generation == edgeGeneration) {
                    if (dir < 0) state.goNext() else state.goPrevious()
                }
                edgeHolder.settle.snapTo(0f)
            } else {
                val canNav = if (dir < 0) state.canGoNext else state.canGoPrevious
                edgeHolder.settle.animateTo(
                    0f,
                    spring(dampingRatio = if (canNav) 0.62f else 0.38f, stiffness = 280f),
                )
            }
            if (generation == edgeGeneration) {
                edgeHolder.dragPx = 0f
                edgeHolder.direction = 0
            }
        }
    }

    // 预览 / 遮罩冻结只在会话认领 / 抬手两个翻牌点读取；每帧跟手值在下方 graphicsLayer lambda 内读取。
    val edgeHasTarget = edgeHolder.direction != 0 &&
        if (edgeHolder.direction < 0) state.canGoNext else state.canGoPrevious

    val toHostRect: (LayoutCoordinates) -> EgDeckRect = { coords ->
        val p = coords.positionInRoot()
        EgDeckRect(p.x, p.y, coords.size.width.toFloat(), coords.size.height.toFloat())
    }

    // 唯一的宿主级触摸调度器：key=Unit，不随状态 / 进度重启或卸载；Initial pass 先于所有子节点观察。
    val deckGestureModifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val geom = geometryHolder.current
            val cfg = configHolder.current
            val mode = when {
                state.expanded -> EgDeckMode.EXPANDED
                !state.isShowing -> EgDeckMode.EMPTY
                state.hidden -> EgDeckMode.HIDDEN
                else -> EgDeckMode.STACK
            }
            val decision = router.down(down.id.value, down.position.x, down.position.y, mode, geom, cfg)
            if (decision.passive) {
                return@awaitEachGesture
            }
            if (decision.consumeDown) down.consume()

            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            val currentId = down.id
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == currentId } ?: return@awaitEachGesture
                val multiPointer = event.changes.any { it.id != currentId && it.pressed }
                if (multiPointer) {
                    router.cancel()
                    return@awaitEachGesture
                }
                if (!change.pressed) {
                    tracker.addPointerInputChange(change)
                    val velocityY = tracker.calculateVelocity().y
                    router.up(currentId.value, velocityY, geom, cfg)
                    return@awaitEachGesture
                }
                tracker.addPointerInputChange(change)
                router.move(currentId.value, change.position.x, change.position.y, geom, cfg)
                if (router.isClaimed) change.consume()
            }
        }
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
                .then(deckGestureModifier)
                .onGloballyPositioned { coords ->
                    if (hostCoords !== coords) hostCoords = coords
                    val w = coords.size.width.toFloat().coerceAtLeast(1f)
                    val h = coords.size.height.toFloat().coerceAtLeast(1f)
                    if (hostWidthPx != w) hostWidthPx = w
                    if (hostHeightPx != h) hostHeightPx = h
                },
        ) {
            // 退场计时：记录带代次 token；token 进 key / effect，旧代次计时器晚到被 finishLeaving 拒绝。
            state.leavingRecords.forEach { record ->
                key(record.card.id, record.token) {
                    LaunchedEffect(record.card.id, record.token) {
                        delay(EgTokens.POPUP_EXIT_MS.toLong())
                        state.finishLeaving(record.card.id, record.token)
                    }
                }
            }

            // 遮罩 + 背景模糊：空白点击 toggle 由宿主调度器统一仲裁，遮罩本身不再挂 tap 检测器。
            // 横滑 / 上拉展开会话期间临时冻结 textureBlur（降级为静态遮罩，避免每帧重新采样模糊背景）；
            // 松手 / 静止后恢复，静态观感不变。
            if (backdrop != null && !edgeHolder.active && !expandHolder.active) {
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
                                        color = colors.windowDimming,
                                    ),
                                ),
                            ),
                        ),
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    colors.windowDimming,
                                    colors.windowDimming.copy(alpha = 0.8f),
                                ),
                            ),
                        ),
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
                    style = MiuixTheme.textStyles.footnote2,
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
                    // 卡身上滑位移：跟随手指 / 回弹动画，由宿主统一维护后传给顶卡。
                    val bodyUpOffsetPx = if (bodyActive) -bodyDragUpPx else -bodySettle.value
                    // 展开过程中底层牌堆保持原位 / 原 alpha：被不透明的放大卡片自然盖住，不再上移缩小淡出。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .graphicsLayer {
                                // 跟手位移 / 拉伸全部在 draw phase 读取：pointer move 只失效本图层，
                                // 不重组卡片列表 / 预览 / 工具条 / 遮罩。
                                val dir = edgeHolder.direction
                                val hasTarget = dir != 0 &&
                                    (if (dir < 0) state.canGoNext else state.canGoPrevious)
                                val signed = edgeHolder.signedPx()
                                val offsetX = EgEdgeDrawPose.stackOffsetX(signed, hasTarget, edgeMaxOverscrollPx)
                                translationX = offsetX
                                translationY = 0f
                                scaleX = EgEdgeDrawPose.stretchScaleX(offsetX, hasTarget, edgeMaxOverscrollPx)
                                scaleY = 1f
                                alpha = 1f
                            }
                            .padding(start = 14.dp, end = 14.dp, top = 112.dp, bottom = 72.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 渲染集合 = cards + leaving；按 id 去重兜底（不变量下二者不重叠），杜绝重复 key / 重复绘制。
                        val leavingIds = state.leavingRecords.map { it.card.id }.toSet()
                        val renderById = LinkedHashMap<Long, EgPopupCard>()
                        state.leavingRecords.forEach { renderById[it.card.id] = it.card }
                        state.cards.forEach { renderById[it.id] = it }
                        val renderCards = renderById.values.toList()
                        renderCards.forEach { card ->
                            key(card.id) {
                                val liveIndex = state.cards.indexOf(card)
                                val isLeaving = liveIndex < 0 && card.id in leavingIds
                                val depth = if (isLeaving) 0 else (state.cards.lastIndex - liveIndex).coerceAtLeast(0)
                                val isTop = !isLeaving && liveIndex == state.cards.lastIndex
                                EgPopupCardItem(
                                    card = card,
                                    depth = depth,
                                    isTop = isTop,
                                    isLeaving = isLeaving,
                                    state = state,
                                    bodyUpOffsetPx = if (card.id == bodyDragCardId) bodyUpOffsetPx else 0f,
                                    toHostRect = toHostRect,
                                    onCardGeometry = { if (isTop) topCardRect = it },
                                    onHandleGeometry = { if (isTop) handleRect = it },
                                )
                            }
                        }
                    }

                    // 边缘拖动时跟随手指滑入的目标卡片预览（zIndex 90，低于工具条 110）。
                    // 子树只在会话认领 / 抬手两个翻牌点组合；每帧平移 / 透明度 / 缩放由下方 layer lambda 驱动。
                    if (edgeHolder.active && edgeHasTarget) {
                        val preview = if (edgeHolder.direction < 0) state.nextPreviewCard else state.previousPreviewCard
                        // 仍在退场旁路的卡已在栈层绘制，预览层跳过，避免同卡双绘叠影。
                        if (preview != null && !state.isLeaving(preview.id)) {
                            val enterSign = -edgeHolder.direction.toFloat()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(90f)
                                    .graphicsLayer {
                                        val fraction = (edgeHolder.dragPx / (edgeThresholdPx * 1.4f)).coerceIn(0f, 1f)
                                        translationX = EgEdgeDrawPose.previewTranslationX(fraction, enterSign, hostWidthPx)
                                        alpha = EgEdgeDrawPose.previewAlpha(fraction)
                                        scaleX = EgEdgeDrawPose.previewScale(fraction)
                                        scaleY = EgEdgeDrawPose.previewScale(fraction)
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
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .zIndex(110f)
                            .onGloballyPositioned { coords -> toolbarRect = toHostRect(coords) },
                    )
                }
            }

            // 放大层：同一张卡片连续等比放大到铺满宿主平面；展开后可滚动正文、可收起/返回。
            val expandedCard = state.expandedCard
            val topCardLocal = rootToHost(topCardRect)
            val fallbackW = min(hostWidthPx * 0.94f, with(density) { 420.dp.toPx() })
            val fallbackH = min(hostHeightPx * 0.72f, with(density) { 590.dp.toPx() })
            val expandCardRect = topCardLocal ?: EgDeckRect(
                x = (hostWidthPx - fallbackW) / 2f,
                y = (hostHeightPx - fallbackH) / 2f,
                w = fallbackW,
                h = fallbackH,
            )
            if (expandedCard != null && expansionVisible) {
                EgPopupExpandLayer(
                    card = expandedCard,
                    cardRect = expandCardRect,
                    hostWidthPx = hostWidthPx,
                    hostHeightPx = hostHeightPx,
                    progress = expandProgress,
                    strings = strings,
                    interactive = interactive,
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
            style = MiuixTheme.textStyles.footnote2,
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
    val colors = MiuixTheme.colorScheme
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
                color = colors.secondaryContainer,
                textColor = colors.onSecondaryContainer,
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
    bodyUpOffsetPx: Float,
    toHostRect: (LayoutCoordinates) -> EgDeckRect,
    onCardGeometry: (EgDeckRect) -> Unit,
    onHandleGeometry: (EgDeckRect) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current

    // 恢复代次参与记忆 key：恢复后条目动画按新代次重建，不残留上一轮退场的视觉值。
    var appeared by remember(card.id, card.restoreGeneration) { mutableStateOf(!card.restored) }
    LaunchedEffect(card.id, card.restoreGeneration) { if (!appeared) appeared = true }

    val clampedDepth = depth.coerceAtMost(4)
    // 沉到后台：缩放 1 → 0.935 → 0.87 → 0.805 → 0.74，下移 24dp/层，左右交错 5dp/层，压暗 12%/层。
    val sinkSpec = spring<Float>(dampingRatio = 0.62f, stiffness = 240f)
    val exiting = isLeaving && card.closing
    val depthScale by animateFloatAsState(
        targetValue = if (exiting) 0.88f else (1f - clampedDepth * 0.065f),
        animationSpec = sinkSpec,
        label = "egui-card-depth-scale",
    )
    val depthOffset by animateDpAsState(
        targetValue = if (exiting) 0.dp else (clampedDepth * 24).dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 240f),
        label = "egui-card-depth-offset",
    )
    val depthOffsetX by animateDpAsState(
        targetValue = if (exiting) 0.dp else if (depth % 2 == 0) (-clampedDepth * 5).dp else (clampedDepth * 5).dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 240f),
        label = "egui-card-depth-x",
    )
    val depthDim by animateFloatAsState(
        targetValue = if (exiting) 0.25f else (1f - clampedDepth * 0.12f).coerceAtLeast(0.48f),
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "egui-card-depth-dim",
    )
    val depthShadow by animateDpAsState(
        targetValue = if (exiting) 4.dp else (26 - clampedDepth * 5).coerceAtLeast(8).dp,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "egui-card-depth-shadow",
    )
    val depthRotationTarget = when {
        exiting -> 0f
        isTop -> 0f
        depth % 2 == 0 -> -1.7f * clampedDepth
        else -> 1.7f * clampedDepth
    }
    val depthRotation by animateFloatAsState(
        targetValue = depthRotationTarget,
        animationSpec = sinkSpec,
        label = "egui-card-depth-rotation",
    )
    // 恢复卡直接就位：不走进场弹簧 / 位移，避免从 0 透明度或缩放下淡入闪烁。
    val enterProgress = if (card.restored) 1f else animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 300f),
        label = "egui-card-enter",
    ).value
    val alpha by animateFloatAsState(
        targetValue = when {
            exiting -> 0f
            appeared -> 1f
            else -> 0f
        },
        animationSpec = tween(if (exiting) EgTokens.POPUP_EXIT_MS else 220),
        label = "egui-card-alpha",
    )
    val enterScale = 0.82f + 0.18f * enterProgress
    val enterTranslationY = if (card.restored || card.enterFrom != 0) 0f else (1f - enterProgress) * with(density) { 84.dp.toPx() }

    var cardWidthPx by remember(card.id) { mutableFloatStateOf(0f) }
    var cardHeightPx by remember(card.id) { mutableFloatStateOf(1f) }

    val enterTranslationX = if (card.restored || card.enterFrom == 0) {
        0f
    } else {
        (1f - enterProgress) * card.enterFrom * cardWidthPx * 0.42f
    }

    val upOffsetPx = bodyUpOffsetPx
    val upFadeFraction = (-upOffsetPx / cardHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)

    // 侧向滑出位移仅在退场旁路生效；恢复后该卡不再残留旧的滑出偏移。
    val sideExitX = if (exiting && card.exitToSide != 0) {
        animateFloatAsState(
            targetValue = card.exitToSide * cardWidthPx * 0.55f,
            animationSpec = tween(EgTokens.POPUP_EXIT_MS),
            label = "egui-card-side-exit",
        ).value
    } else {
        0f
    }

    val shape = RoundedCornerShape(EgTokens.PopupCorner)
    Card(
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 420.dp)
            .heightIn(max = 590.dp)
            .onGloballyPositioned { coords ->
                cardWidthPx = coords.size.width.toFloat()
                cardHeightPx = coords.size.height.toFloat().coerceAtLeast(1f)
                onCardGeometry(toHostRect(coords))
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
                ambientColor = colors.windowDimming.copy(alpha = 0.22f),
                spotColor = colors.windowDimming.copy(alpha = 0.30f),
            )
            .graphicsLayer {
                translationX = with(density) { depthOffsetX.toPx() } + enterTranslationX + sideExitX
                translationY = with(density) { depthOffset.toPx() } + enterTranslationY + upOffsetPx
                rotationZ = if (isTop) 0f else depthRotation
                scaleX = depthScale * enterScale
                scaleY = depthScale * enterScale
                // 整卡 layer alpha 只服务于真正的退场动画；后台压暗走卡面颜色混合，不再让整卡透出背景。
                this.alpha = alpha * (1f - upFadeFraction * 0.7f)
            },
        cornerRadius = EgTokens.PopupCorner,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(
            color = lerp(colors.surfaceContainer, colors.surface, (1f - depthDim) * 0.35f),
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 顶部小横条：只负责上拉展开。触控区按最小触控目标放大，视觉横条居中。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(EgExpandGesture.HandleTouchHeight)
                    .onGloballyPositioned { coords -> onHandleGeometry(toHostRect(coords)) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = EgExpandGesture.HandleVisualWidth, height = EgExpandGesture.HandleVisualHeight)
                        .background(colors.onBackgroundVariant.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
                )
            }
            EgPopupCardContent(
                card = card,
                expanded = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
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
            TextButton(
                text = card.cancelText,
                onClick = onCancel,
                enabled = interactive,
                modifier = Modifier.weight(1f).height(EgTokens.PopupButtonHeight),
                cornerRadius = 24.dp,
                colors = ButtonDefaults.textButtonColors(
                    color = colors.secondaryContainer,
                    textColor = colors.onBackgroundVariant,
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
    Card(
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 420.dp)
            .heightIn(max = 590.dp),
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
                        .background(colors.onBackgroundVariant.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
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

/**
 * 展开层：外层框架随进度严格等比放大（scaleX == scaleY、中心插值、圆角收 0、不透明
 * `surfaceContainer`）；内容走两阶段交叉淡变——缩放态旧卡内容在
 * [EgPopupExpandScale.FadeStart, EgPopupExpandScale.ScaledFadeEnd] 淡出，正常字号的全屏
 * 自适应布局在 [EgPopupExpandScale.FadeStart, EgPopupExpandScale.AdaptiveFadeEnd] 淡入。
 * 两态叠在同一外框 / 同一背景上融合，不出现两个独立窗口的硬跳；自适应层不乘 `pose.scale`，
 * 字号恒为 Miuix 主题正常字号。
 */
@Composable
private fun EgPopupExpandLayer(
    card: EgPopupCard,
    cardRect: EgDeckRect,
    hostWidthPx: Float,
    hostHeightPx: Float,
    progress: () -> Float,
    strings: EgPopupDeckStrings,
    interactive: Boolean,
    onCollapse: () -> Unit,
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
        EgPopupExpandScale.pose(
            progress = progress(),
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
        // 外层等比放大框架：固定布局尺寸为原卡，offset 静态定位到原卡左上角；
        // 缩放、中心平移、圆角收 0 全在 graphicsLayer draw lambda 中按进度求值。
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
                    scaleX = pose.scale
                    scaleY = pose.scale
                    val localCorner = with(density) {
                        (pose.cornerPx / pose.scale.coerceAtLeast(1f)).coerceAtLeast(0f).toDp()
                    }
                    shape = RoundedCornerShape(localCorner)
                    clip = true
                }
                .background(colors.surfaceContainer),
        ) {
            // 缩放态内容：与栈层顶卡同构（44dp 横条 + 卡内容），随框架等比放大，淡变区间内淡出。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = EgPopupExpandScale.scaledContentAlpha(progress()) },
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(EgExpandGesture.HandleTouchHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(
                                    width = EgExpandGesture.HandleVisualWidth,
                                    height = EgExpandGesture.HandleVisualHeight,
                                )
                                .background(colors.onBackgroundVariant.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
                        )
                    }
                    EgPopupCardContent(
                        card = card,
                        expanded = false,
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                        onCancel = onCancel,
                        onConfirm = onConfirm,
                        interactive = false,
                    )
                }
            }
        }

        // 全屏自适应层：正常字号、安全留白、正文 weight(1f) 滚动、底部按钮固定；不参与框架缩放。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress().coerceIn(0f, 1f)
                    alpha = EgPopupExpandScale.adaptiveContentAlpha(p)
                    val cornerVisualPx = cornerBasePx * (1f - p)
                    val cornerVisualDp = with(density) { cornerVisualPx.coerceAtLeast(0f).toDp() }
                    shape = RoundedCornerShape(cornerVisualDp)
                    clip = true
                }
                .background(colors.surfaceContainer)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 顶部小横条视觉（居中，非触控）。
                Box(
                    modifier = Modifier.fillMaxWidth().height(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(
                                width = EgExpandGesture.HandleVisualWidth,
                                height = EgExpandGesture.HandleVisualHeight,
                            )
                            .background(colors.onBackgroundVariant.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
                    )
                }
                // 顶部行：左「收起」按钮（触控 ≥44dp），右侧留白；不重新加右上清除卡片按钮。
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        text = strings.collapse,
                        onClick = onCollapse,
                        enabled = interactive,
                        modifier = Modifier.height(44.dp).widthIn(min = 44.dp),
                        minHeight = 44.dp,
                        minWidth = 44.dp,
                        cornerRadius = 18.dp,
                        colors = ButtonDefaults.textButtonColors(
                            color = colors.secondaryContainer,
                            textColor = colors.onSecondaryContainer,
                        ),
                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    )
                    Spacer(Modifier.weight(1f))
                }
                // 正常字号内容容器：标题 / 副标题 / badge 正常换行，正文滚动，底部 Cancel/Confirm 固定可达。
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
    }
}

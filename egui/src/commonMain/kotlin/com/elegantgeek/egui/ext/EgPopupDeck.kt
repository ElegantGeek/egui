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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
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
import androidx.compose.ui.unit.Dp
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

    /** 边缘切卡提交后直接扶正为新顶卡：深度缩放 / 位移 / 旋转 / 压暗 / 阴影按目标值直出，不再从旧深度弹一下。 */
    internal var settledDirect by mutableStateOf(false)

    /** 退场副本已在屏外（边缘切卡旧顶卡已滑出）：不再重播侧滑退场，保持屏外 + 零透明度等待清理。 */
    internal var parkedOffscreen by mutableStateOf(false)

    /** 恢复代次：每次历史恢复 +1，驱动条目动画状态按新代次重建，避免残留旧视觉值。 */
    internal var restoreGeneration by mutableIntStateOf(0)

    /** 测试 / 宿主只读视图：是否由历史恢复或边缘切卡扶正（直接就位，不弹深度回弹簧）。 */
    val isRestored: Boolean get() = restored
    /** 测试 / 宿主只读视图：是否跳过深度回弹簧直接就位。 */
    val isSettledDirect: Boolean get() = settledDirect
    /** 测试 / 宿主只读视图：退场副本是否已在屏外、不再重播侧滑退场。 */
    val isParkedOffscreen: Boolean get() = parkedOffscreen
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

/** 横滑抬手已承诺提交后的工具栏预览状态：提交动画结束前先同步目标卡与张数，避免长时间旧状态。 */
private data class EdgePendingUi(val card: EgPopupCard, val total: Int)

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

    /** 该方向是否存在可切换目标；认领时快照，动画期间状态尚未切换也能保持预览姿态。 */
    var hasTarget by mutableStateOf(false)
        internal set

    /** 会话是否仍存活：认领后至松手提交 / 取消动画全部结束前保持 true，预览层据此保留组合。 */
    var settling by mutableStateOf(false)
        internal set

    /** 沿语义方向投影的行程（非负 px），拖动期由手指驱动。 */
    var dragPx by mutableFloatStateOf(0f)
        internal set

    /** 目标来源类型：栈内后卡原地抬升 / 历史恢复卡出现过渡。 */
    var targetKind by mutableStateOf(EdgeTargetKind.NONE)
        internal set

    /** 抬手时 x 轴速度（px/s，带符号），提交 / 取消弹簧初速度。 */
    var releaseVelocityXPx by mutableFloatStateOf(0f)
        internal set

    /** 松手回弹 / 滑出过渡动画值；拖动期由手指行程接管。 */
    val settle = Animatable(0f)

    /** 带符号行程：拖动读手指行程，回弹 / 过渡读 settle 动画值。 */
    fun signedPx(): Float =
        (if (active) dragPx else settle.value) * direction

    /** 归一化进度（0..1）：行程占屏宽比例。 */
    fun progress(hostWidthPx: Float): Float =
        EgEdgeDrawPose.progress(signedPx(), hostWidthPx)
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

    /** 宿主可注册的牌堆事件钩子（用于 EGLC 审计日志）；回调异常不影响牌堆状态机。 */
    var onEvent: ((action: String, phase: String, message: String, fields: Map<String, Any?>) -> Unit)? = null

    private fun logEvent(
        action: String,
        phase: String,
        message: String,
        fields: Map<String, Any?> = emptyMap(),
    ) {
        runCatching { onEvent?.invoke(action, phase, message, fields) }
    }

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
        card.settledDirect = false
        card.parkedOffscreen = false
        card.restoreGeneration = 0
        _cards.add(card)
        hidden = false
        expanded = false
        expandedCardId = null
        logEvent("deck.card.push", "start", "push", mapOf("cardId" to card.id, "count" to _cards.size))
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
        logEvent(
            "deck.card.dismiss",
            "end",
            "dismiss",
            mapOf("cardId" to id, "count" to _cards.size, "closed" to _closed.size),
        )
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
        logEvent("deck.card.clear", "end", "clear", mapOf("removed" to active.size))
    }

    /** 立刻清空（不带动画）。 */
    fun clearImmediately() {
        val removed = _cards.size
        leaveToken++
        _cards.clear()
        _leaving.clear()
        _closed.clear()
        _forward.clear()
        hidden = false
        expanded = false
        expandedCardId = null
        logEvent("deck.card.clear", "end", "clear", mapOf("removed" to removed))
    }

    /** 点击空白：收起整副牌堆；再次点击恢复原卡片内容与顺序。不销毁任何数据。 */
    fun toggleHidden() {
        if (expanded) return
        if (_cards.isEmpty()) return
        hidden = !hidden
        logEvent(
            if (hidden) "deck.hide" else "deck.restore",
            "info",
            if (hidden) "hide" else "restore",
            mapOf("count" to _cards.size),
        )
    }

    /** 横条上拉满足阈值：展开为完整窗口。 */
    fun expandTop() {
        val top = _cards.lastOrNull() ?: return
        if (hidden) return
        expandedCardId = top.id
        expanded = true
        logEvent("deck.expand", "start", "expand", mapOf("cardId" to top.id, "count" to _cards.size))
    }

    /** 收起完整窗口回到牌堆。 */
    fun collapseExpanded() {
        val wasExpanded = expanded
        expanded = false
        if (wasExpanded) {
            logEvent("deck.collapse", "end", "collapse", mapOf("cardId" to expandedCardId, "count" to _cards.size))
        }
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
            return EgPopupNavResult.RESTORED.also {
                logEvent("deck.switch", "info", "switch", mapOf("direction" to "previous", "result" to it.name.lowercase(), "count" to _cards.size))
            }
        }
        if (_cards.size > 1) {
            val top = _cards.removeAt(_cards.lastIndex)
            // 旧顶卡已在轮播提交动画中滑出屏外：退场副本不再重播侧滑退场，保持屏外等待清理。
            parkLeaving(top, exitToSide = 1, gone = true)
            _forward.add(top)
            promoteTopAfterEdge()
            return EgPopupNavResult.MOVED.also {
                logEvent("deck.switch", "info", "switch", mapOf("direction" to "previous", "result" to it.name.lowercase(), "count" to _cards.size))
            }
        }
        logEvent("deck.switch", "info", "switch", mapOf("direction" to "previous", "result" to EgPopupNavResult.BOUNDARY.name.lowercase(), "count" to _cards.size))
        return EgPopupNavResult.BOUNDARY
    }

    /** 右边缘向左滑：展示下一张（把之前暂存到前方的卡片滑回来）。 */
    fun goNext(): EgPopupNavResult {
        val card = _forward.lastOrNull()
        if (card == null) {
            logEvent("deck.switch", "info", "switch", mapOf("direction" to "next", "result" to EgPopupNavResult.BOUNDARY.name.lowercase(), "count" to _cards.size))
            return EgPopupNavResult.BOUNDARY
        }
        _forward.removeAt(_forward.lastIndex)
        restoreActive(card, enterFrom = 1)
        logEvent("deck.switch", "info", "switch", mapOf("direction" to "next", "result" to EgPopupNavResult.MOVED.name.lowercase(), "count" to _cards.size))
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
    fun releaseEdgeTarget(dir: Int) {
        val target = if (dir < 0) {
            _forward.lastOrNull()
        } else {
            _closed.lastOrNull() ?: _cards.getOrNull(_cards.lastIndex - 1)
        } ?: return
        invalidateLeaving(target.id)
        target.closing = false
        target.exitToSide = 0
        target.parkedOffscreen = false
    }

    /** 当前牌堆张数（含正在退场中的卡片）。 */
    val totalForLabel: Int get() = _cards.size + _leaving.size

    // ---- 内部归属维护 ----

    /** 失效某卡全部退场记录（恢复 / 重新退场前调用）：旧代次计时器将被拒绝。 */
    private fun invalidateLeaving(id: Long) {
        _leaving.removeAll { it.card.id == id }
    }

    /** 以新代次把卡片放入退场旁路，并写入退出视觉标记。[gone] 为 true 时卡片已在屏外，不再重播退场动画。 */
    private fun parkLeaving(card: EgPopupCard, exitToSide: Int, gone: Boolean = false) {
        invalidateLeaving(card.id)
        card.closing = true
        card.exitToSide = exitToSide
        card.restored = false
        card.settledDirect = false
        card.parkedOffscreen = gone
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
        card.settledDirect = true
        card.parkedOffscreen = false
        card.restoreGeneration++
        _cards.add(card)
        hidden = false
    }

    /** 边缘切卡提交后，把栈内新顶卡直接扶正：跳过深度回弹簧，以预览最终姿态就位。 */
    internal fun promoteTopAfterEdge() {
        val top = _cards.lastOrNull() ?: return
        top.restored = true
        top.settledDirect = true
        top.parkedOffscreen = false
        top.restoreGeneration++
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
 * - 展开态：正文正常滚动，返回键先收起展开回牌堆（不提供收起按钮）；调度器 PASSIVE；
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
    // 只保留宿主的 root 原点快照（Offset），不持有 LayoutCoordinates：
    // 宿主 Box 随 AnimatedVisibility 离屏回收后旧 LayoutCoordinates 会 detach，
    // 若在 composition 中调用它的 positionInRoot() 会抛 "LayoutCoordinate operations are only valid when isAttached is true"。
    var hostOrigin by remember { mutableStateOf(Offset.Zero) }
    var hostWidthPx by remember { mutableFloatStateOf(1f) }
    var hostHeightPx by remember { mutableFloatStateOf(1f) }
    // 子组件 onGloballyPositioned 记录 root 坐标；构建 geometry 时再换算到宿主局部坐标。
    var topCardRect by remember { mutableStateOf<EgDeckRect?>(null) }
    var handleRect by remember { mutableStateOf<EgDeckRect?>(null) }
    var toolbarRect by remember { mutableStateOf<EgDeckRect?>(null) }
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
                // 反向收起：弹簧平滑回到原卡位置与牌堆态，工具条 / 卡片自然显现。
                expandAnim.animateTo(0f, spring(dampingRatio = 0.70f, stiffness = 240f))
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
    var pendingEdgeUi by remember { mutableStateOf<EdgePendingUi?>(null) }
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
        edgeHolder.hasTarget = false
        edgeHolder.settling = false
        edgeHolder.dragPx = 0f
        edgeHolder.targetKind = EdgeTargetKind.NONE
        edgeHolder.releaseVelocityXPx = 0f
        pendingEdgeUi = null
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
        // 手指向上速度（屏幕坐标 velocityY<0）换算成归一化展开进度速度，喂给弹簧做无缝衔接。
        val releaseVelocity = (-velocityY / expandThresholdPx.coerceAtLeast(1f)).coerceIn(-12f, 12f)
        expandHolder.active = false
        scope.launch {
            expandAnim.snapTo(start)
            if (committed) {
                // 先提交展开态，再用自然弹簧补升到全屏（约 280-360ms，沿用手势进度与抬手速度），
                // 避免生硬 220ms 线性跳帧。
                state.expandTop()
                expandAnim.animateTo(
                    1f,
                    spring(dampingRatio = 0.72f, stiffness = 220f),
                    initialVelocity = releaseVelocity,
                )
            } else {
                expandAnim.animateTo(
                    0f,
                    spring(dampingRatio = 0.62f, stiffness = 300f),
                    initialVelocity = releaseVelocity,
                )
            }
        }
        // 单次抬手打点：不在每个 move 上刷屏。
        EgPopupDeckDebug.emit("handle-release", "p=$start v=$releaseVelocity c=$committed")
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
        val preview = if (dir < 0) state.nextPreviewCard else state.previousPreviewCard
        edgeHolder.hasTarget = preview != null
        // 目标来源：右滑拉回栈内后卡 = 原地深度抬升；其余（forward / closed 历史恢复）= 深度出现过渡。
        edgeHolder.targetKind = when {
            preview == null -> EdgeTargetKind.NONE
            dir > 0 && state.cards.any { it.id == preview.id } -> EdgeTargetKind.STACK_PREVIOUS
            else -> EdgeTargetKind.HISTORY_RESTORE
        }
        edgeHolder.direction = dir
        edgeHolder.dragPx = 0f
        edgeHolder.active = true
        edgeHolder.settling = true
    }
    router.onEdgeDrag = { traveled, _ -> edgeHolder.dragPx = traveled.coerceAtLeast(0f) }
    router.onEdgeRelease = { traveled, dir, committed, velocityX ->
        edgeHolder.active = false
        edgeHolder.releaseVelocityXPx = velocityX
        edgeJob?.cancel()
        edgeJob = null
        val generation = edgeGeneration
        val canNav = edgeHolder.hasTarget
        // 抬手已承诺提交时立刻把工具栏切到目标卡 / 目标张数；状态提交本身仍在弹簧到位瞬间执行，
        // 避免 0.5~0.8s 的提交动画期间顶卡已经换面、工具栏还停在旧状态。
        val committedPreview = if (dir < 0) state.nextPreviewCard else state.previousPreviewCard
        pendingEdgeUi = if (committed && canNav && committedPreview != null) {
            val addsCard = dir < 0 || state.closedCount > 0
            EdgePendingUi(
                card = committedPreview,
                total = state.count + if (addsCard) 1 else -1,
            )
        } else {
            null
        }
        edgeJob = scope.launch {
            edgeHolder.settle.snapTo(traveled)
            if (committed && canNav) {
                // 提交：速度感知弹簧平滑滑到完整屏宽（高阻尼、较高刚度，保留抬手初速度），
                // 到位瞬间再切换状态；目标卡在 0 位与新顶卡在 0 位同帧衔接，旧顶卡已在屏外不再重播退场。
                edgeHolder.settle.animateTo(
                    EgEdgeDrawPose.commitTravel(hostWidthPx),
                    spring(dampingRatio = 0.88f, stiffness = 460f),
                    initialVelocity = velocityX,
                )
                if (generation == edgeGeneration) {
                    if (dir < 0) state.goNext() else state.goPrevious()
                    pendingEdgeUi = null
                }
                edgeHolder.settle.snapTo(0f)
            } else {
                // 取消：速度感知弹性回位；边界无目标时阻尼更低，回弹更软。
                edgeHolder.settle.animateTo(
                    0f,
                    spring(dampingRatio = if (canNav) 0.6f else 0.38f, stiffness = 280f),
                    initialVelocity = velocityX,
                )
            }
            if (generation == edgeGeneration) {
                edgeHolder.dragPx = 0f
                edgeHolder.direction = 0
                edgeHolder.hasTarget = false
                edgeHolder.settling = false
                edgeHolder.targetKind = EdgeTargetKind.NONE
                edgeHolder.releaseVelocityXPx = 0f
                pendingEdgeUi = null
            }
        }
    }

    // 预览 / 遮罩冻结只在会话认领 / 抬手两个翻牌点读取；每帧跟手值在下方 graphicsLayer lambda 内读取。
    val edgeHasTarget = edgeHolder.settling && edgeHolder.hasTarget

    val toHostRect: (LayoutCoordinates) -> EgDeckRect? = { coords ->
        // 回调到达时节点可能已经 detach（页面切换 / 离屏回收），此时 LayoutCoordinates 不可再查询坐标。
        if (!coords.isAttached) {
            null
        } else {
            val p = coords.positionInRoot()
            EgDeckRect(p.x, p.y, coords.size.width.toFloat(), coords.size.height.toFloat())
        }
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
                    val velocity = tracker.calculateVelocity()
                    router.up(currentId.value, velocity.y, geom, cfg, velocityXPx = velocity.x)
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
                    if (coords.isAttached) {
                        val origin = coords.positionInRoot()
                        if (hostOrigin != origin) hostOrigin = origin
                    }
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
            // 手势期间保持同一层模糊遮罩，不再临时切换成浅渐变：避免拖动 / 展开瞬间底层页面变亮透出，
            // 也避免松手后遮罩恢复造成二次闪变。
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
                    // 横滑背景视差改挂在“非顶卡 / 非目标卡”的卡片层上，不能再平移整个牌堆容器，
                    // 否则即将被扶正的栈内后卡也会被带偏，造成偏移、裁边和提交时跳回居中。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .padding(start = 14.dp, end = 14.dp, top = 112.dp, bottom = 72.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 渲染集合 = cards + leaving；按 id 去重兜底（不变量下二者不重叠），杜绝重复 key / 重复绘制。
                        val leavingIds = state.leavingRecords.map { it.card.id }.toSet()
                        val renderById = LinkedHashMap<Long, EgPopupCard>()
                        state.leavingRecords.forEach { renderById[it.card.id] = it.card }
                        state.cards.forEach { renderById[it.id] = it }
                        // 预览目标：历史恢复卡不在栈层重复绘制（预览层单独画）；栈内后卡留在栈层原地抬升。
                        val edgePreview = if (edgeHasTarget) {
                            if (edgeHolder.direction < 0) state.nextPreviewCard else state.previousPreviewCard
                        } else null
                        val edgeTargetId = edgePreview?.id
                        val edgeKind = edgeHolder.targetKind
                        val renderCards = renderById.values.toList()
                        renderCards.forEach { card ->
                            if (edgeTargetId != null && card.id == edgeTargetId && edgeKind == EdgeTargetKind.HISTORY_RESTORE) {
                                return@forEach
                            }
                            key(card.id) {
                                val liveIndex = state.cards.indexOf(card)
                                val isLeaving = liveIndex < 0 && card.id in leavingIds
                                val depth = if (isLeaving) 0 else (state.cards.lastIndex - liveIndex).coerceAtLeast(0)
                                val isTop = !isLeaving && liveIndex == state.cards.lastIndex
                                val edgeIsTarget = edgeTargetId != null &&
                                    card.id == edgeTargetId &&
                                    edgeKind == EdgeTargetKind.STACK_PREVIOUS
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
                                    edgeHolder = edgeHolder,
                                    edgeMaxOverscrollPx = edgeMaxOverscrollPx,
                                    hostWidthPx = hostWidthPx,
                                    edgeIsTarget = edgeIsTarget,
                                    edgeTargetKind = edgeKind,
                                )
                            }
                        }
                    }

                    // 历史恢复目标卡预览（zIndex 90，低于工具条 110）：栈内后卡已在栈层原地抬升，不在此重复绘制。
                    // 子树只在会话认领 / 动画结束两个翻牌点组合；每帧缩放 / 透明 / 侧移由下方 layer lambda 驱动。
                    if (edgeHasTarget && edgeHolder.targetKind == EdgeTargetKind.HISTORY_RESTORE) {
                        val preview = if (edgeHolder.direction < 0) state.nextPreviewCard else state.previousPreviewCard
                        // 仍在退场旁路的卡已在栈层绘制，预览层跳过，避免同卡双绘叠影。
                        if (preview != null && !state.isLeaving(preview.id)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(90f)
                                    .graphicsLayer {
                                        val p = edgeHolder.progress(hostWidthPx)
                                        translationX = EgEdgeDrawPose.historyX(p, edgeHolder.direction, hostWidthPx)
                                        translationY = EgEdgeDrawPose.historyY(p, hostHeightPx)
                                        alpha = EgEdgeDrawPose.historyAlpha(p)
                                        val s = EgEdgeDrawPose.historyScale(p)
                                        scaleX = s
                                        scaleY = s
                                        rotationZ = EgEdgeDrawPose.historyRotation(p, edgeHolder.direction)
                                    }
                                    .padding(start = 14.dp, end = 14.dp, top = 112.dp, bottom = 72.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                EgPopupCardSurface(
                                    card = preview,
                                    interactive = false,
                                    onCancel = {},
                                    onConfirm = {},
                                )
                            }
                        }
                    }

                    val toolbarLocked = pendingEdgeUi != null || expansionVisible
                    DeckToolbar(
                        topCard = pendingEdgeUi?.card ?: state.topCard,
                        total = pendingEdgeUi?.total ?: state.cards.size,
                        strings = strings,
                        onAddCard = state.addCardAction,
                        onCloseTop = { state.dismissTop() },
                        onCloseAll = { state.clear() },
                        actionsEnabled = !toolbarLocked,
                        suppressDisabledTint = toolbarLocked,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .zIndex(110f)
                            .graphicsLayer {
                                // 展开一开始工具条就平滑退场，收起时随进度恢复；避免被放大层半透明盖出残影。
                                alpha = EgPopupExpandScale.stackToolbarAlpha(expandProgress())
                            }
                            .onGloballyPositioned { coords -> toHostRect(coords)?.let { toolbarRect = it } },
                    )
                }
            }

            // 放大层：同一张卡片连续等比放大到铺满宿主平面；展开后可滚动正文，返回键收起回牌堆。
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
                    interactive = interactive,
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
    topCard: EgPopupCard?,
    total: Int,
    strings: EgPopupDeckStrings,
    onAddCard: (() -> Unit)?,
    onCloseTop: () -> Unit,
    onCloseAll: () -> Unit,
    actionsEnabled: Boolean = true,
    suppressDisabledTint: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val closeEnabled = actionsEnabled && total > 0
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = strings.countLabel(topCard?.badge, topCard?.title, total),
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
                    enabled = actionsEnabled,
                    suppressDisabledTint = suppressDisabledTint,
                )
            }
            DeckToolbarButton(
                text = strings.closeTop,
                primary = false,
                enabled = closeEnabled,
                onClick = onCloseTop,
                suppressDisabledTint = suppressDisabledTint,
            )
            DeckToolbarButton(
                text = strings.closeAll,
                primary = false,
                enabled = closeEnabled,
                onClick = onCloseAll,
                suppressDisabledTint = suppressDisabledTint,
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
    suppressDisabledTint: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val baseColors = if (primary) {
        ButtonDefaults.textButtonColorsPrimary()
    } else {
        ButtonDefaults.textButtonColors(
            color = colors.secondaryContainer,
            textColor = colors.onSecondaryContainer,
        )
    }
    // 过渡期锁定按钮交互时保持启用态配色，只禁用点击，避免整条工具栏突然发灰。
    val buttonColors = if (suppressDisabledTint) {
        baseColors.copy(
            disabledColor = baseColors.color,
            disabledTextColor = baseColors.textColor,
        )
    } else {
        baseColors
    }
    TextButton(
        text = text,
        onClick = onClick,
        modifier = Modifier.height(36.dp),
        enabled = enabled,
        minHeight = 36.dp,
        minWidth = 0.dp,
        cornerRadius = 18.dp,
        colors = buttonColors,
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
    toHostRect: (LayoutCoordinates) -> EgDeckRect?,
    onCardGeometry: (EgDeckRect) -> Unit,
    onHandleGeometry: (EgDeckRect) -> Unit,
    edgeHolder: EdgeDragHolder,
    edgeMaxOverscrollPx: Float,
    hostWidthPx: Float,
    edgeIsTarget: Boolean = false,
    edgeTargetKind: EdgeTargetKind = EdgeTargetKind.NONE,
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
    // 边缘切卡提交后扶正的新顶卡：深度姿态直接就位，不再从旧深度缩放 / 位移弹一下。
    val direct = card.settledDirect && !exiting

    val depthScaleTarget = if (exiting) 0.88f else (1f - clampedDepth * 0.065f)
    val depthOffsetTarget = if (exiting) 0.dp else (clampedDepth * 24).dp
    val depthOffsetXTarget = if (exiting) 0.dp else if (depth % 2 == 0) (-clampedDepth * 5).dp else (clampedDepth * 5).dp
    val depthDimTarget = if (exiting) 0.25f else (1f - clampedDepth * 0.12f).coerceAtLeast(0.48f)
    val depthShadowTarget = if (exiting) 4.dp else (26 - clampedDepth * 5).coerceAtLeast(8).dp
    val depthRotationTarget = when {
        exiting -> 0f
        isTop -> 0f
        depth % 2 == 0 -> -1.7f * clampedDepth
        else -> 1.7f * clampedDepth
    }

    val depthScale = if (direct) depthScaleTarget else animateFloatAsState(
        targetValue = depthScaleTarget, animationSpec = sinkSpec, label = "egui-card-depth-scale",
    ).value
    val depthOffset = if (direct) depthOffsetTarget else animateDpAsState(
        targetValue = depthOffsetTarget,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 240f),
        label = "egui-card-depth-offset",
    ).value
    val depthOffsetX = if (direct) depthOffsetXTarget else animateDpAsState(
        targetValue = depthOffsetXTarget,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 240f),
        label = "egui-card-depth-x",
    ).value
    val depthDim = if (direct) depthDimTarget else animateFloatAsState(
        targetValue = depthDimTarget,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "egui-card-depth-dim",
    ).value
    val depthShadow = if (direct) depthShadowTarget else animateDpAsState(
        targetValue = depthShadowTarget,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "egui-card-depth-shadow",
    ).value
    val depthRotation = if (direct) depthRotationTarget else animateFloatAsState(
        targetValue = depthRotationTarget, animationSpec = sinkSpec, label = "egui-card-depth-rotation",
    ).value

    // 恢复卡直接就位：不走进场弹簧 / 位移，避免从 0 透明度或缩放下淡入闪烁。
    val enterProgress = if (card.restored) 1f else animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 300f),
        label = "egui-card-enter",
    ).value
    val alpha by animateFloatAsState(
        targetValue = when {
            exiting -> 0f
            // 恢复 / 边缘扶正的卡必须直接就位为不透明：不能从 0 再淡入，否则提交瞬间旧顶卡会先闪回、
            // 随后与新卡透明叠化形成双曝幽灵。
            card.restored -> 1f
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

    // 侧向滑出位移仅在退场旁路生效；屏外退场副本保持屏外零透明度，不重播侧滑退场。
    val sideExitX = when {
        exiting && card.parkedOffscreen -> card.exitToSide * cardWidthPx * 1.15f
        exiting && card.exitToSide != 0 -> animateFloatAsState(
            targetValue = card.exitToSide * cardWidthPx * 0.55f,
            animationSpec = tween(EgTokens.POPUP_EXIT_MS),
            label = "egui-card-side-exit",
        ).value
        else -> 0f
    }

    // 栈内后卡目标：静态卡色统一取基础 surfaceContainer，深度压暗 / 抬升压暗都由 draw-phase 的
    // 整卡叠层连续驱动（覆盖文字与按钮），p=0 与后台深度卡严格同值，认领瞬间不会突然变亮 / 变暗。
    val isEdgeTarget = edgeIsTarget && edgeTargetKind == EdgeTargetKind.STACK_PREVIOUS
    val targetCardColor = colors.surfaceContainer
    val targetElevation = if (isEdgeTarget) 0.dp else depthShadow
    val targetTintAlpha: (() -> Float)? = when {
        isEdgeTarget -> {
            { EgEdgeDrawPose.targetTintAlpha(edgeHolder.progress(hostWidthPx), depth) }
        }
        !isLeaving && clampedDepth > 0 -> {
            { (1f - depthDim) * EgEdgeDrawPose.DepthTintStrength }
        }
        else -> null
    }
    val targetShadowPx: (() -> Float)? = if (isEdgeTarget) {
        { with(density) { EgEdgeDrawPose.targetShadow(edgeHolder.progress(hostWidthPx), depth).dp.toPx() } }
    } else null

    EgPopupCardSurface(
        card = card,
        interactive = true,
        onCancel = {
            card.onCancel()
            state.dismissCard(card.id)
        },
        onConfirm = {
            card.onConfirm()
            state.dismissCard(card.id)
        },
        cardColor = targetCardColor,
        elevation = targetElevation,
        toHostRect = toHostRect,
        onHandleGeometry = onHandleGeometry,
        tintAlpha = targetTintAlpha,
        shadowElevationPx = targetShadowPx,
        modifier = Modifier
            .onGloballyPositioned { coords ->
                cardWidthPx = coords.size.width.toFloat()
                cardHeightPx = coords.size.height.toFloat().coerceAtLeast(1f)
                toHostRect(coords)?.let(onCardGeometry)
            }
            .zIndex(
                when {
                    isLeaving -> 120f
                    isTop -> 100f
                    else -> (50f - depth).coerceAtLeast(1f)
                },
            )
            .graphicsLayer {
                // 横滑跟手姿态全部在 draw phase 读取：pointer move 只失效本图层，不重组卡片列表。
                val isEdgeTop = isTop && edgeHolder.settling && edgeHolder.direction != 0
                val signed = edgeHolder.signedPx()
                val p = edgeHolder.progress(hostWidthPx)
                val topOffsetX = EgEdgeDrawPose.topOffsetX(signed, edgeHolder.hasTarget, edgeMaxOverscrollPx)
                val edgeX = when {
                    isEdgeTop -> topOffsetX
                    isEdgeTarget -> with(density) {
                        EgEdgeDrawPose.targetX(p, depth, edgeHolder.direction).dp.toPx()
                    }
                    else -> with(density) { depthOffsetX.toPx() } +
                        EgEdgeDrawPose.backgroundOffsetX(topOffsetX, edgeHolder.hasTarget, edgeMaxOverscrollPx)
                }
                val edgeY = when {
                    isEdgeTop -> with(density) { EgEdgeDrawPose.topY(p).dp.toPx() }
                    isEdgeTarget -> with(density) { EgEdgeDrawPose.targetY(p, depth).dp.toPx() }
                    else -> with(density) { depthOffset.toPx() }
                }
                val edgeScale = when {
                    isEdgeTop -> EgEdgeDrawPose.topScale(p)
                    isEdgeTarget -> EgEdgeDrawPose.targetScale(p, depth)
                    else -> depthScale
                }
                val edgeRotation = when {
                    isEdgeTop -> EgEdgeDrawPose.topRotation(p, edgeHolder.direction)
                    isEdgeTarget -> EgEdgeDrawPose.targetRotation(p, depth)
                    else -> if (isTop) 0f else depthRotation
                }
                translationX = edgeX + enterTranslationX + sideExitX
                translationY = edgeY + enterTranslationY + upOffsetPx
                rotationZ = edgeRotation
                scaleX = edgeScale * enterScale
                scaleY = edgeScale * enterScale
                // 整卡 layer alpha 只服务于真正的退场动画；后台压暗走卡面颜色混合，不再让整卡透出背景。
                this.alpha = alpha * (1f - upFadeFraction * 0.7f)
            },
    )
}

/**
 * 牌堆卡片共享表面：栈层顶卡 / 后台卡 / 边缘预览卡复用同一套 Miuix Card、圆角、阴影、
 * 宽度 / 高度约束、顶部横条与正文排版，避免两套卡面视觉不一致。
 */
@Composable
private fun EgPopupCardSurface(
    card: EgPopupCard,
    interactive: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    cardColor: Color = MiuixTheme.colorScheme.surfaceContainer,
    elevation: Dp = 26.dp,
    toHostRect: ((LayoutCoordinates) -> EgDeckRect?)? = null,
    onHandleGeometry: ((EgDeckRect) -> Unit)? = null,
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
    Card(
        modifier = modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 420.dp)
            .heightIn(max = 590.dp)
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
            // 顶部小横条：只负责上拉展开。触控区按最小触控目标放大，视觉横条居中。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(EgExpandGesture.HandleTouchHeight)
                    .onGloballyPositioned { coords ->
                        val rect = toHostRect?.invoke(coords) ?: return@onGloballyPositioned
                        onHandleGeometry?.invoke(rect)
                    },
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
                onCancel = onCancel,
                onConfirm = onConfirm,
                interactive = interactive,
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
                text = card.cancelText,
                onClick = onCancel,
                enabled = interactive,
                modifier = Modifier.weight(1f).height(EgTokens.PopupButtonHeight),
                cornerRadius = 24.dp,
                colors = cancelColors,
            )
            TextButton(
                text = card.confirmText,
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
 * 展开层：外层框架随进度严格等比放大（scaleX == scaleY、中心插值、圆角收 0、不透明
 * `surfaceContainer`）；全屏背景铺在缩放外框之下，避免背景色洗掉仍在显示的缩放内容。
 * 缩放态旧卡内容与正常字号的全屏自适应内容在 [EgPopupExpandScale.FadeStart,
 * EgPopupExpandScale.ScaledFadeEnd] 以互补 alpha 交接：任意进度下可见内容总和恒为 1，
 * 既有连续放大的旧内容，也避免长时间双字叠影 / 空屏平台。自适应层不乘 `pose.scale`，字号恒为
 * Miuix 主题正常字号；展开态不提供收起按钮，返回键由宿主 `handleBack` 先收起回牌堆。
 */
@Composable
private fun EgPopupExpandLayer(
    card: EgPopupCard,
    cardRect: EgDeckRect,
    hostWidthPx: Float,
    hostHeightPx: Float,
    progress: () -> Float,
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
        // 全屏自适应背景放在缩放外框之下：先把屏幕铺成同一 surfaceContainer，再由不透明的缩放外框自然盖住，
        // 不能画在外框之上（否则会用背景色把仍在显示的缩放态内容洗掉，重新制造半透明空窗）。
        // 背景延伸到状态栏 / 导航栏之下；圆角随进度收到 0。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress().coerceIn(0f, 1f)
                    alpha = EgPopupExpandScale.adaptiveBackgroundAlpha(p)
                    val cornerVisualPx = cornerBasePx * (1f - p)
                    val cornerVisualDp = with(density) { cornerVisualPx.coerceAtLeast(0f).toDp() }
                    shape = RoundedCornerShape(cornerVisualDp)
                    clip = true
                }
                .background(colors.surfaceContainer),
        )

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
            // 缩放态内容：与栈层顶卡同构（44dp 横条 + 卡内容），随框架等比放大，淡变区间内淡出；
            // 顶部横条随旧内容一起自然融入，到全屏时不再可见。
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

        // 全屏自适应内容：正常字号、安全留白、正文 weight(1f) 滚动、底部按钮固定；不参与框架缩放。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress().coerceIn(0f, 1f)
                    alpha = EgPopupExpandScale.adaptiveContentAlpha(p)
                    translationY = EgPopupExpandScale.adaptiveContentTranslateY(p, hostHeightPx)
                    val s = EgPopupExpandScale.adaptiveContentScale(p)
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
    }
}

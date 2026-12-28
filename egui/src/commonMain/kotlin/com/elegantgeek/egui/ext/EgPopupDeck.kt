// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 弹出式卡片（牌堆）—— Compose + Miuix 版。

package com.elegantgeek.egui.ext

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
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
    /** 正在播放退出动画（关闭）。 */
    var closing by mutableStateOf(false)
        internal set
    /** 进入方向：0 = 默认从下方弹入，-1 = 从左侧拉回，+1 = 从右侧滑入。 */
    var enterFrom by mutableStateOf(0)
        internal set
    /** 退出方向：+1 = 向右侧滑出（兼容字段），0 = 普通退出。 */
    var exitToSide by mutableStateOf(0)
        internal set
    /** 最近一次是否由历史恢复：恢复卡直接以不透明 / 就位位移出现，不再走 0→1 淡入。 */
    internal var restored by mutableStateOf(false)

    /**
     * 边缘切卡提交 / 历史恢复扶正的一次性直就位标记（`settledDirect`）：
     * **仅在该卡仍处于顶位期间有效**——被新卡压顶、被恢复卡盖住或进入退场旁路都会立即清除；
     * 之后经普通路径（关闭上卡浮回、栈内变化）重新成为顶卡时不得跳过深度浮回动画，否则会直接吸附跳帧。
     */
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

/** 当前活跃牌堆内左右边缘切换卡片的结果。 */
enum class EgPopupNavResult {
    /** 没有可切换的卡片，触发边界 overscroll 回弹。 */
    BOUNDARY,

    /** 正常循环切到下一张 / 上一张（活跃牌堆内循环移动）。 */
    MOVED,

    /** 兼容保留（旧版从关闭历史恢复卡片）；当前 goPrevious 不会返回该值，关闭即永久移出。 */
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

    /** 该方向是否存在可切换目标；认领时快照，动画期间状态尚未切换也能保持目标抬升姿态。 */
    var hasTarget by mutableStateOf(false)
        internal set

    /** 会话是否仍存活：认领后至松手提交 / 取消动画全部结束前保持 true，目标卡据此保留组合。 */
    var settling by mutableStateOf(false)
        internal set

    /** 沿语义方向投影的行程（非负 px），拖动期由手指驱动。 */
    var dragPx by mutableFloatStateOf(0f)
        internal set

    /** 目标来源类型：栈内后卡原地抬升 / 覆盖拉回预览出现过渡。 */
    var targetKind by mutableStateOf(EgEdgeTargetKind.NONE)
        internal set

    /** 抬手时 x 轴速度（px/s，带符号），提交 / 取消弹簧初速度。 */
    var releaseVelocityXPx by mutableFloatStateOf(0f)
        internal set

    /** 松手回弹 / 滑出过渡动画值；拖动期由手指行程接管。 */
    val settle = Animatable(0f)

    /** 松手后动画协程是否已把 settle 同步到抬手行程；同步前继续读 dragPx，避免松手首帧闪回 0。 */
    var settleStarted by mutableStateOf(false)
        internal set

    /** 带符号行程：拖动期 / 松手首帧读手指行程，回弹 / 过渡读 settle 动画值。 */
    fun signedPx(): Float = when {
        active -> dragPx
        settling && !settleStarted -> dragPx
        else -> settle.value
    } * direction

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
 * 横条交互的 draw-phase 容器：整卡跟手上移 / 轻触与取消 Q 弹回位 / 提交后无缝等比放大。
 *
 * `active` 只在认领 / 抬手两个翻牌点切换（粗粒度重组）；`liftPx` 跟随每个 pointer move，
 * 只在 `graphicsLayer {}` 中读取，避免拖动每帧重组 Host / 卡片列表 / 模糊子树。
 * 展开动画 [anim] 只在提交后驱动缩放层；[liftAnim] 负责轻触 / 未达阈值时的整卡 Q 弹回位。
 */
internal class ExpandHolder {
    /** 当前是否处于横条拖动会话（认领后至抬手结束）。 */
    var active by mutableStateOf(false)
        internal set

    /** 拖动期整卡向上位移（px，非负，正值向上）：跟随手指，向下拖动为 0。 */
    var liftPx by mutableFloatStateOf(0f)
        internal set

    /** 轻触 / 取消回弹阶段的整卡向上位移（px，正值向上，弹簧过冲时可短暂为负）。 */
    val liftAnim = Animatable(0f)

    /** 松手后动画协程是否尚未接管 lift：先读 releaseLift，避免松手首帧整卡闪回 0。 */
    var liftStarted: Boolean = false
    var releaseLift: Float = 0f

    /** 松手后的缩放展开动画值（0..1）：拖动期与回弹期恒为 0，仅提交后平滑放大到 1。 */
    val anim = Animatable(0f)

    /** 提交瞬间整卡已有的向上抬升 / 轻微放大：展开层 p=0 精确继承，随进度平滑收敛，避免松手跳回原位。 */
    var expandStartLift: Float = 0f
    var expandStartScale: Float = 1f

    /** 是否由拖动提交展开：为 true 时全屏内容在扩大中的卡片窗口内提前渐显，与旧内容交叉过渡不空屏。 */
    var expandFromDrag: Boolean = false

    /** 放大铺满后页面内容的独立渐显进度（0..1），不与缩放进度混用。 */
    val reveal = Animatable(0f)

    /** reveal 动画已经接管且页面内容可显示；收起 / 新拖动时立即置 false，防止读到上一次残留的 reveal 值。 */
    var revealActive by mutableStateOf(false)
        internal set

    /** 松手后动画协程是否尚未接管（松手首帧先读 releaseStart，避免闪回 0 或预览层消失一帧）。 */
    var releasing by mutableStateOf(false)
        internal set
    var releaseStart: Float = 0f
    var releaseStarted: Boolean = false

    /** 当前松手动画的目标：true = 提交展开（anim → 1），false = 回弹回牌堆（lift → 0）。 */
    var expandTarget: Boolean = false
}

/**
 * 展开层与状态机之间的同步交接桥（0.6.8）。
 *
 * 背景：`expanded` 是状态机字段，而展开层是否挂载、收起动画何时启动由宿主维护。
 * 若宿主只在 `LaunchedEffect(state.expanded)` 里响应（上一版做法），返回键把 `expanded` 置 false 后、
 * effect 尚未来得及把 `releasing` 置 true 的那一帧重组就会把展开层直接卸载 → 露出牌堆「闪一下」；
 * 展开窗口里 Cancel / Confirm 直接 `dismissCard` 也会让全屏窗口一帧跳成牌堆里的小卡片。
 *
 * 协议：状态机在 `expanded` 翻转的**同一调用栈**里先回调本桥，宿主据此先把展开层置于正确的挂载 / 动画状态，
 * 状态机再翻转字段；同一帧重组时展开层保持连续挂载。
 */
interface EgExpandBridge {
    /**
     * `expanded` 即将由 false → true：宿主确保展开层已挂载；若当前不在拖动提交会话中（程序化展开），
     * 直接就位到满屏并渐显页面内容。
     */
    fun onExpandRequested(cardId: Long)

    /**
     * `expanded` 即将由 true → false（返回键收起 / 入栈新卡等）：宿主**保持展开层挂载**并启动收起动画，
     * 直到弹簧回到 0 才卸载。返回 true 表示宿主已接管收起（状态机保留展开卡标记供收起内容使用）；
     * false 表示当前没有挂载的展开层（无宿主 / 测试环境），状态机直接清掉展开卡标记。
     */
    fun onCollapseRequested(): Boolean

    /**
     * 展开态下展开卡被关闭（展开窗口 Cancel / Confirm / 返回键关顶卡）：宿主把展开层连续收回到卡片位，
     * 收回到位后再调用 [EgPopupDeckState.dismissCard] 走正常退场动画。返回 true 表示已接管（状态机延后真正退场）；
     * false 表示未挂载（无宿主 / 测试环境），状态机立即退场。
     */
    fun onExpandedDismissRequested(cardId: Long): Boolean

    /** 展开被强制中止（[EgPopupDeckState.clear] / [EgPopupDeckState.clearImmediately]）：宿主取消动画、复位进度并立刻卸载展开层。 */
    fun onExpansionAborted()
}

/**
 * 展开层挂载连续性状态机（0.6.8，纯逻辑，无 Compose UI 依赖）。
 *
 * 不变量：**展开层一旦挂载，只会在以下三种「已回到牌堆 / 已明确结束」的时刻卸载**：
 * 1. 松手回弹动画回到 0（[onDragCancelled]）；2. 收起动画回到 0（[onCollapseFinished]）；3. 强制中止（[abort]）。
 * 收起请求（[onCollapse] / [onDismissExpanded]）本身绝不卸载——这正是 `expanded` 翻 false 那一帧不再闪的关键。
 *
 * 宿主按如下顺序驱动：
 * - 横条提交展开 / 程序化展开 → [onExpanded]（提交前拖动 / 轻触回弹不挂载展开层，由顶卡在栈层跟手位移）；
 * - 拖动提交 / 程序化展开 → 状态机经 [EgExpandBridge.onExpandRequested] → [onExpanded]；
 * - 收起 → 状态机经 [EgExpandBridge.onCollapseRequested] → [onCollapse] → 弹簧回 0 后 [onCollapseFinished]；
 * - 展开卡关闭 → [EgExpandBridge.onExpandedDismissRequested] → [onDismissExpanded] → 弹簧回 0 后
 *   [onCollapseFinished] 返回待退场卡 id；
 * - 新会话抢占 / 清空 → [abort] / [onDragCancelled]。
 */
class EgExpandLayerController {
    // 快照状态支撑：宿主在 composition 读取 mounted / collapsing，变化时触发同帧重组。
    private var mountedState by mutableStateOf(false)
    private var collapsingState by mutableStateOf(false)
    private var pendingDismissState by mutableStateOf<Long?>(null)

    /** 展开层是否保持挂载（宿主据此决定是否组合 [EgPopupDeckHost] 内的展开层及是否拦截下层输入）。 */
    val mounted: Boolean get() = mountedState

    /** 当前是否处于「向回收起」动画（全屏页面内容按进度平滑淡出，而不是直接归零）。 */
    val collapsing: Boolean get() = collapsingState

    /** 收起到位后需要退场的卡片 id（展开窗口 Cancel / Confirm 触发）；普通收起为 null。 */
    val pendingDismissId: Long? get() = pendingDismissState

    /** 横条上拉认领（拖动展开开始）：立即挂载展开层，清掉上一轮可能残留的收起 / 退场待办。 */
    fun onDragStart() {
        mountedState = true
        collapsingState = false
        pendingDismissState = null
    }

    /**
     * 状态机 `expanded` 变为 true：确保展开层已挂载并退出收起态。
     * @return true 表示本次之前展开层未挂载（程序化冷展开），宿主需直接就位到满屏并渐显页面内容。
     */
    fun onExpanded(): Boolean {
        val cold = !mountedState
        mountedState = true
        collapsingState = false
        pendingDismissState = null
        return cold
    }

    /**
     * 状态机 `expanded` 变为 false（收起回牌堆）：**保持挂载**并进入收起态。
     * @return false 表示当前未挂载（无展开层可收），宿主无需播收起动画。
     */
    fun onCollapse(): Boolean {
        if (!mountedState) return false
        collapsingState = true
        return true
    }

    /**
     * 展开卡被关闭：挂载中则保持挂载、进入收起态并记下退场卡；未挂载返回 false（状态机直接退场）。
     */
    fun onDismissExpanded(cardId: Long): Boolean {
        if (!mountedState) return false
        collapsingState = true
        pendingDismissState = cardId
        return true
    }

    /**
     * 收起 / 回弹弹簧回到 0：卸载展开层，返回待退场卡 id（若有，宿主此时再调 `dismissCard`）。
     * 收起途中的普通 [onCollapse] 不吞掉已登记的待退场卡；只有新的拖动 / 展开会话（[onDragStart] / [onExpanded]）或 [abort] 才清空待办。
     */
    fun onCollapseFinished(): Long? {
        val dismissId = pendingDismissState
        pendingDismissState = null
        collapsingState = false
        mountedState = false
        return dismissId
    }

    /** 强制中止（clear / 新会话抢占）：立即卸载并清空待办。 */
    fun abort() {
        mountedState = false
        collapsingState = false
        pendingDismissState = null
    }
}

/**
 * 弹出卡片牌堆状态。
 *
 * 维护三组记录：
 * - `cards`：当前活跃牌堆（底 → 顶）循环队列，横滑只在其中循环切换（>1 张时右滑顶卡沉底、左滑底卡升顶）；
 * - `closed`：已关闭卡片的只读记录（上滑关闭 / dismiss / 返回键 / 按钮关闭均永久移出牌堆，不参与导航、循环与恢复）；
 * - `forward`：旧版暂存兼容字段（恒为空，不参与切卡）。
 */
@Stable
class EgPopupDeckState {
    private val _cards = mutableStateListOf<EgPopupCard>()
    private val _leaving = mutableStateListOf<LeaveRecord>()
    private val _closed = mutableStateListOf<EgPopupCard>()
    private val _forward = mutableStateListOf<EgPopupCard>()

    /** 退场记录代次令牌，每次进入退场旁路单调递增。 */
    private var leaveToken = 0L

    /** 当前仍在牌堆中的卡片（底 → 顶，不包含正在退场的历史卡片）。返回当前快照，避免外部持有可变列表。 */
    val cards: List<EgPopupCard> get() = _cards.toList()
    val count: Int get() = _cards.size
    val isShowing: Boolean get() = !hidden && (_cards.isNotEmpty() || _leaving.isNotEmpty())
    /** 当前最上层卡片。 */
    val topCard: EgPopupCard? get() = _cards.lastOrNull()
    val closedCount: Int get() = _closed.size
    val forwardCount: Int get() = _forward.size
    val canGoNext: Boolean get() = _cards.size > 1
    val canGoPrevious: Boolean get() = _cards.size > 1

    /**
     * 正在播放退场动画的卡片（关闭中的卡），供宿主继续绘制。
     * 自绘宿主低层接线 / 诊断辅助：常规宿主不直接调用（Host 内部已接线）。返回当前快照。
     */
    val leavingCards: List<EgPopupCard> get() = _leaving.map { it.card }

    /** 已关闭卡片的只读记录（仅诊断日志用，不参与导航 / 恢复；关闭即永久移出）。返回当前快照。 */
    val closedCards: List<EgPopupCard> get() = _closed.toList()

    /** 旧版前方暂存只读 API（兼容保留，恒为空；循环切换不再使用）。返回当前快照。 */
    val forwardCards: List<EgPopupCard> get() = _forward.toList()

    /** 退场旁路记录（卡片 + 代次 token），宿主计时器据此绑定代次。 */
    internal val leavingRecords: List<LeaveRecord> get() = _leaving

    /**
     * 该卡当前是否处于退场旁路。
     * 自绘宿主低层接线 / 诊断辅助：常规宿主不直接调用（Host 内部已接线）。
     */
    fun isLeaving(id: Long): Boolean = _leaving.any { it.card.id == id }

    /**
     * 该卡退场记录的代次 token；不在退场旁路时返回 null。
     * 自绘宿主低层接线 / 诊断辅助：常规宿主不直接调用（Host 内部已接线）。
     */
    fun leavingTokenFor(id: Long): Long? = _leaving.firstOrNull { it.card.id == id }?.token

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

    /** 顶部小横条提交上拉后是否处于完整窗口态。 */
    var expanded by mutableStateOf(false)
        private set
    val isExpanded: Boolean get() = expanded

    /**
     * 完整窗口展开层是否正在显示或处于过渡期：拖动展开、松手展开动画、展开态保持、收起回牌堆动画全程为 true，
     * 彻底回到牌堆后才恢复 false。由 [EgPopupDeckHost] 与展开层可见性同步；
     * 宿主可据此隐藏只应在「悬浮牌堆 / 未铺满界面」出现的浮层（例如宿主的同层底部导航栏）。
     */
    var isExpansionActive by mutableStateOf(false)
        internal set
    private var expandedCardId: Long? by mutableStateOf(null)

    /** 当前展开 / 已提交展开的卡片（收起动画期间仍可取得同一张卡）。 */
    val expandedCard: EgPopupCard?
        get() = expandedCardId?.let { id ->
            _cards.firstOrNull { it.id == id }
                ?: _leaving.firstOrNull { it.card.id == id }?.card
        } ?: _cards.lastOrNull()

    /** 返回键是否应由牌堆消费：隐藏态不消费；展开态先收起，普通态只关闭最上层一张。 */
    val canHandleBack: Boolean get() = !hidden && (expanded || _cards.isNotEmpty())

    private var nextId = 1L

    // ---- 展开层交接桥（0.6.8）----

    /** 展开层交接桥：由 [EgPopupDeckHost] 在 composition 期间注册（测试可注入假实现验证同步交接顺序）。 */
    private var expandBridge: EgExpandBridge? = null

    /** 注册 / 注销展开层交接桥；null 表示无宿主（纯状态机 / 测试环境）。 */
    fun attachExpandBridge(bridge: EgExpandBridge?) {
        expandBridge = bridge
    }

    /**
     * 安全调用展开桥：回调异常只记事件日志，绝不破坏牌堆状态机（例如外部 UI 回调抛错不能卡住 `expanded` 翻转）。
     */
    private inline fun withExpandBridge(action: String, block: (EgExpandBridge) -> Boolean): Boolean {
        val bridge = expandBridge ?: return false
        return try {
            block(bridge)
        } catch (t: Throwable) {
            logEvent("deck.expand.bridge", "error", action, mapOf("error" to (t.message ?: t.toString())))
            false
        }
    }

    /** 展开层已卸载（收起动画到位 / 回弹到位 / 中止）后由宿主调用：清掉展开卡标记，[expandedCard] 回落到当前顶卡。 */
    fun endExpansion() {
        expandedCardId = null
    }

    /**
     * 强制中止展开（[clear] / [clearImmediately]）：通知宿主立刻卸载展开层（不播收起动画），再清标记。
     */
    private fun abortExpansion() {
        val wasExpanded = expanded
        val cardId = expandedCardId
        withExpandBridge("abort") { it.onExpansionAborted(); true }
        expanded = false
        expandedCardId = null
        if (wasExpanded) {
            logEvent("deck.collapse", "end", "collapse-abort", mapOf("cardId" to cardId, "count" to _cards.size))
        }
    }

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
        if (_cards.isEmpty()) {
            // 空牌堆开启新一组：丢弃上一组残留的关闭退场记录并推进退场代次，避免新卡 id=1 与旧 leaving 冲突 /
            // 旧计时器误伤新卡；新牌堆编号重新从 1 开始。
            if (_leaving.isNotEmpty()) {
                _leaving.clear()
                leaveToken++
            }
            _closed.clear()
            _forward.clear()
            nextId = 1L
        }
        val card = EgPopupCard(nextId++, title, subtitle, rows, badge, cancelText, confirmText, onCancel, onConfirm)
        card.restored = false
        card.settledDirect = false
        card.parkedOffscreen = false
        card.restoreGeneration = 0
        // 新卡压顶：原顶卡离开顶位 → 清掉它的一次性 direct 标记（防止以后经普通路径回到顶位时直接吸附跳帧）。
        _cards.lastOrNull()?.settledDirect = false
        _cards.add(card)
        hidden = false
        // 展开态下入栈新卡：先把当前展开卡平滑收回牌堆（同步交接宿主保持展开层连续），新卡照常成为新顶卡。
        if (expanded) collapseExpanded()
        logEvent("deck.card.push", "start", "push", mapOf("cardId" to card.id, "count" to _cards.size))
        return card
    }

    /** SDK 内部：关闭最上面一张（返回键 / 上滑 / 卡片按钮）。只动顶卡，关闭后永久移出牌堆，不留恢复入口；宿主不直接调用。 */
    internal fun dismissTop() {
        _cards.lastOrNull()?.let { dismissCard(it.id) }
    }

    /**
     * 关闭指定卡片（仅当前牌堆中的卡有效）；关闭即永久移出活跃牌堆，只在 `closed` 留只读记录。
     *
     * 展开态下关闭的若是当前展开卡（展开窗口 Cancel / Confirm / 返回键关顶卡）：先同步通知宿主把展开层
     * 连续收回到卡片位并保持挂载，`expanded` 立即置 false；收回到位后宿主会再次调用本方法（此时走正常退场）。
     * 宿主没有挂载展开层时（无宿主 / 测试环境）直接退场。
     */
    internal fun dismissCard(id: Long) {
        val card = _cards.firstOrNull { it.id == id } ?: return
        if (expanded && card.id == expandedCardId) {
            val tookOver = withExpandBridge("dismiss") { it.onExpandedDismissRequested(card.id) }
            expanded = false
            logEvent(
                "deck.card.dismiss",
                if (tookOver) "defer" else "end",
                if (tookOver) "dismiss-deferred" else "dismiss",
                mapOf("cardId" to id, "count" to _cards.size, "closed" to _closed.size, "deferred" to tookOver),
            )
            if (tookOver) return
        }
        dismissCardNow(card)
    }

    /** 真正把卡片移出牌堆并送进退场旁路 + 只读关闭记录（dismissCard 的下半段）；关闭不可被横滑恢复。 */
    private fun dismissCardNow(card: EgPopupCard) {
        val id = card.id
        val wasTop = _cards.lastOrNull()?.id == id
        _cards.remove(card)
        // 新代次进入退场旁路：旧计时器持有的旧 token 将被 finishLeaving 拒绝。
        parkLeaving(card, exitToSide = 0)
        if (card.id == expandedCardId) {
            // 无宿主接管（无桥 / 展开层未挂载）直接退场：同时清掉展开卡标记，避免标记粘在已进 closed 的旧卡上。
            expanded = false
            expandedCardId = null
        }
        if (wasTop) {
            // 顶卡经普通关闭路径让位：新顶卡是被「浮回」暴露出来的，不是边缘扶正 —— 清掉可能残留的一次性 direct 标记。
            _cards.lastOrNull()?.settledDirect = false
        }
        // 关闭的卡先进只读关闭记录：关闭即永久移出，横滑不会恢复。
        _closed.add(card)
        if (_cards.isEmpty()) {
            // 最后一张活跃卡关闭＝整副牌堆销毁：重置为初始态（编号回到 1、关闭记录清空、forward 恒空）。
            // 旧卡的退场记录可保留到本次关闭动画结束；若立刻 push，push() 会丢弃残留 leaving 并推进 leaveToken。
            val droppedForward = _forward.size
            if (droppedForward > 0) _forward.clear()
            _closed.clear()
            nextId = 1L
            hidden = false
            expanded = false
            expandedCardId = null
            logEvent(
                "deck.card.dismiss",
                "end",
                "dismiss",
                mapOf("cardId" to id, "count" to 0, "closed" to 0, "droppedForward" to droppedForward, "resetNextId" to 1),
            )
        } else {
            logEvent(
                "deck.card.dismiss",
                "end",
                "dismiss",
                mapOf("cardId" to id, "count" to _cards.size, "closed" to _closed.size),
            )
        }
    }

    /** SDK 内部：显式销毁整副牌堆；所有卡片退场并重置编号 / 关闭记录（宿主不直接调用，返回键与卡片手势负责关闭）。 */
    internal fun clear() {
        val active = _cards.toList()
        abortExpansion()
        // 与 clearImmediately 对称：先作废旧退场旁路（旧计时器持有的旧 token 一律失效），
        // 再把本次活跃卡送进退场旁路；最终 _leaving 只包含本次 clear 的活跃卡。
        leaveToken++
        _leaving.clear()
        _cards.clear()
        active.forEach { parkLeaving(it, exitToSide = 0) }
        _closed.clear()
        _forward.clear()
        nextId = 1L
        hidden = false
        logEvent("deck.card.clear", "end", "clear", mapOf("removed" to active.size, "resetNextId" to 1))
    }

    /** SDK 内部：立刻销毁整副牌堆（不带动画），编号回到 1（宿主不直接调用）。 */
    internal fun clearImmediately() {
        val removed = _cards.size
        abortExpansion()
        leaveToken++
        _cards.clear()
        _leaving.clear()
        _closed.clear()
        _forward.clear()
        nextId = 1L
        hidden = false
        logEvent("deck.card.clear", "end", "clear", mapOf("removed" to removed, "resetNextId" to 1))
    }

    /** 点击空白：收起整副牌堆回宿主正常界面（保留卡片数据与顺序）；再次 push 会重新展开。 */
    fun hide() {
        if (expanded || _cards.isEmpty() || hidden) return
        hidden = true
        logEvent("deck.hide", "info", "hide", mapOf("count" to _cards.size))
    }

    /** 程序化展开当前顶卡为完整窗口（横条手势完成提交时也走此入口）。 */
    fun expandTop() {
        val top = _cards.lastOrNull() ?: return
        if (hidden) return
        expandedCardId = top.id
        // 先同步通知宿主挂载展开层（程序化展开由宿主直接就位到满屏并渐显；拖动提交时宿主已在场，不抢跑），
        // 再翻 expanded —— 顺序不能反，否则宿主首次读到的 expanded 与挂载状态不同步。
        withExpandBridge("expand") { it.onExpandRequested(top.id); true }
        expanded = true
        logEvent("deck.expand", "start", "expand", mapOf("cardId" to top.id, "count" to _cards.size))
    }

    /**
     * 收起完整窗口回到牌堆。
     *
     * 同步交接：先在 `expanded` 仍为 true 时回调宿主进入「保持展开层挂载 + 收起动画」，再把 `expanded` 置 false；
     * 同一帧重组时展开层不会因为 `releasing` 尚未置位而被卸载（否则会露出牌堆闪一帧）。
     */
    fun collapseExpanded() {
        val wasExpanded = expanded
        if (wasExpanded) {
            val cardId = expandedCardId
            val tookOver = withExpandBridge("collapse") { it.onCollapseRequested() }
            expanded = false
            // 无宿主 / 展开层未挂载（纯状态机 / 测试环境）：收起没有动画可播，直接清掉展开卡标记。
            if (!tookOver) expandedCardId = null
            logEvent("deck.collapse", "end", "collapse", mapOf("cardId" to cardId, "count" to _cards.size))
        } else {
            expanded = false
        }
    }

    /** 返回键：隐藏态交还系统；展开态先收起窗口；否则只关闭最上层一张。 */
    fun handleBack(): Boolean {
        if (hidden) return false
        if (expanded) {
            collapseExpanded()
            return true
        }
        val top = _cards.lastOrNull() ?: return false
        dismissCard(top.id)
        return true
    }

    /** 左边缘向右滑（循环队列）：活跃卡 >1 时把顶卡移到牌堆最底部，露出上一张活跃卡；只有 1 张活跃卡时返回 BOUNDARY，绝不恢复已关闭卡。 */
    fun goPrevious(): EgPopupNavResult {
        if (_cards.size > 1) {
            val top = _cards.removeAt(_cards.lastIndex)
            // 循环队列：旧顶卡保持 active 沉到最底部（不进退场旁路、不恢复已关闭卡），保持不透明。
            top.settledDirect = false
            top.restored = true
            _cards.add(0, top)
            promoteTopAfterEdge()
            return EgPopupNavResult.MOVED.also {
                logEvent("deck.switch", "info", "switch", mapOf("direction" to "previous", "result" to it.name.lowercase(), "count" to _cards.size))
            }
        }
        logEvent("deck.switch", "info", "switch", mapOf("direction" to "previous", "result" to EgPopupNavResult.BOUNDARY.name.lowercase(), "count" to _cards.size))
        return EgPopupNavResult.BOUNDARY
    }

    /** 右边缘向左滑（循环队列）：活跃卡 >1 时把最底部活跃卡升到顶部；只有 1 张活跃卡时返回 BOUNDARY，绝不恢复已关闭卡。 */
    fun goNext(): EgPopupNavResult {
        if (_cards.size > 1) {
            val bottom = _cards.removeAt(0)
            restoreActive(bottom, enterFrom = -1)
            logEvent("deck.switch", "info", "switch", mapOf("direction" to "next", "result" to EgPopupNavResult.MOVED.name.lowercase(), "count" to _cards.size))
            return EgPopupNavResult.MOVED
        }
        logEvent("deck.switch", "info", "switch", mapOf("direction" to "next", "result" to EgPopupNavResult.BOUNDARY.name.lowercase(), "count" to _cards.size))
        return EgPopupNavResult.BOUNDARY
    }

    /** 下一次左滑（右边缘向左）会展示的活跃牌堆最底部卡片预览；不包含已关闭卡。 */
    val nextPreviewCard: EgPopupCard? get() = if (_cards.size > 1) _cards.first() else null

    /** 下一次右滑（左边缘向右）会展示的活跃牌堆上一张预览；不包含已关闭卡片。 */
    val previousPreviewCard: EgPopupCard?
        get() = if (_cards.size > 1) _cards[_cards.lastIndex - 1] else null

    /**
     * 退场动画结束后由宿主计时器调用。仅当记录仍在且 token 代次匹配、卡片未恢复为 active 时，
     * 才从退场旁路移除；旧代次计时器晚到直接忽略，绝不改动恢复后的卡片。
     *
     * 自绘宿主低层接线 / 诊断辅助：常规宿主不直接调用（Host 内部已接线）。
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
            // 牌堆彻底空了：若还残留展开态 / 展开卡标记（正常路径不会，防御），按中止处理，避免展开层挂在空牌堆上。
            if (expanded || expandedCardId != null) {
                abortExpansion()
            } else {
                expanded = false
            }
        }
    }

    /**
     * 横滑认领时调用：把候选目标从退场旁路摘下并复位视觉状态，避免目标卡与退场副本叠影。
     *
     * 自绘宿主低层接线 / 诊断辅助：常规宿主不直接调用（Host 内部已接线）。
     */
    fun releaseEdgeTarget(dir: Int) {
        val target = if (dir < 0) {
            if (_cards.size > 1) _cards.first() else null
        } else {
            if (_cards.size > 1) _cards[_cards.lastIndex - 1] else null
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

    /** 循环升顶 / 恢复为 active：摘退场旁路、复位退出/进入视觉标记，代次 +1 驱动条目动画重建。 */
    private fun restoreActive(card: EgPopupCard, enterFrom: Int) {
        invalidateLeaving(card.id)
        card.closing = false
        card.exitToSide = 0
        card.enterFrom = enterFrom
        card.restored = true
        card.settledDirect = true
        card.parkedOffscreen = false
        card.restoreGeneration++
        // 恢复卡成为新顶卡：原顶卡离开顶位 → 清掉它的一次性 direct 标记（否则它以后经普通路径回到顶位会直接吸附跳帧）。
        _cards.lastOrNull()?.settledDirect = false
        _cards.add(card)
        hidden = false
    }

    /**
     * 边缘切卡提交后，把栈内新顶卡直接扶正：跳过深度回弹簧，以顶卡最终姿态就位。
     * 该一次性 direct 标记只在新顶卡仍处顶位期间有效，离开顶位（新卡压顶 / 退场 / 被循环顶卡盖住）即被清除。
     */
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
     * - 渲染集合（cards + leaving）id 唯一，无重复 key / 重复绘制；
     * - 牌堆为空时 `forward` 必须为空（否则下一次 push 后左滑会把上一副牌堆的未关闭卡当「下一张」复活成幽灵卡）；
     * - 一次性 direct 标记（`settledDirect`）至多落在一张卡上，且只能是当前顶卡。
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
        if (_forward.isNotEmpty()) error("popup-deck: legacy forward must stay empty")
        if (_cards.count { it.settledDirect } > 1) error("popup-deck: multiple settledDirect cards")
        if (_cards.dropLast(1).any { it.settledDirect }) error("popup-deck: settledDirect on non-top card")
        val renderIds = (_cards + _leaving.map { it.card }).map { it.id }
        if (renderIds.distinct().size != renderIds.size) error("popup-deck: duplicate render id")
    }
}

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
 * - 顶部横条：轻触 / 短拉（松手时仍在阈值内）Q 弹回位；按住上拉顶卡跟手向上位移，松手时当前向上行程 ≥ 72dp 才提交缩放展开为完整窗口（拉出后再拉回阈值内同样回弹）；
 * - 展开态：正文正常滚动，返回键先收起展开回牌堆（不提供收起按钮）；调度器 PASSIVE；
 * - 点空白：直接收起整副牌堆回宿主正常界面（不销毁数据）；再次 push 新卡重新展开；
 * - 除横条外的卡片区域上滑：关闭当前顶卡（位移 + 淡出 + 下一张浮回）；
 * - 卡身横滑：右滑看活跃牌堆上一张，左滑看下一张（仅活跃牌堆内切换，关闭即永久移出不可恢复）；
 *   两端无目标时阻尼 overscroll 回弹；卡身上滑交回卡身关闭，空白 tap 调 hide()。
 */
@Composable
fun EgPopupDeckHost(
    state: EgPopupDeckState,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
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
    // 真实测量的顶卡宽度：覆盖拉回预览与顶卡共用同一个卡宽 C（节距 = 卡宽）。
    var topCardWidthPx by remember { mutableFloatStateOf(0f) }
    var handleRect by remember { mutableStateOf<EgDeckRect?>(null) }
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
        toolbar = null,
        edgeStripPx = edgeStripPx,
        edgeBandPx = edgeBandPx,
    )
    // 几何快照写入普通持有器：不在 composition 写 snapshot state，手势协程读取最新值。
    val geometryHolder = remember { PlainHolder(geometry) }
    geometryHolder.current = geometry

    // ---- 顶部横条：跟手位移 / 轻触回弹 / 提交后缩放展开 ----
    // 跟手进度下沉到 draw-phase 容器：pointer move 只写 holder 字段，不重组 Host / 卡片列表 / 模糊子树。
    val expandHolder = remember { ExpandHolder() }
    val expandAnim = expandHolder.anim
    val revealAnim = expandHolder.reveal
    val expandCommitDragPx = with(density) { EgExpandGesture.CommitDrag.toPx() }
    val expandFollowDragPx = with(density) { EgExpandGesture.FollowDrag.toPx() }
    val tapBounceLiftPx = with(density) { EgExpandGesture.TapBounceLift.toPx() }
    // 缩放进度只在提交后 / 收起动画中读取（拖动期恒 0）；
    // 轻触 / 拖动 / 回弹位移由独立 lift lambda 在 graphicsLayer draw phase 读取，不触发重组。
    val expandProgress = {
        when {
            expandHolder.active -> 0f
            expandHolder.releasing && !expandHolder.releaseStarted -> expandHolder.releaseStart
            else -> expandAnim.value
        }
    }
    val handleLiftPx = {
        when {
            expandHolder.active -> expandHolder.liftPx
            expandHolder.releasing && !expandHolder.liftStarted -> expandHolder.releaseLift
            else -> expandHolder.liftAnim.value
        }
    }
    // 整卡跟手缩放与抬升同一来源：lift → dragScale；拖动 / 轻触回弹 / 取消 / 提交首帧严格连续。
    val handleDragScale = { EgExpandGesture.dragScale(handleLiftPx(), expandFollowDragPx) }
    // 展开层挂载由 [EgExpandLayerController] 维护（0.6.8）：状态机在 expanded 翻转前经 [EgExpandBridge]
    // 同步回调宿主先保持挂载 / 进入收起动画，不再用「state.expanded || releasing」派生 —— 那会在
    // expanded 已 false、releasing 尚未置位的那一帧把展开层卸载，露出牌堆闪一下。
    val expandSession = remember { EgExpandLayerController() }
    val expandVisible = expandSession.mounted
    // 页面正文只在「已提交展开 + 卡片铺满 + 独立渐显进度」后才可交互，避免透明内容被误触。
    val revealProgress = {
        when {
            // 拖动提交展开：全屏内容在卡片窗口内按展开进度提前渐显（0.02→0.42），与旧内容淡出交叉；
            // 铺满后若独立 reveal 动画尚未结束，取两者最大值，避免回退造成内容闪一下。
            state.expanded && expandHolder.revealActive -> {
                val r = revealAnim.value
                if (expandHolder.expandFromDrag) {
                    maxOf(r, EgPopupExpandScale.expandPageAlpha(expandProgress()))
                } else {
                    r
                }
            }
            state.expanded && expandHolder.expandFromDrag && !expandSession.collapsing ->
                EgPopupExpandScale.expandPageAlpha(expandProgress())
            // 收起阶段：全屏页面内容随展开进度平滑淡出（不再瞬间归零成空白卡），缩放态旧内容随 p 回落淡回。
            expandSession.collapsing -> EgPopupExpandScale.collapseReveal(expandProgress())
            else -> 0f
        }
    }
    val interactive by remember {
        derivedStateOf {
            state.expanded &&
                !expandSession.collapsing &&
                expandProgress() >= EgPopupExpandScale.AdaptiveInteractiveThreshold &&
                revealProgress() >= EgPopupExpandScale.PageRevealInteractiveThreshold
        }
    }
    // 把展开层可见性（挂载期）同步到可观察状态 [EgPopupDeckState.isExpansionActive]：提交展开后 /
    // 展开态保持 / 收起回牌堆 / 展开卡关闭收起的全过渡期都为 true，展开层彻底卸载才恢复 false。
    val expansionActiveSink = state
    SideEffect { expansionActiveSink.isExpansionActive = expandVisible }
    DisposableEffect(expansionActiveSink) {
        onDispose { expansionActiveSink.isExpansionActive = false }
    }
    var expandJob by remember { mutableStateOf<Job?>(null) }
    var expandGeneration by remember { mutableIntStateOf(0) }
    var revealJob by remember { mutableStateOf<Job?>(null) }

    fun cancelExpandAnimation() {
        expandJob?.cancel()
        expandJob = null
        expandGeneration++
        expandHolder.releasing = false
        expandHolder.releaseStarted = false
        expandHolder.liftStarted = false
    }

    fun cancelRevealAnimation() {
        revealJob?.cancel()
        revealJob = null
        expandHolder.revealActive = false
    }

    /** 清掉提交瞬间的起始姿态，程序化展开 / 收起 / 中止时不让上次拖动的抬升残留。 */
    fun resetExpandStart() {
        expandHolder.expandStartLift = 0f
        expandHolder.expandStartScale = 1f
        expandHolder.expandFromDrag = false
    }

    /** 收起 / 回弹弹簧回到 0 后的收尾：卸载展开层、清展开卡标记；若是展开卡关闭引发的收起，再让该卡走正常退场。 */
    fun finishExpandCollapse() {
        val dismissId = expandSession.onCollapseFinished()
        state.endExpansion()
        if (dismissId != null) state.dismissCard(dismissId)
    }

    /** 从指定进度平滑收起展开层（返回键收起 / 展开卡关闭）：保持展开层挂载，弹簧回到 0 后才卸载。 */
    fun beginCollapseFrom(startProgress: Float) {
        cancelRevealAnimation()
        expandJob?.cancel()
        expandJob = null
        expandGeneration++
        val gen = expandGeneration
        expandHolder.active = false
        expandHolder.expandTarget = false
        expandHolder.releaseStart = startProgress
        expandHolder.releaseStarted = false
        expandHolder.releaseLift = 0f
        expandHolder.liftStarted = true
        expandHolder.releasing = true
        resetExpandStart()
        expandJob = scope.launch {
            expandAnim.snapTo(startProgress)
            expandHolder.liftAnim.snapTo(0f)
            expandHolder.releaseStarted = true
            expandAnim.animateTo(0f, spring(dampingRatio = 0.70f, stiffness = 240f))
            if (gen == expandGeneration) {
                expandHolder.releasing = false
                expandHolder.releaseStarted = false
                finishExpandCollapse()
            }
        }
    }

    /** 立刻中止展开层（强制清空 / 新会话抢占）：取消动画与渐显，进度归零，卸载展开层。 */
    fun abortExpandNow() {
        cancelRevealAnimation()
        cancelExpandAnimation()
        expandSession.abort()
        expandHolder.active = false
        expandHolder.liftPx = 0f
        expandHolder.releaseLift = 0f
        expandHolder.liftStarted = false
        expandHolder.expandTarget = false
        resetExpandStart()
        // 从状态机回调（clear / 清空）进来时 expanded 尚未翻转，展开卡标记由状态机自己清；其余路径在此清掉。
        if (!state.expanded) state.endExpansion()
        val gen = expandGeneration
        expandJob = scope.launch {
            if (gen == expandGeneration) {
                expandAnim.snapTo(0f)
                expandHolder.liftAnim.snapTo(0f)
            }
        }
    }

    /** 中止当前展开动画并把进度归零；新会话认领 / 收起时调用，避免残留中途进度污染下一次程序化展开。 */
    fun resetExpandAnimation() {
        abortExpandNow()
    }

    /** 铺满完成后单独渐显页面内容：从 0 重新开始，不与缩放进度赛跑。 */
    fun startRevealAnimation() {
        cancelRevealAnimation()
        revealJob = scope.launch {
            revealAnim.snapTo(0f)
            expandHolder.revealActive = true
            revealAnim.animateTo(
                1f,
                tween(EgPopupExpandScale.PageRevealDurationMs, easing = LinearOutSlowInEasing),
            )
        }
    }

    // ---- 展开层与状态机的同步交接桥（0.6.8）：state 在 expanded 翻转前同步回调，保证展开层连续挂载 ----
    val expandBridge = remember(state) {
        object : EgExpandBridge {
            override fun onExpandRequested(cardId: Long) {
                expandSession.onExpanded()
                val headingToFull = expandHolder.active ||
                    (expandHolder.releasing && expandHolder.expandTarget)
                if (!headingToFull) {
                    // 程序化展开（或收起 / 回弹动画中途再次展开）：取消旧动画，直接就位到满屏并渐显页面内容。
                    cancelExpandAnimation()
                    cancelRevealAnimation()
                    expandHolder.active = false
                    expandHolder.releasing = false
                    expandHolder.releaseStarted = false
                    expandHolder.liftPx = 0f
                    expandHolder.releaseLift = 0f
                    expandHolder.liftStarted = true
                    expandHolder.expandTarget = true
                    resetExpandStart()
                    val gen = ++expandGeneration
                    expandJob = scope.launch {
                        expandAnim.snapTo(1f)
                        expandHolder.liftAnim.snapTo(0f)
                        if (gen == expandGeneration && state.expanded) startRevealAnimation()
                    }
                }
            }

            override fun onCollapseRequested(): Boolean {
                if (!expandSession.onCollapse()) return false
                // 从当前进度（拖动中 / 松手展开途中 / 满屏稳态）平滑收回到 0；展开层保持挂载直到弹簧到位。
                beginCollapseFrom(expandProgress())
                return true
            }

            override fun onExpandedDismissRequested(cardId: Long): Boolean {
                if (!expandSession.onDismissExpanded(cardId)) return false
                // Cancel / Confirm：先把全屏窗口连续收回到卡片位，到位后再由 finishExpandCollapse 让该卡走正常退场。
                beginCollapseFrom(expandProgress())
                return true
            }

            override fun onExpansionAborted() {
                abortExpandNow()
            }
        }
    }

    DisposableEffect(state) {
        state.attachExpandBridge(expandBridge)
        // 宿主重新进场时若状态机已处于展开态（例如离屏期间程序化 expandTop）：补齐挂载与满屏就位。
        if (state.expanded) expandBridge.onExpandRequested(state.expandedCard?.id ?: 0L)
        onDispose {
            state.attachExpandBridge(null)
            state.isExpansionActive = false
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
    // 横滑会话代次：每次认领 +1，旧回弹 / 取消协程凭代次校验，不能在新手势后再次改动姿态。
    var edgeGeneration by remember { mutableIntStateOf(0) }
    // 待提交切卡事务账本（0.6.7）：提交松手即登记，弹簧到位落账；任何新操作开始前先 finalize 提前落账，
    // 已提交的切卡不会被下一次手势取消 / 吞掉（否则会瞬间跳回旧顶卡，或退化成边界 overscroll）。
    val edgeCommit = remember { EgEdgeCommitLedger() }
    val edgeThresholdPx = EgEdgeGesture.thresholdPx(
        with(density) { 88.dp.toPx() },
        hostWidthPx,
        0.18f,
    )
    val edgeMaxOverscrollPx = with(density) { EgEdgeGesture.OverscrollDp.dp.toPx() }

    val config = EgDeckTouchConfig(
        touchSlopPx = viewConfiguration.touchSlop,
        handleCommitDragPx = expandCommitDragPx,
        handleFollowDragPx = expandFollowDragPx,
        bodyThresholdPx = bodyThresholdPx,
        edgeThresholdPx = edgeThresholdPx,
    )
    val configHolder = remember { PlainHolder(config) }
    configHolder.current = config

    /** 原子清空横滑会话的全部姿态字段（不触碰动画协程生命周期）。direction=0 时 signedPx()=settle.value*0=0，残留的 settle 值安全。 */
    fun clearEdgeDragState() {
        edgeHolder.active = false
        edgeHolder.dragPx = 0f
        edgeHolder.direction = 0
        edgeHolder.hasTarget = false
        edgeHolder.settling = false
        edgeHolder.settleStarted = false
        edgeHolder.targetKind = EgEdgeTargetKind.NONE
        edgeHolder.releaseVelocityXPx = 0f
    }

    /** 落账一次已提交的边缘切卡：先原子清空手势姿态，再无挂起点同步切换牌堆状态（新顶卡同帧接管）。 */
    fun applyEdgeCommit(dir: Int) {
        clearEdgeDragState()
        if (dir < 0) state.goNext() else state.goPrevious()
    }

    /**
     * 把仍处于提交弹簧尾段的待提交切卡事务立即落账：取消弹簧协程、失效旧代次、清空手势姿态并同步切卡。
     * 新指针按下 / 横条 / 卡身 / 空白点击 / 横滑认领开始前都会先调用，保证已提交的切卡不会被下一次操作吞掉。
     */
    fun finalizePendingEdgeCommit() {
        val dir = edgeCommit.finalizePending()
        if (dir == 0) return
        edgeJob?.cancel()
        edgeJob = null
        edgeGeneration++
        applyEdgeCommit(dir)
    }

    /** 取消旧横滑协程并失效旧代次，清掉残留的拖动方向 / 行程，避免新旧状态混合；有待提交事务先落账。 */
    fun cancelEdgeGesture() {
        finalizePendingEdgeCommit()
        edgeJob?.cancel()
        edgeJob = null
        edgeGeneration++
        clearEdgeDragState()
    }

    // 调度器回调 → 状态 / 动画接线。
    router.onHandleClaim = {
        cancelEdgeGesture()
        // 新拖动手势认领：取消未完成的展开 / 回弹动画，归零整卡抬升；拖动期整卡跟随手指上移。
        resetExpandAnimation()
        cancelRevealAnimation()
        if (!state.expanded) {
            expandHolder.active = true
            expandHolder.liftPx = 0f
            expandHolder.expandTarget = false
            expandHolder.releaseLift = 0f
            expandHolder.releasing = false
            expandHolder.releaseStarted = false
            expandHolder.liftStarted = true
        }
    }
    router.onHandleProgress = { progress ->
        // 整卡跟手位移 = 归一化拖动进度 × 跟手参考行程（整卡上移 + 轻微放大，不做局部流体变形）。
        expandHolder.liftPx = progress * expandFollowDragPx
    }
    router.onHandleRelease = { _, velocityY, committed ->
        val startLift = expandHolder.liftPx.coerceAtLeast(0f)
        val isTap = startLift < tapBounceLiftPx * 0.2f
        // 整卡向上为正：手指速度向上为负，转成抬升初速度并夹取，避免极端甩动。
        val liftVelocity = (-velocityY).coerceIn(-expandFollowDragPx * 2.5f, expandFollowDragPx * 2.5f)
        expandJob?.cancel()
        cancelRevealAnimation()
        expandGeneration++
        val gen = expandGeneration
        expandHolder.active = false
        expandHolder.releaseStart = 0f
        expandHolder.releaseStarted = false
        expandHolder.releaseLift = startLift
        expandHolder.liftStarted = false
        expandHolder.releasing = true
        expandHolder.expandTarget = committed
        expandJob = scope.launch {
            expandAnim.snapTo(0f)
            expandHolder.releaseStarted = true
            if (committed) {
                // 提交：展开层从 p=0 精确继承当前整卡姿态（上移 + 轻微放大），随后丝滑等比放大铺满宿主；
                // 不再有顶部缩回 / 整卡跳回原位，起跳首帧与拖动最后一帧严格连续。
                expandHolder.expandStartLift = startLift
                expandHolder.expandStartScale = EgExpandGesture.dragScale(startLift, expandFollowDragPx)
                expandHolder.expandFromDrag = true
                expandHolder.liftStarted = true
                expandHolder.releaseLift = 0f
                expandHolder.liftPx = 0f
                expandHolder.liftAnim.snapTo(0f)
                state.expandTop()
                expandAnim.animateTo(
                    1f,
                    tween(
                        durationMillis = EgExpandGesture.ExpandDurationMs,
                        easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f),
                    ),
                )
                if (gen == expandGeneration) {
                    expandHolder.releasing = false
                    expandHolder.releaseStarted = false
                    expandHolder.expandTarget = false
                    expandHolder.liftStarted = false
                    // 协议：先等比拉大铺满，确认仍是本次提交后才渐显页面内容。
                    if (state.expanded) startRevealAnimation()
                }
            } else {
                // 轻触 / 短拉 / 拉出阈值再拉回：整卡 Q 弹回位（与左右滑未过阈值同一弹簧体系）。
                // 轻触先被托起 TapBounceLift 再弹簧回落；短拉从当前抬升位置直接弹簧回落，带一次柔和过冲。
                if (isTap) {
                    expandHolder.liftAnim.snapTo(0f)
                    expandHolder.liftStarted = true
                    expandHolder.liftAnim.animateTo(tapBounceLiftPx, tween(70, easing = LinearOutSlowInEasing))
                } else {
                    expandHolder.liftAnim.snapTo(startLift)
                    expandHolder.liftStarted = true
                }
                expandHolder.liftAnim.animateTo(
                    0f,
                    spring(
                        dampingRatio = if (isTap) EgExpandGesture.BounceDampingRatio else EgExpandGesture.CancelDampingRatio,
                        stiffness = if (isTap) EgExpandGesture.BounceStiffness else EgExpandGesture.CancelStiffness,
                        visibilityThreshold = 0.5f,
                    ),
                    initialVelocity = if (isTap) 0f else liftVelocity,
                )
                if (gen == expandGeneration) {
                    expandHolder.releasing = false
                    expandHolder.releaseStarted = false
                    expandHolder.expandTarget = false
                    expandHolder.liftStarted = false
                    expandHolder.releaseLift = 0f
                    expandHolder.liftPx = 0f
                    expandHolder.liftAnim.snapTo(0f)
                }
            }
        }
        // 单次抬手打点：不在每个 move 上刷屏。
        EgPopupDeckDebug.emit("handle-release", "lift=$startLift c=$committed")
    }
    router.onBodyClaim = {
        cancelEdgeGesture()
        // 收起回弹期间若立刻上滑卡身，先结束展开层动画 / 页面渐显，避免 zIndex=400 的缩小层压在关闭手势上方。
        resetExpandAnimation()
        cancelRevealAnimation()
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
    router.onBlankTap = {
        // 待提交切卡先落账再收起：已提交的切卡不能被空白点击吞掉。
        finalizePendingEdgeCommit()
        resetExpandAnimation()
        cancelRevealAnimation()
        expandHolder.active = false
        state.hide()
    }

    router.edgeCanNavigate = { dir -> if (dir < 0) state.canGoNext else state.canGoPrevious }
    router.onEdgeClaim = { dir ->
        cancelEdgeGesture()
        // 横条横向滑动会先触发 onHandleRelease 回弹；转入横滑时必须取消该展开动画，避免两套动画并发 / 展开层残留。
        resetExpandAnimation()
        cancelRevealAnimation()
        expandHolder.active = false
        // 摘下候选目标的退场旁路并复位视觉标记，避免目标卡与退场副本同卡叠绘。
        state.releaseEdgeTarget(dir)
        val preview = if (dir < 0) state.nextPreviewCard else state.previousPreviewCard
        edgeHolder.hasTarget = preview != null
        // 目标来源：右滑 = 栈内上张原地深度抬升 + 顶卡跟手推出去；左滑 = 底部活跃卡从右侧屏外覆盖拉回
        // （顶卡原地完全冻结不动），拉回预览单独画在预览浮层。
        edgeHolder.targetKind = when {
            preview == null -> EgEdgeTargetKind.NONE
            dir > 0 && state.cards.any { it.id == preview.id } -> EgEdgeTargetKind.STACK_PREVIOUS
            else -> EgEdgeTargetKind.HISTORY_RESTORE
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
        edgeHolder.settleStarted = false
        edgeJob?.cancel()
        edgeJob = null
        val generation = edgeGeneration
        val canNav = edgeHolder.hasTarget
        // settle 坐标是「沿语义方向的非负行程」，抬手速度要投影到同一坐标系再喂给弹簧；
        // 否则左滑（dir=-1、velocityX<0）会以反方向初速度先缩回再前进，造成提交顿挫。
        val projectedVelocity = EgEdgeGesture.projectedVelocity(velocityX, dir)
        // 松手提交立即（同步）登记待提交切卡事务：此后任何新操作（新指针按下 / 横条 / 卡身 / 空白点击 /
        // 横滑认领）都会先 finalize 本事务并立即切卡，不会被取消掉；回弹 / 取消路径 token 为 0。
        val commitToken = if (committed && canNav) edgeCommit.begin(dir) else 0
        val isHistoryRestore = edgeHolder.targetKind == EgEdgeTargetKind.HISTORY_RESTORE
        edgeJob = scope.launch {
            edgeHolder.settle.snapTo(traveled)
            edgeHolder.settleStarted = true
            if (commitToken != 0) {
                // 提交：速度感知弹簧平滑滑到完整屏宽；左滑覆盖拉回（HISTORY_RESTORE）用更柔、更慢的弹簧
                // （300/0.82 + 初速度上限 1.2×屏宽/s），把拉回弹那一下的节奏放慢，避免抖动过快；
                // 右滑保持较硬的 700/0.88 快些推出。
                val commitTravel = EgEdgeGesture.commitTravel(hostWidthPx)
                val rawVelocity = EgEdgeGesture.commitInitialVelocity(projectedVelocity, hostWidthPx)
                edgeHolder.settle.animateTo(
                    commitTravel,
                    spring(
                        dampingRatio = if (isHistoryRestore) EgEdgeDrawPose.HistoryCommitDampingRatio else EgEdgeGesture.CommitSpringDampingRatio,
                        stiffness = if (isHistoryRestore) EgEdgeDrawPose.HistoryCommitStiffness else EgEdgeGesture.CommitSpringStiffness,
                        visibilityThreshold = EgEdgeGesture.CommitVisibilityThresholdPx,
                    ),
                    initialVelocity = if (isHistoryRestore) {
                        rawVelocity.coerceAtMost(commitTravel * EgEdgeDrawPose.HistoryCommitMaxVelocityFactor)
                    } else {
                        rawVelocity
                    },
                )
                // 到位落账：凭 token 原子执行「清空旧手势姿态 + 切卡」，同一事务只落账一次；
                // 若已被 finalizePendingEdgeCommit 提前落账 / 取消，settle 返回 0，这里不再二次切换。
                val applied = edgeCommit.settle(commitToken, dir)
                if (applied != 0) applyEdgeCommit(applied)
            } else {
                // 取消：速度感知弹性回位；左滑覆盖拉回用稍软的弹簧，边界无目标时阻尼更低回弹更软。
                edgeHolder.settle.animateTo(
                    0f,
                    spring(
                        dampingRatio = if (canNav) 0.6f else 0.38f,
                        stiffness = if (isHistoryRestore) 220f else 280f,
                    ),
                    initialVelocity = projectedVelocity,
                )
                if (generation == edgeGeneration) clearEdgeDragState()
            }
        }
    }

    // 预览 / 遮罩冻结只在会话认领 / 抬手两个翻牌点读取；每帧跟手值在下方 graphicsLayer lambda 内读取。
    val edgeHasTarget = edgeHolder.settling && edgeHolder.hasTarget
    // 覆盖拉回节距用的卡宽 C：优先取真实测量到的顶卡宽度，未测量时按卡片约束（屏宽 - 28dp 留白，再 94% / 420dp 上限）兜底。
    // 顶卡与拉回预览必须用同一个 C，才能保证「顶卡边缘 == 预览卡边缘」严格贴合。
    val edgeCardWidthFallbackPx = with(density) {
        min((hostWidthPx - 28.dp.toPx()) * 0.94f, 420.dp.toPx())
    }
    val edgeCardWidthPx = if (topCardWidthPx > 0f) topCardWidthPx else edgeCardWidthFallbackPx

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
            // 新指针按下先结算待提交的切卡事务（仍处于提交弹簧尾段也要立即切卡），再开始新手势；
            // 否则新手势认领会取消 pending 的旧协程，已提交的切卡被吞掉（瞬间跳回旧顶卡 / 退化成边界回弹）。
            finalizePendingEdgeCommit()
            val geom = geometryHolder.current
            val cfg = configHolder.current
            val mode = when {
                state.expanded -> EgDeckMode.EXPANDED
                !state.isShowing -> EgDeckMode.EMPTY
                state.hidden -> EgDeckMode.HIDDEN
                // 提交展开 / 回弹 / 收起动画期间调度器保持 PASSIVE：
                // 展开层已挂载时防止点击穿透；轻触 / 短拉回弹期间也吞掉新触点，避免弹跳中误触卡内按钮。
                expandSession.mounted || expandHolder.releasing -> EgDeckMode.EXPANDED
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

            // 牌堆：点击空白直接隐藏整个宿主，返回正常界面。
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
                        // 预览目标：HISTORY_RESTORE 拉回卡不在栈层重复绘制（预览浮层单独画）；栈内上张留在栈层原地抬升。
                        val edgePreview = if (edgeHasTarget) {
                            if (edgeHolder.direction < 0) state.nextPreviewCard else state.previousPreviewCard
                        } else null
                        val edgeTargetId = edgePreview?.id
                        val edgeKind = edgeHolder.targetKind
                        val renderCards = renderById.values.toList()
                        renderCards.forEach { card ->
                            if (edgeTargetId != null && card.id == edgeTargetId && edgeKind == EgEdgeTargetKind.HISTORY_RESTORE) {
                                return@forEach
                            }
                            key(card.id) {
                                val liveIndex = state.cards.indexOf(card)
                                val isLeaving = liveIndex < 0 && card.id in leavingIds
                                val depth = if (isLeaving) 0 else (state.cards.lastIndex - liveIndex).coerceAtLeast(0)
                                val isTop = !isLeaving && liveIndex == state.cards.lastIndex
                                val edgeIsTarget = edgeTargetId != null &&
                                    card.id == edgeTargetId &&
                                    edgeKind == EgEdgeTargetKind.STACK_PREVIOUS
                                EgPopupCardItem(
                                    card = card,
                                    depth = depth,
                                    isTop = isTop,
                                    isLeaving = isLeaving,
                                    state = state,
                                    bodyUpOffsetPx = if (card.id == bodyDragCardId) bodyUpOffsetPx else 0f,
                                    toHostRect = toHostRect,
                                    onCardGeometry = {
                                        if (isTop) {
                                            topCardRect = it
                                            if (topCardWidthPx != it.w) topCardWidthPx = it.w
                                        }
                                    },
                                    onHandleGeometry = { if (isTop) handleRect = it },
                                    edgeHolder = edgeHolder,
                                    edgeMaxOverscrollPx = edgeMaxOverscrollPx,
                                    hostWidthPx = hostWidthPx,
                                    edgeCardWidthPx = edgeCardWidthPx,
                                    edgeIsTarget = edgeIsTarget,
                                    edgeTargetKind = edgeKind,
                                    handleLiftPx = handleLiftPx,
                                    cardDragScale = handleDragScale,
                                )
                            }
                        }

                        // 左滑覆盖拉回预览卡（HISTORY_RESTORE）：覆盖语义——当前顶卡全程原地不动，拉回卡带着
                        // back-out 弹簧曲线从右侧屏外滑入 / 抬升 / 缩放 / 轻微旋转并叠在顶卡之上。
                        // zIndex = LayerEdgePreview（140）高于当前顶卡（100）与离场卡（120）：p=1 与顶卡完全重合，
                        // 提交后作为新顶卡同帧无缝接管；取消时滑回屏外，顶卡姿态始终未动。
                        // 内层 Box 已应用牌堆统一 padding，这里不再重复 padding；退场旁路中的卡跳过避免双绘叠影。
                        if (edgeHasTarget && edgeHolder.targetKind == EgEdgeTargetKind.HISTORY_RESTORE) {
                            val previewInner = edgePreview
                            if (previewInner != null && !state.isLeaving(previewInner.id)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(EgEdgeDrawPose.LayerEdgePreview)
                                        .graphicsLayer {
                                            val p = edgeHolder.progress(hostWidthPx)
                                            translationX = EgEdgeDrawPose.historyX(
                                                p,
                                                edgeHolder.direction,
                                                hostWidthPx,
                                                edgeCardWidthPx,
                                            )
                                            translationY = EgEdgeDrawPose.historyY(p, hostHeightPx)
                                            alpha = EgEdgeDrawPose.historyAlpha(p)
                                            val s = EgEdgeDrawPose.historyScale(p)
                                            scaleX = s
                                            scaleY = s
                                            rotationZ = EgEdgeDrawPose.historyRotation(p, edgeHolder.direction)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EgPopupCardSurface(
                                        card = previewInner,
                                        interactive = false,
                                        onCancel = {},
                                        onConfirm = {},
                                    )
                                }
                            }
                        }
                    }
                }

            // 放大层：同一张卡片等比放大到铺满宿主平面；展开后可滚动正文，返回键收起回牌堆。
            // 拖动预览 / 松手回弹期间 state.expanded 还没提交，用当前顶卡作为展开层卡片，
            // 否则上拉时画面完全不跟手，松手取消时预览层也会瞬间消失一帧。
            val expandedCard = state.expandedCard ?: state.topCard
            val topCardLocal = rootToHost(topCardRect)
            val fallbackW = min(hostWidthPx * 0.94f, with(density) { 420.dp.toPx() })
            val fallbackH = min(hostHeightPx * 0.72f, with(density) { 590.dp.toPx() })
            val expandCardRect = topCardLocal ?: EgDeckRect(
                x = (hostWidthPx - fallbackW) / 2f,
                y = (hostHeightPx - fallbackH) / 2f,
                w = fallbackW,
                h = fallbackH,
            )
            if (expandedCard != null && expandVisible) {
                EgPopupExpandLayer(
                    card = expandedCard,
                    cardRect = expandCardRect,
                    hostWidthPx = hostWidthPx,
                    hostHeightPx = hostHeightPx,
                    progress = expandProgress,
                    reveal = revealProgress,
                    startLiftPx = { expandHolder.expandStartLift },
                    startScale = { expandHolder.expandStartScale },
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
    /** 覆盖拉回节距用的卡宽 C（与预览浮层同一个数；栈层条目本身不直接使用，参数保留作单一来源透传）。 */
    edgeCardWidthPx: Float,
    edgeIsTarget: Boolean = false,
    edgeTargetKind: EgEdgeTargetKind = EgEdgeTargetKind.NONE,
    /** 横条整卡跟手向上位移（px，正值向上，弹簧过冲可为负）；仅顶卡绘制期读取。 */
    handleLiftPx: () -> Float = { 0f },
    /** 横条整卡跟手缩放系数（1 = 原尺寸）；仅顶卡绘制期读取，与 lift 同源保证连续。 */
    cardDragScale: () -> Float = { 1f },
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
    // 边缘切卡 / 历史恢复扶正的新顶卡（settledDirect）：深度姿态直接就位，不再从旧深度缩放 / 位移弹一下。
    // 仅在「恢复 / 横滑扶正后的顶卡」这一帧直接吸附到顶卡姿态；一旦沉到后台必须让深度动画从 1 连续过渡。
    val direct = card.settledDirect && !exiting && isTop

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

    // 始终保留动画状态；direct 时用 0ms tween 吸附到顶卡目标，后续沉底才会从 1 平滑过渡而不是从旧值跳变。
    val depthScale by animateFloatAsState(
        targetValue = depthScaleTarget,
        animationSpec = if (direct) tween(0) else sinkSpec,
        label = "egui-card-depth-scale",
    )
    val depthOffset by animateDpAsState(
        targetValue = depthOffsetTarget,
        animationSpec = if (direct) tween(0) else spring(dampingRatio = 0.62f, stiffness = 240f),
        label = "egui-card-depth-offset",
    )
    val depthOffsetX by animateDpAsState(
        targetValue = depthOffsetXTarget,
        animationSpec = if (direct) tween(0) else spring(dampingRatio = 0.62f, stiffness = 240f),
        label = "egui-card-depth-x",
    )
    val depthDim by animateFloatAsState(
        targetValue = depthDimTarget,
        animationSpec = if (direct) tween(0) else spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "egui-card-depth-dim",
    )
    val depthShadow by animateDpAsState(
        targetValue = depthShadowTarget,
        animationSpec = if (direct) tween(0) else spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "egui-card-depth-shadow",
    )
    val depthRotation by animateFloatAsState(
        targetValue = depthRotationTarget,
        animationSpec = if (direct) tween(0) else sinkSpec,
        label = "egui-card-depth-rotation",
    )

    // stale 帧消除（0.6.7）：animate*AsState / animateDpAsState 在目标切到顶卡姿态时最早下一帧才生效
    //（即使 tween(0) 也有一次重组延迟），切换那一帧仍会读出旧的深度值（缩放 0.935 / 下移 24dp /
    // 左右交错 / 压暗 / 低阴影），肉眼就是「提交瞬间缩一下 / 重影闪一下」。
    // direct（边缘切卡 / 历史恢复扶正的顶卡）当帧直接取顶卡精确姿态（scale=1、offset=0、dim=1、shadow=26dp）
    // 绘制，不等动画收口；进入后台的非顶卡继续走原 spring 连续下沉，普通 push / 关闭浮回动画不受影响。
    val poseScale = if (direct) 1f else depthScale
    val poseOffset = if (direct) 0.dp else depthOffset
    val poseOffsetX = if (direct) 0.dp else depthOffsetX
    val poseDim = if (direct) 1f else depthDim
    val poseShadow = if (direct) 26.dp else depthShadow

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
        animationSpec = tween(
            when {
                exiting -> EgTokens.POPUP_EXIT_MS
                card.restored && direct -> 0 // 恢复 / 扶正顶卡立即不透明，禁止从退场半透明状态淡回
                else -> 220
            },
        ),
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

    // 横滑目标卡：静态卡色统一取基础 surfaceContainer，深度压暗 / 抬升压暗都由 draw-phase 的
    // 整卡叠层连续驱动（覆盖文字与按钮），p=0 与后台深度卡严格同值，认领瞬间不会突然变亮 / 变暗。
    // 仅 STACK_PREVIOUS（右滑栈内上张）在栈层抬升；HISTORY_RESTORE 拉回卡由预览浮层单独绘制。
    val isEdgeTarget = edgeIsTarget && edgeTargetKind == EgEdgeTargetKind.STACK_PREVIOUS
    val targetCardColor = colors.surfaceContainer
    val targetElevation = if (isEdgeTarget) 0.dp else poseShadow
    val targetTintAlpha: (() -> Float)? = when {
        isEdgeTarget -> {
            {
                val p = edgeHolder.progress(hostWidthPx)
                EgEdgeDrawPose.targetTintAlpha(p, depth)
            }
        }
        !isLeaving && clampedDepth > 0 -> {
            { (1f - poseDim) * EgEdgeDrawPose.DepthTintStrength }
        }
        else -> null
    }
    val targetShadowPx: (() -> Float)? = if (isEdgeTarget) {
        {
            val p = edgeHolder.progress(hostWidthPx)
            with(density) { EgEdgeDrawPose.targetShadow(p, depth).dp.toPx() }
        }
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
                    isLeaving -> EgEdgeDrawPose.LayerLeaving
                    isTop -> EgEdgeDrawPose.LayerTop
                    else -> EgEdgeDrawPose.layerDepth(depth)
                },
            )
            .graphicsLayer {
                // 横滑跟手姿态全部在 draw phase 读取：pointer move 只失效本图层，不重组卡片列表。
                // 右滑 STACK_PREVIOUS / 边界 overscroll：顶卡跟手横移 / 旋转 / 缩放 / 下沉；
                // 左滑 HISTORY_RESTORE 覆盖拉回：顶卡原地完全冻结（不跟手位移 / 不旋转 / 不缩放 / 不下沉），
                // 拉回卡在预览浮层按 historyX 等姿态覆盖滑入。
                val isEdgeTop = isTop && edgeHolder.settling && edgeHolder.direction != 0
                val isHistoryEdge = isEdgeTop && edgeHolder.targetKind == EgEdgeTargetKind.HISTORY_RESTORE
                val signed = edgeHolder.signedPx()
                val p = edgeHolder.progress(hostWidthPx)
                val topOffsetX = EgEdgeDrawPose.topOffsetX(signed, edgeHolder.hasTarget, edgeMaxOverscrollPx)
                val edgeX = when {
                    isHistoryEdge -> 0f
                    isEdgeTop -> topOffsetX
                    isEdgeTarget -> with(density) {
                        EgEdgeDrawPose.targetX(p, depth, edgeHolder.direction).dp.toPx()
                    }
                    // 多卡横滑（0.6.8）：更深层背景卡全程可见，不再整卡 alpha=0 隐藏。姿态 = 当前离散 depth 的
                    // 连续动画值 + 随 p 衰减到 0 的轻量视差（backgroundParallaxX）。
                    // p=1（提交帧）处视差为 0，与提交后背景卡从当前动画值出发的新 depth 弹簧严格衔接；
                    // 取消时视差随 p→0 连续退回 0，不会先「弹出旧 depth」再追新 depth。
                    else -> with(density) { poseOffsetX.toPx() } +
                        EgEdgeDrawPose.backgroundParallaxX(
                            topOffsetX = topOffsetX,
                            hasTarget = edgeHolder.hasTarget,
                            targetKind = edgeHolder.targetKind,
                            maxOverscrollPx = edgeMaxOverscrollPx,
                            progress = p,
                        )
                }
                val edgeY = when {
                    isHistoryEdge -> 0f
                    isEdgeTop -> with(density) { EgEdgeDrawPose.topY(p).dp.toPx() }
                    isEdgeTarget -> with(density) {
                        EgEdgeDrawPose.targetY(p, depth).dp.toPx()
                    }
                    else -> with(density) { poseOffset.toPx() }
                }
                val edgeScale = when {
                    isHistoryEdge -> 1f
                    isEdgeTop -> EgEdgeDrawPose.topScale(p)
                    isEdgeTarget -> EgEdgeDrawPose.targetScale(p, depth)
                    else -> poseScale
                }
                val edgeRotation = when {
                    isHistoryEdge -> 0f
                    isEdgeTop -> EgEdgeDrawPose.topRotation(p, edgeHolder.direction)
                    isEdgeTarget -> EgEdgeDrawPose.targetRotation(p, depth)
                    else -> if (isTop) 0f else depthRotation
                }
                val dragLift = if (isTop && !isLeaving) handleLiftPx() else 0f
                val dragScale = if (isTop && !isLeaving) cardDragScale() else 1f
                translationX = edgeX + enterTranslationX + sideExitX
                translationY = edgeY + enterTranslationY + upOffsetPx - dragLift
                rotationZ = edgeRotation
                scaleX = edgeScale * enterScale * dragScale
                scaleY = edgeScale * enterScale * dragScale
                // 整卡 layer alpha 只服务于真正的退场 / 进场动画；后台压暗走卡面颜色混合，不再让整卡透出背景。
                // 多卡横滑期间背景卡保持整卡可见（alpha 不变），姿态连续由 depth 弹簧 + 衰减视差保证。
                val baseAlpha = if (direct) 1f else alpha
                this.alpha = baseAlpha * (1f - upFadeFraction * 0.7f)
            },
    )
}

/**
 * 牌堆卡片共享表面：栈层顶卡 / 后台卡 / 边缘目标卡复用同一套 Miuix Card、圆角、阴影、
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
    val density = LocalDensity.current
    val shape = RoundedCornerShape(EgTokens.PopupCorner)
    val pillBaseTopPx = with(density) {
        ((EgExpandGesture.HandleTouchHeight - EgExpandGesture.HandleVisualHeight) / 2f).toPx()
    }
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
            .heightIn(max = 590.dp),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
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
                // 顶部小横条触控区：只保留 44dp 占位与几何测量，视觉横条独立画在卡片裁剪层之外（可随拉伸移出卡片顶边）。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(EgExpandGesture.HandleTouchHeight)
                        .onGloballyPositioned { coords ->
                            val rect = toHostRect?.invoke(coords) ?: return@onGloballyPositioned
                            onHandleGeometry?.invoke(rect)
                        },
                )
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
        // 视觉小横条：固定在卡片顶部触控区中心，随整卡一起移动，不做局部拉伸变形。
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(width = EgExpandGesture.HandleVisualWidth, height = EgExpandGesture.HandleVisualHeight)
                .graphicsLayer { translationY = pillBaseTopPx }
                .background(colors.onBackgroundVariant.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
        )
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
 * 卡片正文主体（标题 / 副标题 / 行列表 / Cancel & Confirm），供普通卡片、展开窗口和边缘目标卡复用。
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
private fun EgPopupExpandLayer(
    card: EgPopupCard,
    cardRect: EgDeckRect,
    hostWidthPx: Float,
    hostHeightPx: Float,
    progress: () -> Float,
    reveal: () -> Float,
    startLiftPx: () -> Float,
    startScale: () -> Float,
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
            startLiftPx = startLiftPx(),
            startScale = startScale(),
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
            // 缩放态内容：与栈层顶卡同构（44dp 横条 + 卡内容），随框架等比拉大，淡变区间内淡出；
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
        // 展开 / 收起期间按当前扩展卡片的圆角矩形裁剪：内容在扩大中的卡片窗口内提前渐显，
        // 不会缩放旧文字成巨大裁切字，也不会出现中间空白卡面停留。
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
                    val r = reveal().coerceIn(0f, 1f)
                    alpha = EgPopupExpandScale.pageContentAlpha(r)
                    translationY = EgPopupExpandScale.pageContentTranslateY(r, hostHeightPx)
                    val s = EgPopupExpandScale.pageContentScale(r)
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

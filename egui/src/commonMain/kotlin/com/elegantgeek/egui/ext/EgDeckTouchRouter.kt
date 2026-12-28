// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// 牌堆宿主级触摸调度器的纯路由 / 状态机：命中分类、会话认领与松手决策。
//
// 本文件不依赖 Compose 手势节点，几何以宿主局部像素描述，便于 JVM 单测覆盖；
// Compose 侧只负责把指针事件喂给 [EgDeckTouchRouter]，并执行其回调。

package com.elegantgeek.egui.ext

/** 牌堆当前所处交互模式，决定调度器是否仲裁触摸。 */
enum class EgDeckMode {
    /** 牌堆态：横条展开 / 卡身关闭 / 空白 toggle 都由调度器仲裁。 */
    STACK,

    /** 已被空白点击收起：整屏视为空白，抬手 toggle 恢复，不销毁卡片与顺序。 */
    HIDDEN,

    /** 完整窗口展开态：调度器 PASSIVE，正文滚动与按钮点击自行处理。 */
    EXPANDED,

    /** 没有卡片：PASSIVE，不消费任何事件。 */
    EMPTY,
}

/** 触点命中区域。 */
enum class EgDeckTouchZone {
    /** 顶部横条：轻触 / 短拉回弹，按住上拉；松手时仍越过阈值才展开，点击不触发空白 toggle。 */
    HANDLE,

    /** 工具条 / 展开层等可交互区域：PASSIVE，按钮可点，不触发空白 toggle。 */
    TOOLBAR,

    /** 卡片身体：上滑关闭，down 不消费以保证卡内按钮可点。 */
    BODY,

    /** 卡片之外的遮罩空白：抬手 toggle 收起 / 恢复。 */
    BLANK,

    /** 预留枚举：横滑切卡由卡身 move 主轴仲裁，classify 不再返回边缘区。 */
    EDGE_LEFT,
    EDGE_RIGHT,
}

/** 轴对齐矩形（宿主局部坐标，px）。 */
data class EgDeckRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= right && py >= y && py <= bottom
}

/** 调度器仲裁所需的几何快照（宿主局部坐标，px）。 */
data class EgDeckGeometry(
    val hostWidth: Float,
    val hostHeight: Float,
    val topCard: EgDeckRect? = null,
    val handle: EgDeckRect? = null,
    val toolbar: EgDeckRect? = null,
    val edgeStripPx: Float = 0f,
    val edgeBandPx: Float = 0f,
)

/** 调度器阈值配置（px）。 */
data class EgDeckTouchConfig(
    val touchSlopPx: Float,
    /** 横条松手提交展开的当前向上行程阈值（px）；只看松手时位置，不看速度。 */
    val handleCommitDragPx: Float,
    /** 横条跟手参考行程（px），用于把向上位移归一化为 0..1 拖动进度。 */
    val handleFollowDragPx: Float,
    val bodyThresholdPx: Float,
    /** 横滑切卡的提交行程阈值（px）。 */
    val edgeThresholdPx: Float = 0f,
    /** 横滑切卡方向正确的甩动速度阈值（px/s）；行程未达标时速度足够快也提交。 */
    val edgeFlingVelocityPx: Float = EgEdgeGesture.FlingVelocityPx,
)

/** 一次 down 的仲裁结果。 */
data class EgDeckTouchDecision(
    val zone: EgDeckTouchZone,
    /** 调度器是否 PASSIVE：PASSIVE 时不消费、不认领、不触发 toggle。 */
    val passive: Boolean,
    /** 是否应在 Initial pass 消费本次 down。 */
    val consumeDown: Boolean,
    /** 抬手时是否允许触发空白 toggle。 */
    val allowBlankToggle: Boolean,
)

/** 一次横滑抬手会话的结果摘要（非横滑会话为 null）。 */
data class EgEdgeRelease(
    /** +1 = 上一张（右滑），-1 = 下一张（左滑）。 */
    val direction: Int,
    /** 沿语义方向投影的行程（px，非负）。 */
    val traveledPx: Float,
    /** 该方向是否存在可切换目标。 */
    val canNavigate: Boolean,
    /** 行程达标且有目标：提交切卡；否则回弹 / overscroll。 */
    val committed: Boolean,
    /** 沿 x 轴的抬手速度（px/s，带符号），供宿主做速度感知弹簧初速度。 */
    val velocityXPx: Float = 0f,
)

/** 一次抬手会话的结果摘要，供测试 / 调试断言。 */
data class EgDeckRelease(
    val zone: EgDeckTouchZone,
    /** 横条松手是否承诺展开。 */
    val committed: Boolean,
    /** 卡身松手是否承诺关闭。 */
    val dismissed: Boolean,
    /** 本次抬手是否触发了空白 toggle。 */
    val blankToggle: Boolean,
    /** 边缘横滑抬手结果；非边缘会话为 null。 */
    val edge: EgEdgeRelease? = null,
)

/** 一次指针会话的跟踪阶段。 */
private enum class EgDeckSession {
    IDLE,
    HANDLE,
    BODY,
    BLANK,
    EDGE,
    PASSIVE,
}

/**
 * 牌堆触摸纯状态机：接收合成 / 真实的 down → move* → up 序列，输出命中分类与仲裁决策，
 * 并通过回调把展开 / 关闭 / toggle 动作交给宿主执行。
 *
 * 坐标约定：x / y 为宿主局部坐标（px）；增量 dy 向上为负；速度向上为负。
 */
class EgDeckTouchRouter {

    // ---- 宿主接线回调（Compose 侧注入；测试可直接挂到状态对象上）----

    /** 横条 down 认领（Initial pass 已消费 down）。 */
    var onHandleClaim: () -> Unit = {}

    /** 横条拖动进度跟随（0..1，向上行程 / 跟手参考行程；向下拖动为 0）。 */
    var onHandleProgress: (progress: Float) -> Unit = {}

    /**
     * 横条抬手。[committed] 为 true 时当前向上行程达到阈值、提交展开；否则回弹（含轻触 / 短拉 / 拉出后回拉）。
     * [velocityYPx] 为抬手瞬时 y 轴速度（px/s，向上为负），仅供回弹 / 展开弹簧做初速度。
     */
    var onHandleRelease: (progress: Float, velocityYPx: Float, committed: Boolean) -> Unit = { _, _, _ -> }

    /** 卡身上滑越过 slop 认领。 */
    var onBodyClaim: () -> Unit = {}

    /** 卡身上滑跟随（已上移距离，px）。 */
    var onBodyDrag: (dragUpPx: Float) -> Unit = {}

    /** 卡身抬手；[dismissed] 为 true 时关闭顶卡，否则回弹。 */
    var onBodyRelease: (dragUpPx: Float, dismissed: Boolean) -> Unit = { _, _ -> }

    /** 空白抬手（位移 ≤ slop）触发 toggle。 */
    var onBlankTap: () -> Unit = {}

    /** 横滑认领：[dir] 语义方向（+1 上一张 / -1 下一张）。 */
    var onEdgeClaim: (dir: Int) -> Unit = {}

    /** 横滑跟随：沿语义方向投影的行程（非负 px）。 */
    var onEdgeDrag: (traveledAbs: Float, dir: Int) -> Unit = { _, _ -> }

    /** 横滑抬手；[committed] 为 true 时提交切卡，否则回弹 / overscroll；[velocityXPx] 为 x 轴速度（px/s）。 */
    var onEdgeRelease: (traveledAbs: Float, dir: Int, committed: Boolean, velocityXPx: Float) -> Unit =
        { _, _, _, _ -> }

    /** 由宿主注入：该方向是否存在可切换目标（dir < 0 看下一张，否则看上一张）。 */
    var edgeCanNavigate: (dir: Int) -> Boolean = { false }

    // ---- 会话状态 ----

    private var session = EgDeckSession.IDLE
    private var pointerId: Long = -1
    private var zone = EgDeckTouchZone.BLANK
    private var startX = 0f
    private var startY = 0f
    private var lastY = 0f
    private var claimed = false
    private var handleProgress = 0f
    private var handleDragUpPx = 0f
    private var bodyDragUpPx = 0f
    private var edgeDir = 0
    private var edgeInCard = false
    private var edgeTraveled = 0f

    /** 当前会话是否已认领（宿主据此消费 move 事件）。 */
    val isClaimed: Boolean get() = claimed && session != EgDeckSession.PASSIVE

    /**
     * 纯命中分类：横条优先级最高，其次工具条，再次顶卡卡身，最后空白。
     * 横滑切卡由卡身（或横条转出）的 move 阶段按主轴仲裁，不设边缘热区。
     */
    fun classify(x: Float, y: Float, geom: EgDeckGeometry): EgDeckTouchZone {
        val card = geom.topCard
        if (card != null && card.contains(x, y)) {
            geom.handle?.let { if (it.contains(x, y)) return EgDeckTouchZone.HANDLE }
        }
        // 工具条优先于卡身：若卡顶与工具条有重叠，按钮仍需可点。
        geom.toolbar?.let { if (it.contains(x, y)) return EgDeckTouchZone.TOOLBAR }
        if (card != null && card.contains(x, y)) {
            return EgDeckTouchZone.BODY
        }
        return EgDeckTouchZone.BLANK
    }

    /** down：仲裁命中区域并开启会话。 */
    fun down(
        id: Long,
        x: Float,
        y: Float,
        mode: EgDeckMode,
        geom: EgDeckGeometry,
        config: EgDeckTouchConfig,
    ): EgDeckTouchDecision {
        resetSession()
        pointerId = id
        startX = x
        startY = y
        lastY = y

        if (mode == EgDeckMode.EXPANDED || mode == EgDeckMode.EMPTY) {
            session = EgDeckSession.PASSIVE
            zone = EgDeckTouchZone.BLANK
            EgPopupDeckDebug.emit("down", "passive")
            return EgDeckTouchDecision(
                zone = zone,
                passive = true,
                consumeDown = false,
                allowBlankToggle = false,
            )
        }

        val rawZone = classify(x, y, geom)
        zone = rawZone

        if (mode == EgDeckMode.HIDDEN) {
            session = EgDeckSession.BLANK
            zone = EgDeckTouchZone.BLANK
            EgPopupDeckDebug.emit("down", zone.name)
            return EgDeckTouchDecision(
                zone = zone,
                passive = false,
                consumeDown = false,
                allowBlankToggle = true,
            )
        }

        when (rawZone) {
            EgDeckTouchZone.TOOLBAR -> {
                EgPopupDeckDebug.emit("down", zone.name)
                return EgDeckTouchDecision(
                    zone = zone,
                    passive = true,
                    consumeDown = false,
                    allowBlankToggle = false,
                )
            }
            EgDeckTouchZone.HANDLE -> {
                session = EgDeckSession.HANDLE
                claimed = true
                handleProgress = 0f
                handleDragUpPx = 0f
                onHandleClaim()
                EgPopupDeckDebug.emit("claim-handle")
                return EgDeckTouchDecision(
                    zone = zone,
                    passive = false,
                    consumeDown = true,
                    allowBlankToggle = false,
                )
            }
            EgDeckTouchZone.BODY -> {
                session = EgDeckSession.BODY
                EgPopupDeckDebug.emit("down", zone.name)
                return EgDeckTouchDecision(
                    zone = zone,
                    passive = false,
                    consumeDown = false,
                    allowBlankToggle = false,
                )
            }
            EgDeckTouchZone.BLANK -> {
                session = EgDeckSession.BLANK
                EgPopupDeckDebug.emit("down", zone.name)
                return EgDeckTouchDecision(
                    zone = zone,
                    passive = false,
                    consumeDown = false,
                    allowBlankToggle = true,
                )
            }
            EgDeckTouchZone.EDGE_LEFT,
            EgDeckTouchZone.EDGE_RIGHT -> {
                // 预留枚举：classify 不再返回边缘区，防御性按卡身 / 空白处理。
                edgeInCard = geom.topCard?.contains(x, y) == true
                session = if (edgeInCard) EgDeckSession.BODY else EgDeckSession.BLANK
                zone = if (edgeInCard) EgDeckTouchZone.BODY else EgDeckTouchZone.BLANK
                EgPopupDeckDebug.emit("down", zone.name)
                return EgDeckTouchDecision(
                    zone = zone,
                    passive = false,
                    consumeDown = false,
                    allowBlankToggle = !edgeInCard,
                )
            }
        }
    }

    /** move：跟进会话，越过 slop 后认领并驱动对应拖动。 */
    fun move(
        id: Long,
        x: Float,
        y: Float,
        geom: EgDeckGeometry,
        config: EgDeckTouchConfig,
    ) {
        if (id != pointerId || session == EgDeckSession.IDLE || session == EgDeckSession.PASSIVE) {
            return
        }
        val totalDx = x - startX
        val totalDy = y - startY
        val slop = config.touchSlopPx

        when (session) {
            EgDeckSession.HANDLE -> {
                lastY = y
                // 横条 down 后首次明显为横向、且尚未拉起：结束横条复位，转卡身横滑，不让横条吃掉横向。
                if (handleDragUpPx <= slop && abs(totalDx) > slop && abs(totalDx) > abs(totalDy)) {
                    onHandleRelease(handleProgress, 0f, false)
                    startSwipe(totalDx)
                    return
                }
                // 只跟随「相对按下点的当前向上位移」：向上拉跟随，向下拉回到 0，拉出再拉回自然回落。
                handleDragUpPx = (startY - y).coerceAtLeast(0f)
                handleProgress = EgExpandGesture.followProgress(handleDragUpPx, config.handleFollowDragPx)
                onHandleProgress(handleProgress)
            }
            EgDeckSession.BODY -> {
                if (!claimed) {
                    val horizontal = abs(totalDx) >= abs(totalDy)
                    if (horizontal && abs(totalDx) > slop) {
                        // 横向主轴：认领为卡身横滑切卡（方向由 dx 符号决定）。
                        startSwipe(totalDx)
                        return
                    }
                    if (totalDy > slop) {
                        // 向下滑动：不认领。
                        session = EgDeckSession.PASSIVE
                        return
                    }
                    if (-totalDy > slop) {
                        claimed = true
                        bodyDragUpPx = (-totalDy).coerceAtLeast(0f)
                        onBodyClaim()
                        onBodyDrag(bodyDragUpPx)
                        EgPopupDeckDebug.emit("claim-body")
                    }
                } else {
                    bodyDragUpPx = (-totalDy).coerceAtLeast(0f)
                    onBodyDrag(bodyDragUpPx)
                }
            }
            EgDeckSession.BLANK -> {
                if (abs(totalDx) > slop || abs(totalDy) > slop) {
                    // 抬手位移越界：取消本次空白 toggle。
                    session = EgDeckSession.IDLE
                }
            }
            EgDeckSession.EDGE -> {
                // 同一手势内反向越过 slop 时切换方向并重新认领目标，避免回拖时卡在 0 行程。
                val newDir = when {
                    totalDx > slop -> 1
                    totalDx < -slop -> -1
                    else -> edgeDir
                }
                if (newDir != edgeDir) {
                    edgeDir = newDir
                    edgeTraveled = projectedTravel(totalDx)
                    onEdgeClaim(edgeDir)
                    onEdgeDrag(edgeTraveled, edgeDir)
                    EgPopupDeckDebug.emit("switch-swipe", "d=$edgeDir")
                    return
                }
                edgeTraveled = projectedTravel(totalDx)
                onEdgeDrag(edgeTraveled, edgeDir)
            }
            else -> Unit
        }
    }

    /** up：按会话执行松手决策，返回摘要。 */
    fun up(
        id: Long,
        velocityYPx: Float,
        geom: EgDeckGeometry,
        config: EgDeckTouchConfig,
        velocityXPx: Float = 0f,
    ): EgDeckRelease {
        if (id != pointerId) return EgDeckRelease(zone, committed = false, dismissed = false, blankToggle = false)
        val release = when (session) {
            EgDeckSession.HANDLE -> {
                val committed = claimed && EgExpandGesture.shouldExpand(
                    dragUpPx = handleDragUpPx,
                    commitDragPx = config.handleCommitDragPx,
                )
                onHandleRelease(handleProgress, velocityYPx, committed)
                EgDeckRelease(zone, committed = committed, dismissed = false, blankToggle = false)
            }
            EgDeckSession.BODY -> {
                val dismissed = claimed && bodyDragUpPx >= config.bodyThresholdPx
                onBodyRelease(bodyDragUpPx, dismissed)
                EgDeckRelease(zone, committed = false, dismissed = dismissed, blankToggle = false)
            }
            EgDeckSession.BLANK -> {
                onBlankTap()
                EgDeckRelease(zone, committed = false, dismissed = false, blankToggle = true)
            }
            EgDeckSession.EDGE -> {
                val canNavigate = edgeCanNavigate(edgeDir)
                val committed = claimed && EgEdgeGesture.commit(
                    canNavigate = canNavigate,
                    traveledPx = edgeTraveled,
                    thresholdPx = config.edgeThresholdPx,
                    velocityPx = velocityXPx,
                    dir = edgeDir,
                    flingVelocityPx = config.edgeFlingVelocityPx,
                )
                if (claimed) {
                    onEdgeRelease(edgeTraveled, edgeDir, committed, velocityXPx)
                }
                // 横滑会话不触发空白 toggle。
                val edgeRelease = EgEdgeRelease(edgeDir, edgeTraveled, canNavigate, committed, velocityXPx)
                EgDeckRelease(zone, committed = false, dismissed = false, blankToggle = false, edge = edgeRelease)
            }
            else -> EgDeckRelease(zone, committed = false, dismissed = false, blankToggle = false)
        }
        val edgeDetail = release.edge?.let {
            " t=${it.traveledPx} n=${it.canNavigate} c=${it.committed}"
        } ?: ""
        EgPopupDeckDebug.emit(
            "release",
            "${release.zone} c=${release.committed} d=${release.dismissed} b=${release.blankToggle} up=${handleDragUpPx}$edgeDetail",
        )
        resetSession()
        return release
    }

    /** 会话被取消（多指 / 中断）：回弹未完成的拖动，不认领任何动作。 */
    fun cancel() {
        when (session) {
            EgDeckSession.HANDLE -> onHandleRelease(handleProgress, 0f, false)
            EgDeckSession.BODY -> onBodyRelease(bodyDragUpPx, false)
            EgDeckSession.EDGE -> if (claimed) onEdgeRelease(edgeTraveled, edgeDir, false, 0f)
            else -> Unit
        }
        EgPopupDeckDebug.emit("cancel", "session")
        resetSession()
    }

    private fun resetSession() {
        session = EgDeckSession.IDLE
        pointerId = -1
        claimed = false
        handleProgress = 0f
        handleDragUpPx = 0f
        bodyDragUpPx = 0f
        startX = 0f
        startY = 0f
        lastY = 0f
        edgeDir = 0
        edgeInCard = false
        edgeTraveled = 0f
    }

    /** 沿语义方向投影的行程（非负 px）。 */
    private fun projectedTravel(totalDx: Float): Float =
        if (edgeDir > 0) totalDx.coerceAtLeast(0f) else (-totalDx).coerceAtLeast(0f)

    /**
     * 从卡身 / 横条会话转入横滑切卡会话：方向由 dx 符号决定
     *（右滑 dx>0 = 上一张 +1，左滑 dx<0 = 下一张 -1）。
     */
    private fun startSwipe(totalDx: Float) {
        session = EgDeckSession.EDGE
        claimed = true
        edgeInCard = true
        edgeDir = if (totalDx > 0f) 1 else -1
        edgeTraveled = projectedTravel(totalDx)
        onEdgeClaim(edgeDir)
        onEdgeDrag(edgeTraveled, edgeDir)
        EgPopupDeckDebug.emit("claim-swipe", "d=$edgeDir")
    }
}

/** 调度器调试可观测性：分类 / 认领 / 抬手打点。默认静默（不输出到 System.out）；可挂外部 listener，或显式开启日志。 */
object EgPopupDeckDebug {
    private const val TAG = "egui-popup-deck"

    /** 外部监听；非空时事件只走 listener，不再走日志输出。 */
    var listener: ((String) -> Unit)? = null

    /** 显式日志开关：为 true 且未挂 listener 时才 println 到 System.out；默认 false（静默）。 */
    var enabled: Boolean = false

    /** 自上次 reset 以来的事件计数。 */
    var eventCount: Int = 0
        private set

    /** 最近一条事件内容。 */
    var lastEvent: String = ""
        private set

    fun emit(tag: String, detail: String = "") {
        eventCount++
        lastEvent = if (detail.isEmpty()) tag else "$tag $detail"
        val sink = listener
        when {
            sink != null -> sink(lastEvent)
            enabled -> println("$TAG $lastEvent")
            else -> Unit
        }
    }

    fun reset() {
        eventCount = 0
        lastEvent = ""
    }
}

private fun abs(value: Float): Float = if (value < 0f) -value else value

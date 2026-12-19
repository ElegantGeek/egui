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
    /** 顶部横条：上拉展开，点击不触发空白 toggle。 */
    HANDLE,

    /** 工具条 / 展开层等可交互区域：PASSIVE，按钮可点，不触发空白 toggle。 */
    TOOLBAR,

    /** 卡片身体：上滑关闭，down 不消费以保证卡内按钮可点。 */
    BODY,

    /** 卡片之外的遮罩空白：抬手 toggle 收起 / 恢复。 */
    BLANK,

    /** 左缘热区：右滑看上一张 / 恢复历史。 */
    EDGE_LEFT,

    /** 右缘热区：左滑看下一张 / 暂存恢复。 */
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
    val handleFullDragPx: Float,
    val handleCommitFraction: Float = EgExpandGesture.CommitFraction,
    val handleFlingVelocityPx: Float,
    val bodyThresholdPx: Float,
    /** 边缘横滑切卡的提交行程阈值（px）。 */
    val edgeThresholdPx: Float = 0f,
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

/** 一次边缘横滑抬手会话的结果摘要（非边缘会话为 null）。 */
data class EgEdgeRelease(
    val side: EgEdgeSide,
    /** +1 = 上一张（左缘右滑），-1 = 下一张（右缘左滑）。 */
    val direction: Int,
    /** 沿语义方向投影的行程（px，非负）。 */
    val traveledPx: Float,
    /** 该方向是否存在可切换目标。 */
    val canNavigate: Boolean,
    /** 行程达标且有目标：提交切卡；否则回弹 / overscroll。 */
    val committed: Boolean,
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

    /** 横条拖动进度跟随（0..1）。 */
    var onHandleProgress: (progress: Float) -> Unit = {}

    /**
     * 横条抬手。[committed] 为 true 时承诺展开，否则回弹。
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

    /** 边缘横滑认领：[side] 起手侧，[dir] 语义方向（+1 上一张 / -1 下一张）。 */
    var onEdgeClaim: (side: EgEdgeSide, dir: Int) -> Unit = { _, _ -> }

    /** 边缘横滑跟随：沿语义方向投影的行程（非负 px）。 */
    var onEdgeDrag: (traveledAbs: Float, side: EgEdgeSide, dir: Int) -> Unit = { _, _, _ -> }

    /** 边缘横滑抬手；[committed] 为 true 时提交切卡，否则回弹 / overscroll。 */
    var onEdgeRelease: (traveledAbs: Float, side: EgEdgeSide, dir: Int, committed: Boolean) -> Unit =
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
    private var bodyDragUpPx = 0f
    private var edgeSide = EgEdgeSide.NONE
    private var edgeDir = 0
    private var edgeInCard = false
    private var edgeTraveled = 0f

    /** 当前会话是否已认领（宿主据此消费 move 事件）。 */
    val isClaimed: Boolean get() = claimed && session != EgDeckSession.PASSIVE

    /**
     * 纯命中分类：横条优先级最高（避免横条与边缘 / 工具条冲突），其次工具条，
     * 再次左右边缘热区（含卡内边缘带），最后顶卡卡身与空白。
     */
    fun classify(x: Float, y: Float, geom: EgDeckGeometry): EgDeckTouchZone {
        val card = geom.topCard
        if (card != null && card.contains(x, y)) {
            geom.handle?.let { if (it.contains(x, y)) return EgDeckTouchZone.HANDLE }
        }
        geom.toolbar?.let { if (it.contains(x, y)) return EgDeckTouchZone.TOOLBAR }
        val band = geom.edgeStripPx + geom.edgeBandPx
        if (band > 0f) {
            if (x < band) return EgDeckTouchZone.EDGE_LEFT
            if (x > geom.hostWidth - band) return EgDeckTouchZone.EDGE_RIGHT
        }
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
                val hit = EgEdgeGesture.classify(x, geom.hostWidth, geom.edgeStripPx + geom.edgeBandPx)
                edgeSide = hit.side
                edgeDir = hit.direction
                edgeInCard = geom.topCard?.contains(x, y) == true
                edgeTraveled = 0f
                session = EgDeckSession.EDGE
                // 决策区沿用卡身 / 空白语义：卡内边缘不 toggle，卡外空白 tap 可 toggle；
                // down 不消费，待横向匹配方向越过 slop 后再认领边缘导航。
                zone = if (edgeInCard) EgDeckTouchZone.BODY else EgDeckTouchZone.BLANK
                EgPopupDeckDebug.emit("down", "${edgeSide.name} d=$edgeDir c=$edgeInCard")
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
                val dy = y - lastY
                lastY = y
                handleProgress = EgExpandGesture.progress(handleProgress, dy, config.handleFullDragPx)
                onHandleProgress(handleProgress)
            }
            EgDeckSession.BODY -> {
                if (!claimed) {
                    val horizontal = abs(totalDx) > abs(totalDy)
                    if (horizontal && abs(totalDx) > slop) {
                        // 横向滑动：不认领，交还其它检测器 / 卡片内容。
                        session = EgDeckSession.PASSIVE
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
                if (claimed) {
                    edgeTraveled = projectedTravel(totalDx)
                    onEdgeDrag(edgeTraveled, edgeSide, edgeDir)
                    return
                }
                val horizontal = abs(totalDx) >= abs(totalDy)
                if (!horizontal) {
                    // 纵向主导：卡内向上交回卡身上滑关闭；向下 / 空白纵滑不认领先走。
                    if (edgeInCard && totalDy < -slop && -totalDy > abs(totalDx)) {
                        session = EgDeckSession.BODY
                        claimed = true
                        bodyDragUpPx = (-totalDy).coerceAtLeast(0f)
                        onBodyClaim()
                        onBodyDrag(bodyDragUpPx)
                        EgPopupDeckDebug.emit("claim-body")
                    } else if (abs(totalDy) > slop) {
                        session = EgDeckSession.PASSIVE
                    }
                    return
                }
                if (!EgEdgeGesture.matchesDirection(edgeSide, totalDx)) {
                    if (abs(totalDx) > slop) session = EgDeckSession.PASSIVE
                    return
                }
                if (abs(totalDx) <= slop) return
                claimed = true
                edgeTraveled = projectedTravel(totalDx)
                onEdgeClaim(edgeSide, edgeDir)
                onEdgeDrag(edgeTraveled, edgeSide, edgeDir)
                EgPopupDeckDebug.emit("claim-edge", "s=$edgeSide d=$edgeDir")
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
    ): EgDeckRelease {
        if (id != pointerId) return EgDeckRelease(zone, committed = false, dismissed = false, blankToggle = false)
        val release = when (session) {
            EgDeckSession.HANDLE -> {
                val committed = EgExpandGesture.shouldExpand(
                    progress = handleProgress,
                    velocityYPx = velocityYPx,
                    commitFraction = config.handleCommitFraction,
                    flingVelocityPx = config.handleFlingVelocityPx,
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
                val committed = claimed && EgEdgeGesture.commit(canNavigate, edgeTraveled, config.edgeThresholdPx)
                if (claimed) {
                    onEdgeRelease(edgeTraveled, edgeSide, edgeDir, committed)
                }
                // 未认领的边缘空白 tap（位移 ≤ slop）仍触发空白 toggle；卡内边缘 tap 不 toggle。
                val blankToggle = !claimed && !edgeInCard
                val edgeRelease = EgEdgeRelease(edgeSide, edgeDir, edgeTraveled, canNavigate, committed)
                EgDeckRelease(zone, committed = false, dismissed = false, blankToggle = blankToggle, edge = edgeRelease)
            }
            else -> EgDeckRelease(zone, committed = false, dismissed = false, blankToggle = false)
        }
        val edgeDetail = release.edge?.let {
            " t=${it.traveledPx} n=${it.canNavigate} c=${it.committed}"
        } ?: ""
        EgPopupDeckDebug.emit(
            "release",
            "${release.zone} c=${release.committed} d=${release.dismissed} b=${release.blankToggle}$edgeDetail",
        )
        resetSession()
        return release
    }

    /** 会话被取消（多指 / 中断）：回弹未完成的拖动，不认领任何动作。 */
    fun cancel() {
        when (session) {
            EgDeckSession.HANDLE -> onHandleRelease(handleProgress, 0f, false)
            EgDeckSession.BODY -> onBodyRelease(bodyDragUpPx, false)
            EgDeckSession.EDGE -> if (claimed) onEdgeRelease(edgeTraveled, edgeSide, edgeDir, false)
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
        bodyDragUpPx = 0f
        startX = 0f
        startY = 0f
        lastY = 0f
        edgeSide = EgEdgeSide.NONE
        edgeDir = 0
        edgeInCard = false
        edgeTraveled = 0f
    }

    /** 沿边缘语义方向投影的行程（非负 px）。 */
    private fun projectedTravel(totalDx: Float): Float =
        if (edgeDir > 0) totalDx.coerceAtLeast(0f) else (-totalDx).coerceAtLeast(0f)
}

/** 调度器调试可观测性：分类 / 认领 / 抬手打点，默认输出到 System.out，可挂外部 listener。 */
object EgPopupDeckDebug {
    private const val TAG = "egui-popup-deck"

    /** 外部监听；非空时事件只走 listener，不再 println。 */
    var listener: ((String) -> Unit)? = null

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
        if (sink != null) sink(lastEvent) else println("$TAG $lastEvent")
    }

    fun reset() {
        eventCount = 0
        lastEvent = ""
    }
}

private fun abs(value: Float): Float = if (value < 0f) -value else value

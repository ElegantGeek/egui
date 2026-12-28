// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// 牌堆横滑切卡手势的纯判定逻辑（不依赖 Compose 状态，便于 JVM 单测）。

package com.elegantgeek.egui.ext

/**
 * 牌堆横滑切卡手势的几何 / 决策纯函数。
 *
 * 触发面是顶卡身体任意位置：由 [EgDeckTouchRouter] 在 move 阶段按主轴仲裁，
 * 方向由 dx 符号推断（右滑 dx>0 = 上一张 +1，左滑 dx<0 = 下一张 -1）。
 */
object EgEdgeGesture {
    /** 边界 overscroll 最大拉伸距离（dp）。 */
    const val OverscrollDp: Float = 34f

    /** 方向正确的快速甩动提交阈值（px/s）：行程未达距离阈值时，速度足够快且方向一致也提交。 */
    const val FlingVelocityPx: Float = 900f

    /** 切卡松手阈值：取 [minDp] 与屏宽 [widthFraction] 的较大值。 */
    fun thresholdPx(minDp: Float, widthPx: Float, widthFraction: Float): Float =
        maxOf(minDp, widthPx.coerceAtLeast(1f) * widthFraction)

    /**
     * 松手决策：存在可切换目标，且行程达标 **或** 方向正确的快速甩动达到速度阈值，才提交切卡；否则回弹。
     *
     * @param velocityPx 沿 x 轴的抬手速度（px/s，带符号）。
     * @param dir 语义方向（+1 上一张 / -1 下一张），用于校验速度方向是否一致。
     * @param flingVelocityPx 甩动速度阈值（px/s）；<=0 时不启用速度提交。
     */
    fun commit(
        canNavigate: Boolean,
        traveledPx: Float,
        thresholdPx: Float,
        velocityPx: Float = 0f,
        dir: Int = 0,
        flingVelocityPx: Float = FlingVelocityPx,
    ): Boolean {
        if (!canNavigate) return false
        if (traveledPx >= thresholdPx) return true
        if (flingVelocityPx <= 0f) return false
        val directionCorrect = (dir > 0 && velocityPx > 0f) || (dir < 0 && velocityPx < 0f)
        return directionCorrect && abs(velocityPx) >= flingVelocityPx
    }

    /** 边界 overscroll 行程：按阻尼系数折算并夹在 [maxPx] 内。 */
    fun overscrollPx(traveledPx: Float, maxPx: Float, damping: Float = 0.16f): Float =
        (traveledPx * damping).coerceIn(-maxPx, maxPx)

    /** 把带符号的抬手 x 速度投影到「沿语义方向的非负行程」速度，供提交 / 回弹弹簧使用。 */
    fun projectedVelocity(velocityXPx: Float, dir: Int): Float =
        velocityXPx * when {
            dir > 0 -> 1f
            dir < 0 -> -1f
            else -> 0f
        }

    /** 提交切卡时顶卡滑出屏外的目标行程：完整屏宽。 */
    fun commitTravel(hostWidth: Float): Float = hostWidth.coerceAtLeast(1f)

    // ---- 提交弹簧参数（0.6.7：缩短尾拖，状态切换紧跟视觉到位）----

    /** 提交切卡弹簧阻尼比（与回弹同源的克制回弹手感）。 */
    const val CommitSpringDampingRatio: Float = 0.88f

    /** 提交切卡弹簧刚度：比回弹略硬，缩短到位时间（约 0.25~0.35s），仍是速度感知弹簧而非线性生硬切换。 */
    const val CommitSpringStiffness: Float = 700f

    /**
     * 提交切卡弹簧的到位判定阈值（px）：行程距终点 ≤ 0.5px（视觉亚像素）即视为到位并结算切卡。
     * Compose 弹簧默认阈值 0.01px 会拖出 0.57~0.77s 的视觉静止长尾，期间状态尚未切换。
     */
    const val CommitVisibilityThresholdPx: Float = 0.5f

    /** 提交初速度上限系数：相对完整屏宽行程 [commitTravel]（3 倍屏宽/秒），避免极快甩动造成过冲与长尾。 */
    const val CommitMaxVelocityFactor: Float = 3f

    /**
     * 提交切卡弹簧的初速度：沿语义方向投影的非负速度，夹在 `0..commitTravel * [CommitMaxVelocityFactor]`。
     * 反方向速度（拖得够远但仍反向甩手）按 0 起步，避免提交瞬间先反向顿一下再前进；
     * 超过上限的极快甩动被钳制，避免过冲与尾拖变长。
     */
    fun commitInitialVelocity(projectedVelocity: Float, hostWidth: Float): Float =
        projectedVelocity.coerceIn(0f, commitTravel(hostWidth) * CommitMaxVelocityFactor)
}

/**
 * 边缘切卡「待提交事务」账本（0.6.7）：解决提交弹簧尾拖期间又开始新手势时，已提交的切卡被新手势取消 / 吞掉的问题。
 *
 * 协议：
 * 1. 松手判定提交且存在可切换目标时立即 [begin] 登记待提交方向并拿到本次 token；
 * 2. 提交弹簧到位后调用 [settle]：token 仍是当前代次且方向一致才落账（返回切卡方向），同一事务只能落账一次；
 * 3. 任何新操作（新指针按下 / 横条认领 / 卡身认领 / 空白点击 / 横滑认领）开始前先 [finalizePending]：
 *    有 pending 就立即返回切卡方向并作废旧 token，由宿主同步执行 `goNext` / `goPrevious`，再进入新会话；
 * 4. [cancel] 用于回弹 / 取消：作废 pending 与代次。
 *
 * 这样右滑提交后立刻左滑，会先把上一张在循环牌堆内正式切换为顶卡（旧版 forward 暂存已废弃恒空），
 * 左滑再照常把下一张从牌堆内拉到顶位，不会瞬间跳回旧顶卡，也不会退化成边界 overscroll。
 */
class EgEdgeCommitLedger {
    /** 待提交方向：+1 上一张（右滑）/ -1 下一张（左滑）/ 0 无。 */
    var pendingDirection: Int = 0
        private set

    /** 事务代次：每次登记 / 落账 / 收尾 / 作废单调递增，旧 token 永远失效。 */
    private var token: Int = 0

    /** 是否有尚未落账的已提交切卡。 */
    val hasPending: Boolean get() = pendingDirection != 0

    /** 登记一次待提交切卡事务，返回本次 token；[dir] 必须为 +1 或 -1。 */
    fun begin(dir: Int): Int {
        // 不变量（开发期诊断）：待提交方向只允许 +1（右滑上一张）或 -1（左滑下一张）。
        if (dir != 1 && dir != -1) error("edge commit direction must be +1 or -1, was $dir")
        token++
        pendingDirection = dir
        return token
    }

    /**
     * 提交弹簧到位落账：token 仍为当前代次且方向一致时清空 pending 并返回切卡方向供宿主执行；
     * 否则（已被 [finalizePending] 提前落账 / 被 [cancel] 作废）返回 0，宿主不得二次切换。
     */
    fun settle(token: Int, dir: Int): Int {
        if (token != this.token || pendingDirection != dir) return 0
        pendingDirection = 0
        this.token++
        return dir
    }

    /**
     * 新操作前提前收尾：有 pending 则清空并返回其方向（同时递增代次使旧弹簧协程失效），
     * 无待提交返回 0。宿主拿到非 0 后应立即同步执行 `goNext` / `goPrevious`。
     */
    fun finalizePending(): Int {
        val dir = pendingDirection
        pendingDirection = 0
        token++
        return dir
    }

    /** 作废：清空 pending 并递增代次（取消 / 回弹路径使用）。 */
    fun cancel() {
        pendingDirection = 0
        token++
    }
}

/** 横滑目标来源类型，决定目标卡的连续抬升姿态。 */
enum class EgEdgeTargetKind {
    /** 无目标（边界 overscroll）。 */
    NONE,

    /** 上一张来自栈内后卡：从深度姿态原地连续抬升到顶卡姿态，不从屏外平推。 */
    STACK_PREVIOUS,

    /**
     * 左滑把底部活跃卡覆盖拉回：目标卡从右侧屏外按 [EgEdgeDrawPose.historyX] 等姿态拉回并覆盖在当前
     * 顶卡之上；当前顶卡原地完全冻结（不跟手位移 / 旋转 / 缩放 / 下沉），恢复卡带 back-out 弹簧轻微
     * 过冲，p=1 居中与顶卡重合，提交后无缝接管为顶卡。
     */
    HISTORY_RESTORE,
}

/**
 * 横滑连续姿态纯计算（顶卡 / 目标卡 / 后台视差）。
 *
 * 两种目标分别走独立的姿态插值：
 * - [EgEdgeTargetKind.STACK_PREVIOUS]（右滑）：后卡按进度从其栈内深度姿态（缩放 <1、下移、旋转、压暗、
 *   阴影、交错位移）连续抬升到顶卡姿态；`p=0` 与栈内隐藏前完全一致，`p=1` 与顶卡姿态完全一致，端点无跳变。
 * - [EgEdgeTargetKind.HISTORY_RESTORE]（左滑）：覆盖式拉回——当前顶卡全程原地完全不动（不跟手左移、
 *   不旋转、不缩放、不下沉）；底部活跃卡从右侧屏外按 [historyX]（back-out 弹簧曲线）拉回并覆盖在顶卡
 *   之上，同时以 [historyScale] / [historyRotation] / [historyY] 做背后抬升与轻微过冲回弹；`p=1`
 *   精确居中与顶卡重合，提交后无缝接管为顶卡；取消时拉回卡滑回屏外，顶卡始终未动。
 *
 * 顶卡在右滑 / 边界 overscroll 下随手横移并带克制的旋转 / 缩放 / 下沉避让；左滑覆盖拉回时顶卡冻结，
 * 后台其余卡做轻量视差；所有值在宿主 `graphicsLayer {}` draw lambda 中读取，不参与 composition 计算。
 */
object EgEdgeDrawPose {
    /** 牌堆卡面 zIndex 层级：历史恢复预览位于当前顶卡之上（覆盖滑入），离场卡次之，顶卡再次之。 */
    const val LayerEdgePreview: Float = 140f
    const val LayerLeaving: Float = 120f
    const val LayerTop: Float = 100f

    /** 第 [depth] 层普通后卡的 zIndex（depth=1 为 49，逐层递减，最低 1）。 */
    fun layerDepth(depth: Int): Float = (50f - depth.coerceAtLeast(1)).coerceAtLeast(1f)

    /** 后台其余卡相对顶卡的视差系数：轻微跟随，不做假拉伸。 */
    const val ParallaxRatio: Float = 0.12f

    /** 顶卡跟手时的最大缩放下降量（克制）。 */
    const val TopScaleDrop: Float = 0.03f

    /** 顶卡跟手时的最大旋转角（度，克制）。 */
    const val TopRotationDeg: Float = 2.5f

    /** 顶卡跟手时的最大下沉避让量（dp）。 */
    const val TopSettleDp: Float = 10f

    // ---- 栈内深度基线（与 EgPopupCardItem 的深度下沉常量保持单一来源）----

    /** 第 [depth] 层的基线缩放（顶卡 depth=0 为 1）。 */
    fun depthScale(depth: Int): Float = 1f - depth.coerceIn(0, 4) * 0.065f

    /** 第 [depth] 层的基线下移（dp）。 */
    fun depthY(depth: Int): Float = depth.coerceIn(0, 4) * 24f

    /** 第 [depth] 层的基线旋转角（度），奇偶层左右交错。 */
    fun depthRotation(depth: Int): Float {
        val d = depth.coerceIn(0, 4)
        return if (d % 2 == 0) -1.7f * d else 1.7f * d
    }

    /** 第 [depth] 层的基线压暗系数（1 为不压暗）。 */
    fun depthDim(depth: Int): Float = (1f - depth.coerceIn(0, 4) * 0.12f).coerceAtLeast(0.48f)

    /** 第 [depth] 层的基线阴影高度（dp）。 */
    fun depthShadow(depth: Int): Float = (26 - depth.coerceIn(0, 4) * 5).coerceAtLeast(8).toFloat()

    /** 第 [depth] 层的基线水平交错位移（dp）。 */
    fun depthStaggerX(depth: Int): Float {
        val d = depth.coerceIn(0, 4)
        return if (d % 2 == 0) -5f * d else 5f * d
    }

    /** 通用 ease-out 三次缓动：1 - (1-t)³，先快后慢。 */
    fun easeOut(p: Float): Float {
        val t = p.coerceIn(0f, 1f)
        return 1f - (1f - t) * (1f - t) * (1f - t)
    }

    /**
     * 栈内后卡抬升缓动：smoothstep，先稳后升。
     *
     * 若用 easeOut，拖到 30% 时后卡就已接近满尺寸，两张卡会像并排平铺；
     * 用 smoothstep 让后卡在行程前半段保持明显深度（缩放 / 下移 / 压暗），后半段再快速扶正，
     * 读起来才是“从牌堆里抬出来”，且 p=1 精确落到顶卡姿态。
     */
    fun liftEase(p: Float): Float {
        val t = p.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** 进度归一化：行程占屏宽比例，0..1。 */
    fun progress(signedPx: Float, hostWidth: Float): Float =
        (abs(signedPx) / hostWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)

    /**
     * 顶卡横向位移 px。
     * - 有目标：1:1 跟手（[signedPx] 已带符号）；
     * - 无目标（边界）：按阻尼 overscroll 折算并夹住。
     */
    fun topOffsetX(signedPx: Float, hasTarget: Boolean, maxOverscrollPx: Float): Float =
        if (hasTarget) signedPx
        else EgEdgeGesture.overscrollPx(signedPx, maxOverscrollPx)

    /**
     * 后台其余卡的视差位移 px：轻量跟随顶卡；边界时同样按阻尼折算。
     *
     * 0.6.8 起带提交进度衰减 `(1 - progress)`：提交瞬间手势会话被清空（`topOffsetX` 直接归 0），
     * 若视差仍残留 `0.12 × 行程`（屏宽行程下可达 ~86px），后台整叠会在提交那一帧横向跳回，
     * 肉眼看就是「整叠抖一下」。`progress = 1` 时视差精确为 0，与提交后各卡按离散深度姿态的
     * 弹簧过渡无缝衔接；`progress = 0`（认领瞬间 / 取消回到原位）与旧值一致，取消路径由 settle 弹簧连续收敛。
     *
     * @param progress 横滑进度 `p`（0..1），默认 0 保持旧的无衰减语义（便于只关心静态端点的调用方与旧测试）。
     */
    fun backgroundOffsetX(
        topOffsetX: Float,
        hasTarget: Boolean,
        maxOverscrollPx: Float,
        progress: Float = 0f,
    ): Float {
        val decay = 1f - progress.coerceIn(0f, 1f)
        val raw = if (hasTarget) topOffsetX else EgEdgeGesture.overscrollPx(topOffsetX, maxOverscrollPx)
        return raw * ParallaxRatio * decay
    }

    /**
     * 后台深度卡（非顶卡 / 非目标卡）的最终视差位移 px —— 宿主 draw lambda 的唯一入口。
     *
     * [EgEdgeTargetKind.STACK_PREVIOUS] / [EgEdgeTargetKind.NONE]：后台卡轻量跟随顶卡，
     * 并在 `p → 1` 收敛到 0（见 [backgroundOffsetX]），避免提交帧整叠跳回。
     * [EgEdgeTargetKind.HISTORY_RESTORE]：覆盖拉回时顶卡与后台卡都原地不动，视差恒为 0。
     */
    fun backgroundParallaxX(
        topOffsetX: Float,
        hasTarget: Boolean,
        targetKind: EgEdgeTargetKind,
        maxOverscrollPx: Float,
        progress: Float,
    ): Float = if (targetKind == EgEdgeTargetKind.HISTORY_RESTORE) {
        0f
    } else {
        backgroundOffsetX(topOffsetX, hasTarget, maxOverscrollPx, progress)
    }

    /**
     * 顶卡跟手幅度因子：HISTORY_RESTORE（左滑覆盖拉回）顶卡完全冻结为 0，其余情形为 1（正常跟手）。
     * 冻结语义与纯函数单一来源，宿主 draw lambda 据此决定顶卡是否跟随手势。
     */
    fun topFollowFactor(targetKind: EgEdgeTargetKind): Float =
        if (targetKind == EgEdgeTargetKind.HISTORY_RESTORE) 0f else 1f

    /** 顶卡跟手缩放：行程占屏宽越大缩得越小，下限 1 - [TopScaleDrop]。 */
    fun topScale(p: Float): Float = 1f - TopScaleDrop * p.coerceIn(0f, 1f)

    /** 顶卡跟手旋转（度），方向随手势；静止回到 0。 */
    fun topRotation(p: Float, dir: Int): Float = -dir * TopRotationDeg * p.coerceIn(0f, 1f)

    /** 顶卡跟手下沉避让（dp）：随手势轻微下沉，静止回到 0。 */
    fun topY(p: Float): Float = TopSettleDp * p.coerceIn(0f, 1f)

    // ---- 栈内后卡原地抬升（STACK_PREVIOUS）----

    /** 后卡抬升缩放：从深度基线缩放到 1。 */
    fun targetScale(p: Float, depth: Int): Float =
        lerp(depthScale(depth), 1f, liftEase(p))

    /** 后卡抬升下移（dp）：从深度基线回到 0。 */
    fun targetY(p: Float, depth: Int): Float =
        lerp(depthY(depth), 0f, liftEase(p))

    /** 后卡抬升旋转（度）：从深度交错旋转回到 0。 */
    fun targetRotation(p: Float, depth: Int): Float =
        lerp(depthRotation(depth), 0f, liftEase(p))

    /** 后卡抬升压暗：从深度基线压暗回到 1（不压暗）。 */
    fun targetDim(p: Float, depth: Int): Float =
        lerp(depthDim(depth), 1f, liftEase(p))

    /** 后卡抬升阴影（dp）：从深度基线阴影回到顶卡 26dp。 */
    fun targetShadow(p: Float, depth: Int): Float =
        lerp(depthShadow(depth), 26f, liftEase(p))

    /**
     * 后卡抬升水平位移（dp）：先收回深度交错，终点精确落在 0（与顶卡姿态一致）。
     *
     * 不再在 p=1 额外向侧偏移 4dp：否则提交瞬间扶正到 x=0 会产生肉眼可见的跳位。
     * [dir] 保留作签名与历史兼容，抬升姿态本身不依赖手滑方向。
     */
    @Suppress("UNUSED_PARAMETER")
    fun targetX(p: Float, depth: Int, dir: Int): Float =
        lerp(depthStaggerX(depth), 0f, liftEase(p))

    /** 栈内后卡全程不透明：本来就在牌堆里可见，不做淡入。 */
    fun targetAlpha(): Float = 1f

    /** 深度卡整卡压暗强度：0.8 让 depth=1 约压暗 9.6%，与“压暗 12%/层”的视觉层级接近。 */
    const val DepthTintStrength: Float = 0.8f

    /** 后台深度卡（非顶卡 / 非目标卡）的整卡压暗 alpha，与抬升起点 p=0 严格一致，认领瞬间不跳变。 */
    fun depthTintAlpha(depth: Int): Float =
        (1f - depthDim(depth)) * DepthTintStrength

    /**
     * 栈内后卡压暗遮罩 alpha（draw-phase 整卡黑色叠层，覆盖文字与按钮）：
     * p=0 与 [depthTintAlpha] 严格一致，随抬升单调回零，p=1 精确为 0；
     * 前半段保持压暗、后半段提亮，避免两张卡同样亮而看起来像并排平铺。
     */
    fun targetTintAlpha(p: Float, depth: Int): Float =
        (1f - targetDim(p, depth)) * DepthTintStrength

    // ---- 左滑覆盖拉回预览卡（HISTORY_RESTORE，back-out 弹簧轻微过冲 Q 弹）----

    /**
     * 覆盖拉回的弹簧缓动（back-out，轻微过冲后回落）：与 [liftEase]（smoothstep 无过冲）区分，
     * 用于位移 / 缩放 / 旋转 / 抬升，带轻微过冲 Q 弹：0→0、1→1，约 p≈0.65 处峰值 ≈1.046。
     * 过冲幅度较 0.13.0 略收、配合更慢的提交弹簧，避免拉回弹那一下抖动过快。
     */
    fun historySpringEase(p: Float): Float {
        val t = p.coerceIn(0f, 1f)
        val c1 = 1.22f
        val c3 = c1 + 1f
        val u = t - 1f
        return 1f + c3 * u * u * u + c1 * u * u
    }

    /** 左滑覆盖拉回提交弹簧阻尼比：比右滑更柔、更慢，减轻回弹抖动过快的观感。 */
    const val HistoryCommitDampingRatio: Float = 0.92f

    /** 左滑覆盖拉回提交弹簧刚度：低于通用 CommitSpringStiffness(700)，把拉回弹的节奏放慢。 */
    const val HistoryCommitStiffness: Float = 300f

    /** 左滑覆盖拉回提交初速度上限系数（相对完整屏宽行程），避免快速甩动让拉回过快。 */
    const val HistoryCommitMaxVelocityFactor: Float = 1.2f

    /** 拉回预览卡起始缩放：从略小 / 背后状态抬升到 1（带轻微过冲回弹）。 */
    const val HistoryRestoreStartScale: Float = 0.92f

    /** 拉回预览卡轻微旋转角（度，进入时略倾斜，带过冲回正）。 */
    const val HistoryRotationDeg: Float = 2.2f

    /** 拉回预览卡起始下沉量（占宿主高度比例，随弹簧抬升回 0 并轻微负向过冲）。 */
    const val HistoryRestoreLiftRatio: Float = 0.018f

    /**
     * 拉回预览卡相对「居中位」的横向位移（px），带 back-out 弹簧过冲（越过居中位一点再回弹）。
     *
     * 卡片宽 C、屏宽 W，左右留白 `m=(W-C)/2`，滑入行程 `exitDist=W-m=(W+C)/2`：
     * - `dir=-1`（左滑把底卡升顶）：p=0 位移 `+exitDist`，左缘 = W（整卡在右侧屏外）；p=1 位移精确 0，居中与顶卡重合；
     *   中途弹簧略过冲越过中心；
     * - `dir=+1` 镜像兼容。
     *
     * @param p 进度 0..1（行程占屏宽 W 的比例，由宿主 [progress] 归一化）。
     * @param dir 手势语义方向：-1 左滑（从右侧屏外拉回）/ +1 右滑（兼容镜像）。
     * @param hostWidth 宿主屏宽 W。
     * @param cardWidth 实测卡片宽 C（夹在 0..W），与顶卡同一个数。
     */
    fun historyX(p: Float, dir: Int, hostWidth: Float, cardWidth: Float): Float {
        val t = p.coerceIn(0f, 1f)
        val w = hostWidth.coerceAtLeast(1f)
        val c = cardWidth.coerceIn(0f, w)
        val m = (w - c) / 2f
        val exitDist = w - m
        return -dir * exitDist * (1f - historySpringEase(t))
    }

    /** 拉回预览卡缩放：0.92 → 1（back-out 弹簧，轻微过冲峰值 ≈1.0048 后回落，端点精确 1）。 */
    fun historyScale(p: Float): Float =
        HistoryRestoreStartScale + (1f - HistoryRestoreStartScale) * historySpringEase(p)

    /** 拉回预览卡垂直偏移 px：从略低位置抬升回 0，带轻微负向过冲后回落。 */
    fun historyY(p: Float, hostHeight: Float): Float =
        hostHeight.coerceAtLeast(0f) * HistoryRestoreLiftRatio * (1f - historySpringEase(p))

    /** 拉回预览卡轻微旋转（度）：dir=-1 起 +2.2°、dir=+1 起 -2.2°，随弹簧回正并带轻微反向过冲。 */
    fun historyRotation(p: Float, dir: Int): Float =
        -dir * HistoryRotationDeg * (1f - historySpringEase(p))

    /**
     * 拉回预览卡透明度：p=0 完全隐藏（整卡停在屏外时连阴影也不从屏幕边缘渗出），
     * 一旦拉回即整卡不透明，不在滑入过程中做淡入（避免与顶卡叠影）。
     */
    fun historyAlpha(p: Float): Float = if (p <= 0f) 0f else 1f

    /**
     * 提交切卡时顶卡滑出屏外的目标行程：完整屏宽。
     * 委托 [EgEdgeGesture.commitTravel]，保持单一实现；签名兼容保留。
     */
    fun commitTravel(hostWidth: Float): Float = EgEdgeGesture.commitTravel(hostWidth)

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

private fun abs(value: Float): Float = if (value < 0f) -value else value

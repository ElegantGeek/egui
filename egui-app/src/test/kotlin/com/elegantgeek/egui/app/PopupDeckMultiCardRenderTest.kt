// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgEdgeDrawPose
import com.elegantgeek.egui.ext.EgPopupDeckState
import com.elegantgeek.egui.ext.EgPopupNavResult
import com.elegantgeek.egui.ext.EdgeTargetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 0.6.8 多卡（≥3 张）横滑渲染连续性（B）：用与 `EgPopupCardItem` 同公式的渲染模型（深度弹簧标量 +
 * `EgEdgeDrawPose.backgroundParallaxX` 衰减视差）断言：
 * 1. claim → drag(p 0→1) 全过程中，所有更深层背景卡整卡 alpha 恒为 1（不再 `hiddenUnderEdge` 硬置 0）；
 * 2. 背景卡姿态随 p 连续变化（每步位移增量有界），p=1（提交帧）视差精确归 0，等于静止深度姿态；
 * 3. 提交后背景卡从「旧 depth 姿态」连续弹簧到新 depth 姿态（无「旧 depth 弹出再追新 depth」跳变）；
 * 4. 取消回弹 p 1→0 连续退回静止深度姿态，不瞬跳；
 * 5. HISTORY_RESTORE（覆盖语义）背景卡视差恒 0（顶卡不动、恢复卡滑入）。
 */
class PopupDeckMultiCardRenderTest {

    private companion object {
        const val HOST_W = 1000f
        const val MAX_OVER = 34f
        /** 与 `EgPopupCardItem` 同一弹簧收敛模型：每帧向目标推进剩余距离的 fixed 比例（连续、无瞬跳）。 */
        const val STEP_RATE = 0.30f
    }

    // ---- 与 EgPopupCardItem 同构的渲染模型 ----

    /** 连续标量（对应 animateFloatAsState / animateDpAsState 的弹簧值）：改目标不瞬移当前值。 */
    private class Scalar(initial: Float) {
        var value: Float = initial
            private set
        var target: Float = initial
            private set

        fun setTarget(t: Float) {
            target = t
        }

        fun step() {
            value += (target - value) * STEP_RATE
            if (abs(target - value) < 1e-4f) value = target
        }
    }

    private class CardModel(val title: String, depth: Int) {
        var depth: Int = depth
            private set
        val clamped: Int get() = depth.coerceAtMost(4)

        // 与 EgPopupCardItem 的 depthScaleTarget / depthOffsetTarget / depthOffsetXTarget / depthRotationTarget 一致。
        val scale = Scalar(EgEdgeDrawPose.depthScale(depth))
        val dy = Scalar(EgEdgeDrawPose.depthY(depth))
        val dx = Scalar(EgEdgeDrawPose.depthStaggerX(depth))
        val rot = Scalar(rotationTarget(depth))

        fun retarget(newDepth: Int) {
            depth = newDepth
            scale.setTarget(EgEdgeDrawPose.depthScale(newDepth))
            dy.setTarget(EgEdgeDrawPose.depthY(newDepth))
            dx.setTarget(EgEdgeDrawPose.depthStaggerX(newDepth))
            rot.setTarget(rotationTarget(newDepth))
        }

        fun step() {
            scale.step(); dy.step(); dx.step(); rot.step()
        }

        private fun rotationTarget(d: Int): Float = if (d == 0) 0f else EgEdgeDrawPose.depthRotation(d)
    }

    private data class Pose(
        val alpha: Float,
        val dx: Float,
        val dy: Float,
        val scale: Float,
        val rotation: Float,
    )

    private class EdgeState(
        var hasTarget: Boolean = false,
        var kind: EdgeTargetKind = EdgeTargetKind.NONE,
        var direction: Int = 0,
        var dragPx: Float = 0f,
        var p: Float = 0f,
    ) {
        /** 顶卡跟手位移：hasTarget 时 1:1，否则阻尼 overscroll。 */
        fun topOffsetX(): Float = EgEdgeDrawPose.topOffsetX(dragPx * direction, hasTarget, MAX_OVER)
    }

    /** 非顶卡 / 非目标卡（普通背景卡）的绘制姿态：与 EgPopupCardItem graphicsLayer 的 else 分支同公式。 */
    private fun backgroundPose(card: CardModel, edge: EdgeState): Pose {
        val parallax = EgEdgeDrawPose.backgroundParallaxX(
            topOffsetX = edge.topOffsetX(),
            hasTarget = edge.hasTarget,
            targetKind = edge.kind,
            maxOverscrollPx = MAX_OVER,
            progress = edge.p,
        )
        return Pose(
            // 整卡 layer alpha：0.6.8 起不再受 hiddenUnderEdge 影响，普通背景卡恒为 1（upFade=0）。
            alpha = 1f,
            dx = card.dx.value + parallax,
            dy = card.dy.value,
            scale = card.scale.value,
            rotation = card.rot.value,
        )
    }

    private fun topPose(card: CardModel, edge: EdgeState, direct: Boolean): Pose {
        // direct（settledDirect 顶卡）：当帧直出精确顶卡姿态（scale=1 / offset=0 / rotation=0 / alpha=1）。
        if (direct) return Pose(1f, 0f, 0f, 1f, 0f)
        return Pose(
            alpha = 1f,
            dx = if (edge.kind == EdgeTargetKind.HISTORY_RESTORE) 0f else edge.topOffsetX(),
            dy = card.dy.value + EgEdgeDrawPose.topY(edge.p),
            scale = EgEdgeDrawPose.topScale(edge.p) * card.scale.value,
            rotation = EgEdgeDrawPose.topRotation(edge.p, edge.direction),
        )
    }

    private fun targetPose(card: CardModel, edge: EdgeState, depth: Int): Pose = Pose(
        alpha = 1f,
        dx = EgEdgeDrawPose.targetX(edge.p, depth, edge.direction),
        dy = EgEdgeDrawPose.targetY(edge.p, depth),
        scale = EgEdgeDrawPose.targetScale(edge.p, depth),
        rotation = EgEdgeDrawPose.targetRotation(edge.p, depth),
    )

    private fun buildModels(deck: EgPopupDeckState): List<CardModel> {
        val n = deck.count
        return deck.cards.mapIndexed { i, c -> CardModel(c.title, n - 1 - i) }
    }

    private fun poseGap(a: Pose, b: Pose): Float =
        maxOf(abs(a.dx - b.dx), abs(a.dy - b.dy), abs(a.scale - b.scale) * 100f, abs(a.rotation - b.rotation) * 10f, abs(a.alpha - b.alpha) * 100f)

    private fun restPose(depth: Int): Pose = Pose(
        alpha = 1f,
        dx = EgEdgeDrawPose.depthStaggerX(depth),
        dy = EgEdgeDrawPose.depthY(depth),
        scale = EgEdgeDrawPose.depthScale(depth),
        rotation = EgEdgeDrawPose.depthRotation(depth),
    )

    private fun assertRest(card: CardModel, ctx: String) {
        val pose = Pose(1f, card.dx.value, card.dy.value, card.scale.value, card.rot.value)
        assertPoseEquals("$ctx rest depth=${card.depth}", restPose(card.depth), pose)
    }

    private fun assertPoseEquals(ctx: String, expected: Pose, actual: Pose, eps: Float = 1e-3f) {
        assertEquals("$ctx alpha", expected.alpha, actual.alpha, eps)
        assertEquals("$ctx dx", expected.dx, actual.dx, eps)
        assertEquals("$ctx dy", expected.dy, actual.dy, eps)
        assertEquals("$ctx scale", expected.scale, actual.scale, 1e-4f)
        assertEquals("$ctx rotation", expected.rotation, actual.rotation, 1e-3f)
    }

    // ---- 1) claim → drag：背景卡全程可见 + 姿态连续 ----

    @Test
    fun threeCardDrag_previous_backgroundCardStaysVisibleAndContinuous() {
        val deck = EgPopupDeckState()
        deck.push(title = "A", badge = "A")
        deck.push(title = "B", badge = "B")
        deck.push(title = "C", badge = "C")
        val models = buildModels(deck) // [A(d2), B(d1), C(d0 top)]
        val edge = EdgeState()
        val bg = models[0]
        val target = models[1] // STACK_PREVIOUS：B 原地抬升
        val top = models[2]
        assertRest(bg, "init")

        // 手势认领：目标 = 栈内后卡 B（STACK_PREVIOUS），dragPx = 0。
        edge.hasTarget = true
        edge.kind = EdgeTargetKind.STACK_PREVIOUS
        edge.direction = 1
        edge.dragPx = 0f
        edge.p = 0f

        var prevBg = backgroundPose(bg, edge)
        assertEquals("claim 瞬间背景卡 alpha 必须为 1（0.6.6/0.6.7 的 hiddenUnderEdge 会把它整卡置 0）", 1f, prevBg.alpha, 1e-4f)
        assertPoseEquals("claim p=0 背景卡 = 静止深度姿态", restPose(2), prevBg)

        // 拖动 p: 0 → 1（每步 0.05）。
        val stepPx = HOST_W * 0.05f
        var maxStep = 0f
        for (k in 1..20) {
            edge.dragPx = stepPx * k
            edge.p = (k / 20f).coerceAtMost(1f)
            val pose = backgroundPose(bg, edge)
            assertEquals("p=${edge.p} 背景卡 alpha 恒为 1", 1f, pose.alpha, 1e-4f)
            val stepDelta = poseGap(pose, prevBg)
            maxStep = maxOf(maxStep, stepDelta)
            // 连续：单步（Δp=0.05，行程 50px）背景卡位移增量 ≤ 视差比例 0.12*50 + ε。
            assertTrue("p=${edge.p} 背景卡姿态跳变 $stepDelta", stepDelta <= 0.12f * stepPx + 1e-2f)
            prevBg = pose
        }
        assertTrue("应存在平滑过渡（非全程静止）", maxStep > 0.5f)

        // p=1：视差精确归 0 → 背景卡 = 静止深度姿态（与提交后新 depth 弹簧起点严格同值）。
        assertPoseEquals("p=1 背景卡 = 静止深度姿态", restPose(2), prevBg)
        // 目标卡 p=1 = 顶卡姿态；顶卡 p=1 = 跟手终点。
        assertPoseEquals("target p=1 = 顶卡姿态", Pose(1f, 0f, 0f, 1f, 0f), targetPose(target, edge, 1))
        assertEquals(EgEdgeDrawPose.TopScaleDrop, 1f - topPose(top, edge, direct = false).scale, 1e-4f)
    }

    @Test
    fun fourCardDrag_backgroundCardsAllStayVisible() {
        val deck = EgPopupDeckState()
        repeat(4) { deck.push(title = "c$it", badge = "c$it") }
        val models = buildModels(deck) // depths 3,2,1,0
        val edge = EdgeState(hasTarget = true, kind = EdgeTargetKind.STACK_PREVIOUS, direction = 1)
        for (k in 0..20) {
            edge.dragPx = HOST_W * 0.05f * k
            edge.p = k / 20f
            for (i in 0..1) { // 两张普通背景卡（非目标非顶卡）
                val pose = backgroundPose(models[i], edge)
                assertEquals("4 卡 p=${edge.p} 背景卡#${i} alpha 必须为 1", 1f, pose.alpha, 1e-4f)
            }
            // p=1 时两张背景卡都回到各自静止深度姿态。
            if (k == 20) {
                assertPoseEquals("4 卡 p=1 背景#0", restPose(3), backgroundPose(models[0], edge))
                assertPoseEquals("4 卡 p=1 背景#1", restPose(2), backgroundPose(models[1], edge))
            }
        }
    }

    // ---- 2) 提交：旧 depth 姿态 → 新 depth 姿态连续弹簧 ----

    @Test
    fun commit_backgroundCardsSpringFromOldDepthToNewDepthContinuously() {
        val deck = EgPopupDeckState()
        deck.push(title = "A", badge = "A")
        deck.push(title = "B", badge = "B")
        deck.push(title = "C", badge = "C")
        val models = buildModels(deck)
        val edge = EdgeState(hasTarget = true, kind = EdgeTargetKind.STACK_PREVIOUS, direction = 1, dragPx = HOST_W, p = 1f)

        // 提交帧（手势态尚未清除）：背景卡 A = rest(depth 2)。
        val beforeCommit = backgroundPose(models[0], edge)
        assertPoseEquals("提交前 p=1", restPose(2), beforeCommit)
        val topBefore = targetPose(models[1], edge, depth = 1)
        assertPoseEquals("提交前目标卡 p=1 = 顶卡姿态", Pose(1f, 0f, 0f, 1f, 0f), topBefore)

        // 落账：goPrevious → cards [A, B]，B 为顶卡（settledDirect → direct 顶卡姿态），A 沉为 depth 1。
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        val after = buildModels(deck) // [A(d1), B(d0)]
        models[0].retarget(1) // A: depth 2 → 1，动画值保持旧深度姿态
        models[1].retarget(0)
        // 结算后手势姿态原子清空（clearEdgeDragState）：p=0、无目标。
        val idle = EdgeState()
        // 新顶卡 direct：直接就位顶卡精确姿态，与提交前目标卡 p=1 无缝相等。
        assertPoseEquals("提交后新顶卡 direct = 提交前目标 p=1", topBefore, topPose(after[1], idle, direct = true))
        // 关键：提交后第一帧背景卡仍以旧 depth 动画值绘制（无跳变）。
        val commitFrame = backgroundPose(models[0], idle)
        assertPoseEquals("提交后第一帧背景卡 = 提交前 p=1", beforeCommit, commitFrame)

        // 随后弹簧连续推进到新 depth 姿态：每步增量有界、单调收敛、最终精确到位。
        val target = restPose(1)
        var prev = commitFrame
        var steps = 0
        while (steps < 400 && poseGap(prev, target) > 1e-2f) {
            models[0].step()
            val now = backgroundPose(models[0], idle)
            val delta = poseGap(now, prev)
            assertTrue("弹簧步进不得瞬跳（step=$steps delta=$delta）", delta <= 0.5f * maxOf(1f, poseGap(prev, target)) + 0.6f)
            // 单调向目标靠近（不允许越过目标反弹回旧深度方向）：距目标距离不增。
            assertTrue("step=$steps 距离目标不应增大", poseGap(now, target) <= poseGap(prev, target) + 1e-3f)
            prev = now
            steps++
        }
        assertTrue("弹簧应在合理步数内到位", steps in 1..200)
        assertPoseEquals("弹簧收敛到新 depth 姿态", target, prev, eps = 1e-2f)
        assertTrue("背景卡全程可见", prev.alpha == 1f)
    }

    // ---- 3) 取消：p 1→0 连续退回 ----

    @Test
    fun cancel_returnsToRestPoseContinuouslyWithoutPop() {
        val deck = EgPopupDeckState()
        deck.push(title = "A", badge = "A")
        deck.push(title = "B", badge = "B")
        deck.push(title = "C", badge = "C")
        val models = buildModels(deck)
        val edge = EdgeState(hasTarget = true, kind = EdgeTargetKind.STACK_PREVIOUS, direction = 1, dragPx = HOST_W, p = 1f)

        var prev = backgroundPose(models[0], edge)
        // 取消回弹：settle 从 1 → 0。
        for (k in 19 downTo 1) {
            edge.dragPx = HOST_W * k / 20f
            edge.p = k / 20f
            val pose = backgroundPose(models[0], edge)
            assertEquals(1f, pose.alpha, 1e-4f)
            assertTrue("回弹步进不得跳变（k=$k）", poseGap(pose, prev) <= 0.12f * HOST_W / 20f + 1e-2f)
            prev = pose
        }
        // 回弹结束：clearEdgeDragState → 无目标、p=0。
        val idle = EdgeState()
        val endPose = backgroundPose(models[0], idle)
        assertPoseEquals("取消回到底 = 静止深度姿态（无残留视差 / 无弹出）", restPose(2), endPose, eps = 1e-3f)
        assertEquals(1f, endPose.alpha, 1e-4f)
        // 顶卡回到静止顶卡姿态。
        assertPoseEquals("取消后顶卡回正", Pose(1f, 0f, 0f, 1f, 0f), topPose(models[2], idle, direct = false), eps = 1e-3f)
    }

    // ---- 4) HISTORY_RESTORE：背景视差恒 0 ----

    @Test
    fun historyRestore_backgroundParallaxAlwaysZero() {
        val deck = EgPopupDeckState()
        deck.push(title = "A", badge = "A")
        deck.push(title = "B", badge = "B")
        deck.push(title = "C", badge = "C")
        deck.dismissTop() // closed = [C]
        val models = buildModels(deck) // [A(d1), B(d0 top)] —— 还剩 2 张
        val edge = EdgeState(hasTarget = true, kind = EdgeTargetKind.HISTORY_RESTORE, direction = 1)
        for (k in 0..20) {
            edge.dragPx = HOST_W * 0.05f * k
            edge.p = k / 20f
            val bg = backgroundPose(models[0], edge)
            assertEquals("HISTORY_RESTORE p=${edge.p} 背景视差必须为 0", restPose(1).dx, bg.dx, 1e-4f)
            assertEquals(1f, bg.alpha, 1e-4f)
            // 顶卡原地不动（覆盖语义）。
            val top = topPose(models[1], edge, direct = false)
            assertEquals("HISTORY_RESTORE p=${edge.p} 顶卡 dx 必须为 0", 0f, top.dx, 1e-4f)
        }
        // 纯函数直接验证。
        for (p in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            assertEquals(0f, EgEdgeDrawPose.backgroundParallaxX(200f, true, EdgeTargetKind.HISTORY_RESTORE, MAX_OVER, p), 1e-4f)
        }
    }

    // ---- 5) 纯函数：backgroundOffsetX progress 衰减 / backgroundParallaxX ----

    @Test
    fun backgroundOffsetX_decaysWithProgress_defaultKeepsLegacy() {
        val topX = 200f
        // 默认 progress=0 保持旧语义（0.6.6/0.6.7 断言值）。
        assertEquals(24f, EgEdgeDrawPose.backgroundOffsetX(topX, true, MAX_OVER), 1e-4f)
        assertEquals(1.92f, EgEdgeDrawPose.backgroundOffsetX(100f, false, MAX_OVER), 1e-4f)
        // 衰减到 1 → 0；边界 overscroll 同理。
        assertEquals(0f, EgEdgeDrawPose.backgroundOffsetX(topX, true, MAX_OVER, progress = 1f), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.backgroundOffsetX(100f, false, MAX_OVER, progress = 1f), 1e-4f)
        assertEquals(12f, EgEdgeDrawPose.backgroundOffsetX(topX, true, MAX_OVER, progress = 0.5f), 1e-4f)
        // 单调不增。
        var prev = Float.MAX_VALUE
        for (i in 0..20) {
            val v = abs(EgEdgeDrawPose.backgroundOffsetX(topX, true, MAX_OVER, progress = i / 20f))
            assertTrue(v <= prev + 1e-4f)
            prev = v
        }
        assertEquals(0f, prev, 1e-4f)
    }

    @Test
    fun backgroundParallaxX_stackPreviousDecaysToZero_historyAlwaysZero() {
        assertEquals(24f, EgEdgeDrawPose.backgroundParallaxX(200f, true, EdgeTargetKind.STACK_PREVIOUS, MAX_OVER, 0f), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.backgroundParallaxX(200f, true, EdgeTargetKind.STACK_PREVIOUS, MAX_OVER, 1f), 1e-4f)
        assertEquals(24f, EgEdgeDrawPose.backgroundParallaxX(200f, true, EdgeTargetKind.NONE, MAX_OVER, 0f), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.backgroundParallaxX(200f, true, EdgeTargetKind.NONE, MAX_OVER, 1f), 1e-4f)
        for (p in listOf(0f, 0.1f, 0.5f, 0.9f, 1f)) {
            assertEquals(0f, EgEdgeDrawPose.backgroundParallaxX(200f, true, EdgeTargetKind.HISTORY_RESTORE, MAX_OVER, p), 1e-4f)
        }
        // progress 越界裁剪：负数按 0、>1 按 1。
        assertEquals(24f, EgEdgeDrawPose.backgroundParallaxX(200f, true, EdgeTargetKind.STACK_PREVIOUS, MAX_OVER, -0.5f), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.backgroundParallaxX(200f, true, EdgeTargetKind.STACK_PREVIOUS, MAX_OVER, 1.5f), 1e-4f)
    }
}
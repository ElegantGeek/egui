// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgEdgeDrawPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 横滑连续姿态纯函数测试（0.6.5 节距贴合模型）。
 *
 * 覆盖：顶卡跟手姿态、栈内后卡原地抬升（STACK_PREVIOUS，p=0 与栈内深度姿态一致、
 * p=1 与顶卡姿态一致、全程不从屏外平推）、历史恢复卡无缝整页滑动（HISTORY_RESTORE，
 * 顶卡 historyTopX 与恢复卡 historyX 共用同一线性 p 与同一卡宽 C：p=0 恢复卡完全屏外、
 * p∈[catch, C/exitDist] 两卡边缘严格贴合 0 空隙、p≥pb 恢复卡居中且顶卡继续滑出），
 * 以及关键进度 0 / 0.25 / 0.5 / 0.75 / 1 的端点精确性。
 */
class PopupDeckEdgeDrawPoseTest {

    private companion object {
        const val MAX_OVERSCROLL = 34f
        const val HOST_W = 1000f
        const val HOST_H = 2000f
        /** 历史恢复节距用的卡宽 C（W=1000 时左右留白 m=100、exitDist=900、pb≈0.8889）。 */
        const val CARD_W = 800f
        /** 栈内后卡层级（顶卡 depth=0，后卡 depth=1）。 */
        const val DEPTH = 1
    }

    private val progresses = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)

    // ---- 顶卡跟手姿态 ----

    @Test
    fun topOffsetX_withTarget_followsFingerOneToOne() {
        assertEquals(100f, EgEdgeDrawPose.topOffsetX(100f, true, MAX_OVERSCROLL), 1e-4f)
        assertEquals(-100f, EgEdgeDrawPose.topOffsetX(-100f, true, MAX_OVERSCROLL), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.topOffsetX(0f, true, MAX_OVERSCROLL), 1e-4f)
    }

    @Test
    fun topOffsetX_boundary_dampedAndClamped() {
        assertEquals(16f, EgEdgeDrawPose.topOffsetX(100f, false, MAX_OVERSCROLL), 1e-4f)
        assertEquals(-16f, EgEdgeDrawPose.topOffsetX(-100f, false, MAX_OVERSCROLL), 1e-4f)
        assertEquals(MAX_OVERSCROLL, EgEdgeDrawPose.topOffsetX(10_000f, false, MAX_OVERSCROLL), 1e-4f)
        assertEquals(-MAX_OVERSCROLL, EgEdgeDrawPose.topOffsetX(-10_000f, false, MAX_OVERSCROLL), 1e-4f)
    }

    @Test
    fun backgroundOffsetX_lightParallax() {
        val topX = 200f
        assertEquals(24f, EgEdgeDrawPose.backgroundOffsetX(topX, true, MAX_OVERSCROLL), 1e-4f)
        assertTrue(abs(EgEdgeDrawPose.backgroundOffsetX(topX, true, MAX_OVERSCROLL)) < abs(topX))
        assertEquals(1.92f, EgEdgeDrawPose.backgroundOffsetX(100f, false, MAX_OVERSCROLL), 1e-4f)
    }

    @Test
    fun topScale_restrainedShrinkMonotonic() {
        assertEquals(1f, EgEdgeDrawPose.topScale(0f), 1e-4f)
        assertEquals(1f - EgEdgeDrawPose.TopScaleDrop, EgEdgeDrawPose.topScale(1f), 1e-4f)
        for (i in 1 until progresses.size) {
            assertTrue(EgEdgeDrawPose.topScale(progresses[i]) < EgEdgeDrawPose.topScale(progresses[i - 1]))
        }
    }

    @Test
    fun topRotation_restrainedAndDirectional() {
        assertEquals(0f, EgEdgeDrawPose.topRotation(0f, 1), 1e-4f)
        assertEquals(-EgEdgeDrawPose.TopRotationDeg, EgEdgeDrawPose.topRotation(1f, 1), 1e-4f)
        assertEquals(EgEdgeDrawPose.TopRotationDeg, EgEdgeDrawPose.topRotation(1f, -1), 1e-4f)
        assertTrue(abs(EgEdgeDrawPose.topRotation(0.5f, 1)) < EgEdgeDrawPose.TopRotationDeg)
    }

    @Test
    fun topY_slightSettleMonotonic() {
        assertEquals(0f, EgEdgeDrawPose.topY(0f), 1e-4f)
        assertEquals(EgEdgeDrawPose.TopSettleDp, EgEdgeDrawPose.topY(1f), 1e-4f)
        for (i in 1 until progresses.size) {
            assertTrue(EgEdgeDrawPose.topY(progresses[i]) > EgEdgeDrawPose.topY(progresses[i - 1]))
        }
    }

    @Test
    fun commitTravel_isFullHostWidth() {
        assertEquals(HOST_W, EgEdgeDrawPose.commitTravel(HOST_W), 1e-4f)
        assertEquals(1f, EgEdgeDrawPose.commitTravel(0f), 1e-4f)
    }

    // ---- STACK_PREVIOUS：栈内后卡原地抬升 ----

    @Test
    fun stackTarget_atRest_matchesDepthPoseExactly() {
        // p=0：后卡姿态与栈内 hidden 前完全一致，无跳变。
        assertEquals(EgEdgeDrawPose.depthScale(DEPTH), EgEdgeDrawPose.targetScale(0f, DEPTH), 1e-4f)
        assertEquals(EgEdgeDrawPose.depthY(DEPTH), EgEdgeDrawPose.targetY(0f, DEPTH), 1e-4f)
        assertEquals(EgEdgeDrawPose.depthRotation(DEPTH), EgEdgeDrawPose.targetRotation(0f, DEPTH), 1e-4f)
        assertEquals(EgEdgeDrawPose.depthDim(DEPTH), EgEdgeDrawPose.targetDim(0f, DEPTH), 1e-4f)
        assertEquals(EgEdgeDrawPose.depthShadow(DEPTH), EgEdgeDrawPose.targetShadow(0f, DEPTH), 1e-4f)
        assertEquals(EgEdgeDrawPose.depthStaggerX(DEPTH), EgEdgeDrawPose.targetX(0f, DEPTH, 1), 1e-4f)
    }

    @Test
    fun stackTarget_atFullLift_matchesTopPoseExactly() {
        // p=1：目标姿态与顶卡完全一致，提交同帧衔接无跳变。
        assertEquals(1f, EgEdgeDrawPose.targetScale(1f, DEPTH), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.targetY(1f, DEPTH), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.targetRotation(1f, DEPTH), 1e-4f)
        assertEquals(1f, EgEdgeDrawPose.targetDim(1f, DEPTH), 1e-4f)
        assertEquals(26f, EgEdgeDrawPose.targetShadow(1f, DEPTH), 1e-4f)
        // 终点水平位移必须精确回到 0，与提交后扶正到顶卡姿态同帧无缝衔接。
        assertEquals(0f, EgEdgeDrawPose.targetX(1f, DEPTH, 1), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.targetX(1f, DEPTH, -1), 1e-4f)
    }

    @Test
    fun stackTarget_liftMonotonicAcrossProgress() {
        // 缩放 / 压暗 / 阴影随进度持续抬升，下移 / 交错位移持续回收，无回跳。
        val scales = progresses.map { EgEdgeDrawPose.targetScale(it, DEPTH) }
        val dims = progresses.map { EgEdgeDrawPose.targetDim(it, DEPTH) }
        val shadows = progresses.map { EgEdgeDrawPose.targetShadow(it, DEPTH) }
        val ys = progresses.map { EgEdgeDrawPose.targetY(it, DEPTH) }
        for (i in 1 until progresses.size) {
            assertTrue(scales[i] > scales[i - 1])
            assertTrue(dims[i] > dims[i - 1])
            assertTrue(shadows[i] > shadows[i - 1])
            assertTrue(ys[i] < ys[i - 1])
        }
    }

    @Test
    fun stackTarget_neverPushedFromOffscreen() {
        // 栈内后卡在原地抬升：水平位移始终停留在小交错 / 轻避让区间，绝不平移到 ±屏宽。
        for (p in progresses) {
            for (dir in listOf(1, -1)) {
                val x = abs(EgEdgeDrawPose.targetX(p, DEPTH, dir))
                assertTrue(x <= 8f)
                assertTrue(abs(x) < HOST_W)
            }
        }
    }

    @Test
    fun stackTarget_tintAlpha_endpointsAndMonotonic() {
        // p=0 与后台深度卡整卡压暗严格同值（depth=1 约 9.6%），p=1 精确为 0，随抬升单调回零。
        assertEquals(
            EgEdgeDrawPose.depthTintAlpha(DEPTH),
            EgEdgeDrawPose.targetTintAlpha(0f, DEPTH),
            1e-4f,
        )
        assertEquals(
            (1f - EgEdgeDrawPose.depthDim(DEPTH)) * EgEdgeDrawPose.DepthTintStrength,
            EgEdgeDrawPose.targetTintAlpha(0f, DEPTH),
            1e-4f,
        )
        assertTrue(EgEdgeDrawPose.targetTintAlpha(0f, DEPTH) > 0.05f)
        assertEquals(0f, EgEdgeDrawPose.targetTintAlpha(1f, DEPTH), 1e-4f)
        val tints = progresses.map { EgEdgeDrawPose.targetTintAlpha(it, DEPTH) }
        for (i in 1 until progresses.size) {
            assertTrue(tints[i] <= tints[i - 1])
        }
    }

    @Test
    fun stackTarget_midProgress_betweenEndpoints() {
        val p = 0.5f
        assertTrue(EgEdgeDrawPose.targetScale(p, DEPTH) in EgEdgeDrawPose.depthScale(DEPTH)..1f)
        assertTrue(EgEdgeDrawPose.targetY(p, DEPTH) in 0f..EgEdgeDrawPose.depthY(DEPTH))
        assertTrue(EgEdgeDrawPose.targetDim(p, DEPTH) in EgEdgeDrawPose.depthDim(DEPTH)..1f)
    }

    // ---- HISTORY_RESTORE：0.6.5 节距贴合的无缝整页滑动 ----

    /** 左右留白 m=(W-C)/2。 */
    private fun margin(w: Float, c: Float): Float = (w - c) / 2f

    /** 顶卡离场行程 exitDist = W - m = (W+C)/2。 */
    private fun exitDist(w: Float, c: Float): Float = w - margin(w, c)

    /** 恢复卡贴合并居中的临界进度 pb = C / exitDist。 */
    private fun contactEnd(w: Float, c: Float): Float = c / exitDist(w, c)

    /** dir=-1 时两卡间空隙：恢复卡左缘 - 顶卡右缘（非负 = 中间露缝宽度）。 */
    private fun gapLeftSwipe(p: Float, w: Float, c: Float): Float {
        val topRight = (w - margin(w, c)) + EgEdgeDrawPose.historyTopX(p, -1, w, c)
        val previewLeft = margin(w, c) + EgEdgeDrawPose.historyX(p, -1, w, c)
        return previewLeft - topRight
    }

    @Test
    fun historyTop_atRest_doesNotMove() {
        for (dir in listOf(1, -1)) {
            assertEquals(0f, EgEdgeDrawPose.historyTopX(0f, dir, HOST_W, CARD_W), 1e-4f)
        }
    }

    @Test
    fun historyTop_atFullTravel_leavesScreenExactly() {
        val m = margin(HOST_W, CARD_W)
        val exit = exitDist(HOST_W, CARD_W)
        // dir=-1 向左离场：p=1 时右缘精确贴到 x=0。
        val leftTop = EgEdgeDrawPose.historyTopX(1f, -1, HOST_W, CARD_W)
        assertEquals(-exit, leftTop, 1e-4f)
        assertEquals(0f, (HOST_W - m) + leftTop, 1e-4f)
        // dir=+1 向右离场：p=1 时左缘精确贴到 x=W。
        val rightTop = EgEdgeDrawPose.historyTopX(1f, 1, HOST_W, CARD_W)
        assertEquals(exit, rightTop, 1e-4f)
        assertEquals(HOST_W, m + rightTop, 1e-4f)
    }

    @Test
    fun historyPreview_atRest_sitsFullyOffscreenOnOppositeSide() {
        val m = margin(HOST_W, CARD_W)
        // dir=-1（左滑，从右侧拉回）：预览左缘恰好 = W，整卡在屏外。
        assertEquals(HOST_W, m + EgEdgeDrawPose.historyX(0f, -1, HOST_W, CARD_W), 1e-4f)
        // dir=+1（右滑，从左侧拉回）：预览右缘恰好 = 0，即位移 = -(W - m)。
        assertEquals(0f, m + EgEdgeDrawPose.historyX(0f, 1, HOST_W, CARD_W) + CARD_W, 1e-4f)
        assertEquals(-(HOST_W - m), EgEdgeDrawPose.historyX(0f, 1, HOST_W, CARD_W), 1e-4f)
    }

    @Test
    fun historyPreview_atFullTravel_sitsCentered() {
        val m = margin(HOST_W, CARD_W)
        val exit = exitDist(HOST_W, CARD_W)
        for (dir in listOf(1, -1)) {
            // p=1：预览回到居中位（translation 0），顶卡恰好离场 exitDist。
            assertEquals(0f, EgEdgeDrawPose.historyX(1f, dir, HOST_W, CARD_W), 1e-4f)
            assertEquals(m, m + EgEdgeDrawPose.historyX(1f, dir, HOST_W, CARD_W), 1e-4f)
            assertEquals(dir * exit, EgEdgeDrawPose.historyTopX(1f, dir, HOST_W, CARD_W), 1e-4f)
        }
    }

    @Test
    fun historySeam_topAndPreviewEdgesTouchExactlyDuringContactPhase() {
        // 贴合不变量：p ∈ [HistoryCatchFraction, pb] 时顶卡后退边缘与预览领先边缘严格相接（0 空隙）。
        val m = margin(HOST_W, CARD_W)
        val pb = contactEnd(HOST_W, CARD_W)
        val samples = listOf(EgEdgeDrawPose.HistoryCatchFraction, 0.2f, 0.5f, 0.8f, pb)
        for (p in samples) {
            // dir=-1：顶卡右缘 == 预览左缘。
            val topRight = (HOST_W - m) + EgEdgeDrawPose.historyTopX(p, -1, HOST_W, CARD_W)
            val previewLeft = m + EgEdgeDrawPose.historyX(p, -1, HOST_W, CARD_W)
            assertEquals(topRight, previewLeft, 1e-3f)
            // dir=+1 镜像：顶卡左缘 == 预览右缘。
            val topLeft = m + EgEdgeDrawPose.historyTopX(p, 1, HOST_W, CARD_W)
            val previewRight = m + EgEdgeDrawPose.historyX(p, 1, HOST_W, CARD_W) + CARD_W
            assertEquals(topLeft, previewRight, 1e-3f)
            // 空隙恒在 [0, margin] 内。
            val gap = previewLeft - topRight
            assertTrue(gap >= -1e-3f && gap <= m + 1e-3f)
        }
    }

    @Test
    fun historySeam_matchesRecordedVideoGeometry() {
        // 录屏实测几何：W=720、卡宽 C=618（左右留白 m=51、exitDist=669、pb≈0.9238）。
        // 0.6.4 的问题：p=0.5 时顶卡只到 360、预览只到 460 → 中间露出约 90px 后卡；现模型贴合线恒等。
        val w = 720f
        val c = 618f
        val m = margin(w, c)
        assertEquals(51f, m, 1e-4f)
        assertEquals(669f, exitDist(w, c), 1e-4f)
        assertEquals(0.9238f, contactEnd(w, c), 1e-3f)

        val topRightMid = (w - m) + EgEdgeDrawPose.historyTopX(0.5f, -1, w, c)
        val previewLeftMid = m + EgEdgeDrawPose.historyX(0.5f, -1, w, c)
        assertEquals(334.5f, topRightMid, 1e-2f)
        assertEquals(topRightMid, previewLeftMid, 1e-3f)
        assertEquals(0f, gapLeftSwipe(0.5f, w, c), 1e-3f)

        // p=pb：预览精确居中（x=51），顶卡右缘也恰好到 51，随后顶卡独自滑出。
        val pb = contactEnd(w, c)
        assertEquals(0f, EgEdgeDrawPose.historyX(pb, -1, w, c), 1e-3f)
        assertEquals(m, m + EgEdgeDrawPose.historyX(pb, -1, w, c), 1e-3f)
        assertEquals(m, (w - m) + EgEdgeDrawPose.historyTopX(pb, -1, w, c), 1e-3f)

        // 0.6.4 旧模型在 p=0.5 有 90px 空隙；新模型全部贴合（回归保护）。
        for (p in listOf(0.06f, 0.2f, 0.5f, 0.8f, pb)) {
            assertEquals(0f, gapLeftSwipe(p, w, c), 1e-3f)
        }
    }

    @Test
    fun historyCatchPhase_gapClosesMonotonicallyWithinMargin() {
        // p < HistoryCatchFraction：gap 由 margin 单调收口到 0，绝不超过 margin（不会露出后卡整列）。
        val m = margin(HOST_W, CARD_W)
        val catchEnd = EgEdgeDrawPose.HistoryCatchFraction
        var prevGap = gapLeftSwipe(0f, HOST_W, CARD_W)
        assertEquals(m, prevGap, 1e-3f)
        val samples = listOf(0.01f, 0.02f, 0.03f, 0.045f, 0.055f, catchEnd)
        for (p in samples) {
            val gap = gapLeftSwipe(p, HOST_W, CARD_W)
            assertTrue(gap >= -1e-3f)
            assertTrue(gap <= m + 1e-3f)
            assertTrue(gap <= prevGap + 1e-4f)
            prevGap = gap
        }
        assertEquals(0f, prevGap, 1e-3f)
    }

    @Test
    fun historyTail_afterPreviewCenters_topCardKeepsLeavingWithoutRebound() {
        // p >= pb：预览恒居中（historyX=0），顶卡继续朝同方向滑出直到完全离场，不向中间回弹。
        val pb = contactEnd(HOST_W, CARD_W)
        val tail = listOf(pb, (pb + 1f) / 2f, 1f)
        var prevAbsTop = 0f
        for (p in tail) {
            assertEquals(0f, EgEdgeDrawPose.historyX(p, -1, HOST_W, CARD_W), 1e-4f)
            assertEquals(0f, EgEdgeDrawPose.historyX(p, 1, HOST_W, CARD_W), 1e-4f)
            val top = abs(EgEdgeDrawPose.historyTopX(p, -1, HOST_W, CARD_W))
            assertTrue(top >= prevAbsTop - 1e-4f)
            prevAbsTop = top
        }
        // 顶卡滑出期间不侵入中间区域：右缘始终在预览居中的左缘（m）以内。
        for (p in tail) {
            val topRight = (HOST_W - margin(HOST_W, CARD_W)) + EgEdgeDrawPose.historyTopX(p, -1, HOST_W, CARD_W)
            assertTrue(topRight <= margin(HOST_W, CARD_W) + 1e-3f)
        }
        assertEquals(exitDist(HOST_W, CARD_W), prevAbsTop, 1e-4f)
    }

    @Test
    fun historyPreview_approachesCenterMonotonicallyAndStops() {
        // 预览位移绝对值单调不增（不抢跑、不回弹），dir=-1 时位移非负、dir=+1 时非正，p=1 精确归零。
        for (dir in listOf(1, -1)) {
            var prevAbs = Float.MAX_VALUE
            for (i in 0..20) {
                val p = i / 20f
                val x = EgEdgeDrawPose.historyX(p, dir, HOST_W, CARD_W)
                // dir=-1 时预览从右侧屏外回来（位移为正）；dir=+1 从左侧回来（位移为负）。
                if (dir < 0) assertTrue(x >= -1e-4f) else assertTrue(x <= 1e-4f)
                assertTrue(abs(x) <= prevAbs + 1e-4f)
                prevAbs = abs(x)
            }
            assertEquals(0f, EgEdgeDrawPose.historyX(1f, dir, HOST_W, CARD_W), 1e-4f)
        }
    }

    @Test
    fun historyTarget_atRest_hidesOffscreenCard() {
        // p=0：整卡恰好停在手势反方向的屏外并隐藏（避免阴影从屏边渗出）；不做缩小、淡入、下沉或旋转。
        assertEquals(1f, EgEdgeDrawPose.historyScale(0f), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.historyAlpha(0f), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.historyY(0f, HOST_H), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.historyRotation(0f, 1), 1e-4f)
    }

    @Test
    fun historyTarget_staysOpaqueAndFullSizeThroughoutPullBack() {
        // 恢复卡是被手指拉回来的整页：全程不透明、不缩放、不下沉、不旋转，只做横向位移。
        for (p in progresses) {
            assertEquals(1f, EgEdgeDrawPose.historyScale(p), 1e-4f)
            assertEquals(if (p <= 0f) 0f else 1f, EgEdgeDrawPose.historyAlpha(p), 1e-4f)
            assertEquals(0f, EgEdgeDrawPose.historyY(p, HOST_H), 1e-4f)
            assertEquals(0f, EgEdgeDrawPose.historyRotation(p, -1), 1e-4f)
        }
    }

    // ---- 历史恢复预览层级：后卡之上、顶卡之下 ----

    @Test
    fun historyPreviewLayer_sitsAboveBackCardsAndBelowTopCard() {
        // 左滑拉回时恢复卡必须在离场顶卡下方、普通后卡上方；
        // 若层级反了（盖在顶卡上），拖动前半段就会变成“划走的卡突然从右侧盖出来”。
        assertTrue(EgEdgeDrawPose.LayerEdgePreview < EgEdgeDrawPose.LayerTop)
        for (depth in 1..4) {
            assertTrue(EgEdgeDrawPose.LayerEdgePreview > EgEdgeDrawPose.layerDepth(depth))
        }
        assertTrue(EgEdgeDrawPose.LayerLeaving > EgEdgeDrawPose.LayerTop)
    }

    // ---- 深度基线与卡片层常量一致 ----

    @Test
    fun depthBaseline_matchesCardLayerConstants() {
        assertEquals(0.935f, EgEdgeDrawPose.depthScale(1), 1e-4f)
        assertEquals(24f, EgEdgeDrawPose.depthY(1), 1e-4f)
        assertEquals(1.7f, EgEdgeDrawPose.depthRotation(1), 1e-4f)
        assertEquals(0.88f, EgEdgeDrawPose.depthDim(1), 1e-4f)
        assertEquals(21f, EgEdgeDrawPose.depthShadow(1), 1e-4f)
        assertEquals(5f, EgEdgeDrawPose.depthStaggerX(1), 1e-4f)
        // 顶卡基线即顶卡姿态。
        assertEquals(1f, EgEdgeDrawPose.depthScale(0), 1e-4f)
        assertEquals(0f, EgEdgeDrawPose.depthY(0), 1e-4f)
        assertEquals(26f, EgEdgeDrawPose.depthShadow(0), 1e-4f)
    }
}

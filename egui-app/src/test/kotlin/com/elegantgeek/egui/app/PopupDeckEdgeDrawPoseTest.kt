// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgEdgeDrawPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 横滑连续姿态纯函数测试（0.6.6 覆盖语义）。
 *
 * 覆盖：顶卡跟手姿态、栈内后卡原地抬升（STACK_PREVIOUS，p=0 与栈内深度姿态一致、
 * p=1 与顶卡姿态一致、全程不从屏外平推）、历史恢复覆盖滑入（HISTORY_RESTORE：
 * 当前顶卡不动，恢复卡按 historyX = -dir · exitDist · (1 - p) 从屏外 1:1 线性滑入并叠在顶卡之上，
 * p=0 整卡屏外、p=1 精确居中重合，预览层级高于顶卡），以及关键进度 0 / 0.25 / 0.5 / 0.75 / 1 的端点精确性。
 */
class PopupDeckEdgeDrawPoseTest {

    private companion object {
        const val MAX_OVERSCROLL = 34f
        const val HOST_W = 1000f
        const val HOST_H = 2000f
        /** 历史恢复滑入用的卡宽 C（W=1000 时左右留白 m=100、行程 exitDist=900）。 */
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

    // ---- HISTORY_RESTORE：0.6.6 覆盖语义（顶卡不动，恢复卡叠在顶卡之上滑入）----

    /** 左右留白 m=(W-C)/2。 */
    private fun margin(w: Float, c: Float): Float = (w - c) / 2f

    /** 恢复卡滑入行程 exitDist = W - m = (W+C)/2。 */
    private fun exitDist(w: Float, c: Float): Float = w - margin(w, c)

    /** 恢复卡左缘位置（居中位左缘 m + 横向位移）。 */
    private fun previewLeft(p: Float, dir: Int, w: Float, c: Float): Float =
        margin(w, c) + EgEdgeDrawPose.historyX(p, dir, w, c)

    /** 恢复卡右缘位置。 */
    private fun previewRight(p: Float, dir: Int, w: Float, c: Float): Float =
        previewLeft(p, dir, w, c) + c

    @Test
    fun historyLeftSwipe_atRest_sitsFullyOffscreenOnRight() {
        // dir=-1（左滑拉 forward 恢复卡）：p=0 位移 = +exitDist，左缘 = m+exitDist = W，整卡在右侧屏外。
        // W=1000、C=800：m=100、exitDist=900。
        val m = margin(HOST_W, CARD_W)
        val exit = exitDist(HOST_W, CARD_W)
        assertEquals(100f, m, 1e-4f)
        assertEquals(900f, exit, 1e-4f)
        val x = EgEdgeDrawPose.historyX(0f, -1, HOST_W, CARD_W)
        assertEquals(exit, x, 1e-4f)
        assertEquals(HOST_W, m + x, 1e-4f)
        assertEquals(HOST_W, previewLeft(0f, -1, HOST_W, CARD_W), 1e-4f)
    }

    @Test
    fun historyRightSwipe_atRest_sitsFullyOffscreenOnLeft() {
        // dir=+1（右滑拉 closed 历史卡）：p=0 位移 = -exitDist，左缘 = m-exitDist = -C、右缘 = 0，整卡在左侧屏外。
        val m = margin(HOST_W, CARD_W)
        val exit = exitDist(HOST_W, CARD_W)
        val x = EgEdgeDrawPose.historyX(0f, 1, HOST_W, CARD_W)
        assertEquals(-exit, x, 1e-4f)
        assertEquals(-CARD_W, previewLeft(0f, 1, HOST_W, CARD_W), 1e-4f)
        assertEquals(0f, previewRight(0f, 1, HOST_W, CARD_W), 1e-4f)
        assertEquals(0f, m + x + CARD_W, 1e-4f)
    }

    @Test
    fun historyPreview_atFullTravel_coversTopCardExactly() {
        // p=1：恢复卡位移精确为 0，居中并与顶卡完全重合（左缘 = m、右缘 = W - m）。
        val m = margin(HOST_W, CARD_W)
        for (dir in listOf(1, -1)) {
            assertEquals(0f, EgEdgeDrawPose.historyX(1f, dir, HOST_W, CARD_W), 1e-4f)
            assertEquals(m, previewLeft(1f, dir, HOST_W, CARD_W), 1e-4f)
            assertEquals(HOST_W - m, previewRight(1f, dir, HOST_W, CARD_W), 1e-4f)
        }
    }

    @Test
    fun historyX_followsFingerLinearlyAndMirrorsByDirection() {
        // 与手指 1:1 线性：位移 = -dir · exitDist · (1 - p)，p=0.25 / 0.5 / 0.75 分别还剩 75% / 50% / 25% 行程。
        val exit = exitDist(HOST_W, CARD_W)
        for ((p, remain) in listOf(0f to 1f, 0.25f to 0.75f, 0.5f to 0.5f, 0.75f to 0.25f, 1f to 0f)) {
            assertEquals(exit * remain, EgEdgeDrawPose.historyX(p, -1, HOST_W, CARD_W), 1e-4f)
            assertEquals(-exit * remain, EgEdgeDrawPose.historyX(p, 1, HOST_W, CARD_W), 1e-4f)
        }
        // 左右镜像：同一 p 下两个方向的位移互为相反数。
        for (p in progresses) {
            assertEquals(
                EgEdgeDrawPose.historyX(p, -1, HOST_W, CARD_W),
                -EgEdgeDrawPose.historyX(p, 1, HOST_W, CARD_W),
                1e-4f,
            )
        }
    }

    @Test
    fun historyX_matchesRecordedVideoGeometry() {
        // 录屏几何：W=720、卡宽 C=618（留白 m=51、行程 exitDist=669）。
        // p=0 位移 +669（左缘 51+669=720 恰好在屏外）；p=0.5 位移 +334.5；p=1 位移 0、居中左缘 51。
        val w = 720f
        val c = 618f
        assertEquals(51f, margin(w, c), 1e-4f)
        assertEquals(669f, exitDist(w, c), 1e-4f)
        assertEquals(669f, EgEdgeDrawPose.historyX(0f, -1, w, c), 1e-3f)
        assertEquals(w, previewLeft(0f, -1, w, c), 1e-3f)
        assertEquals(334.5f, EgEdgeDrawPose.historyX(0.5f, -1, w, c), 1e-2f)
        assertEquals(0f, EgEdgeDrawPose.historyX(1f, -1, w, c), 1e-4f)
        assertEquals(51f, previewLeft(1f, -1, w, c), 1e-4f)
    }

    @Test
    fun historyX_approachesCenterMonotonicallyAndStops() {
        // 位移绝对值随 p 单调不增（不抢跑、不回弹）；dir=-1 位移非负、dir=+1 非正；p=1 精确归零。
        for (dir in listOf(1, -1)) {
            var prevAbs = Float.MAX_VALUE
            for (i in 0..20) {
                val p = i / 20f
                val x = EgEdgeDrawPose.historyX(p, dir, HOST_W, CARD_W)
                if (dir < 0) assertTrue(x >= -1e-4f) else assertTrue(x <= 1e-4f)
                assertTrue(abs(x) <= prevAbs + 1e-4f)
                prevAbs = abs(x)
            }
            assertEquals(0f, prevAbs, 1e-4f)
        }
    }

    @Test
    fun historyTarget_atRest_hidesOffscreenCard() {
        // p=0：整卡恰好停在手势反方向屏外并隐藏（避免阴影从屏边渗出）；不做缩小、淡入、下沉或旋转。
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

    // ---- 历史恢复预览层级：叠在当前顶卡之上（覆盖滑入）----

    @Test
    fun historyPreviewLayer_sitsAboveTopCardAndBackCards() {
        // 覆盖语义：恢复卡拖入过程必须在当前顶卡（100）之上，也在离场卡（120）与普通后卡（<=50）之上；
        // p=1 与顶卡完全重合，提交后由恢复卡无缝接管为顶卡；取消时滑回屏外，顶卡原样不动。
        assertTrue(EgEdgeDrawPose.LayerEdgePreview > EgEdgeDrawPose.LayerTop)
        assertTrue(EgEdgeDrawPose.LayerEdgePreview > EgEdgeDrawPose.LayerLeaving)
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

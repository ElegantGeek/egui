// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [EgEdgeGesture] 横滑提交判定 / overscroll / 速度投影纯函数单测。 */
class EgEdgeGestureDecisionTest {

    // ---- commit() ----

    @Test
    fun commitTraveledPastThresholdSubmits() {
        assertTrue(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 100f,
                thresholdPx = 80f,
                velocityPx = 0f,
                dir = 1,
            ),
        )
    }

    @Test
    fun commitBelowThresholdBouncesBack() {
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 50f,
                thresholdPx = 80f,
                velocityPx = 0f,
                dir = 1,
            ),
        )
    }

    @Test
    fun commitCannotNavigateAlwaysFalse() {
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = false,
                traveledPx = 1000f,
                thresholdPx = 80f,
                velocityPx = 5000f,
                dir = 1,
            ),
        )
    }

    @Test
    fun commitFlingSubmitsWhenDirectionAlignedAndSpeedReached() {
        assertTrue(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 50f,
                thresholdPx = 80f,
                velocityPx = 1000f,
                dir = 1,
            ),
        )
        assertTrue(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 50f,
                thresholdPx = 80f,
                velocityPx = -1000f,
                dir = -1,
            ),
        )
    }

    @Test
    fun commitFlingIgnoredWhenDirectionOpposed() {
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 50f,
                thresholdPx = 80f,
                velocityPx = -1000f,
                dir = 1,
            ),
        )
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 50f,
                thresholdPx = 80f,
                velocityPx = 1000f,
                dir = -1,
            ),
        )
    }

    @Test
    fun commitFlingBelowSpeedThresholdDoesNotSubmit() {
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 50f,
                thresholdPx = 80f,
                velocityPx = 500f,
                dir = 1,
            ),
        )
    }

    @Test
    fun commitFlingDisabledWhenThresholdNonPositive() {
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 50f,
                thresholdPx = 80f,
                velocityPx = 5000f,
                dir = 1,
                flingVelocityPx = 0f,
            ),
        )
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 50f,
                thresholdPx = 80f,
                velocityPx = 5000f,
                dir = -1,
                flingVelocityPx = -100f,
            ),
        )
    }

    @Test
    fun commitDirZeroNeverSubmitsByFling() {
        assertFalse(
            EgEdgeGesture.commit(
                canNavigate = true,
                traveledPx = 50f,
                thresholdPx = 80f,
                velocityPx = 1000f,
                dir = 0,
            ),
        )
    }

    // ---- overscrollPx() ----

    @Test
    fun overscrollPxAppliesDampingAndClampsToMax() {
        assertEquals(16f, EgEdgeGesture.overscrollPx(100f, 60f, damping = 0.16f), 1e-6f)
        assertEquals(-16f, EgEdgeGesture.overscrollPx(-100f, 60f, damping = 0.16f), 1e-6f)
        assertEquals(60f, EgEdgeGesture.overscrollPx(1000f, 60f, damping = 0.16f), 1e-6f)
        assertEquals(-60f, EgEdgeGesture.overscrollPx(-1000f, 60f, damping = 0.16f), 1e-6f)
        // 负阻尼：方向取反，仍夹在 ±maxPx 内
        assertEquals(-16f, EgEdgeGesture.overscrollPx(100f, 60f, damping = -0.16f), 1e-6f)
        assertEquals(-60f, EgEdgeGesture.overscrollPx(1000f, 60f, damping = -0.16f), 1e-6f)
    }

    // ---- projectedVelocity() ----

    @Test
    fun projectedVelocityFollowsSemanticDirection() {
        assertEquals(400f, EgEdgeGesture.projectedVelocity(400f, 1), 1e-6f)
        assertEquals(-400f, EgEdgeGesture.projectedVelocity(400f, -1), 1e-6f)
        assertEquals(0f, EgEdgeGesture.projectedVelocity(400f, 0), 1e-6f)
    }

    // ---- commitInitialVelocity() ----

    @Test
    fun commitInitialVelocityClampsNegativeAndUpperBound() {
        val travel = EgEdgeGesture.commitTravel(1000f)
        assertEquals(3000f, travel * EgEdgeGesture.CommitMaxVelocityFactor, 1e-6f)
        assertEquals(0f, EgEdgeGesture.commitInitialVelocity(-100f, 1000f), 1e-6f)
        assertEquals(0f, EgEdgeGesture.commitInitialVelocity(0f, 1000f), 1e-6f)
        assertEquals(500f, EgEdgeGesture.commitInitialVelocity(500f, 1000f), 1e-6f)
        assertEquals(3000f, EgEdgeGesture.commitInitialVelocity(5000f, 1000f), 1e-6f)
    }

    // ---- thresholdPx() ----

    @Test
    fun thresholdPxTakesMaxOfMinDpAndWidthFraction() {
        assertEquals(200f, EgEdgeGesture.thresholdPx(minDp = 40f, widthPx = 1000f, widthFraction = 0.2f), 1e-6f)
        assertEquals(300f, EgEdgeGesture.thresholdPx(minDp = 300f, widthPx = 1000f, widthFraction = 0.2f), 1e-6f)
    }
}

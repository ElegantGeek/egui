// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EgQueueSwipeTest {
    @Test
    fun thresholdUsesLongCardRatioAndMinFloor() {
        val min = 300f
        assertEquals(300f, EgQueueSwipe.thresholdPx(400f, min), 1e-4f)
        assertEquals(342f, EgQueueSwipe.thresholdPx(900f, min), 1e-4f)
        // 比旧卡身关闭阈值（12% / 76dp）明显更长
        assertTrue(EgQueueSwipe.ThresholdHeightRatio > 0.12f)
        assertEquals(112f, EgQueueSwipe.ThresholdMin.value, 0.001f)
    }

    @Test
    fun progressClampsAndIgnoresNegativeOrZeroThreshold() {
        assertEquals(0f, EgQueueSwipe.progress(-20f, 300f), 1e-6f)
        assertEquals(0.5f, EgQueueSwipe.progress(150f, 300f), 1e-6f)
        assertEquals(1f, EgQueueSwipe.progress(600f, 300f), 1e-6f)
        assertEquals(1f, EgQueueSwipe.progress(20f, 0f), 1e-6f)
    }

    @Test
    fun topScaleShrinksSlightlyWithProgress() {
        assertEquals(1f, EgQueueSwipe.topScale(0f), 1e-6f)
        assertEquals(1f - EgQueueSwipe.TopScaleDrop, EgQueueSwipe.topScale(1f), 1e-6f)
        assertEquals(1f - EgQueueSwipe.TopScaleDrop * 0.5f, EgQueueSwipe.topScale(0.5f), 1e-6f)
        assertEquals(1f - EgQueueSwipe.TopScaleDrop, EgQueueSwipe.topScale(3f), 1e-6f)
    }

    @Test
    fun commitChecksCurrentDragOnly() {
        val th = 300f
        assertFalse(EgQueueSwipe.shouldCommit(0f, th))
        assertFalse(EgQueueSwipe.shouldCommit(299f, th))
        assertTrue(EgQueueSwipe.shouldCommit(300f, th))
        assertTrue(EgQueueSwipe.shouldCommit(500f, th))
    }
}

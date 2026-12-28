// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [EgDeckTouchRouter] 新交互：横条被动（放行关闭按钮）+ 卡身上滑滑动排队 + 左右横滑保留。 */
class EgDeckTouchRouterQueueTest {
    private val config = EgDeckTouchConfig(
        touchSlopPx = 8f,
        queueThresholdPx = 300f,
        edgeThresholdPx = 216f,
    )
    private val geom = EgDeckGeometry(
        hostWidth = 720f,
        hostHeight = 1600f,
        topCard = EgDeckRect(40f, 200f, 640f, 900f),
        handle = EgDeckRect(40f, 200f, 640f, 44f),
    )

    private class Recorder(router: EgDeckTouchRouter) {
        var queueClaims = 0
        var queueDrag = 0f
        var queueReleased = false
        var queueCommitted = false
        var queueReleasePx = 0f
        var swipeClaims = 0

        init {
            router.onQueueClaim = { queueClaims++ }
            router.onQueueDrag = { queueDrag = it }
            router.onQueueRelease = { px, committed ->
                queueReleased = true
                queueReleasePx = px
                queueCommitted = committed
            }
            router.onEdgeClaim = { swipeClaims++ }
        }
    }

    @Test
    fun handleZoneIsPassiveAndNeverExpandsOrTaps() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        val d = router.down(1L, 360f, 220f, EgDeckMode.STACK, geom, config)
        assertEquals(EgDeckTouchZone.HANDLE, d.zone)
        assertTrue(d.passive)
        assertFalse(d.consumeDown)
        assertFalse(d.allowBlankToggle)
        router.move(1L, 360f, 120f, geom, config)
        val release = router.up(1L, 0f, geom, config)
        assertEquals(0, rec.queueClaims)
        assertFalse(rec.queueReleased)
        assertFalse(rec.queueCommitted)
        assertFalse(release.queueCommitted)
    }

    @Test
    fun bodyUpDragBelowQueueThresholdFollowsAndBouncesBack() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        val d = router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        assertEquals(EgDeckTouchZone.BODY, d.zone)
        assertFalse(d.consumeDown)
        router.move(1L, 360f, 500f - 120f, geom, config)
        assertEquals(1, rec.queueClaims)
        assertEquals(120f, rec.queueDrag, 1e-3f)
        val release = router.up(1L, 0f, geom, config)
        assertTrue(rec.queueReleased)
        assertFalse(rec.queueCommitted)
        assertFalse(release.queueCommitted)
        assertEquals(120f, rec.queueReleasePx, 1e-3f)
    }

    @Test
    fun bodyUpDragAtLongThresholdCommitsQueue() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        router.move(1L, 360f, 500f - 300f, geom, config)
        val release = router.up(1L, 0f, geom, config)
        assertTrue(rec.queueCommitted)
        assertTrue(release.queueCommitted)
        assertEquals(300f, rec.queueReleasePx, 1e-3f)
    }

    @Test
    fun bodyPullPastThresholdThenBackInsideCancelsOnRelease() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        router.move(1L, 360f, 500f - 420f, geom, config)
        router.move(1L, 360f, 500f - 150f, geom, config)
        val release = router.up(1L, 0f, geom, config)
        assertFalse(rec.queueCommitted)
        assertFalse(release.queueCommitted)
        assertEquals(150f, rec.queueReleasePx, 1e-3f)
    }

    @Test
    fun bodyFastFlingBelowThresholdDoesNotCommit() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        router.move(1L, 360f, 500f - 90f, geom, config)
        val release = router.up(1L, -7000f, geom, config)
        assertFalse(rec.queueCommitted)
        assertFalse(release.queueCommitted)
    }

    @Test
    fun bodyDownwardDragIsPassiveAndNeverClaims() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        router.move(1L, 360f, 700f, geom, config)
        assertFalse(router.isClaimed)
        assertEquals(0, rec.queueClaims)
    }

    @Test
    fun bodyHorizontalDragStillStartsEdgeSwipe() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        router.move(1L, 430f, 502f, geom, config)
        assertEquals(1, rec.swipeClaims)
        assertEquals(0, rec.queueClaims)
    }

    @Test
    fun queueCancelReleasesWithoutCommit() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        router.move(1L, 360f, 500f - 180f, geom, config)
        router.cancel()
        assertTrue(rec.queueReleased)
        assertFalse(rec.queueCommitted)
        assertEquals(180f, rec.queueReleasePx, 1e-3f)
    }
}

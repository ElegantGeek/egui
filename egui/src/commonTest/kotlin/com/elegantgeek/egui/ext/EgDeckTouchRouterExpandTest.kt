// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [EgDeckTouchRouter] 横条交互：轻触回弹、跟手进度、按当前位移阈值提交与回拉取消。 */
class EgDeckTouchRouterExpandTest {

    private val commitDragPx = 216f
    private val followDragPx = 384f
    private val config = EgDeckTouchConfig(
        touchSlopPx = 8f,
        handleCommitDragPx = commitDragPx,
        handleFollowDragPx = followDragPx,
        bodyThresholdPx = 120f,
        edgeThresholdPx = 216f,
    )
    private val geom = EgDeckGeometry(
        hostWidth = 720f,
        hostHeight = 1600f,
        topCard = EgDeckRect(40f, 200f, 640f, 900f),
        handle = EgDeckRect(300f, 200f, 120f, 44f),
    )
    private val downX = 360f
    private val downY = 220f

    private class Recorder(router: EgDeckTouchRouter) {
        var claims = 0
        var progress = 0f
        var progressCalls = 0
        var releaseProgress = -1f
        var releaseVelocity = 0f
        var released = false
        var committed = false
        var swipeClaims = 0

        init {
            router.onHandleClaim = { claims++ }
            router.onHandleProgress = { progress = it; progressCalls++ }
            router.onHandleRelease = { p, v, c ->
                releaseProgress = p
                releaseVelocity = v
                released = true
                committed = c
            }
            router.onEdgeClaim = { swipeClaims++ }
        }
    }

    private fun down(router: EgDeckTouchRouter) {
        val d = router.down(1L, downX, downY, EgDeckMode.STACK, geom, config)
        assertEquals(EgDeckTouchZone.HANDLE, d.zone)
        assertTrue(d.consumeDown)
    }

    @Test
    fun tapHandleReleasesWithoutCommitAndReportsZeroProgress() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        down(router)
        val release = router.up(1L, velocityYPx = 0f, geom = geom, config = config)
        assertEquals(1, rec.claims)
        assertTrue(rec.released)
        assertFalse(rec.committed)
        assertFalse(release.committed)
        assertEquals(0f, rec.releaseProgress, 1e-6f)
        assertEquals(0f, rec.progress, 1e-6f)
    }

    @Test
    fun dragBelowCommitThresholdFollowsFingerAndBouncesBack() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        down(router)
        router.move(1L, downX, downY - 150f, geom, config)
        assertEquals(150f / followDragPx, rec.progress, 1e-5f)
        val release = router.up(1L, velocityYPx = 0f, geom = geom, config = config)
        assertFalse(rec.committed)
        assertFalse(release.committed)
        assertEquals(150f / followDragPx, rec.releaseProgress, 1e-5f)
    }

    @Test
    fun releaseAtOrBeyondCommitThresholdCommitsExpand() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        down(router)
        router.move(1L, downX, downY - commitDragPx, geom, config)
        val release = router.up(1L, velocityYPx = 0f, geom = geom, config = config)
        assertTrue(rec.committed)
        assertTrue(release.committed)
        assertEquals(commitDragPx / followDragPx, rec.releaseProgress, 1e-5f)
    }

    @Test
    fun pullPastThresholdThenBackInsideBouncesBackOnRelease() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        down(router)
        router.move(1L, downX, downY - commitDragPx - 120f, geom, config)
        router.move(1L, downX, downY - 120f, geom, config)
        val release = router.up(1L, velocityYPx = 0f, geom = geom, config = config)
        assertFalse(rec.committed)
        assertFalse(release.committed)
        assertEquals(120f / followDragPx, rec.releaseProgress, 1e-5f)
    }

    @Test
    fun fastUpwardFlingWithoutReachingThresholdDoesNotCommit() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        down(router)
        router.move(1L, downX, downY - 100f, geom, config)
        val release = router.up(1L, velocityYPx = -6000f, geom = geom, config = config)
        assertFalse(rec.committed)
        assertFalse(release.committed)
        assertEquals(-6000f, rec.releaseVelocity)
    }

    @Test
    fun draggingDownClampsToZeroAndNeverCommits() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        down(router)
        router.move(1L, downX, downY + 200f, geom, config)
        assertEquals(0f, rec.progress, 1e-6f)
        val release = router.up(1L, velocityYPx = 0f, geom = geom, config = config)
        assertFalse(rec.committed)
        assertFalse(release.committed)
    }

    @Test
    fun horizontalDragFromHandleTransfersToSwipeAndCancelsHandle() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        down(router)
        router.move(1L, downX + 60f, downY + 2f, geom, config)
        assertTrue(rec.released)
        assertFalse(rec.committed)
        assertEquals(1, rec.swipeClaims)
    }

    @Test
    fun cancelReleasesHandleWithoutCommit() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        down(router)
        router.move(1L, downX, downY - 100f, geom, config)
        router.cancel()
        assertTrue(rec.released)
        assertFalse(rec.committed)
        assertEquals(0f, rec.releaseVelocity, 1e-6f)
    }
}

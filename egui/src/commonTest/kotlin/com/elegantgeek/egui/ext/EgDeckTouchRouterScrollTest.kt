// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [EgDeckTouchRouter] 0.19.0：小横条已删除；卡身纵向滑动放行给内部正文滚动；顶部交通灯按钮位于 BODY 且 down 不消费；仅横向切卡。 */
class EgDeckTouchRouterScrollTest {
    private val config = EgDeckTouchConfig(
        touchSlopPx = 8f,
        edgeThresholdPx = 216f,
    )
    private val geom = EgDeckGeometry(
        hostWidth = 720f,
        hostHeight = 1600f,
        topCard = EgDeckRect(40f, 200f, 640f, 900f),
    )

    private class Recorder(router: EgDeckTouchRouter) {
        var blankTaps = 0
        var swipeClaims = 0
        var swipeReleases = 0
        var lastCommitted = false

        init {
            router.onBlankTap = { blankTaps++ }
            router.onEdgeClaim = { swipeClaims++ }
            router.onEdgeRelease = { _, _, committed, _ ->
                swipeReleases++
                lastCommitted = committed
            }
        }
    }

    @Test
    fun trafficLightTopLeftAreaIsBodyAndAllowsButtonClick() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        // 交通灯按钮位于卡片顶部左侧（x=40..130, y=200..238），命中 BODY 且 down 不消费，放行子级 clickable。
        val d = router.down(1L, 80f, 218f, EgDeckMode.STACK, geom, config)
        assertEquals(EgDeckTouchZone.BODY, d.zone)
        assertFalse(d.passive)
        assertFalse(d.consumeDown)
        assertFalse(d.allowBlankToggle)
        val release = router.up(1L, 0f, geom, config)
        assertFalse(release.blankToggle)
        assertEquals(0, rec.swipeClaims)
        assertEquals(0, rec.blankTaps)
    }

    @Test
    fun bodyUpwardDragNeverClaimsSoContentScrolls() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        val d = router.down(1L, 360f, 600f, EgDeckMode.STACK, geom, config)
        assertEquals(EgDeckTouchZone.BODY, d.zone)
        assertFalse(d.consumeDown)
        assertFalse(d.allowBlankToggle)
        router.move(1L, 360f, 500f, geom, config)
        assertFalse(router.isClaimed, "纵向拖动不应被牌堆调度器认领，必须放行给 verticalScroll")
        router.move(1L, 362f, 300f, geom, config)
        assertFalse(router.isClaimed)
        val release = router.up(1L, -2000f, geom, config)
        assertFalse(release.blankToggle)
        assertEquals(0, rec.swipeClaims)
        assertEquals(0, rec.blankTaps)
        assertEquals(null, release.edge)
    }

    @Test
    fun bodyDownwardDragAlsoNeverClaims() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        router.move(1L, 360f, 760f, geom, config)
        assertFalse(router.isClaimed)
        val release = router.up(1L, 1800f, geom, config)
        assertEquals(0, rec.swipeClaims)
        assertFalse(release.blankToggle)
    }

    @Test
    fun bodyHorizontalDragStillStartsEdgeSwipe() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        router.move(1L, 430f, 502f, geom, config)
        assertTrue(router.isClaimed)
        assertEquals(1, rec.swipeClaims)
        router.move(1L, 620f, 504f, geom, config)
        val release = router.up(1L, 0f, geom, config, velocityXPx = 1200f)
        assertEquals(1, rec.swipeReleases)
        assertEquals(1, release.edge?.direction)
        assertEquals(0, rec.blankTaps)
    }

    @Test
    fun verticalScrollThenHorizontalSwipesStillWorks() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 600f, EgDeckMode.STACK, geom, config)
        router.move(1L, 360f, 520f, geom, config)
        assertFalse(router.isClaimed)
        router.move(1L, 300f, 520f, geom, config)
        assertFalse(router.isClaimed, "纵向总位移仍占优时继续放行滚动")
        router.move(1L, 230f, 520f, geom, config)
        assertTrue(router.isClaimed)
        assertEquals(1, rec.swipeClaims)
    }

    @Test
    fun swipeCancelReleasesWithoutCommit() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 360f, 500f, EgDeckMode.STACK, geom, config)
        router.move(1L, 300f, 500f, geom, config)
        router.cancel()
        assertEquals(1, rec.swipeReleases)
        assertFalse(rec.lastCommitted)
        assertFalse(router.isClaimed)
    }

    @Test
    fun blankTapStillTogglesAndBlankDragCancels() {
        val router = EgDeckTouchRouter()
        val rec = Recorder(router)
        router.down(1L, 10f, 10f, EgDeckMode.STACK, geom, config)
        router.up(1L, 0f, geom, config)
        assertEquals(1, rec.blankTaps)
        router.down(2L, 10f, 10f, EgDeckMode.STACK, geom, config)
        router.move(2L, 10f, 60f, geom, config)
        router.up(2L, 0f, geom, config)
        assertEquals(1, rec.blankTaps)
    }

    @Test
    fun cardUsesPlayingCardAspectRatioAndTrafficLightTokens() {
        assertEquals(0.70f, EgTokens.PopupCardAspectRatio, 1e-6f)
        assertEquals(38f, EgTokens.PopupWindowBarHeight.value, 1e-6f)
        assertEquals(12f, EgTokens.PopupTrafficLightSize.value, 1e-6f)
        assertEquals(24f, EgTokens.PopupTrafficLightHitSize.value, 1e-6f)
    }
}

// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgPopupDeckState
import com.elegantgeek.egui.ext.EgPopupNavResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupDeckTest {
    private fun EgPopupDeckState.pushThree() {
        push(title = "One", badge = "#1")
        push(title = "Two", badge = "#2")
        push(title = "Three", badge = "#3")
    }

    @Test
    fun push_stacksMultipleCardsAndNeverAutoCloses() {
        val deck = EgPopupDeckState()
        assertFalse(deck.isShowing)
        assertNull(deck.topCard)

        deck.pushThree()

        assertEquals(3, deck.count)
        assertTrue(deck.isShowing)
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals("#3", deck.topCard?.badge)
        assertTrue(deck.cards.none { it.closing })
    }

    @Test
    fun backKey_dismissesOnlyTopCard_andDelegatesWhenEmpty() {
        val deck = EgPopupDeckState()
        deck.pushThree()

        assertTrue(deck.handleBack())
        assertEquals(2, deck.count)
        assertEquals("Two", deck.topCard?.title)
        assertEquals(1, deck.closedCount)

        assertTrue(deck.handleBack())
        assertEquals("One", deck.topCard?.title)
        assertEquals(2, deck.closedCount)

        assertTrue(deck.handleBack())
        assertEquals(0, deck.count)
        assertNull(deck.topCard)
        // No cards left: back is handed back to the system / underlying screen.
        assertFalse(deck.canHandleBack)
        assertFalse(deck.handleBack())
        assertEquals(3, deck.closedCount)
    }

    @Test
    fun expandedWindow_backCollapsesBeforeDismissingCard() {
        val deck = EgPopupDeckState()
        deck.pushThree()

        assertFalse(deck.isExpanded)
        deck.expandTop()
        assertTrue(deck.isExpanded)
        assertEquals("#3", deck.expandedCard?.badge)
        assertEquals(3, deck.count)

        assertTrue(deck.handleBack())
        assertFalse(deck.isExpanded)
        assertEquals(3, deck.count)
        assertEquals("#3", deck.topCard?.badge)

        // Next back in stack mode dismisses only the top card.
        assertTrue(deck.handleBack())
        assertEquals(2, deck.count)
        assertEquals("#2", deck.topCard?.badge)
        assertFalse(deck.isExpanded)
    }

    @Test
    fun expandTop_withoutCardOrWhileHiddenDoesNothing() {
        val deck = EgPopupDeckState()
        deck.expandTop()
        assertFalse(deck.isExpanded)

        deck.pushThree()
        deck.hide()
        assertTrue(deck.hidden)
        deck.expandTop()
        assertFalse(deck.isExpanded)
    }

    @Test
    fun blankTap_hidesToHostAndNextPushReopensWithoutDestroyingDataOrOrder() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val idsBefore = deck.cards.map { it.id }

        deck.hide()
        assertTrue(deck.hidden)
        assertFalse("隐藏后宿主不再拦截页面", deck.isShowing)
        assertFalse("隐藏态不消费返回键", deck.canHandleBack)
        assertFalse(deck.handleBack())
        assertEquals(idsBefore, deck.cards.map { it.id })
        assertEquals("#3", deck.topCard?.badge)

        // 再次「新加」：push 一张并重新唤出排队窗口，旧卡与顺序保留。
        deck.push(title = "Four", badge = "#4")
        assertFalse(deck.hidden)
        assertTrue(deck.isShowing)
        assertTrue(deck.canHandleBack)
        assertEquals(4, deck.count)
        assertEquals(listOf("#1", "#2", "#3", "#4"), deck.cards.map { it.badge })
        assertEquals("#4", deck.topCard?.badge)
        deck.checkInvariants()
    }

    @Test
    fun swipeUpDismiss_closesTopOnlyAndKeepsRestFloatingBack() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val top = deck.topCard!!

        // 卡身上滑与「关闭最上」走同一条状态路径：只移走上层卡，下一张立即成为顶卡。
        deck.dismissTop()
        assertTrue(top.closing)
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals("#2", deck.topCard?.badge)
        assertFalse(deck.cards.any { it.closing })
        assertEquals(1, deck.closedCount)

        // 被上滑/返回关闭的卡仍留在历史里，可由左边缘右滑拉回。
        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertFalse(top.closing)
    }

    @Test
    fun edgeNavigation_nextPreviousBoundaryOverscrollOnBothEnds() {
        val deck = EgPopupDeckState()
        deck.pushThree()

        // At the newest end: no "next".
        assertFalse(deck.canGoNext)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())

        // Left-edge swipe right -> previous card; current top is parked forward.
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals(1, deck.forwardCount)
        assertEquals("#3", deck.nextPreviewCard?.badge)

        // Right-edge swipe left -> next card returns from forward.
        assertTrue(deck.canGoNext)
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals(0, deck.forwardCount)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())

        // Walk to the oldest end: previous works twice, then boundary (overscroll).
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(listOf("#1"), deck.cards.map { it.badge })
        assertFalse(deck.canGoPrevious)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious())

        // Forward again in order restores #2 then #3.
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
    }

    @Test
    fun previousEdge_restoresSwipedAndBackClosedCardsInReverseOrder() {
        val deck = EgPopupDeckState()
        deck.pushThree()

        // Dismiss #3 (swipe up / back), then #2.
        deck.dismissTop()
        deck.dismissTop()
        assertEquals(listOf("#1"), deck.cards.map { it.badge })
        assertEquals(2, deck.closedCount)
        assertEquals("#2", deck.previousPreviewCard?.badge)

        // Right swipe pulls back #2 first (reverse animation entry from left), then #3.
        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals("#2", deck.topCard?.badge)
        assertEquals("#3", deck.previousPreviewCard?.badge)

        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals("#3", deck.topCard?.badge)
        assertEquals(0, deck.closedCount)
        assertTrue(deck.cards.none { it.closing })
        // Restored stack is back at the newest end: next boundary; previous still walks to #1.
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(listOf("#1", "#2"), deck.cards.map { it.badge })
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(listOf("#1"), deck.cards.map { it.badge })
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious())
    }

    @Test
    fun clearAll_destroysHistoryUnlikeBlankTapHide() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.dismissTop()
        assertEquals(1, deck.closedCount)

        deck.clear()
        assertEquals(0, deck.count)
        assertEquals(0, deck.closedCount)
        assertEquals(0, deck.forwardCount)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious())
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())

        deck.clearImmediately()
        assertFalse(deck.isShowing)
        assertFalse(deck.hidden)
        assertFalse(deck.isExpanded)
    }
}

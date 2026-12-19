// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgPopupDeckState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupDeckTest {
    @Test
    fun push_stacksMultipleCardsAndNeverAutoCloses() {
        val deck = EgPopupDeckState()
        assertFalse(deck.isShowing)
        assertNull(deck.topCard)

        deck.push(title = "One", badge = "#1")
        deck.push(title = "Two", badge = "#2")
        deck.push(title = "Three", badge = "#3")

        assertEquals(3, deck.count)
        assertTrue(deck.isShowing)
        assertEquals(listOf("#1", "#2", "#3"), deck.cards.map { it.badge })
        assertEquals("#3", deck.topCard?.badge)
        // Pushing/stacking must leave every card open until an explicit user action.
        assertTrue(deck.cards.none { it.closing })
    }

    @Test
    fun dismissTop_onlyMarksTopNonClosingCard() {
        val deck = EgPopupDeckState()
        deck.push(title = "One")
        deck.push(title = "Two")
        deck.push(title = "Three")

        deck.dismissTop()
        assertTrue(deck.cards[2].closing)
        assertFalse(deck.cards[0].closing)
        assertFalse(deck.cards[1].closing)
        assertEquals("Two", deck.topCard?.title)

        // Closing the next top card works while the previous one is still animating out.
        deck.dismissTop()
        assertTrue(deck.cards[1].closing)
        assertEquals("One", deck.topCard?.title)
    }

    @Test
    fun clear_closesWholeDeckOnlyWhenExplicitlyCalled() {
        val deck = EgPopupDeckState()
        deck.push(title = "One")
        deck.push(title = "Two")
        deck.clear()
        assertTrue(deck.cards.all { it.closing })
    }

    @Test
    fun moveTopToBottom_switchesTopCard() {
        val deck = EgPopupDeckState()
        deck.push(title = "One", badge = "#1")
        deck.push(title = "Two", badge = "#2")
        deck.moveTopToBottom()
        assertEquals("#1", deck.topCard?.badge)
        assertEquals(listOf("#2", "#1"), deck.cards.map { it.badge })
    }
}

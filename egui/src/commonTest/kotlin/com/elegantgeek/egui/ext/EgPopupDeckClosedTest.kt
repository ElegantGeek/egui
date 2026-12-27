// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EgPopupDeckClosedTest {
    private fun EgPopupDeckState.titles() = cards.map { it.title }

    @Test
    fun dismissedCardNeverReturnsAndActiveDeckCycles() {
        val deck = EgPopupDeckState()
        val a = deck.push("A")
        val b = deck.push("B")
        val c = deck.push("C")
        deck.checkInvariants()
        deck.dismissTop()
        deck.checkInvariants()
        assertEquals(listOf("A", "B"), deck.titles())
        assertEquals(listOf("C"), deck.closedCards.map { it.title })
        assertTrue(deck.canGoPrevious && deck.canGoNext)

        // 右滑 B 沉底：[A,B] -> [B,A]，显示 A；C 绝不被恢复
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        deck.checkInvariants()
        assertEquals(listOf("B", "A"), deck.titles())
        assertEquals(a.id, deck.topCard?.id)
        assertEquals(b.id, deck.nextPreviewCard?.id)
        assertEquals(listOf("C"), deck.closedCards.map { it.title })

        // 再右滑 A 沉底：[B,A] -> [A,B]，显示 B；继续循环
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        deck.checkInvariants()
        assertEquals(listOf("A", "B"), deck.titles())
        assertEquals(b.id, deck.topCard?.id)
        assertEquals(a.id, deck.previousPreviewCard?.id)
        assertEquals(listOf("C"), deck.closedCards.map { it.title })
        assertEquals(c.id, deck.closedCards.single().id)

        // 左滑把底卡升顶：从 [A,B] 左滑 -> [B,A]
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        deck.checkInvariants()
        assertEquals(listOf("B", "A"), deck.titles())
        assertEquals(listOf("C"), deck.closedCards.map { it.title })
    }

    @Test
    fun singleActiveCardIsBoundaryInBothDirections() {
        val deck = EgPopupDeckState()
        val a = deck.push("A")
        deck.push("B")
        deck.checkInvariants()
        deck.dismissTop()
        deck.checkInvariants()
        assertEquals(1, deck.closedCount)
        assertEquals(listOf("A"), deck.titles())
        assertTrue(!deck.canGoPrevious && !deck.canGoNext)
        assertNull(deck.previousPreviewCard)
        assertNull(deck.nextPreviewCard)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious())
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
        deck.releaseEdgeTarget(+1)
        deck.releaseEdgeTarget(-1)
        deck.checkInvariants()
        assertEquals(listOf("A"), deck.titles())
        assertEquals(1, deck.closedCount)
        assertEquals(listOf("B"), deck.closedCards.map { it.title })
        assertEquals(a.id, deck.topCard?.id)
    }

    @Test
    fun closedCardsStayOutAfterAllClosedAndNewPush() {
        val deck = EgPopupDeckState()
        deck.push("A")
        deck.push("B")
        deck.dismissTop()
        deck.dismissTop()
        deck.checkInvariants()
        assertEquals(0, deck.count)
        assertEquals(listOf("B", "A"), deck.closedCards.map { it.title })

        val x = deck.push("X")
        deck.checkInvariants()
        assertTrue(!deck.canGoPrevious && !deck.canGoNext)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious())
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
        deck.releaseEdgeTarget(+1)
        deck.releaseEdgeTarget(-1)
        deck.checkInvariants()
        assertEquals(listOf("X"), deck.titles())
        assertEquals(x.id, deck.topCard?.id)
        assertEquals(listOf("B", "A"), deck.closedCards.map { it.title })

        val y = deck.push("Y")
        deck.checkInvariants()
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        deck.checkInvariants()
        assertEquals(listOf("Y", "X"), deck.titles())
        assertEquals(x.id, deck.topCard?.id)
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        deck.checkInvariants()
        assertEquals(listOf("X", "Y"), deck.titles())
        assertEquals(y.id, deck.topCard?.id)
        assertEquals(listOf("B", "A"), deck.closedCards.map { it.title })
    }

    @Test
    fun rightSwipeCyclesThreeCardsAndLeftSwipeReverses() {
        val deck = EgPopupDeckState()
        val a = deck.push("A")
        val b = deck.push("B")
        val c = deck.push("C")
        deck.checkInvariants()
        assertEquals(b.id, deck.previousPreviewCard?.id)
        assertEquals(a.id, deck.nextPreviewCard?.id)

        // [A,B,C] 右滑 -> [C,A,B]
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        deck.checkInvariants()
        assertEquals(listOf("C", "A", "B"), deck.titles())
        assertEquals(b.id, deck.topCard?.id)
        assertEquals(a.id, deck.previousPreviewCard?.id)
        assertEquals(c.id, deck.nextPreviewCard?.id)

        // [C,A,B] 左滑回退 -> [A,B,C]
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        deck.checkInvariants()
        assertEquals(listOf("A", "B", "C"), deck.titles())
        assertEquals(c.id, deck.topCard?.id)

        // [A,B,C] 连续右滑两轮：-> [C,A,B] -> [B,C,A]
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        deck.checkInvariants()
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        deck.checkInvariants()
        assertEquals(listOf("B", "C", "A"), deck.titles())
        assertEquals(a.id, deck.topCard?.id)

        // [B,C,A] 左滑回退 -> [C,A,B]
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        deck.checkInvariants()
        assertEquals(listOf("C", "A", "B"), deck.titles())

        // [C,A,B] 左滑 -> [A,B,C]
        assertEquals(EgPopupNavResult.MOVED, deck.goNext())
        deck.checkInvariants()
        assertEquals(listOf("A", "B", "C"), deck.titles())

        // [A,B,C] 连续右滑 3 次回到原位，无边界
        repeat(3) {
            assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
            deck.checkInvariants()
        }
        assertEquals(listOf("A", "B", "C"), deck.titles())
        assertEquals(c.id, deck.topCard?.id)
        assertEquals(0, deck.closedCount)
        assertTrue(deck.closedCards.isEmpty())
        assertTrue(deck.forwardCards.isEmpty())
    }
}

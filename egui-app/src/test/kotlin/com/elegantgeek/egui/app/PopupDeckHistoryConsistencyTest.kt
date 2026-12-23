// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgPopupNavResult
import com.elegantgeek.egui.ext.EgPopupDeckState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 横滑历史一致性回归测试。
 *
 * 覆盖：`canGoPrevious` / `canGoNext` 与 closed / forward / cards 归属一致；
 * 预览卡按 LIFO 顺序；两端边界导航不改写历史；收起 / 恢复后历史与顺序保留；
 * 快速连续往返不产生重复卡、不丢失归属；旧 token 晚到不影响恢复后的卡。
 */
class PopupDeckHistoryConsistencyTest {

    private fun EgPopupDeckState.pushThree() {
        push(title = "One", badge = "#1")
        push(title = "Two", badge = "#2")
        push(title = "Three", badge = "#3")
    }

    private fun EgPopupDeckState.push(n: Int) {
        repeat(n) { i -> push(title = "Card$i", badge = "#$i") }
    }

    // ---- canGo* 与归属桶一致 ----

    @Test
    fun canGoFlags_matchClosedForwardAndStackSize() {
        val deck = EgPopupDeckState()
        assertFalse(deck.canGoNext)
        assertFalse(deck.canGoPrevious)

        deck.pushThree()
        // 三张在栈：可回上一张（栈内后退），无前向暂存。
        assertFalse(deck.canGoNext)
        assertTrue(deck.canGoPrevious)

        deck.goPrevious()
        assertTrue(deck.canGoNext)
        assertTrue(deck.canGoPrevious)

        deck.goNext()
        assertFalse(deck.canGoNext)
        assertTrue(deck.canGoPrevious)

        // 关闭顶卡：closed 可由 goPrevious 拉回；forward 仍为空，goNext 不可用。
        deck.dismissTop()
        assertFalse(deck.canGoNext)
        assertTrue(deck.canGoPrevious)

        deck.goPrevious()
        assertFalse(deck.canGoNext)
        assertTrue(deck.canGoPrevious)

        // 连续两次栈内后退：顶卡暂存 forward，直到栈内只剩一张才不可回上一张。
        deck.goPrevious()
        assertTrue(deck.canGoNext)
        assertTrue(deck.canGoPrevious)
        deck.goPrevious()
        assertTrue(deck.canGoNext)
        assertFalse(deck.canGoPrevious)
    }

    @Test
    fun boundaryNavigation_doesNotMutateHistory() {
        val deck = EgPopupDeckState()
        deck.pushThree()

        // 最新端无下一张：边界导航不改写历史。
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
        assertEquals(3, deck.count)
        assertEquals(0, deck.forwardCount)

        // 退到最老端（cards 只剩 #1，#2/#3 暂存 forward），再测上一张边界。
        deck.goPrevious()
        deck.goPrevious()
        val cardsBefore = deck.cards.map { it.id }
        val closedBefore = deck.closedCards.map { it.id }
        val forwardBefore = deck.forwardCards.map { it.id }

        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious())
        assertEquals(cardsBefore, deck.cards.map { it.id })
        assertEquals(closedBefore, deck.closedCards.map { it.id })
        assertEquals(forwardBefore, deck.forwardCards.map { it.id })
        deck.checkInvariants()
    }

    // ---- 预览顺序：closed LIFO，forward LIFO ----

    @Test
    fun previousPreview_closedLifoThenSecondTop() {
        val deck = EgPopupDeckState()
        deck.pushThree()

        // 未关闭时预览栈内第二张。
        assertEquals("#2", deck.previousPreviewCard?.badge)

        deck.dismissTop()
        deck.dismissTop()
        assertEquals("#2", deck.previousPreviewCard?.badge)
        deck.goPrevious()
        assertEquals("#3", deck.previousPreviewCard?.badge)
        deck.goPrevious()
        // 全部恢复回栈后，预览栈内第二张。
        assertEquals("#2", deck.previousPreviewCard?.badge)
    }

    @Test
    fun nextPreview_forwardLifoOrder() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        assertNull(deck.nextPreviewCard)

        deck.goPrevious()
        assertEquals("#3", deck.nextPreviewCard?.badge)
        deck.goPrevious()
        assertEquals("#2", deck.nextPreviewCard?.badge)

        deck.goNext()
        assertEquals("#3", deck.nextPreviewCard?.badge)
        deck.goNext()
        assertNull(deck.nextPreviewCard)
    }

    // ---- 收起 / 恢复不丢历史 ----

    @Test
    fun hiddenRoundTrip_preservesCardsHistoryAndGoFlags() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        deck.dismissTop()
        val cardsIds = deck.cards.map { it.id }
        val closedIds = deck.closedCards.map { it.id }
        val prevFlag = deck.canGoPrevious
        val nextFlag = deck.canGoNext

        deck.hide()
        assertTrue(deck.hidden)
        assertFalse(deck.isShowing)
        assertEquals(cardsIds, deck.cards.map { it.id })
        assertEquals(closedIds, deck.closedCards.map { it.id })

        // 再次「新加」重开排队窗口：旧卡 / 历史 / 可切标记都保留。
        deck.push(title = "Reopen", badge = "#R")
        assertFalse(deck.hidden)
        assertTrue(deck.isShowing)
        assertTrue(deck.cards.map { it.id }.containsAll(cardsIds))
        assertEquals(closedIds, deck.closedCards.map { it.id })
        assertEquals(prevFlag, deck.canGoPrevious)
        assertEquals(nextFlag, deck.canGoNext)
        deck.checkInvariants()
    }

    // ---- 快速连续往返：无重复、无丢失、归属守恒 ----

    @Test
    fun rapidAlternatingRoundTrip_noDuplicateAndMembershipConserved() {
        val deck = EgPopupDeckState()
        deck.push(6)
        val pushed = deck.cards.map { it.id }.toSet()

        repeat(60) {
            if (deck.canGoPrevious) deck.goPrevious()
            if (deck.canGoNext) deck.goNext()
            deck.checkInvariants()
            assertEquals("cards 内不得出现重复 id", deck.cards.size, deck.cards.map { it.id }.toSet().size)
            val all = deck.cards + deck.leavingCards + deck.closedCards + deck.forwardCards
            assertTrue("不得冒出未推送的卡", all.all { it.id in pushed })
            assertEquals("归属守恒", pushed.size, all.map { it.id }.toSet().size)
        }
    }

    @Test
    fun dismissThenImmediateRestore_goFlagsCorrectAndNotClosing() {
        val deck = EgPopupDeckState()
        deck.pushThree()
        val top = deck.topCard!!

        deck.dismissTop()
        assertTrue(top.closing)
        assertTrue(deck.canGoPrevious)

        deck.goPrevious()
        assertFalse(top.closing)
        assertEquals(top.id, deck.topCard?.id)
        // 恢复后回到最新端：无前向，可在栈内后退。
        assertFalse(deck.canGoNext)
        assertTrue(deck.canGoPrevious)
        deck.checkInvariants()
    }

    @Test
    fun staleTokenAfterRestore_doesNotDropActiveCard() {
        val deck = EgPopupDeckState()
        deck.push(2)
        val top = deck.topCard!!
        deck.dismissTop()
        val oldToken = deck.leavingTokenFor(top.id)!!

        deck.goPrevious()
        assertTrue(deck.cards.any { it.id == top.id })
        deck.finishLeaving(top.id, oldToken)
        assertTrue("旧 token 不得把恢复后的卡移出", deck.cards.any { it.id == top.id })
        assertFalse(deck.isLeaving(top.id))
        deck.checkInvariants()
    }

    @Test
    fun clear_resetsAllHistoryAndGoFlags() {
        val deck = EgPopupDeckState()
        deck.push(4)
        deck.goPrevious()
        deck.dismissTop()
        deck.clear()

        assertEquals(0, deck.count)
        assertEquals(0, deck.closedCount)
        assertEquals(0, deck.forwardCount)
        assertFalse(deck.canGoPrevious)
        assertFalse(deck.canGoNext)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious())
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
        deck.checkInvariants()
    }
}

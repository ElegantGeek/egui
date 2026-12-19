// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgPopupDeckState
import com.elegantgeek.egui.ext.EgPopupNavResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 牌堆状态机压力 / 乱序测试。
 *
 * 覆盖：快速连续左右交替滑、退场动画中反向恢复、关闭后立刻恢复、旧代次 token 晚到不得影响
 * 恢复后的卡、重复恢复不产生重复卡、cards/closed/forward 两两互斥、cards+leaving 无重复 id、
 * 每步操作后归属守恒，以及 800 步随机操作序列不变量压测。
 */
class PopupDeckStressTest {

    private fun EgPopupDeckState.push(n: Int) {
        repeat(n) { i -> push(title = "Card$i", badge = "#$i") }
    }

    private fun EgPopupDeckState.allIds(): Set<Long> =
        (cards + leavingCards + closedCards + forwardCards).map { it.id }.toSet()

    @Test
    fun rapidAlternateSwipe_noDuplicateCardsAndMembershipConserved() {
        val deck = EgPopupDeckState()
        deck.push(5)
        val pushed = deck.cards.map { it.id }.toSet()

        repeat(40) {
            if (deck.canGoPrevious) deck.goPrevious()
            if (deck.canGoNext) deck.goNext()
            deck.checkInvariants()
            assertEquals("cards 内不得出现重复 id", deck.cards.size, deck.cards.map { it.id }.toSet().size)
            assertTrue("不得出现未推送过的卡", deck.allIds().all { it in pushed })
            assertEquals("归属守恒：活跃+历史+退场卡总数不变", pushed.size, deck.allIds().size)
        }
    }

    @Test
    fun dismissThenImmediateRestore_cardActiveAndNotClosing() {
        val deck = EgPopupDeckState()
        deck.push(3)
        val top = deck.topCard!!

        deck.dismissTop()
        assertTrue(top.closing)
        assertTrue(deck.isLeaving(top.id))
        assertEquals(2, deck.count)

        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertEquals(3, deck.count)
        assertEquals(top.id, deck.topCard?.id)
        assertFalse(top.closing)
        assertFalse(deck.isLeaving(top.id))
        deck.checkInvariants()
    }

    @Test
    fun staleFinishLeaving_oldToken_doesNotTouchRestoredCard() {
        val deck = EgPopupDeckState()
        deck.push(2)
        val top = deck.topCard!!
        deck.dismissTop()
        val oldToken = deck.leavingTokenFor(top.id)
        assertNotNull(oldToken)

        // 恢复为 active 后，旧代次计时器才晚到。
        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertTrue(deck.cards.any { it.id == top.id })
        assertFalse(top.closing)

        deck.finishLeaving(top.id, oldToken!!)
        assertTrue("旧 token 不得把恢复后的卡移出", deck.cards.any { it.id == top.id })
        assertFalse(top.closing)
        assertFalse(deck.isLeaving(top.id))
        deck.checkInvariants()
    }

    @Test
    fun finishLeaving_matchingToken_removesLeavingRecordOnly() {
        val deck = EgPopupDeckState()
        deck.push(2)
        val top = deck.topCard!!
        deck.dismissTop()
        val token = deck.leavingTokenFor(top.id)
        assertNotNull(token)
        assertTrue(deck.isLeaving(top.id))

        deck.finishLeaving(top.id, token!!)
        assertFalse(deck.isLeaving(top.id))
        // 历史归属保留：关闭历史仍可拉回。
        assertEquals(1, deck.closedCount)
        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertEquals(2, deck.count)
        deck.checkInvariants()
    }

    @Test
    fun unknownTokenFinishLeaving_isNoOp() {
        val deck = EgPopupDeckState()
        deck.push(2)
        val top = deck.topCard!!
        deck.dismissTop()
        assertTrue(deck.isLeaving(top.id))

        deck.finishLeaving(top.id, -999L)
        assertTrue(deck.isLeaving(top.id))
        deck.checkInvariants()
    }

    @Test
    fun repeatedRestore_noDuplicateCards() {
        val deck = EgPopupDeckState()
        deck.push(3)

        // 连续多次往返：每一轮 cards 内每卡至多出现一次。
        repeat(12) {
            if (deck.canGoPrevious) deck.goPrevious()
            deck.checkInvariants()
            if (deck.canGoNext) deck.goNext()
            deck.checkInvariants()
            assertEquals(deck.cards.size, deck.cards.map { it.id }.toSet().size)
        }
        assertEquals(3, deck.count)
    }

    @Test
    fun randomSequence_800Steps_invariantsAndConservationHold() {
        val deck = EgPopupDeckState()
        val random = Random(42)
        val pushed = mutableSetOf<Long>()

        repeat(800) { step ->
            when (random.nextInt(8)) {
                0 -> if (deck.count < 8) {
                    val card = deck.push(title = "Random$step", badge = "R$step")
                    pushed.add(card.id)
                }
                1 -> deck.dismissTop()
                2 -> if (deck.canGoNext) deck.goNext()
                3 -> if (deck.canGoPrevious) deck.goPrevious()
                4 -> deck.handleBack()
                5 -> deck.toggleHidden()
                6 -> {
                    deck.expandTop()
                    deck.collapseExpanded()
                }
                else -> deck.checkInvariants()
            }
            deck.checkInvariants()
            // cards 内 id 唯一。
            assertEquals(deck.cards.size, deck.cards.map { it.id }.toSet().size)
            // 不得冒出未推送的卡。
            assertTrue(deck.allIds().all { it in pushed })
            // 归属守恒：四张归属桶（含退场旁路）合计不超过推送总数。
            assertTrue("step=$step 归属桶合计溢出", deck.allIds().size <= pushed.size)
        }
    }

    @Test
    fun clear_destroysHistoryAndLeaving() {
        val deck = EgPopupDeckState()
        deck.push(4)
        deck.dismissTop()
        deck.dismissTop()
        deck.clear()

        assertEquals(0, deck.count)
        assertEquals(0, deck.closedCount)
        assertEquals(0, deck.forwardCount)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious())
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
        deck.clearImmediately()
        assertFalse(deck.isShowing)
        deck.checkInvariants()
    }

    @Test
    fun rapidParkAndReturn_forwardHistoryOrdered() {
        val deck = EgPopupDeckState()
        deck.push(4)

        // 连续右滑暂存三张，再连续左滑按反序滑回。
        repeat(3) { assertTrue(deck.canGoPrevious); deck.goPrevious() }
        assertEquals(1, deck.count)
        assertEquals(3, deck.forwardCount)
        repeat(3) { assertTrue(deck.canGoNext); deck.goNext() }
        assertEquals(4, deck.count)
        assertEquals(0, deck.forwardCount)
        deck.checkInvariants()
    }
}

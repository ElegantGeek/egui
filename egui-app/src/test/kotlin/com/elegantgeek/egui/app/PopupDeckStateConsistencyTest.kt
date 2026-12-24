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
import kotlin.random.Random

/**
 * 0.6.8 状态一致性（C）：空栈关闭清 `forward` 防幽灵卡、`settledDirect` 离开顶位即清（不粘滞）、
 * 快速交替横滑日志 / 归属不变量（cards / closed / forward 互斥且完整，leaving 是纯视觉旁路）。
 */
class PopupDeckStateConsistencyTest {

    private fun EgPopupDeckState.pushCard(title: String) = push(title = title, badge = title)

    private data class DeckEvent(val action: String, val phase: String, val message: String, val fields: Map<String, Any?>)

    private fun EgPopupDeckState.recordEvents(sink: MutableList<DeckEvent>) {
        onEvent = { action, phase, message, fields -> sink += DeckEvent(action, phase, message, fields) }
    }

    // ---- 幽灵 forward：空栈 dismiss 后 forward 必须清 ----

    @Test
    fun emptyStackDismiss_clearsForward_nextAfterNewPushDoesNotReviveGhostCards() {
        // 复原 04:43 日志：push1/2/3 → previous×2（3、2 暂存进 forward，只剩 1）
        // → dismiss card1（count 0、closed 1）→ 之后 push 新卡，右缘左滑（goNext）绝不能把 #2/#3 复活。
        val deck = EgPopupDeckState()
        val events = mutableListOf<DeckEvent>()
        deck.recordEvents(events)
        deck.pushCard("1")
        deck.pushCard("2")
        deck.pushCard("3")
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        assertEquals(2, deck.forwardCount)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goPrevious()) // 只剩 #1：无 target
        assertEquals(listOf("1"), deck.cards.map { it.title })
        deck.checkInvariants()

        deck.dismissCard(deck.topCard!!.id)

        assertEquals(0, deck.count)
        assertEquals(1, deck.closedCount)
        assertEquals("空栈时未关闭的 forward 必须清掉", 0, deck.forwardCount)
        assertFalse(deck.canGoNext)
        assertNull(deck.nextPreviewCard)
        val dismissEvent = events.last { it.message == "dismiss" }
        assertEquals(2, dismissEvent.fields["droppedForward"])
        assertEquals(0, dismissEvent.fields["count"])
        assertEquals(1, dismissEvent.fields["closed"])
        deck.checkInvariants()

        // 重新 push 一张新卡：右缘左滑只能停在边界，绝不复活上一副牌堆的 #2/#3。
        deck.pushCard("new")
        assertEquals(listOf("new"), deck.cards.map { it.title })
        assertEquals(0, deck.forwardCount)
        assertEquals(EgPopupNavResult.BOUNDARY, deck.goNext())
        assertEquals("goNext 边界不得改动牌堆", listOf("new"), deck.cards.map { it.title })
        assertNull(deck.nextPreviewCard)
        deck.checkInvariants()

        // 关闭历史（closed）按既有语义保留：左缘右滑只拉回已关闭的 #1，不会出现从未关闭的 #2/#3。
        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertEquals(listOf("new", "1"), deck.cards.map { it.title })
        assertEquals(0, deck.closedCount)
        assertEquals(0, deck.forwardCount)
        deck.checkInvariants()
    }

    @Test
    fun emptyStackDismiss_withoutForward_dropsNothing() {
        val deck = EgPopupDeckState()
        deck.pushCard("A")
        deck.dismissCard(deck.topCard!!.id)
        assertEquals(0, deck.count)
        assertEquals(0, deck.forwardCount)
        assertEquals(1, deck.closedCount)
        deck.checkInvariants()
    }

    @Test
    fun dismissTopUntilEmpty_eachDismissKeepsClosedHistory() {
        val deck = EgPopupDeckState()
        deck.pushCard("A")
        deck.pushCard("B")
        deck.pushCard("C")
        deck.dismissTop()
        deck.dismissTop()
        deck.dismissTop()
        assertEquals(0, deck.count)
        assertEquals(3, deck.closedCount)
        assertEquals(0, deck.forwardCount)
        deck.checkInvariants()
    }

    // ---- settledDirect 一次性标记：离开顶位即清 ----

    @Test
    fun settledDirect_clearedWhenCardLeavesTopViaPush() {
        val deck = EgPopupDeckState()
        deck.pushCard("A")
        deck.pushCard("B")
        assertEquals(EgPopupNavResult.MOVED, deck.goPrevious())
        val a = deck.topCard!!
        assertEquals("A", a.title)
        assertTrue(a.isSettledDirect)
        deck.checkInvariants()

        deck.pushCard("C")

        assertFalse("被新卡压顶后不再处于顶位，direct 标记必须清除", a.isSettledDirect)
        assertFalse(deck.topCard!!.isSettledDirect)
        deck.checkInvariants()
    }

    @Test
    fun settledDirect_clearedWhenPromotedCardFallsBackAfterTopDismiss() {
        val deck = EgPopupDeckState()
        deck.pushCard("A")
        deck.pushCard("B")
        deck.goPrevious() // A 扶正（direct），B 进 forward
        val a = deck.topCard!!
        assertTrue(a.isSettledDirect)
        deck.pushCard("C") // 压住 A → A 清 direct
        assertFalse(a.isSettledDirect)
        // 关闭 C 后 A 只是「浮回」暴露出的顶卡，不是边缘扶正 → 不得走 direct 直接吸附。
        deck.dismissCard(deck.topCard!!.id)
        assertEquals("A", deck.topCard!!.title)
        assertFalse("关闭上卡后浮回的顶卡不得粘滞 direct", deck.topCard!!.isSettledDirect)
        deck.checkInvariants()
    }

    @Test
    fun settledDirect_clearedOnRestoreFromForwardAndClosed() {
        val deck = EgPopupDeckState()
        deck.pushCard("A")
        deck.pushCard("B")
        deck.pushCard("C")
        deck.goPrevious() // B 扶正 direct=true，C 进 forward
        assertTrue(deck.topCard!!.isSettledDirect)
        assertEquals("B", deck.topCard!!.title)

        deck.goNext() // C 从 forward 恢复 → B 离开顶位必须清 direct

        assertFalse("被恢复卡盖住的旧顶卡必须清 direct", deck.cards[1].isSettledDirect)
        assertTrue(deck.topCard!!.isSettledDirect)
        assertEquals("C", deck.topCard!!.title)
        deck.checkInvariants()

        // 关闭 C（direct 随退场清除）→ 新顶卡 B 只是浮回，不带 direct。
        deck.dismissCard(deck.topCard!!.id)
        assertFalse(deck.topCard!!.isSettledDirect)
        // 再从 closed 拉回 C：恢复卡 direct，旧顶卡 B 清。
        assertEquals(EgPopupNavResult.RESTORED, deck.goPrevious())
        assertTrue(deck.topCard!!.isSettledDirect)
        assertEquals("C", deck.topCard!!.title)
        assertFalse(deck.cards[0].isSettledDirect)
        deck.checkInvariants()
    }

    @Test
    fun settledDirect_neverOnLeavingOrForwardOrClosedCards() {
        val deck = EgPopupDeckState()
        deck.pushCard("A")
        deck.pushCard("B")
        deck.pushCard("C")
        deck.goPrevious()
        deck.dismissCard(deck.topCard!!.id)
        deck.checkInvariants()
        assertTrue(deck.leavingCards.none { it.isSettledDirect })
        assertTrue(deck.forwardCards.none { it.isSettledDirect })
        assertTrue(deck.closedCards.none { it.isSettledDirect })
    }

    // ---- 快速交替横滑：日志与计数一致 ----

    @Test
    fun rapidAlternatingSwipes_eventLogCountsMatchStateEveryStep() {
        // 复原 04:27 / 04:43 日志里的「连续 previous + next 多轮快速交替」。
        val deck = EgPopupDeckState()
        val events = mutableListOf<DeckEvent>()
        deck.recordEvents(events)
        repeat(4) { deck.pushCard("c${it + 1}") }
        val counts = mutableListOf<Int>()
        val dirs = listOf(1, 1, -1, 1, -1, -1, 1, 1, -1, 1, -1, 1, 1, -1, -1, -1, 1, -1, 1, 1, -1, 1)

        for (dir in dirs) {
            val result = if (dir > 0) deck.goPrevious() else deck.goNext()
            val ev = events.last()
            assertEquals("switch", ev.message)
            assertEquals(if (dir > 0) "previous" else "next", ev.fields["direction"])
            assertEquals(result.name.lowercase(), ev.fields["result"])
            assertEquals("日志 count 必须等于实际牌堆张数", deck.count, ev.fields["count"])
            counts += deck.count
            assertTrue("count 必须在 1..4 之间", deck.count in 1..4)
            deck.checkInvariants()
            // 归属完整：所有 push 的卡恰好落在 cards / closed / forward 之一。
            assertEquals(4, deck.cards.size + deck.closedCount + deck.forwardCount)
        }
        assertTrue("应实际发生过多次切换", counts.toSet().size >= 3)
    }

    // ---- 随机 walk：不变量 + 归属完整 + direct 唯一性 + 日志一致 ----

    @Test
    fun randomWalk_invariantsOwnershipAndDirectUniqueness() {
        val rnd = Random(0x0E608)
        repeat(60) { round ->
            val deck = EgPopupDeckState()
            val events = mutableListOf<DeckEvent>()
            deck.recordEvents(events)
            var pushed = 0
            var dropped = 0
            var pushedEver = 0
            var nextTitle = 0
            val history = ArrayDeque<String>()
            repeat(300) { step ->
                var opKind = "none"
                when (rnd.nextInt(100)) {
                    in 0..23 -> {
                        opKind = "push"
                        deck.pushCard("t${nextTitle++}")
                        pushed++
                        pushedEver++
                    }
                    in 24..46 -> if (deck.count > 0) {
                        opKind = "dismiss"
                        deck.dismissCard(deck.topCard!!.id)
                        // 空栈收尾按设计清掉 forward（未关闭的前方卡随旧牌堆一并作废），日志给出 droppedForward。
                        events.lastOrNull()?.takeIf { it.message == "dismiss" }?.let {
                            dropped += (it.fields["droppedForward"] as? Int) ?: 0
                        }
                    }
                    in 47..63 -> {
                        opKind = "prev"
                        deck.goPrevious()
                    }
                    in 64..79 -> {
                        opKind = "next"
                        deck.goNext()
                    }
                    in 80..84 -> {
                        opKind = "hide"
                        deck.hide()
                    }
                    in 85..90 -> {
                        opKind = "expand"
                        val before = deck.count
                        val wasHidden = deck.hidden
                        deck.expandTop()
                        if (before > 0 && !wasHidden) {
                            assertTrue("有卡且未隐藏时 expandTop 必须进入展开态", deck.isExpanded)
                            assertEquals(deck.topCard!!.id, deck.expandedCard?.id)
                        } else {
                            assertFalse(deck.isExpanded)
                        }
                    }
                    in 91..95 -> {
                        opKind = "collapse"
                        deck.collapseExpanded()
                    }
                    96 -> {
                        opKind = "leaving"
                        // 模拟退场计时器到期（含已失效 token 的迟到调用）。
                        val leaving = deck.leavingCards
                        if (leaving.isNotEmpty()) {
                            val c = leaving[rnd.nextInt(leaving.size)]
                            val token = deck.leavingTokenFor(c.id) ?: 0L
                            deck.finishLeaving(c.id, if (rnd.nextInt(4) == 0) token - 1 else token)
                        }
                    }
                    97 -> {
                        opKind = "clear"
                        deck.clear()
                        pushed = 0
                        dropped = 0
                    }
                    in 98..99 -> {
                        opKind = "next"
                        deck.goNext()
                    }
                }
                history += "$opKind(${deck.cards.size}/${deck.closedCount}/${deck.forwardCount})"
                if (history.size > 32) history.removeFirst()
                val histStr = history.takeLast(16).joinToString(" > ")
                val ctx = "round=$round step=$step op=$opKind hist=[$histStr]"
                try {
                    deck.checkInvariants()
                } catch (e: IllegalStateException) {
                    throw AssertionError("不变量破坏 ($ctx): ${e.message}\ncards=${deck.cards.map { it.badge }} closed=${deck.closedCards.map { it.badge }} forward=${deck.forwardCards.map { it.badge }} leaving=${deck.leavingCards.map { it.badge }}")
                }
                val live = deck.cards.size
                val closed = deck.closedCount
                val forward = deck.forwardCount
                val leaving = deck.leavingCards.size
                // 归属完整：所有「已 push 且未清空 / 未随空栈作废」的卡恰好落在 cards / closed / forward 之一。
                assertEquals("cards/closed/forward 总和必须等于累计 push 数 - droppedForward ($ctx)", pushed - dropped, live + closed + forward)
                assertTrue("leaving 数不得超过累计 push 数 ($ctx)", leaving <= pushedEver)
                // 每次操作后：settledDirect 至多一张且必为顶卡。
                val directCount = if (live == 0) 0 else (if (deck.cards.last().isSettledDirect) 1 else 0) + deck.cards.dropLast(1).count { it.isSettledDirect }
                assertTrue("settledDirect 至多一张 ($ctx): $directCount", directCount <= 1)
                if (deck.cards.isNotEmpty()) {
                    assertTrue("settledDirect 只能在顶卡 ($ctx)", deck.cards.dropLast(1).none { it.isSettledDirect })
                }
                // 顶卡 direct 只允许来自「刚做过边缘切卡 / 恢复」；push / dismiss / expand / clear 之后顶卡绝不能带旧 direct。
                if (deck.cards.isNotEmpty() && deck.cards.last().isSettledDirect) {
                    assertFalse("$opKind 之后顶卡不得残留 direct 标记 ($ctx)", opKind in setOf("push", "dismiss", "clear"))
                }
                // 事件日志与状态一致：最近一条 switch 的 count 等于当前牌堆张数（若该 op 刚做了 switch）。
                events.lastOrNull()?.takeIf { it.message == "switch" }?.let { ev ->
                    assertEquals(ctx, live, ev.fields["count"])
                }
                if (events.lastOrNull()?.message == "dismiss") {
                    val ev = events.last()
                    assertEquals(ctx, closed, ev.fields["closed"])
                    assertEquals(ctx, live, ev.fields["count"])
                }
                if (deck.count == 0) {
                    assertEquals("空栈时 forward 必须为空 ($ctx)", 0, forward)
                    assertFalse(deck.canGoNext)
                    assertNull(deck.nextPreviewCard)
                }
            }
        }
    }
}
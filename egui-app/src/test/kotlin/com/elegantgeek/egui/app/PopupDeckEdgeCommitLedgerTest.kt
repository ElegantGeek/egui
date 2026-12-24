// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EdgeTargetKind
import com.elegantgeek.egui.ext.EgEdgeCommitLedger
import com.elegantgeek.egui.ext.EgPopupDeckState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 0.6.7 边缘切卡「待提交事务」时序回归测试。
 *
 * 背景：提交弹簧尾段（视觉已到位但状态还没切）若被新手势取消，`goPrevious` / `goNext` 会被吞掉——
 * 右滑提交后立刻左滑会瞬间跳回旧顶卡并退化成边界 overscroll。修复后宿主用 [EgEdgeCommitLedger]
 * 在松手提交时同步登记待提交方向，任何新操作（指针按下 / 认领 / 空白点击）开始前先 finalize 落账，
 * 弹簧到位则凭 token 落账且同一事务只生效一次。
 */
class PopupDeckEdgeCommitLedgerTest {

    /**
     * 最小宿主模型：把 `EgPopupDeckHost` 横滑路径的调用顺序（指针按下收尾 → 认领先取预览 → 松手登记 →
     * 弹簧到位落账）原样映射到 [EgEdgeCommitLedger] + [EgPopupDeckState]。
     */
    private class EdgeHostModel {
        val deck = EgPopupDeckState()
        val ledger = EgEdgeCommitLedger()

        var hasTarget = false
            private set
        var targetKind = EdgeTargetKind.NONE
            private set
        var direction = 0
            private set

        private fun apply(dir: Int) {
            if (dir < 0) deck.goNext() else deck.goPrevious()
        }

        /** 新指针按下（awaitFirstDown 后、router.down 前）：先把待提交事务落账。 */
        fun pointerDown() {
            val dir = ledger.finalizePending()
            if (dir != 0) apply(dir)
        }

        /** 横滑认领（onEdgeClaim）：先收尾旧会话（含 finalize），再从当前牌堆状态取预览目标。 */
        fun claim(dir: Int) {
            pointerDown()
            deck.releaseEdgeTarget(dir)
            val preview = if (dir < 0) deck.nextPreviewCard else deck.previousPreviewCard
            hasTarget = preview != null
            targetKind = when {
                preview == null -> EdgeTargetKind.NONE
                dir > 0 && deck.cards.any { it.id == preview.id } -> EdgeTargetKind.STACK_PREVIOUS
                else -> EdgeTargetKind.HISTORY_RESTORE
            }
            direction = dir
        }

        /** 松手提交（onEdgeRelease committed）：同步登记待提交事务并返回 token（弹簧尾段尚未落账）。 */
        fun releaseCommit(): Int {
            assertTrue("无目标不得提交", hasTarget)
            return ledger.begin(direction)
        }

        /** 提交弹簧到位（animateTo 返回后）：凭 token 落账，只有首次落账会真正切卡。 */
        fun springSettled(token: Int, dir: Int): Boolean {
            val applied = ledger.settle(token, dir)
            if (applied == 0) return false
            apply(applied)
            return true
        }
    }

    private fun EdgeHostModel.push(vararg badges: String) {
        badges.forEach { deck.push(title = "Card$it", badge = it) }
    }

    private fun EdgeHostModel.badges() = deck.cards.map { it.badge }

    private fun EdgeHostModel.forwardBadges() = deck.forwardCards.map { it.badge }

    private fun EdgeHostModel.closedBadges() = deck.closedCards.map { it.badge }

    // ---- (i) 右滑提交 pending 时立刻左滑认领 ----

    @Test
    fun rightSwipeCommitPending_thenLeftSwipeClaim_finalizesFirstThenPullsForwardBack() {
        val h = EdgeHostModel()
        h.push("#1", "#2")

        // 右滑：#2 是顶卡，#1 为栈内后卡原地抬升目标。
        h.claim(+1)
        assertTrue(h.hasTarget)
        assertEquals(EdgeTargetKind.STACK_PREVIOUS, h.targetKind)
        val rightToken = h.releaseCommit()
        assertTrue("提交松手即登记待提交事务", h.ledger.hasPending)
        assertEquals(+1, h.ledger.pendingDirection)

        // 弹簧还没到位，用户立刻左滑：新指针按下先把待提交事务落账（#2 进 forward、#1 置顶）。
        h.pointerDown()
        assertFalse(h.ledger.hasPending)
        assertEquals(listOf("#1"), h.badges())
        assertEquals("#1", h.deck.topCard?.badge)
        assertEquals(listOf("#2"), h.forwardBadges())
        assertTrue("旧顶卡 #2 进退场旁路且已在屏外", h.deck.forwardCards.single().isParkedOffscreen)

        // 旧提交协程晚到：token 已失效，不得二次切换。
        assertFalse(h.springSettled(rightToken, +1))
        assertEquals(listOf("#1"), h.badges())
        assertEquals(listOf("#2"), h.forwardBadges())
        h.deck.checkInvariants()

        // 左滑认领：现在目标是 forward 里的 #2（HISTORY_RESTORE 从屏外拉回覆盖 #1），不再是边界 overscroll。
        h.claim(-1)
        assertTrue("左滑必须能拉回 #2，不得退化成边界", h.hasTarget)
        assertEquals(EdgeTargetKind.HISTORY_RESTORE, h.targetKind)
        assertEquals(-1, h.direction)
        assertEquals("#2", h.deck.nextPreviewCard?.badge)

        // 左滑提交并正常到位：#2 回到栈顶，历史守恒。
        val leftToken = h.releaseCommit()
        assertTrue(h.springSettled(leftToken, -1))
        assertEquals(listOf("#1", "#2"), h.badges())
        assertEquals("#2", h.deck.topCard?.badge)
        assertEquals(emptyList<String>(), h.forwardBadges())
        assertEquals(emptyList<String>(), h.closedBadges())
        h.deck.checkInvariants()
    }

    // ---- (ii) 左滑提交 pending 时立刻右滑认领 ----

    @Test
    fun leftSwipeCommitPending_thenRightSwipeClaim_finalizesFirstThenLiftsStackPrevious() {
        val h = EdgeHostModel()
        h.push("#1", "#2", "#3")

        // 先正常右滑一次：#3 进 forward，#2 置顶。
        h.claim(+1)
        assertEquals(EdgeTargetKind.STACK_PREVIOUS, h.targetKind)
        assertTrue(h.springSettled(h.releaseCommit(), +1))
        assertEquals(listOf("#1", "#2"), h.badges())
        assertEquals(listOf("#3"), h.forwardBadges())

        // 左滑：拉回 forward 的 #3（覆盖语义）。
        h.claim(-1)
        assertEquals(EdgeTargetKind.HISTORY_RESTORE, h.targetKind)
        val leftToken = h.releaseCommit()

        // 左滑弹簧还没到位，立刻右滑：指针按下先落账 → #3 正式回到栈顶。
        h.pointerDown()
        assertEquals(listOf("#1", "#2", "#3"), h.badges())
        assertEquals("#3", h.deck.topCard?.badge)
        assertEquals(emptyList<String>(), h.forwardBadges())
        assertFalse("旧左滑事务不得二次切回", h.springSettled(leftToken, -1))
        h.deck.checkInvariants()

        // 右滑认领：#3 的栈内后卡 #2 原地抬升（若左滑提交未落账，当前牌堆顶为 #2，目标会错成 #1）。
        h.claim(+1)
        assertTrue(h.hasTarget)
        assertEquals(EdgeTargetKind.STACK_PREVIOUS, h.targetKind)
        assertEquals("#2", h.deck.previousPreviewCard?.badge)
        assertTrue(h.springSettled(h.releaseCommit(), +1))
        assertEquals(listOf("#1", "#2"), h.badges())
        assertEquals("#2", h.deck.topCard?.badge)
        assertEquals(listOf("#3"), h.forwardBadges())
        h.deck.checkInvariants()
    }

    // ---- 边界：无目标提交不登记 pending；取消不落账 ----

    @Test
    fun boundaryClaim_isNotPending_andNeverMutatesDeck() {
        val h = EdgeHostModel()
        h.push("#1", "#2")
        // 最新端无下一张：左滑是边界。
        h.claim(-1)
        assertFalse(h.hasTarget)
        assertEquals(EdgeTargetKind.NONE, h.targetKind)
        // 边界回弹（committed=false）不登记 pending；即使误调 settle 也不切卡。
        assertFalse(h.ledger.hasPending)
        assertEquals(0, h.ledger.finalizePending())
        assertEquals(listOf("#1", "#2"), h.badges())
        h.deck.checkInvariants()
    }

    // ---- (iii) generation / token 防双切 ----

    @Test
    fun ledger_settleIsIdempotentOnce_andFinalizeInvalidatesToken() {
        val ledger = EgEdgeCommitLedger()
        assertFalse(ledger.hasPending)
        assertEquals(0, ledger.finalizePending())

        val first = ledger.begin(+1)
        assertTrue(ledger.hasPending)
        assertEquals(+1, ledger.pendingDirection)
        assertEquals(+1, ledger.settle(first, +1))
        assertFalse(ledger.hasPending)
        // 同一 token 再落账 / 方向不符 / finalize：全部返回 0，不得二次切卡。
        assertEquals(0, ledger.settle(first, +1))
        assertEquals(0, ledger.finalizePending())
        assertEquals(0, ledger.settle(first, -1))

        // begin → finalize 提前落账后，旧 token 的 settle 必须失效。
        val second = ledger.begin(-1)
        assertEquals(-1, ledger.finalizePending())
        assertFalse(ledger.hasPending)
        assertEquals(0, ledger.settle(second, -1))

        // 新事务拿到新 token，不受更早 token 影响。
        val third = ledger.begin(+1)
        assertTrue(third != first && third != second)
        assertEquals(0, ledger.settle(first, +1))
        assertEquals(0, ledger.settle(second, +1))
        assertEquals(+1, ledger.settle(third, +1))
        assertEquals(0, ledger.settle(third, +1))
    }

    @Test
    fun ledger_cancel_clearsPendingAndBurnsToken() {
        val ledger = EgEdgeCommitLedger()
        val token = ledger.begin(-1)
        ledger.cancel()
        assertFalse(ledger.hasPending)
        assertEquals(0, ledger.settle(token, -1))
        assertEquals(0, ledger.finalizePending())

        // 取消后重新登记可正常工作。
        val next = ledger.begin(-1)
        assertEquals(-1, ledger.settle(next, -1))
    }

    @Test
    fun ledger_beginRejectsZeroDirection() {
        val ledger = EgEdgeCommitLedger()
        var threw = false
        try {
            ledger.begin(0)
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue("begin(0) 必须被拒绝", threw)
        assertFalse(ledger.hasPending)
    }

    @Test
    fun staleSpringCompletion_afterFinalize_neverDoubleSwitches() {
        val h = EdgeHostModel()
        h.push("#1", "#2", "#3")

        h.claim(+1)
        val token = h.releaseCommit()
        // 新手势按下提前落账一次。
        h.pointerDown()
        val cardsAfterFinalize = h.deck.cards.map { it.id }
        val forwardAfterFinalize = h.deck.forwardCards.map { it.id }
        val closedAfterFinalize = h.deck.closedCards.map { it.id }

        // 旧弹簧协程多次晚到都不能再切一次。
        repeat(3) { assertFalse(h.springSettled(token, +1)) }
        assertEquals(cardsAfterFinalize, h.deck.cards.map { it.id })
        assertEquals(forwardAfterFinalize, h.deck.forwardCards.map { it.id })
        assertEquals(closedAfterFinalize, h.deck.closedCards.map { it.id })
        h.deck.checkInvariants()
    }

    // ---- (iv) 连续交替快速滑动不变量 ----

    @Test
    fun rapidAlternatingSwipes_commitSometimesInterrupted_invariantsHold() {
        val h = EdgeHostModel()
        h.push("#1", "#2", "#3", "#4", "#5")
        val pushed = h.deck.cards.map { it.id }.toSet()
        val random = Random(20261225)
        var settledCommits = 0
        var interruptedCommits = 0
        var claims = 0

        repeat(400) {
            // 新指针按下：落账上一轮尚未到位的提交。
            h.pointerDown()
            val dir = if (random.nextBoolean()) 1 else -1
            h.claim(dir)
            claims++
            if (h.hasTarget && random.nextInt(3) != 0) {
                val token = h.releaseCommit()
                when (random.nextInt(3)) {
                    0 -> {
                        // 弹簧尾段被下一轮 pointerDown 打断 → 由 finalize 提前落账。
                        interruptedCommits++
                    }
                    1 -> {
                        assertTrue("首次落账必须切卡", h.springSettled(token, dir))
                        settledCommits++
                    }
                    else -> {
                        h.pointerDown()
                        interruptedCommits++
                        assertFalse("finalize 后旧 token 不得二次切卡", h.springSettled(token, dir))
                    }
                }
            }
            h.deck.checkInvariants()
            assertTrue("牌堆不得变空", h.deck.cards.isNotEmpty())
            val all = h.deck.cards + h.deck.leavingCards + h.deck.closedCards + h.deck.forwardCards
            assertTrue("不得冒出未推送过的卡", all.all { it.id in pushed })
            assertEquals("归属守恒：活跃 + 退场 + closed + forward 覆盖全部已推送卡", pushed.size, all.map { it.id }.toSet().size)
            assertEquals("cards 内不得有重复 id", h.deck.cards.size, h.deck.cards.map { it.id }.toSet().size)
        }

        // 收尾：最后可能残留一次 pending，按新指针按下语义落账后校验。
        h.pointerDown()
        assertFalse(h.ledger.hasPending)
        h.deck.checkInvariants()
        val all = h.deck.cards + h.deck.leavingCards + h.deck.closedCards + h.deck.forwardCards
        assertEquals(pushed.size, all.map { it.id }.toSet().size)
        assertEquals(400, claims)
        assertTrue("应触发过至少一次正常到位提交：$settledCommits", settledCommits > 30)
        assertTrue("应触发过至少一次提交尾段被打断：$interruptedCommits", interruptedCommits > 30)
    }
}
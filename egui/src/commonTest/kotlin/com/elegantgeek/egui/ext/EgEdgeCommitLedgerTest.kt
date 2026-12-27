// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** [EgEdgeCommitLedger] 待提交事务代次 / 落账 / 作废语义单测。 */
class EgEdgeCommitLedgerTest {

    @Test
    fun beginWithLegalDirectionReturnsTokenAndTracksPending() {
        val ledger = EgEdgeCommitLedger()
        val token = ledger.begin(1)
        assertTrue(token > 0)
        assertTrue(ledger.hasPending)
        assertEquals(1, ledger.pendingDirection)

        val ledger2 = EgEdgeCommitLedger()
        val token2 = ledger2.begin(-1)
        assertTrue(token2 > 0)
        assertTrue(ledger2.hasPending)
        assertEquals(-1, ledger2.pendingDirection)
    }

    @Test
    fun beginWithIllegalDirectionThrows() {
        val ledger = EgEdgeCommitLedger()
        assertFailsWith<IllegalStateException> { ledger.begin(0) }
        assertFailsWith<IllegalStateException> { ledger.begin(2) }
        assertFailsWith<IllegalStateException> { ledger.begin(-2) }
        assertFalse(ledger.hasPending)
        assertEquals(0, ledger.pendingDirection)
    }

    @Test
    fun settleOnlyAcceptsCurrentTokenAndMatchingDirectionOnce() {
        val ledger = EgEdgeCommitLedger()
        val token = ledger.begin(1)

        // 方向不匹配：不落账，pending 保留
        assertEquals(0, ledger.settle(token, -1))
        assertTrue(ledger.hasPending)

        // 正确 token + 方向：落账一次并返回方向
        assertEquals(1, ledger.settle(token, 1))
        assertFalse(ledger.hasPending)
        assertEquals(0, ledger.pendingDirection)

        // 同一事务二次落账被拒
        assertEquals(0, ledger.settle(token, 1))
    }

    @Test
    fun settleRejectsOldToken() {
        val ledger = EgEdgeCommitLedger()
        val oldToken = ledger.begin(1)
        ledger.cancel()

        assertEquals(0, ledger.settle(oldToken, 1))
        assertFalse(ledger.hasPending)
    }

    @Test
    fun finalizePendingReturnsDirectionAndInvalidatesOldToken() {
        val ledger = EgEdgeCommitLedger()
        val token = ledger.begin(-1)

        assertEquals(-1, ledger.finalizePending())
        assertFalse(ledger.hasPending)
        assertEquals(0, ledger.pendingDirection)

        // 旧 token 落账被拒
        assertEquals(0, ledger.settle(token, -1))
        // 无 pending 再收尾返回 0
        assertEquals(0, ledger.finalizePending())
    }

    @Test
    fun cancelClearsPendingAndInvalidatesOldToken() {
        val ledger = EgEdgeCommitLedger()
        val token = ledger.begin(1)
        ledger.cancel()

        assertFalse(ledger.hasPending)
        assertEquals(0, ledger.pendingDirection)
        assertEquals(0, ledger.settle(token, 1))
    }

    @Test
    fun beginAdvancesGenerationAndOldTokensInvalid() {
        val ledger = EgEdgeCommitLedger()
        val first = ledger.begin(1)
        val second = ledger.begin(-1)

        assertTrue(second > first)
        // 旧代次 token 落账被拒
        assertEquals(0, ledger.settle(first, 1))
        assertTrue(ledger.hasPending)
        assertEquals(-1, ledger.pendingDirection)
        assertEquals(-1, ledger.settle(second, -1))
    }
}

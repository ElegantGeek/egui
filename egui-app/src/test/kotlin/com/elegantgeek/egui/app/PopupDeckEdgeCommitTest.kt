package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgCardRow
import com.elegantgeek.egui.ext.EgPopupDeckState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.5.5 边缘切卡提交后的状态衔接测试：旧顶卡屏外退场不重播、新顶卡直接就位不弹一下、
 * 单一归属与退场 token 不变量保持。
 */
class PopupDeckEdgeCommitTest {

    private fun EgPopupDeckState.pushCard(title: String) = push(
        title = title,
        subtitle = "subtitle-$title",
        rows = listOf(EgCardRow(title = "row-$title", subtitle = null, dotColor = null, status = null, statusColor = null)),
        badge = null,
        cancelText = "Cancel",
        confirmText = "Confirm",
        onCancel = {},
        onConfirm = {},
    )

    private fun checkInvariants(state: EgPopupDeckState) {
        val cards = state.cards.map { it.id }.toSet()
        val leaving = state.leavingCards.map { it.id }.toSet()
        val closed = state.closedCards.map { it.id }.toSet()
        val forward = state.forwardCards.map { it.id }.toSet()
        assertTrue("cards/closed 归属冲突", (cards intersect closed).isEmpty())
        assertTrue("cards/forward 归属冲突", (cards intersect forward).isEmpty())
        assertTrue("closed/forward 归属冲突", (closed intersect forward).isEmpty())
        assertTrue("cards/leaving 归属冲突", (cards intersect leaving).isEmpty())
        leaving.forEach { id ->
            requireNotNull(state.leavingTokenFor(id)) { "退场记录必须带代次 token" }
        }
    }

    @Test
    fun goPrevious_moveOldTopOffscreen_noReplayExit() {
        val s = EgPopupDeckState()
        s.pushCard("A")
        s.pushCard("B")
        assertEquals("B", s.cards.last().title)

        s.goPrevious()

        // 旧顶卡 B 进 forward；退场副本标记屏外，不再重播侧滑退场。
        assertEquals(1, s.forwardCards.size)
        val oldTop = s.forwardCards.first()
        assertEquals("B", oldTop.title)
        assertTrue(oldTop.isParkedOffscreen)
        val leavingCopy = s.leavingCards.singleOrNull()
        requireNotNull(leavingCopy)
        assertEquals("B", leavingCopy.title)
        assertTrue(leavingCopy.isParkedOffscreen)

        checkInvariants(s)
    }

    @Test
    fun goPrevious_promotedTop_settlesDirectWithoutDepthPop() {
        val s = EgPopupDeckState()
        s.pushCard("A")
        s.pushCard("B")

        s.goPrevious()

        val newTop = s.cards.last()
        assertEquals("A", newTop.title)
        // 新顶卡直接以预览最终姿态就位：跳过深度回弹簧与进场淡入。
        assertTrue(newTop.isSettledDirect)
        assertTrue(newTop.isRestored)
        checkInvariants(s)
    }

    @Test
    fun goPrevious_restoreClosed_cardSettlesDirect() {
        val s = EgPopupDeckState()
        s.pushCard("A")
        s.pushCard("B")
        s.dismissCard(s.cards.last().id) // B 进 closed
        s.goPrevious()

        val restored = s.cards.last()
        assertEquals("B", restored.title)
        assertTrue(restored.isSettledDirect)
        assertTrue(restored.isRestored)
        checkInvariants(s)
    }

    @Test
    fun goNext_restoreForward_cardSettlesDirect() {
        val s = EgPopupDeckState()
        s.pushCard("A")
        s.pushCard("B")
        s.goPrevious() // B 进 forward，A 扶正
        s.goNext()

        val restored = s.cards.last()
        assertEquals("B", restored.title)
        assertTrue(restored.isSettledDirect)
        assertTrue(restored.isRestored)
        checkInvariants(s)
    }

    @Test
    fun goPrevious_boundary_stateUnchanged() {
        val s = EgPopupDeckState()
        s.pushCard("A")
        val before = s.cards.last().id
        s.goPrevious()
        assertEquals(before, s.cards.last().id)
        checkInvariants(s)
    }
}

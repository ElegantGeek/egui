// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgExpandBridge
import com.elegantgeek.egui.ext.EgExpandLayerController
import com.elegantgeek.egui.ext.EgPopupDeckState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 0.6.8 展开层挂载连续性与同步交接（A：展开窗口返回 / 收起闪一帧、Cancel/Confirm 直接 dismiss 瞬移）。
 *
 * 覆盖：
 * - [EgExpandLayerController]：mounted 只会在「回弹到位 / 收起到位 / 强制中止」卸载，收起请求本身绝不卸载；
 * - 随机状态机不变量：collapsing ⇒ mounted、pendingDismiss ⇒ collapsing、onCollapse / onDismissExpanded 返回 false ⇔ 未挂载；
 * - [EgPopupDeckState] + [EgExpandBridge]：
 *   * collapseExpanded 回调时 state.expanded 仍为 true，回调返回后同一调用栈内才翻 false（同帧重组不会卸载展开层）；
 *   * 展开态 dismissCard：第一次只延后（卡仍在 cards、closed 未增、expanded=false、层保持挂载 + collapsing），
 *     弹簧到位后再调一次才真正退场；
 *   * expandTop 先回调桥再翻 expanded；
 *   * endExpansion 后 expandedCard 回落新 top（stale marker 回归）；
 *   * 展开态 push：先平滑收起当前展开卡，新卡成为顶卡；
 *   * clear 触发 onExpansionAborted 并中止挂载。
 */
class PopupExpandLifecycleTest {

    private fun EgPopupDeckState.pushCard(title: String) = push(title = title, badge = title)

    /** 记录调用顺序与回调瞬间的状态快照（用于断言同步交接顺序）。 */
    private class RecordingBridge(
        val state: EgPopupDeckState,
        val controller: EgExpandLayerController = EgExpandLayerController(),
    ) : EgExpandBridge {
        val calls = mutableListOf<String>()
        var expandedSeenInCallbacks = mutableListOf<Boolean>()
        var collapseTakeover = true
        var dismissTakeover = true
        var dismissRequestedIds = mutableListOf<Long>()

        override fun onExpandRequested(cardId: Long) {
            calls += "expand-request"
            expandedSeenInCallbacks += state.expanded
            controller.onExpanded()
        }

        override fun onCollapseRequested(): Boolean {
            calls += "collapse-request"
            expandedSeenInCallbacks += state.expanded
            if (!collapseTakeover) return false
            return controller.onCollapse()
        }

        override fun onExpandedDismissRequested(cardId: Long): Boolean {
            calls += "dismiss-request"
            expandedSeenInCallbacks += state.expanded
            dismissRequestedIds += cardId
            if (!dismissTakeover) return false
            return controller.onDismissExpanded(cardId)
        }

        override fun onExpansionAborted() {
            calls += "abort"
            expandedSeenInCallbacks += state.expanded
            controller.abort()
        }
    }

    private fun attach(
        state: EgPopupDeckState,
        bridge: RecordingBridge,
    ) = state.attachExpandBridge(bridge)

    // ---- EgExpandLayerController 纯状态机 ----

    @Test
    fun controller_mountLifecycle_neverUnmountsOnCollapseRequest() {
        val c = EgExpandLayerController()
        assertFalse(c.mounted)
        assertFalse(c.collapsing)

        // 拖动展开：认领即挂载（此时 progress 还接近 0，展开层必须已在场）。
        c.onDragStart()
        assertTrue(c.mounted)
        assertFalse(c.collapsing)

        // 拖动提交：expanded → true，保持挂载、返回 cold=false（拖动会话已经在场，不抢跑）。
        assertFalse(c.onExpanded())
        assertTrue(c.mounted)

        // 收起请求（返回键）：保持挂载、进入收起态。
        assertTrue(c.onCollapse())
        assertTrue("收起请求绝不能卸载展开层（否则 expanded 翻 false 那一帧露出牌堆闪一下）", c.mounted)
        assertTrue(c.collapsing)

        // 收起弹簧到底：才真正卸载。
        assertNull(c.onCollapseFinished())
        assertFalse(c.mounted)
        assertFalse(c.collapsing)
    }

    @Test
    fun controller_programmaticExpand_reportsColdAndUnmountsWithoutMountedCollapse() {
        val c = EgExpandLayerController()
        // 未挂载时程序化展开：cold=true（宿主需直接就位到满屏并渐显）。
        assertTrue(c.onExpanded())
        assertTrue(c.mounted)
        assertFalse(c.collapsing)

        // 未挂载时收起重置 false（无展开层可收）。
        assertNull(c.onCollapseFinished())
        assertFalse(c.onCollapse())
        assertFalse(c.onDismissExpanded(1L))
        assertFalse(c.mounted)
    }

    @Test
    fun controller_dismissExpanded_keepsMountedUntilCollapseFinished_thenReportsCardId() {
        val c = EgExpandLayerController()
        c.onExpanded()
        c.onDragStart()
        assertTrue(c.onDismissExpanded(42L))
        assertTrue(c.mounted)
        assertTrue(c.collapsing)
        assertEquals(42L, c.pendingDismissId)

        // 收起途中的普通 onCollapse 不应吞掉待退场卡（同一次收起）。
        assertTrue(c.onCollapse())
        assertEquals(42L, c.pendingDismissId)

        assertEquals(42L, c.onCollapseFinished())
        assertNull(c.pendingDismissId)
        assertFalse(c.mounted)
        assertFalse(c.collapsing)
        // 待退场卡只交付一次。
        assertNull(c.onCollapseFinished())
    }

    @Test
    fun controller_dragStartClearsStalePendingCollapseOrDismiss() {
        val c = EgExpandLayerController()
        c.onDragStart()
        c.onDismissExpanded(7L)
        assertNotNull(c.pendingDismissId)
        // 收起动画途中新手势抢占：立即挂载并清掉上一轮残留待办。
        c.abort()
        c.onDragStart()
        assertTrue(c.mounted)
        assertFalse(c.collapsing)
        assertNull(c.pendingDismissId)
    }

    @Test
    fun controller_randomWalk_mountContinuityInvariants() {
        val rnd = Random(20261225)
        repeat(400) { round ->
            val c = EgExpandLayerController()
            var pendingExpected: Long? = null
            repeat(200) { step ->
                val wasMounted = c.mounted
                var op = -1
                when (rnd.nextInt(7)) {
                    0 -> {
                        op = 0
                        c.onDragStart()
                        pendingExpected = null
                    }
                    1 -> {
                        op = 1
                        c.onExpanded()
                        pendingExpected = null
                    }
                    2 -> {
                        op = 2
                        val took = c.onCollapse()
                        assertEquals("onCollapse 返回 false ⇔ 未挂载", wasMounted, took)
                        // 收起请求绝不卸载。
                        if (wasMounted) assertTrue("round=$round step=$step", c.mounted)
                    }
                    3 -> {
                        op = 3
                        val id = rnd.nextLong(1L, 100L)
                        val took = c.onDismissExpanded(id)
                        assertEquals("onDismissExpanded 返回 false ⇔ 未挂载", wasMounted, took)
                        if (took) {
                            pendingExpected = id
                            assertTrue("round=$round step=$step", c.mounted)
                        }
                    }
                    4 -> {
                        op = 4
                        val got = c.onCollapseFinished()
                        assertEquals("pendingDismiss 只在收起到位时交付一次", pendingExpected, got)
                        pendingExpected = null
                        assertFalse(c.mounted)
                    }
                    5 -> {
                        op = 5
                        c.abort()
                        pendingExpected = null
                        assertFalse(c.mounted)
                    }
                    else -> op = 6 // 只读快照
                }
                val ctx = "round=$round step=$step op=$op"
                if (c.collapsing) assertTrue("collapsing 必须 mounted: $ctx", c.mounted)
                if (c.pendingDismissId != null) {
                    assertTrue("pendingDismiss 必须 collapsing: $ctx", c.collapsing)
                    assertTrue(c.mounted)
                    assertEquals(pendingExpected, c.pendingDismissId)
                }
                // 关键不变量：mounted 从 true 变 false 只允许发生在「收起到位」或「强制中止」，绝不因收起请求卸载。
                if (wasMounted && !c.mounted) {
                    assertTrue("展开层只在 onCollapseFinished / abort 后卸载: $ctx", op == 4 || op == 5)
                }
            }
        }
    }

    // ---- 状态机 + 桥的同步交接 ----

    @Test
    fun expandTop_callsBridgeBeforeFlippingExpanded() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")

        state.expandTop()

        assertEquals(listOf("expand-request"), bridge.calls)
        assertEquals("回调时 expanded 仍为 false（先让宿主挂载 / 就位，再由状态机翻字段）", listOf(false), bridge.expandedSeenInCallbacks)
        assertTrue(state.expanded)
        assertTrue("展开层已挂载", bridge.controller.mounted)
    }

    @Test
    fun collapseExpanded_callsBridgeWhileExpandedStillTrue_thenKeepsLayerMounted() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")
        state.pushCard("B")
        state.expandTop()
        val expandedId = state.expandedCard!!.id
        bridge.calls.clear()
        bridge.expandedSeenInCallbacks.clear()

        state.collapseExpanded()

        assertEquals(listOf("collapse-request"), bridge.calls)
        assertEquals("收起回调发生在 expanded 翻 false 之前（同一调用栈，同帧重组时展开层保持挂载）", listOf(true), bridge.expandedSeenInCallbacks)
        assertFalse(state.expanded)
        // 关键：expanded 已 false，但展开层必须仍然 mounted（不再依赖 LaunchedEffect 后置 releasing 撑住挂载）。
        assertTrue("收起动画期间展开层保持挂载", bridge.controller.mounted)
        assertTrue(bridge.controller.collapsing)
        // 收起内容仍指向被收起的卡片。
        assertEquals(expandedId, state.expandedCard?.id)

        // 弹簧回到 0：卸载并清标记。
        assertNull(bridge.controller.onCollapseFinished())
        state.endExpansion()
        assertFalse(bridge.controller.mounted)
        assertFalse(bridge.controller.collapsing)
        // 标记已清：expandedCard 回落到当前顶卡（B 仍是顶卡）。
        assertEquals("B", state.expandedCard?.badge)
    }

    @Test
    fun collapseExpanded_withoutMountedLayer_clearsMarkerImmediately() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")
        state.pushCard("B")
        // 未挂载展开层（例如无宿主 / 纯状态机）：onCollapse 返回 false → 直接清标记。
        bridge.controller.abort()
        state.expandTop() // onExpandRequested 使 controller.onExpanded() 挂载 → 先手动关掉
        bridge.controller.abort()
        bridge.calls.clear()

        state.collapseExpanded()

        assertFalse(state.expanded)
        assertFalse(bridge.controller.mounted)
        // 标记已清 → expandedCard 回落当前顶卡。
        assertEquals("B", state.expandedCard?.badge)
    }

    @Test
    fun dismissCard_whileExpanded_defersDismissUntilCollapseFinishes() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")
        state.pushCard("B")
        state.expandTop()
        bridge.calls.clear()
        bridge.expandedSeenInCallbacks.clear()
        val b = state.topCard!!
        val events = mutableListOf<String>()
        state.onEvent = { _, _, message, fields -> events += "$message:${fields["deferred"]}" }

        // 展开窗口里按 Cancel / Confirm：dismissCard(expandedCardId)。
        state.dismissCard(b.id)

        assertEquals(listOf(b.id), bridge.dismissRequestedIds)
        assertEquals("回调时 expanded 仍为 true", listOf(true), bridge.expandedSeenInCallbacks)
        // 状态机延后真正退场：卡仍在 cards、不在 leaving / closed，expanded 已翻 false。
        assertFalse(state.expanded)
        assertEquals(2, state.count)
        assertTrue(b.id in state.cards.map { it.id })
        assertFalse(state.isLeaving(b.id))
        assertEquals(0, state.closedCount)
        assertTrue("收起动画期间展开层保持挂载", bridge.controller.mounted)
        assertTrue(bridge.controller.collapsing)
        assertEquals(b.id, bridge.controller.pendingDismissId)
        assertTrue("日志应记录 dismiss-deferred", events.any { it == "dismiss-deferred:true" })

        // 收起弹簧到底 → 宿主拿到待退场卡，清标记后再次 dismissCard 走正常退场。
        val pending = bridge.controller.onCollapseFinished()
        assertEquals(b.id, pending)
        state.endExpansion()
        assertFalse(bridge.controller.mounted)
        state.dismissCard(pending!!)

        assertEquals(1, state.count)
        assertTrue("第二次调用才真正进入退场旁路", state.isLeaving(b.id))
        assertTrue(b.closing)
        assertEquals(1, state.closedCount)
        assertEquals("A", state.topCard?.title)
        assertTrue("退场应以正常 dismiss 落账: $events", events.any { it == "dismiss:null" })
        state.checkInvariants()
    }

    @Test
    fun dismissCard_whileExpanded_withoutMountedLayer_dismissesImmediately() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")
        state.expandTop()
        val a = state.topCard!!
        // 模拟展开层已不在场（无挂载层可播收起动画）：桥回调返回 false → 状态机立即退场并清标记。
        bridge.controller.abort()
        bridge.calls.clear()

        state.dismissCard(a.id)

        assertEquals(listOf("dismiss-request"), bridge.calls)
        assertFalse(state.expanded)
        assertEquals(0, state.count)
        assertTrue(state.isLeaving(a.id))
        assertEquals(1, state.closedCount)
        assertFalse(bridge.controller.mounted)
        assertNull("标记已清：不得回落到 closed 里的旧卡", state.expandedCard)
    }

    @Test
    fun expandedDismiss_thenSecondDismissOfAnotherCard_doesNotDoubleDefer() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")
        state.pushCard("B")
        state.expandTop()
        val b = state.topCard!!
        state.dismissCard(b.id)
        // 收起途中（controller 仍 collapsing）再次调用同一卡：expanded 已 false → 走正常退场（若宿主误调）。
        state.dismissCard(b.id)
        assertEquals(1, state.count)
        assertTrue(state.isLeaving(b.id))
        assertEquals(0, state.forwardCount)
        state.checkInvariants()
    }

    @Test
    fun staleExpandedMarker_clearedByEndExpansion_nextExpandShowsNewTop() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")
        state.pushCard("B")
        state.expandTop() // 展开 B
        state.collapseExpanded() // 返回键收起
        bridge.controller.onCollapseFinished()
        state.endExpansion()
        // B 被关闭进 closed；再 push 新卡 C。
        state.dismissCard(state.topCard!!.id)
        state.pushCard("C")

        state.expandTop()

        assertEquals("展开层必须显示新顶卡 C，而不是回落到已关闭旧卡 B（stale expandedCardId 回归）", "C", state.expandedCard?.badge)
        state.checkInvariants()
    }

    @Test
    fun pushWhileExpanded_collapsesCurrentCardFirst_thenNewTop() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")
        state.expandTop()
        val aId = state.topCard!!.id
        bridge.calls.clear()
        bridge.expandedSeenInCallbacks.clear()

        state.pushCard("B")

        assertEquals(listOf("collapse-request"), bridge.calls)
        assertEquals("入栈触发收起时 expanded 仍为 true", listOf(true), bridge.expandedSeenInCallbacks)
        assertFalse(state.expanded)
        assertEquals(listOf("A", "B"), state.cards.map { it.title })
        assertTrue(bridge.controller.mounted)
        assertTrue(bridge.controller.collapsing)
        // 收起内容仍是 A（新卡 B 在下面等待，而不是把展开层瞬间换成 B 的满屏窗口）。
        assertEquals(aId, state.expandedCard?.id)

        bridge.controller.onCollapseFinished()
        state.endExpansion()
        assertEquals("B", state.expandedCard?.badge)
        state.checkInvariants()
    }

    @Test
    fun clear_whileExpanded_notifiesAbortBridgeAndUnmounts() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")
        state.pushCard("B")
        state.expandTop()
        val events = mutableListOf<String>()
        state.onEvent = { _, _, message, _ -> events += message }
        bridge.calls.clear()
        bridge.expandedSeenInCallbacks.clear()

        state.clear()

        assertEquals(listOf("abort"), bridge.calls)
        assertEquals("中止回调发生在 expanded 翻转前", listOf(true), bridge.expandedSeenInCallbacks)
        assertFalse(state.expanded)
        assertFalse(bridge.controller.mounted)
        assertFalse(bridge.controller.collapsing)
        assertNull("标记已清：空牌堆没有 expandedCard", state.expandedCard)
        assertEquals(0, state.count)
        assertTrue("日志记录 collapse-abort", events.contains("collapse-abort"))
    }

    @Test
    fun clearImmediately_whileExpanded_abortsExpansion() {
        val state = EgPopupDeckState()
        val bridge = RecordingBridge(state)
        attach(state, bridge)
        state.pushCard("A")
        state.expandTop()

        state.clearImmediately()

        assertTrue(bridge.calls.contains("abort"))
        assertFalse(state.expanded)
        assertFalse(bridge.controller.mounted)
        assertNull(state.expandedCard)
    }
}
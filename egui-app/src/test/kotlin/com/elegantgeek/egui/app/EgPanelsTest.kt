// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EgEglcPanel / EgEgmPanel 纯状态派生与双语文案完整性单测（JVM，不依赖 Android / Compose 运行时）。

package com.elegantgeek.egui.app

import com.elegantgeek.egui.ext.EgEgmPanelState
import com.elegantgeek.egui.ext.EgEgmTool
import com.elegantgeek.egui.ext.EgEglcLogEntry
import com.elegantgeek.egui.ext.EgEglcLogLevel
import com.elegantgeek.egui.ext.EgEglcPanelState
import com.elegantgeek.egui.ext.EgEglcPanelStats
import com.elegantgeek.egui.i18n.AppLanguage
import com.elegantgeek.egui.i18n.EgLocale
import com.elegantgeek.egui.i18n.applyAppLanguage
import panel.eglcPanelDemoEntries
import panel.eglcPanelDemoEmptyStats
import panel.eglcPanelDemoStats
import panel.eglcPanelTexts
import panel.egmPanelDemoTools
import panel.egmPanelTexts
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.elegantgeek.egui.ext.EgEglcPanelTexts
import com.elegantgeek.egui.ext.EgEgmPanelTexts

class EgPanelsTest {

    @After
    fun reset() {
        EgLocale.isChinese = false
    }

    private fun entry(
        id: String,
        level: EgEglcLogLevel,
        message: String,
        source: String? = null,
        details: String? = null,
    ) = EgEglcLogEntry(
        id = id,
        time = "00:00:00",
        level = level,
        source = source,
        message = message,
        details = details,
    )

    // ------------------------------------------------------------------ 查询过滤

    @Test
    fun visibleEntries_default_returnsAll() {
        val state = EgEglcPanelState(
            entries = listOf(
                entry("1", EgEglcLogLevel.Info, "first"),
                entry("2", EgEglcLogLevel.Error, "second"),
            ),
        )
        assertEquals(2, state.visibleEntries.size)
    }

    @Test
    fun query_matchesMessage_caseInsensitive() {
        val state = EgEglcPanelState(
            query = "PANEL",
            entries = listOf(
                entry("1", EgEglcLogLevel.Info, "Panel rendered"),
                entry("2", EgEglcLogLevel.Info, "Other message"),
            ),
        )
        assertEquals(listOf("1"), state.visibleEntries.map { it.id })
    }

    @Test
    fun query_matchesSource() {
        val state = EgEglcPanelState(
            query = "egui.blur",
            entries = listOf(
                entry("1", EgEglcLogLevel.Warn, "shader", source = "egui.blur"),
                entry("2", EgEglcLogLevel.Info, "other", source = "egui.theme"),
            ),
        )
        assertEquals(listOf("1"), state.visibleEntries.map { it.id })
    }

    @Test
    fun query_matchesDetails() {
        val state = EgEglcPanelState(
            query = "opaque",
            entries = listOf(
                entry("1", EgEglcLogLevel.Warn, "fallback", details = "Falling back to opaque surface"),
                entry("2", EgEglcLogLevel.Info, "plain", details = "nothing here"),
            ),
        )
        assertEquals(listOf("1"), state.visibleEntries.map { it.id })
    }

    @Test
    fun levelFilter_onlyKeepsMatchingLevel() {
        val state = EgEglcPanelState(
            levelFilter = EgEglcLogLevel.Error,
            entries = listOf(
                entry("1", EgEglcLogLevel.Info, "info"),
                entry("2", EgEglcLogLevel.Error, "error one"),
                entry("3", EgEglcLogLevel.Fatal, "fatal"),
            ),
        )
        assertEquals(listOf("2"), state.visibleEntries.map { it.id })
    }

    @Test
    fun queryAndLevel_combinedIntersection() {
        val state = EgEglcPanelState(
            query = "dialog",
            levelFilter = EgEglcLogLevel.Error,
            entries = listOf(
                entry("1", EgEglcLogLevel.Error, "Dialog action dropped"),
                entry("2", EgEglcLogLevel.Error, "plain error"),
                entry("3", EgEglcLogLevel.Warn, "Dialog warning"),
            ),
        )
        assertEquals(listOf("1"), state.visibleEntries.map { it.id })
    }

    @Test
    fun blankOrWhitespaceQuery_doesNotFilter() {
        val entries = listOf(
            entry("1", EgEglcLogLevel.Info, "first"),
            entry("2", EgEglcLogLevel.Error, "second"),
        )
        assertEquals(entries.size, EgEglcPanelState(query = "", entries = entries).visibleEntries.size)
        assertEquals(entries.size, EgEglcPanelState(query = "   ", entries = entries).visibleEntries.size)
    }

    @Test
    fun noMatch_returnsEmpty() {
        val state = EgEglcPanelState(
            query = "zzz-no-such-word",
            entries = listOf(entry("1", EgEglcLogLevel.Info, "message")),
        )
        assertTrue(state.visibleEntries.isEmpty())
    }

    @Test
    fun query_trimmedBeforeMatching() {
        val state = EgEglcPanelState(
            query = "  render  ",
            entries = listOf(
                entry("1", EgEglcLogLevel.Fatal, "Render pass interrupted"),
                entry("2", EgEglcLogLevel.Info, "other"),
            ),
        )
        assertEquals(listOf("1"), state.visibleEntries.map { it.id })
    }

    // ------------------------------------------------------------------ 默认值

    @Test
    fun eglcDefaultState_hasExpectedDefaults() {
        val state = EgEglcPanelState()
        assertNull(state.stats)
        assertTrue(state.entries.isEmpty())
        assertEquals("", state.query)
        assertNull(state.levelFilter)
        assertFalse(state.isLoading)
        assertFalse(state.isBusy)
        assertNull(state.error)
        assertNull(state.statusMessage)
        assertFalse(state.showClearConfirm)
        assertTrue(state.visibleEntries.isEmpty())
    }

    @Test
    fun egmDefaultState_hasExpectedDefaults() {
        val state = EgEgmPanelState()
        assertFalse(state.running)
        assertEquals("", state.host)
        assertNull(state.port)
        assertEquals("", state.adbCommand)
        assertNull(state.connectionHint)
        assertTrue(state.tools.isEmpty())
        assertFalse(state.isLoading)
        assertFalse(state.isBusy)
        assertNull(state.error)
        assertNull(state.statusMessage)
        assertNull(state.lastRefreshed)
    }

    // ------------------------------------------------------------------ 双语完整性

    private fun eglcStrings(t: EgEglcPanelTexts): Map<String, String> = mapOf(
        "statsTitle" to t.statsTitle,
        "labelRecords" to t.labelRecords,
        "labelBytes" to t.labelBytes,
        "labelSegments" to t.labelSegments,
        "labelDropped" to t.labelDropped,
        "labelQueued" to t.labelQueued,
        "labelFailedWrites" to t.labelFailedWrites,
        "labelOldest" to t.labelOldest,
        "labelNewest" to t.labelNewest,
        "searchPlaceholder" to t.searchPlaceholder,
        "levelAll" to t.levelAll,
        "actionsTitle" to t.actionsTitle,
        "actionRefresh" to t.actionRefresh,
        "actionExport" to t.actionExport,
        "actionClear" to t.actionClear,
        "listTitle" to t.listTitle,
        "emptyText" to t.emptyText,
        "noMatchText" to t.noMatchText,
        "loadingText" to t.loadingText,
        "errorLabel" to t.errorLabel,
        "statusLabel" to t.statusLabel,
        "clearDialogTitle" to t.clearDialogTitle,
        "clearDialogSummary" to t.clearDialogSummary,
        "clearDialogCancel" to t.clearDialogCancel,
        "clearDialogConfirm" to t.clearDialogConfirm,
    )

    private fun egmStrings(t: EgEgmPanelTexts): Map<String, String> = mapOf(
        "statusLabel" to t.statusLabel,
        "runningText" to t.runningText,
        "stoppedText" to t.stoppedText,
        "loadingText" to t.loadingText,
        "startAction" to t.startAction,
        "stopAction" to t.stopAction,
        "refreshAction" to t.refreshAction,
        "lastRefreshedLabel" to t.lastRefreshedLabel,
        "hostLabel" to t.hostLabel,
        "portLabel" to t.portLabel,
        "adbSectionTitle" to t.adbSectionTitle,
        "adbEmptyText" to t.adbEmptyText,
        "toolsTitle" to t.toolsTitle,
        "readOnlyBadge" to t.readOnlyBadge,
        "toolsEmptyText" to t.toolsEmptyText,
        "errorLabel" to t.errorLabel,
    )

    private fun assertBilingualComplete(
        zhStrings: Map<String, String>,
        enStrings: Map<String, String>,
    ) {
        assertEquals(zhStrings.keys, enStrings.keys)
        assertEquals(zhStrings.size, enStrings.size)
        zhStrings.forEach { (name, zhValue) ->
            assertTrue("[$name] zh 文案为空", zhValue.isNotBlank())
            val enValue = enStrings.getValue(name)
            assertTrue("[$name] en 文案为空", enValue.isNotBlank())
            assertNotEquals("[$name] 中英文案相同", zhValue, enValue)
        }
    }

    @Test
    fun eglcTexts_bilingualComplete() {
        applyAppLanguage(AppLanguage.CHINESE.value)
        val zh = eglcPanelTexts()
        applyAppLanguage(AppLanguage.ENGLISH.value)
        val en = eglcPanelTexts()
        assertBilingualComplete(eglcStrings(zh), eglcStrings(en))
        assertEquals(EgEglcLogLevel.entries.size, zh.levelLabels.size)
        zh.levelLabels.values.forEach { assertTrue(it.isNotBlank()) }
        en.levelLabels.values.forEach { assertTrue(it.isNotBlank()) }
    }

    @Test
    fun egmTexts_bilingualComplete() {
        applyAppLanguage(AppLanguage.CHINESE.value)
        val zh = egmPanelTexts()
        applyAppLanguage(AppLanguage.ENGLISH.value)
        val en = egmPanelTexts()
        assertBilingualComplete(egmStrings(zh), egmStrings(en))
    }

    // ------------------------------------------------------------------ 示例数据

    @Test
    fun demoEntries_nonEmptyAndCoverAllLevels() {
        val entries = eglcPanelDemoEntries()
        assertTrue(entries.size >= 8)
        val levels = entries.map { it.level }.toSet()
        EgEglcLogLevel.entries.forEach { assertTrue("缺少级别 $it", levels.contains(it)) }
        entries.forEach { entry ->
            assertTrue(entry.id.isNotBlank())
            assertTrue(entry.time.isNotBlank())
            assertTrue(entry.message.isNotBlank())
        }
    }

    @Test
    fun demoTools_nonEmptyWithExpectedNames() {
        val tools = egmPanelDemoTools()
        assertEquals(
            listOf("triage", "query_logs", "sessions", "stats", "share_logs"),
            tools.map(EgEgmTool::name),
        )
        tools.forEach { tool ->
            assertTrue(tool.description.isNotBlank())
        }
    }

    @Test
    fun demoStats_fieldsNonBlank() {
        val stats = eglcPanelDemoStats()
        listOf(
            stats.records,
            stats.bytes,
            stats.segments,
            stats.dropped,
            stats.queued,
            stats.failedWrites,
            stats.oldest,
            stats.newest,
        ).forEach { assertTrue(it.isNotBlank()) }
    }

    @Test
    fun emptyStats_isZeroed() {
        val stats = eglcPanelDemoEmptyStats()
        assertEquals("0", stats.records)
        assertEquals("0", stats.segments)
        assertEquals("0", stats.dropped)
        assertEquals("0", stats.queued)
        assertEquals("0", stats.failedWrites)
        assertTrue(stats.bytes.isNotBlank())
        assertTrue(stats.oldest.isNotBlank())
        assertTrue(stats.newest.isNotBlank())
    }

    @Test
    fun demoStats_isDistinctFromEmptyStats() {
        val populated: EgEglcPanelStats = eglcPanelDemoStats()
        val empty: EgEglcPanelStats = eglcPanelDemoEmptyStats()
        assertNotEquals(populated.records, empty.records)
        assertNotEquals(populated.newest, empty.newest)
    }
}

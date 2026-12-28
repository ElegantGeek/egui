// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class EgStringsTest {
    @Test
    fun builtInCancelConfirmSwitchBetweenChineseAndEnglish() {
        assertEquals("取消", EgStrings.cancel(EgLanguage.Chinese))
        assertEquals("Cancel", EgStrings.cancel(EgLanguage.English))
        assertEquals("确认", EgStrings.confirm(EgLanguage.Chinese))
        assertEquals("Confirm", EgStrings.confirm(EgLanguage.English))
        assertNotEquals(EgStrings.cancel(EgLanguage.Chinese), EgStrings.cancel(EgLanguage.English))
    }

    @Test
    fun panelTextsHaveCompleteBilingualDefaults() {
        for (language in EgLanguage.entries) {
            val eglc = EgStrings.eglcPanelTexts(language)
            assertEquals(6, eglc.levelLabels.size)
            assertTrue(eglc.statsTitle.isNotBlank() && eglc.searchPlaceholder.isNotBlank() && eglc.emptyText.isNotBlank())
            val egm = EgStrings.egmPanelTexts(language)
            assertTrue(egm.startAction.isNotBlank() && egm.stopAction.isNotBlank() && egm.adbSectionTitle.isNotBlank())
        }
        val zh = EgStrings.eglcPanelTexts(EgLanguage.Chinese)
        val en = EgStrings.eglcPanelTexts(EgLanguage.English)
        assertEquals("统计", zh.statsTitle)
        assertEquals("Statistics", en.statsTitle)
        assertNotEquals(zh.actionRefresh, en.actionRefresh)
        val zhEgm = EgStrings.egmPanelTexts(EgLanguage.Chinese)
        val enEgm = EgStrings.egmPanelTexts(EgLanguage.English)
        assertEquals("启动", zhEgm.startAction)
        assertEquals("Start", enEgm.startAction)
    }

    @Test
    fun languageCodesAreStable() {
        assertEquals("zh", EgLanguage.Chinese.code)
        assertEquals("en", EgLanguage.English.code)
    }
}

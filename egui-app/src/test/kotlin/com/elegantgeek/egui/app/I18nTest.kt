// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.app

import com.elegantgeek.egui.i18n.AppLanguage
import com.elegantgeek.egui.i18n.EgLocale
import com.elegantgeek.egui.i18n.applyAppLanguage
import com.elegantgeek.egui.i18n.isChineseLanguageTag
import com.elegantgeek.egui.i18n.resolveIsChinese
import com.elegantgeek.egui.i18n.systemChineseProvider
import com.elegantgeek.egui.i18n.systemIsChinese
import com.elegantgeek.egui.i18n.tr
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class I18nTest {
    @After
    fun reset() {
        EgLocale.isChinese = false
        systemChineseProvider = null
    }

    @Test
    fun tr_returnsEnglishWhenNotChinese() {
        EgLocale.isChinese = false
        assertEquals("Confirm", tr("Confirm"))
        assertEquals("Home", tr("Home"))
        // Explicit zh is ignored in English mode.
        assertEquals("Confirm", tr("Confirm", "确认"))
        assertEquals("Sample Card #2", tr("Sample Card #2", "示例卡片 #2"))
    }

    @Test
    fun tr_returnsChineseWhenChinese() {
        EgLocale.isChinese = true
        assertEquals("确认", tr("Confirm"))
        assertEquals("首页", tr("Home"))
        assertEquals("确认", tr("Confirm", "确认"))
        assertEquals("示例卡片 #2", tr("Sample Card #2", "示例卡片 #2"))
        assertEquals("选项 3", tr("Option 3"))
        assertEquals("标签 2", tr("Tab 2"))
        assertEquals("已复制「EG-5G」", tr("Copied \"EG-5G\""))
        assertEquals("取消", tr("Cancel", "取消"))
    }

    @Test
    fun applyAppLanguage_updatesGlobalFlagAndTrOutput() {
        // CHINESE -> Chinese output, flag changed from default false.
        systemChineseProvider = { false }
        applyAppLanguage(AppLanguage.CHINESE.value)
        assertTrue(EgLocale.isChinese)
        assertEquals("确认", tr("Confirm"))
        assertNotEquals("Confirm", tr("Confirm"))

        // ENGLISH -> English output even if system is Chinese.
        systemChineseProvider = { true }
        applyAppLanguage(AppLanguage.ENGLISH.value)
        assertFalse(EgLocale.isChinese)
        assertEquals("Confirm", tr("Confirm"))

        // SYSTEM follows the system language.
        systemChineseProvider = { true }
        applyAppLanguage(AppLanguage.SYSTEM.value)
        assertTrue(EgLocale.isChinese)
        assertEquals("确认", tr("Confirm"))

        systemChineseProvider = { false }
        applyAppLanguage(AppLanguage.SYSTEM.value)
        assertFalse(EgLocale.isChinese)
        assertEquals("Confirm", tr("Confirm"))
    }

    @Test
    fun resolveIsChinese_mapsLanguagesAndSystem() {
        assertEquals(true, resolveIsChinese(AppLanguage.CHINESE))
        assertEquals(false, resolveIsChinese(AppLanguage.ENGLISH))
        systemChineseProvider = { true }
        assertEquals(true, resolveIsChinese(AppLanguage.SYSTEM))
        systemChineseProvider = { false }
        assertEquals(false, resolveIsChinese(AppLanguage.SYSTEM))
        systemChineseProvider = null
        // Actual Android/JVM implementation must be callable without throwing.
        assertTrue(systemIsChinese() || !systemIsChinese())
    }

    @Test
    fun languageTags_detectedAsChinese() {
        assertTrue(isChineseLanguageTag("zh"))
        assertTrue(isChineseLanguageTag("zh-CN"))
        assertTrue(isChineseLanguageTag("zh-Hans"))
        assertTrue(isChineseLanguageTag("ZH_TW"))
        assertFalse(isChineseLanguageTag("en"))
        assertFalse(isChineseLanguageTag("en-US"))
        assertFalse(isChineseLanguageTag("ja"))
        assertFalse(isChineseLanguageTag(null))
    }
}

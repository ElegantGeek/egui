// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class EgThemeTest {
    @Test
    fun defaultThemeColorIsGreen36d167() {
        assertEquals(EgThemeColor.Green, EgThemeColor.Default)
        assertEquals(Color(0xFF36D167), EgThemeColor.Default.color)
    }

    @Test
    fun exposesSevenFixedPresetsInStableOrder() {
        assertEquals(
            listOf(
                Color(0xFF36D167),
                Color(0xFF3482FF),
                Color(0xFF7C4DFF),
                Color(0xFFFFB21D),
                Color(0xFFFF5722),
                Color(0xFFE91E63),
                Color(0xFF00BCD4),
            ),
            EgThemeColor.All.map { it.color },
        )
        assertEquals(8, EgThemeColor.entries.size)
        assertEquals(7, EgThemeColor.All.size)
        assertEquals(EgThemeColor.All + EgThemeColor.System, EgThemeColor.WithSystem)
        assertEquals(Color.Unspecified, EgThemeColor.System.color)
    }

    @Test
    fun colorAtFallsBackToDefaultGreen() {
        assertEquals(Color(0xFF3482FF), egThemeColorAt(1))
        assertEquals(Color(0xFF36D167), egThemeColorAt(-1))
        assertEquals(Color(0xFF36D167), egThemeColorAt(7))
    }
}
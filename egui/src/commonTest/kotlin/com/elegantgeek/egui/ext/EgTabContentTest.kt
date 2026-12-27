// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EgTabContentTest {
    @Test
    fun slideDirectionForwardBackward() {
        assertEquals(1, egTabSlideDirection(0, 1))
        assertEquals(-1, egTabSlideDirection(2, 1))
        // 相等按前进处理。
        assertEquals(1, egTabSlideDirection(1, 1))
    }

    @Test
    fun sourceContainsAnimatedContentAndFadeTransitions() {
        val source = locateSourceFile()
        val text = source.readText()
        assertTrue(text.contains("fun EgTabContent("), "declaration missing")
        assertTrue(text.contains("AnimatedContent"), "AnimatedContent missing")
        assertTrue(text.contains("fadeIn"), "fadeIn missing")
        assertTrue(text.contains("fadeOut"), "fadeOut missing")
        assertTrue(text.contains("scaleIn"), "scaleIn missing")
    }

    private fun locateSourceFile(): File {
        val relative = "src/commonMain/kotlin/com/elegantgeek/egui/ext/EgTabContent.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".")
        repeat(6) {
            val candidate = dir?.let { File(it, relative) }
            if (candidate != null && candidate.isFile) return candidate
            dir = dir?.parentFile
        }
        throw AssertionError("source file not found")
    }
}

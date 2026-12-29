// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class EgEglcPanelTest {
    @Test
    fun logListUsesBoundedLazyColumnWithStableKeys() {
        val source = locateSourceFile()
        val text = source.readText()
        val required = listOf(
            "LazyColumn(",
            "items(",
            "key = { it.id }",
            "heightIn(max = EgEglcLogListMaxHeight)",
            "derivedStateOf { state.visibleEntries }",
            "EgEglcLogListMaxHeight = 420.dp",
        )
        for (token in required) {
            assertTrue(text.contains(token), "required lazy log list token missing: $token")
        }
        assertTrue(!text.contains("state.visibleEntries.forEach { entry -> LogEntryRow"), "日志列表不得用普通 Column 全量渲染")
    }

    private fun locateSourceFile(): File {
        val relative = "src/commonMain/kotlin/com/elegantgeek/egui/ext/EgEglcPanel.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".")
        repeat(6) {
            val candidate = dir?.let { File(it, relative) }
            if (candidate != null && candidate.isFile) return candidate
            dir = dir?.parentFile
        }
        throw AssertionError("source file not found")
    }
}

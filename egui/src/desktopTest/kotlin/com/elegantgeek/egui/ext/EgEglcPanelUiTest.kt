// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class EgEglcPanelUiTest {

    private fun entry(index: Int) = EgEglcLogEntry(
        id = "id-$index",
        time = "12:00:0$index",
        level = EgEglcLogLevel.Info,
        source = "App",
        message = "entry-$index",
    )

    @Test
    fun manyLogsComposeLazilyWithinBoundedList() = runComposeUiTest {
        val entries = List(300) { entry(it) }
        setContent {
            MiuixTheme {
                EgEglcPanel(
                    state = EgEglcPanelState(entries = entries),
                    texts = null,
                    onQueryChange = {},
                    onLevelFilterChange = {},
                    onRefresh = {},
                    onExport = {},
                    onClearRequest = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        waitForIdle()
        onNodeWithText("entry-0").assertIsDisplayed()
        // 有界 LazyColumn 不应一次性实例化全部 300 行。
        onNodeWithText("entry-299").assertDoesNotExist()
    }
}

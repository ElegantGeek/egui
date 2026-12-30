// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class EgTabContentUiTest {

    @Test
    fun switchingTabsShowsTargetAndKeepsPageState() = runComposeUiTest {
        var tab by mutableStateOf(0)
        setContent {
            MiuixTheme {
                EgTabContent(selectedIndex = tab) { index ->
                    when (index) {
                        0 -> CounterPage(tag = "page-count")
                        else -> Box(Modifier.fillMaxSize().testTag("page-logs")) {
                            BasicText("日志页面")
                        }
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("page-count").assertIsDisplayed()
        onNodeWithText("计数 0").assertIsDisplayed()
        onNodeWithTag("page-count").performClick()
        waitForIdle()
        onNodeWithText("计数 1").assertIsDisplayed()

        tab = 1
        waitForIdle()
        onNodeWithTag("page-logs").assertIsDisplayed()
        onNodeWithText("日志页面").assertIsDisplayed()
        // 非当前页应被隐藏出可访问性语义树。
        onNodeWithTag("page-count").assertIsNotDisplayed()

        tab = 0
        waitForIdle()
        onNodeWithTag("page-count").assertIsDisplayed()
        onNodeWithText("计数 1").assertIsDisplayed()
    }

    @Test
    fun rapidTabSwitchingSettlesOnLastSelectedPage() = runComposeUiTest {
        var tab by mutableStateOf(0)
        setContent {
            MiuixTheme {
                EgTabContent(selectedIndex = tab) { index ->
                    Box(Modifier.fillMaxSize().testTag("page-$index")) {
                        BasicText("页面 $index")
                    }
                }
            }
        }
        waitForIdle()
        for (next in listOf(1, 2, 1, 0, 2, 1)) {
            tab = next
            waitForIdle()
            onNodeWithTag("page-$next").assertIsDisplayed()
        }
    }

    @Composable
    private fun CounterPage(tag: String) {
        var count by remember { mutableIntStateOf(0) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(tag)
                .clickable { count++ },
        ) {
            BasicText("计数 $count")
        }
    }
}

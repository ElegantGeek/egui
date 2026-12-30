// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class EgPopupDeckUiTest {

    @Test
    fun pushedCardIsRenderedByHost() = runComposeUiTest {
        val state = EgPopupDeckState()
        state.push(
            title = "测试卡片标题",
            subtitle = "测试副标题",
            rows = listOf(EgCardRow(title = "第一行", subtitle = "内容")),
            cancelText = "关闭",
            confirmText = "确定",
        )
        setContent {
            MiuixTheme {
                Box(Modifier.fillMaxSize()) {
                    EgPopupDeckHost(state = state)
                }
            }
        }
        waitForIdle()
        onNodeWithText("测试卡片标题").assertExists()
        onNodeWithText("第一行").assertExists()
    }
}

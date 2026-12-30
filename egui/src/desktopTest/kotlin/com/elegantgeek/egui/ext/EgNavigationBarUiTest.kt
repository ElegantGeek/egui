// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class EgNavigationBarUiTest {

    private val testIcon: ImageVector = ImageVector.Builder(
        name = "test-nav",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).build()

    @Test
    fun overlayNavigationBarSitsOverFullScreenContent() = runComposeUiTest {
        setContent {
            MiuixTheme {
                Box(Modifier.fillMaxSize().testTag("root")) {
                    Box(Modifier.fillMaxSize().testTag("content"))
                    EgNavigationBar(
                        items = listOf(
                            EgNavItem(icon = testIcon, label = "首页"),
                            EgNavItem(icon = testIcon, label = "设置"),
                        ),
                        selectedIndex = 0,
                        onSelect = {},
                        modifier = Modifier.testTag("nav").align(Alignment.BottomCenter),
                        backdrop = null,
                    )
                }
            }
        }
        waitForIdle()
        val root = onNodeWithTag("root").getUnclippedBoundsInRoot()
        val content = onNodeWithTag("content").getUnclippedBoundsInRoot()
        val nav = onNodeWithTag("nav").getUnclippedBoundsInRoot()
        // 内容层保持全屏：不能像 bottomBar 那样被压到导航栏上方。
        assertEquals(root.top.value, content.top.value, 0.5f)
        assertEquals(root.bottom.value, content.bottom.value, 0.5f)
        assertEquals(root.left.value, content.left.value, 0.5f)
        assertEquals(root.right.value, content.right.value, 0.5f)
        // 导航栏贴底并与内容区域重叠，才能被 layerBackdrop 采样。
        assertTrue((nav.bottom - nav.top).value > 0f)
        assertTrue(content.bottom.value > nav.top.value)
        assertTrue(nav.bottom.value <= root.bottom.value + 0.5f)
    }
}

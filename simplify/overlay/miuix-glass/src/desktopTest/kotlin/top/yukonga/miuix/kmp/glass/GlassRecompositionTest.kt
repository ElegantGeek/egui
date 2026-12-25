// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.glass

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class GlassRecompositionTest {

    @Test
    fun glassPressDoesNotRecomposeCallerDuringPressAnimation() = runComposeUiTest {
        mainClock.autoAdvance = false
        var callerCompositions = 0
        lateinit var interactionSource: MutableInteractionSource
        setContent {
            DialogTestHost {
                interactionSource = remember { MutableInteractionSource() }
                SideEffect { callerCompositions++ }
                Box(
                    modifier = Modifier
                        .size(120.dp, 48.dp)
                        .glassPress(interactionSource)
                        .clickable(interactionSource = interactionSource, indication = null) {},
                )
            }
        }
        mainClock.advanceTimeBy(500)
        waitForIdle()
        val beforePress = callerCompositions

        val press = PressInteraction.Press(Offset(20f, 20f))
        interactionSource.tryEmit(press)
        repeat(10) {
            mainClock.advanceTimeBy(16)
            waitForIdle()
        }
        interactionSource.tryEmit(PressInteraction.Release(press))
        repeat(10) {
            mainClock.advanceTimeBy(16)
            waitForIdle()
        }
        val afterPress = callerCompositions
        assertTrue(
            afterPress == beforePress,
            "Expected callerCompositions during press animation to stay $beforePress, but was $afterPress",
        )
    }

    @Test
    fun segmentedTabRowDoesNotRecomposeHostDuringPress() = runComposeUiTest {
        mainClock.autoAdvance = false
        var hostCompositions = 0
        setContent {
            DialogTestHost {
                val backdrop = rememberLayerBackdrop()
                val tabs = remember { listOf("First", "Second") }
                SideEffect { hostCompositions++ }
                GlassSegmentedTabRow(
                    tabs = tabs,
                    selectedIndex = 0,
                    onSelect = {},
                    backdrop = backdrop,
                    stroke = null,
                    shadow = null,
                )
            }
        }
        mainClock.advanceTimeBy(500)
        waitForIdle()
        val beforePress = hostCompositions

        onRoot().performTouchInput { down(centerLeft + Offset(20f, 0f)) }
        repeat(8) {
            mainClock.advanceTimeBy(16)
            waitForIdle()
        }
        onRoot().performTouchInput { up() }
        repeat(8) {
            mainClock.advanceTimeBy(16)
            waitForIdle()
        }
        val afterPress = hostCompositions
        assertTrue(
            afterPress == beforePress,
            "Expected hostCompositions during SegmentedTabRow press to stay $beforePress, but was $afterPress",
        )
    }
}

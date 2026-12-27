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
    fun slideStartOffsetPxFollowsDirection() {
        assertEquals(60, egTabSlideStartOffsetPx(1, 60))
        assertEquals(-60, egTabSlideStartOffsetPx(-1, 60))
    }

    @Test
    fun transitionConstantsWithinRanges() {
        assertTrue(EgTabTransitionDurationMs in 220..260, "durationMs out of 220..260: $EgTabTransitionDurationMs")
        assertTrue(EgTabSlideDistanceDp in 16..24, "slideDistanceDp out of 16..24: $EgTabSlideDistanceDp")
    }

    @Test
    fun sourceIsOpaqueOverlaySlideWithoutFadeOrScale() {
        val source = locateSourceFile()
        val text = source.readText()

        val required = listOf(
            "fun EgTabContent(",
            "AnimatedContent(",
            "slideInHorizontally(",
            "ExitTransition.None",
            "togetherWith",
            "MiuixTheme.colorScheme.background",
            "CubicBezierEasing",
            "tween(",
            "zIndex(",
            "contentKey",
        )
        for (token in required) {
            assertTrue(text.contains(token), "required token missing: $token")
        }

        val backgroundCount = Regex("background\\(").findAll(text).count()
        assertTrue(backgroundCount >= 2, "background( appears $backgroundCount times, expected >= 2 (outer + per-page)")

        val forbidden = listOf(
            "fadeIn",
            "fadeOut",
            "scaleIn",
            "scaleOut",
            "delayMillis",
            "SizeTransform",
            "AnimatedVisibility",
            ".alpha(",
        )
        for (token in forbidden) {
            assertTrue(!text.contains(token), "forbidden transition token present: $token")
        }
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

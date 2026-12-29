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
    fun enterOffsetPxFollowsDirectionWithFullWidth() {
        assertEquals(1080, egTabEnterOffsetPx(1, 1080))
        assertEquals(-1080, egTabEnterOffsetPx(-1, 1080))
    }

    @Test
    fun exitOffsetPxFollowsDirectionWithQuarterWidth() {
        assertEquals(-270, egTabExitOffsetPx(1, 1080))
        assertEquals(270, egTabExitOffsetPx(-1, 1080))
        assertEquals(0, egTabExitOffsetPx(1, 0))
    }

    @Test
    fun transitionOffsetsAndScalesAreContinuousAndBounded() {
        // 新页：p=0 整屏宽屏外，p=1 归 0；缩放 0.98 → 1。
        assertEquals(1080f, egTabEnterTranslationX(1, 1080f, 0f), 1e-3f)
        assertEquals(0f, egTabEnterTranslationX(1, 1080f, 1f), 1e-3f)
        assertEquals(-1080f, egTabEnterTranslationX(-1, 1080f, 0f), 1e-3f)
        assertEquals(EgTabEnterStartScale, egTabEnterScaleAt(0f), 1e-6f)
        assertEquals(1f, egTabEnterScaleAt(1f), 1e-6f)
        // 旧页：p=0 归 0，p=1 反向 1/4 屏宽；缩放 1 → 0.96。
        assertEquals(0f, egTabExitTranslationX(1, 1080f, 0f), 1e-3f)
        assertEquals(-270f, egTabExitTranslationX(1, 1080f, 1f), 1e-3f)
        assertEquals(270f, egTabExitTranslationX(-1, 1080f, 1f), 1e-3f)
        assertEquals(1f, egTabExitScaleAt(0f), 1e-6f)
        assertEquals(EgTabExitScale, egTabExitScaleAt(1f), 1e-6f)
        // 越界 progress 夹取。
        assertEquals(0f, egTabEnterTranslationX(1, 1080f, 2f), 1e-3f)
        assertEquals(1f, egTabExitScaleAt(-1f), 1e-6f)
    }

    @Test
    fun transitionConstantsWithinRanges() {
        assertTrue(
            EgTabTransitionDurationMs in 280..320,
            "durationMs out of 280..320: $EgTabTransitionDurationMs",
        )
        assertEquals(0.25f, EgTabExitParallaxFraction)
        assertEquals(0.96f, EgTabExitScale)
        assertEquals(0.98f, EgTabEnterStartScale)
    }

    @Test
    fun sourceUsesCachedPagesGraphicsLayerAndStableSemanticsWithoutLayoutTransitions() {
        val source = locateSourceFile()
        val text = source.readText()

        val required = listOf(
            "fun EgTabContent(",
            "graphicsLayer",
            "hideFromAccessibility",
            ".semantics {",
            "focusProperties { canFocus = semanticsActive }",
            "mutableStateListOf",
            "key(pageIndex)",
            "egTabEnterTranslationX(dir, width, p)",
            "egTabExitTranslationX(dir, width, p)",
            "egTabEnterScaleAt(p)",
            "egTabExitScaleAt(p)",
            "MiuixTheme.colorScheme.background",
            "CubicBezierEasing",
            "tween(",
            "zIndex(",
            "TransformOrigin.Center",
        )
        for (token in required) {
            assertTrue(text.contains(token), "required token missing: $token")
        }

        val backgroundCount = Regex("background\\(").findAll(text).count()
        assertTrue(backgroundCount >= 2, "background( appears $backgroundCount times, expected >= 2 (outer + per-page)")

        val forbidden = listOf(
            "clearAndSetSemantics",
            "AnimatedContent",
            "slideInHorizontally",
            "slideOutHorizontally",
            "scaleIn(",
            "scaleOut(",
            "togetherWith",
            "ExitTransition.None",
            "fadeIn",
            "fadeOut",
            "delayMillis",
            "SizeTransform",
            "AnimatedVisibility",
            ".alpha(",
        )
        for (token in forbidden) {
            assertTrue(!text.contains(token), "forbidden layout/transition token present: $token")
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

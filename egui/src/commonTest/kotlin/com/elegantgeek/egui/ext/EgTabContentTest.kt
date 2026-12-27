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
    fun sourceIsFullPageSlideParallaxWithoutFadeOrAlpha() {
        val source = locateSourceFile()
        val text = source.readText()

        val required = listOf(
            "fun EgTabContent(",
            "AnimatedContent(",
            "slideInHorizontally(",
            "slideOutHorizontally(",
            "scaleOut(",
            "scaleIn(",
            "togetherWith",
            "MiuixTheme.colorScheme.background",
            "CubicBezierEasing",
            "tween(",
            "zIndex(",
            "contentKey",
            "egTabEnterOffsetPx(dir, fullWidth)",
            "egTabExitOffsetPx(dir, fullWidth)",
        )
        for (token in required) {
            assertTrue(text.contains(token), "required token missing: $token")
        }

        val backgroundCount = Regex("background\\(").findAll(text).count()
        assertTrue(backgroundCount >= 2, "background( appears $backgroundCount times, expected >= 2 (outer + per-page)")

        // 新页整屏宽滑入，不能用固定 dp 偏移。
        val enterStart = text.indexOf("slideInHorizontally(")
        assertTrue(enterStart >= 0, "slideInHorizontally(...) block not found")
        val enterBlock = text.substring(enterStart, text.indexOf("scaleIn(", enterStart))
        assertTrue(
            enterBlock.contains("initialOffsetX = { fullWidth -> egTabEnterOffsetPx(dir, fullWidth) }"),
            "initialOffsetX must use egTabEnterOffsetPx(dir, fullWidth) (full width, not fixed dp)",
        )

        // 旧页 1/4 屏宽视差退出。
        val exitStart = text.indexOf("slideOutHorizontally(")
        assertTrue(exitStart >= 0, "slideOutHorizontally(...) block not found")
        val exitBlock = text.substring(exitStart, text.indexOf("scaleOut(", exitStart))
        assertTrue(
            exitBlock.contains("targetOffsetX = { fullWidth -> egTabExitOffsetPx(dir, fullWidth) }"),
            "targetOffsetX must use egTabExitOffsetPx(dir, fullWidth)",
        )

        val forbidden = listOf(
            "ExitTransition.None",
            "fadeIn",
            "fadeOut",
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

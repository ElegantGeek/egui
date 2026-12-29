// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 主题色：7 套固定预设显式种子色，另提供 EgThemeColor.System 跟随系统主题色（平台动态取色）。

package com.elegantgeek.egui.ext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

/** EGUI 亮暗模式：跟随系统 / 固定亮色 / 固定暗色。 */
enum class EgColorMode {
    System,
    Light,
    Dark,
}

/**
 * EGUI 主题色：7 套固定预设 + [System]（跟随系统主题色 / 动态取色）。
 *
 * - 固定预设由 [color] 显式给定种子色，默认 [Default] 为绿色 `#36D167`。
 * - [System] 交给 Miuix 平台动态取色（Android 12+ Monet / 系统调色板），
 *   其 [color] 为 [Color.Unspecified]，不可直接作为颜色使用；系统主题色变化或切亮暗时自动刷新。
 */
enum class EgThemeColor(val color: Color) {
    Green(Color(0xFF36D167)),
    Blue(Color(0xFF3482FF)),
    Purple(Color(0xFF7C4DFF)),
    Yellow(Color(0xFFFFB21D)),
    Orange(Color(0xFFFF5722)),
    Pink(Color(0xFFE91E63)),
    Teal(Color(0xFF00BCD4)),

    /** 跟随系统主题色（动态取色；不支持动态色的设备回退 Miuix MonetSystem 调色板）。 */
    System(Color.Unspecified),
    ;

    companion object {
        /** 默认主题色：绿色 `#36D167`。 */
        val Default: EgThemeColor = Green

        /** 7 套固定主题色（顺序固定：Green / Blue / Purple / Yellow / Orange / Pink / Teal）。 */
        val All: List<EgThemeColor> = listOf(Green, Blue, Purple, Yellow, Orange, Pink, Teal)

        /** 7 套固定预设 + 跟随系统主题色（供主题选择 UI 遍历）。 */
        val WithSystem: List<EgThemeColor> = All + System
    }
}

/**
 * 按下标取固定主题色；下标越界时回退到默认绿色，不再有 null / 系统壁纸取色。
 */
fun egThemeColorAt(index: Int): Color =
    EgThemeColor.All.getOrNull(index)?.color ?: EgThemeColor.Default.color

/**
 * 生成主题色的 [ThemeController]：固定预设用显式 keyColor 种子；[EgThemeColor.System] 传 `keyColor = null` 走 Miuix 平台动态取色。
 *
 * @param colorMode 亮暗模式；[EgColorMode.System] 跟随系统（或 [isDark]）。
 * @param themeColor 主题色：7 套固定预设默认绿色 `#36D167`，或 [EgThemeColor.System] 跟随系统主题色。
 * @param isDark 显式指定暗色，仅在需要覆盖系统判断时传入；[EgColorMode.Light] / [EgColorMode.Dark] 下忽略。
 */
@Composable
fun rememberEgThemeController(
    colorMode: EgColorMode = EgColorMode.System,
    themeColor: EgThemeColor = EgThemeColor.Default,
    isDark: Boolean? = null,
): ThemeController = remember(colorMode, themeColor, isDark) {
    ThemeController(
        colorSchemeMode = when (colorMode) {
            EgColorMode.System -> ColorSchemeMode.MonetSystem
            EgColorMode.Light -> ColorSchemeMode.MonetLight
            EgColorMode.Dark -> ColorSchemeMode.MonetDark
        },
        keyColor = if (themeColor == EgThemeColor.System) null else themeColor.color,
        colorSpec = ThemeColorSpec.Spec2021,
        paletteStyle = ThemePaletteStyle.TonalSpot,
        isDark = isDark,
    )
}

/**
 * EGUI 固定主题色主题壳：等价于 `MiuixTheme(controller = rememberEgThemeController(...))`。
 *
 * 宿主只需调用 [EgTheme] 即可选择固定主题色（默认绿色 `#36D167`，7 套预设）或 [EgThemeColor.System] 跟随系统主题色，
 * 亮暗用 [EgColorMode.System] / [EgColorMode.Light] / [EgColorMode.Dark] 切换；并带可选内置语言（[language]，默认跟随 [LocalEgLanguage]）。
 */
@Composable
fun EgTheme(
    colorMode: EgColorMode = EgColorMode.System,
    themeColor: EgThemeColor = EgThemeColor.Default,
    isDark: Boolean? = null,
    textStyles: TextStyles = MiuixTheme.textStyles,
    language: EgLanguage? = null,
    content: @Composable () -> Unit,
) {
    val resolvedLanguage = language ?: LocalEgLanguage.current
    CompositionLocalProvider(LocalEgLanguage provides resolvedLanguage) {
        MiuixTheme(
            controller = rememberEgThemeController(colorMode, themeColor, isDark),
            textStyles = textStyles,
            content = content,
        )
    }
}
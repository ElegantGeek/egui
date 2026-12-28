// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 固定主题色：不再读取系统壁纸动态取色，始终以显式 keyColor 种子派生配色。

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
 * EGUI 固定的 7 套主题色。默认 [Default] 为绿色 `#36D167`。
 *
 * 与上游 Miuix 不同，EGUI 不启用系统壁纸动态取色路径；
 * [EgTheme] / [rememberEgThemeController] 始终以这里的色值作为 keyColor 种子。
 */
enum class EgThemeColor(val color: Color) {
    Green(Color(0xFF36D167)),
    Blue(Color(0xFF3482FF)),
    Purple(Color(0xFF7C4DFF)),
    Yellow(Color(0xFFFFB21D)),
    Orange(Color(0xFFFF5722)),
    Pink(Color(0xFFE91E63)),
    Teal(Color(0xFF00BCD4)),
    ;

    companion object {
        /** 默认主题色：绿色 `#36D167`。 */
        val Default: EgThemeColor = Green

        /** 全部固定主题色（顺序固定：Green / Blue / Purple / Yellow / Orange / Pink / Teal）。 */
        val All: List<EgThemeColor> = entries
    }
}

/**
 * 按下标取固定主题色；下标越界时回退到默认绿色，不再有 null / 系统壁纸取色。
 */
fun egThemeColorAt(index: Int): Color =
    EgThemeColor.All.getOrNull(index)?.color ?: EgThemeColor.Default.color

/**
 * 生成固定主题色的 [ThemeController]：keyColor 恒为非空种子，不读取系统动态色 / 壁纸。
 *
 * @param colorMode 亮暗模式；[EgColorMode.System] 跟随系统（或 [isDark]）。
 * @param themeColor 固定主题色，默认绿色 `#36D167`。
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
        keyColor = themeColor.color,
        colorSpec = ThemeColorSpec.Spec2021,
        paletteStyle = ThemePaletteStyle.TonalSpot,
        isDark = isDark,
    )
}

/**
 * EGUI 固定主题色主题壳：等价于 `MiuixTheme(controller = rememberEgThemeController(...))`。
 *
 * 宿主只需调用 [EgTheme] 即可锁定固定主题色（默认绿色 `#36D167`，7 套预设）与可选内置语言（[language]，默认跟随 [LocalEgLanguage]），
 * 不会走上游 Miuix 的系统壁纸动态取色。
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
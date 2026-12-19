// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/** EGUI 三档主题模式。 */
enum class EgThemeMode { LIGHT, DARK, SYSTEM }

/** 当前 EGUI 皮肤调色板（与 MiuixTheme 同步解析）。 */
val LocalEgPalette = staticCompositionLocalOf { EgTokens.palette(false) }

/**
 * EGUI 三档主题（浅色 / 深色 / 跟随系统）接入 Miuix 主题：
 * - `EgThemeMode` → Miuix `ColorSchemeMode`；
 * - `EgPalette`（单一强调色 + 灰阶）→ Miuix `Colors`；
 * - EGUI 字体层级 → Miuix `TextStyles`。
 */
@Composable
fun EguiTheme(
    mode: EgThemeMode = EgThemeMode.SYSTEM,
    accent: Color? = null,
    content: @Composable () -> Unit,
) {
    val night = when (mode) {
        EgThemeMode.LIGHT -> false
        EgThemeMode.DARK -> true
        EgThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = remember(night, accent) { EgTokens.palette(night, accent) }
    val lightColors = remember(accent) { EgTokens.miuixColors(EgTokens.palette(false, accent)) }
    val darkColors = remember(accent) { EgTokens.miuixColors(EgTokens.palette(true, accent)) }
    val controller = remember(mode, lightColors, darkColors) {
        ThemeController(
            colorSchemeMode = when (mode) {
                EgThemeMode.LIGHT -> ColorSchemeMode.Light
                EgThemeMode.DARK -> ColorSchemeMode.Dark
                EgThemeMode.SYSTEM -> ColorSchemeMode.System
            },
            lightColors = lightColors,
            darkColors = darkColors,
        )
    }
    val baseText = MiuixTheme.textStyles
    val textStyles = remember(baseText) {
        baseText.copy(
            title1 = baseText.title1.copy(fontSize = EgTokens.PageTitle, fontWeight = FontWeight.Bold),
            title2 = baseText.title2.copy(fontSize = EgTokens.CardTitle, fontWeight = FontWeight.Bold),
            subtitle = baseText.subtitle.copy(fontSize = EgTokens.GroupTitle, fontWeight = FontWeight.Bold),
            body1 = baseText.body1.copy(fontSize = EgTokens.Body, fontWeight = FontWeight.Bold),
            body2 = baseText.body2.copy(fontSize = EgTokens.Caption),
            footnote1 = baseText.footnote1.copy(fontSize = EgTokens.Label, fontWeight = FontWeight.Bold),
            footnote2 = baseText.footnote2.copy(fontSize = EgTokens.Small),
        )
    }
    CompositionLocalProvider(LocalEgPalette provides palette) {
        MiuixTheme(controller = controller, textStyles = textStyles, content = content)
    }
}

// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package ui

import com.elegantgeek.egui.i18n.tr

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

val LocalColorMode = compositionLocalOf { 0 }
val LocalIsDarkTheme = compositionLocalOf<Boolean?> { null }

@Composable
fun AppTheme(
    colorMode: Int = 0,
    keyColor: Color,
    isDark: Boolean? = null,
    textStyles: TextStyles = MiuixTheme.textStyles,
    content: @Composable () -> Unit,
) {
    val parentIsDark = LocalIsDarkTheme.current
    val resolvedIsDark = isDark ?: parentIsDark
    val controller = remember(colorMode, keyColor, resolvedIsDark) {
        when (colorMode) {
            1 -> fixedKeyColorController(ColorSchemeMode.MonetLight, keyColor)
            2 -> fixedKeyColorController(ColorSchemeMode.MonetDark, keyColor)
            else -> fixedKeyColorController(ColorSchemeMode.MonetSystem, keyColor, resolvedIsDark)
        }
    }
    CompositionLocalProvider(
        LocalColorMode provides colorMode,
        LocalIsDarkTheme provides resolvedIsDark,
    ) {
        MiuixTheme(
            controller = controller,
            textStyles = textStyles,
            content = content,
        )
    }
}

fun TextStyles.withFontFamily(fontFamily: FontFamily): TextStyles = copy(
    main = main.copy(fontFamily = fontFamily),
    paragraph = paragraph.copy(fontFamily = fontFamily),
    body1 = body1.copy(fontFamily = fontFamily),
    body2 = body2.copy(fontFamily = fontFamily),
    button = button.copy(fontFamily = fontFamily),
    footnote1 = footnote1.copy(fontFamily = fontFamily),
    footnote2 = footnote2.copy(fontFamily = fontFamily),
    headline1 = headline1.copy(fontFamily = fontFamily),
    headline2 = headline2.copy(fontFamily = fontFamily),
    subtitle = subtitle.copy(fontFamily = fontFamily),
    title1 = title1.copy(fontFamily = fontFamily),
    title2 = title2.copy(fontFamily = fontFamily),
    title3 = title3.copy(fontFamily = fontFamily),
    title4 = title4.copy(fontFamily = fontFamily),
)

@Composable
fun isInDarkTheme(): Boolean = when (LocalColorMode.current) {
    1 -> false
    2 -> true
    else -> LocalIsDarkTheme.current ?: isSystemInDarkTheme()
}

val KeyColors: List<Pair<String, Color>> = listOf(
    tr("Green") to Color(0xFF36D167),
    tr("Blue") to Color(0xFF3482FF),
    tr("Purple") to Color(0xFF7C4DFF),
    tr("Yellow") to Color(0xFFFFB21D),
    tr("Orange") to Color(0xFFFF5722),
    tr("Pink") to Color(0xFFE91E63),
    tr("Teal") to Color(0xFF00BCD4),
)

/** 按下标取主题色；默认绿色（下标 0）。不再有 null / Default 系统壁纸取色。 */
fun keyColorFor(index: Int): Color = KeyColors.getOrNull(index)?.second ?: KeyColors[0].second

/**
 * 固定用户选择的 keyColor 生成配色：不读取系统动态色 / 壁纸。
 *
 * Miuix 的 keyColor 种子生成 API 挂在 [ColorSchemeMode.MonetSystem] /
 * [ColorSchemeMode.MonetLight] / [ColorSchemeMode.MonetDark] 上；当 keyColor 非空时，
 * [ThemeController] 直接按该种子派生配色，不会回退到平台壁纸动态取色。
 */
fun fixedKeyColorController(
    mode: ColorSchemeMode,
    keyColor: Color,
    isDark: Boolean? = null,
): ThemeController = ThemeController(
    colorSchemeMode = mode,
    keyColor = keyColor,
    colorSpec = ThemeColorSpec.Spec2021,
    paletteStyle = ThemePaletteStyle.TonalSpot,
    isDark = isDark,
)

// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 设计 token 的 Compose / Miuix 映射（纯 Compose，不依赖 egui-native）。

package com.elegantgeek.egui.ext

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * EGUI 设计 token → Compose / Miuix 的单一映射入口。
 * 数值与 egui-native 的 `EgDimens / EgRadii / EgDurations / EgType` 保持一致（28·24·16 圆角层级、单一强调色等）。
 */
object EgTokens {
    // ---- 颜色（单一强调色）----
    val AccentLight = Color(0xFF12A45C)
    val AccentDark = Color(0xFF3AD67F)

    // ---- 圆角层级 28 > 24 > 16 ----
    val CardCorner: Dp = 28.dp
    val GroupCorner: Dp = 24.dp
    val RowCorner: Dp = 16.dp

    // ---- 尺寸 ----
    val PageSide: Dp = 16.dp
    val PageBottom: Dp = 32.dp
    val CardGap: Dp = 14.dp
    val RowGap: Dp = 10.dp
    val RowHeight: Dp = 52.dp
    val DotSize: Dp = 8.dp
    val DotGap: Dp = 10.dp
    val CardPadding: Dp = 18.dp
    val CardHeaderPadding: Dp = 20.dp
    val SectionLabelTop: Dp = 14.dp
    val PopupCorner: Dp = 28.dp
    val PopupButtonHeight: Dp = 50.dp

    // ---- 时长（毫秒）----
    const val TOGGLE_MS: Int = 180
    const val POPUP_ENTER_MS: Int = 320
    const val POPUP_EXIT_MS: Int = 180

    // ---- 字体层级（sp）----
    val PageTitle: TextUnit = 32.sp
    val CardTitle: TextUnit = 17.sp
    val GroupTitle: TextUnit = 16.sp
    val RowTitle: TextUnit = 15.sp
    val Body: TextUnit = 15.sp
    val Caption: TextUnit = 12.5f.sp
    val Label: TextUnit = 11.5f.sp
    val Small: TextUnit = 10.5f.sp

    /** 由夜/日模式生成 EGUI 调色板（单一强调色 + 灰阶）。 */
    fun palette(night: Boolean, accent: Color? = null): EgPalette {
        val a = accent ?: if (night) AccentDark else AccentLight
        return if (night) {
            EgPalette(
                night = true,
                accent = a,
                onAccent = Color(0xFF062716),
                bg = Color(0xFF0C0E0D),
                ink = Color(0xFFF3F5F4),
                soft = Color(0xFF9BA29F),
                faint = Color(0xFF6B716E),
                hair = Color(0xFF262B29),
                rowFill = Color(0xFF151917),
                solidTop = Color(0xFF171B19),
                ghostButtonFill = Color(0xFF1E2421),
            )
        } else {
            EgPalette(
                night = false,
                accent = a,
                onAccent = Color(0xFFFFFFFF),
                bg = Color(0xFFF2F4F3),
                ink = Color(0xFF121615),
                soft = Color(0xFF6E7773),
                faint = Color(0xFFA3ABA7),
                hair = Color(0xFFE3E8E5),
                rowFill = Color(0xFFE9EEEC),
                solidTop = Color(0xFFFFFFFF),
                ghostButtonFill = Color(0xFFE7ECE9),
            )
        }
    }

    /** EGUI 调色板 → Miuix `Colors`，把唯一强调色映射到 Miuix primary 体系。 */
    fun miuixColors(p: EgPalette): Colors {
        val base = if (p.night) darkColorScheme() else lightColorScheme()
        return base.copy(
            primary = p.accent,
            onPrimary = p.onAccent,
            primaryVariant = p.accent,
            onPrimaryVariant = p.onAccent,
            primaryContainer = p.accent,
            onPrimaryContainer = p.onAccent,
            background = p.bg,
            onBackground = p.ink,
            onBackgroundVariant = p.soft,
            surface = p.bg,
            onSurface = p.ink,
            surfaceVariant = p.rowFill,
            onSurfaceSecondary = p.soft,
            onSurfaceVariantSummary = p.soft,
            onSurfaceVariantActions = p.soft,
            surfaceContainer = p.solidTop,
            onSurfaceContainer = p.ink,
            onSurfaceContainerVariant = p.soft,
            dividerLine = p.hair,
        )
    }
}

/** EGUI 皮肤调色板（全是 Compose Color，可用于 Miuix 主题与组件）。 */
data class EgPalette(
    val night: Boolean,
    val accent: Color,
    val onAccent: Color,
    val bg: Color,
    val ink: Color,
    val soft: Color,
    val faint: Color,
    val hair: Color,
    val rowFill: Color,
    val solidTop: Color,
    val ghostButtonFill: Color,
)

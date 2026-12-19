// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI Ext: EGUI 设计 token 的 Compose / Miuix 映射。

package com.elegantgeek.egui.ext

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elegantgeek.egui.EgColor
import com.elegantgeek.egui.EgDimens
import com.elegantgeek.egui.EgDurations
import com.elegantgeek.egui.EgRadii
import com.elegantgeek.egui.EgSkin
import com.elegantgeek.egui.EgType
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * EGUI 设计 token → Compose / Miuix 的单一映射入口。
 *
 * 数值唯一出处仍是 egui-native 的 `EgDimens / EgRadii / EgDurations / EgType`（单测锁住），
 * 这里只做单位换算与 Miuix 色彩映射，不再定义第二份魔法数字。
 */
object EgTokens {
    // ---- 颜色（单一强调色）----
    const val ACCENT_LIGHT: Long = 0xFF12A45C
    const val ACCENT_DARK: Long = 0xFF3AD67F

    val AccentLight = Color(ACCENT_LIGHT)
    val AccentDark = Color(ACCENT_DARK)

    // ---- 圆角层级 28 > 24 > 16 ----
    val CardCorner: Dp = EgRadii.CARD_DP.dp
    val PanelCorner: Dp = EgRadii.PANEL_DP.dp
    val GroupCorner: Dp = EgRadii.GROUP_DP.dp
    val RowCorner: Dp = EgRadii.ROW_DP.dp

    // ---- 尺寸 ----
    val PageSide: Dp = EgDimens.PAGE_SIDE_DP.dp
    val PageBottom: Dp = EgDimens.PAGE_BOTTOM_DP.dp
    val CardGap: Dp = EgDimens.CARD_GAP_DP.dp
    val RowGap: Dp = EgDimens.ROW_GAP_DP.dp
    val RowHeight: Dp = EgDimens.ROW_HEIGHT_DP.dp
    val GroupHeaderHeight: Dp = EgDimens.GROUP_HEADER_HEIGHT_DP.dp
    val ChildRowHeight: Dp = EgDimens.CHILD_ROW_HEIGHT_DP.dp
    val DotSize: Dp = EgDimens.DOT_SIZE_DP.dp
    val DotGap: Dp = EgDimens.DOT_GAP_DP.dp
    val CardPadding: Dp = EgDimens.CARD_PADDING_DP.dp
    val CardHeaderPadding: Dp = EgDimens.CARD_HEADER_PADDING_DP.dp
    val SectionLabelTop: Dp = EgDimens.SECTION_LABEL_TOP_DP.dp
    val StarButtonSize: Dp = EgDimens.STAR_BUTTON_DP.dp
    val StarGlyphRatio: Float = EgDimens.STAR_GLYPH_RATIO
    val StarBallRatio: Float = EgDimens.STAR_BALL_RATIO
    val StarRimRatio: Float = EgDimens.STAR_RIM_RATIO
    val StarRimMin: Dp = EgDimens.STAR_RIM_MIN_DP.dp
    val StarBezierK: Float = EgDimens.STAR_BEZIER_K
    val StarPressScale: Float = EgDurations.STAR_PRESS_SCALE
    val StarPressGlyphScale: Float = EgDurations.STAR_PRESS_GLYPH_SCALE
    val StarDisabledAlpha: Float = EgDurations.STAR_DISABLED_ALPHA

    // ---- 时长（毫秒）----
    val ToggleMs: Int = EgDurations.TOGGLE_MS.toInt()
    val PressDownMs: Int = EgDurations.PRESS_DOWN_MS.toInt()
    val PressUpMs: Int = EgDurations.PRESS_UP_MS.toInt()
    val CardExpandMs: Int = EgDurations.CARD_EXPAND_MS.toInt()
    val PageSwitchMs: Int = EgDurations.PAGE_SWITCH_MS.toInt()

    // ---- 字体层级（sp）----
    val PageTitle: TextUnit = EgType.PAGE_TITLE_SP.sp
    val CardTitle: TextUnit = EgType.CARD_TITLE_SP.sp
    val GroupTitle: TextUnit = EgType.GROUP_TITLE_SP.sp
    val RowTitle: TextUnit = EgType.ROW_TITLE_SP.sp
    val Body: TextUnit = EgType.BODY_SP.sp
    val Caption: TextUnit = EgType.CAPTION_SP.sp
    val Meta: TextUnit = EgType.META_SP.sp
    val Label: TextUnit = EgType.LABEL_SP.sp
    val Small: TextUnit = EgType.SMALL_SP.sp

    /** EGUI `EgSkin`（ARGB Int 配色）→ Miuix `Colors`，把唯一强调色映射到 Miuix primary 体系。 */
    fun miuixColors(skin: EgSkin): Colors {
        val base = if (skin.night) darkColorScheme() else lightColorScheme()
        val accent = Color(skin.accent)
        val onAccent = Color(EgColor.inkOn(skin.accent))
        return base.copy(
            primary = accent,
            onPrimary = onAccent,
            primaryVariant = accent,
            onPrimaryVariant = accent,
            primaryContainer = accent,
            onPrimaryContainer = onAccent,
            background = Color(skin.bg),
            onBackground = Color(skin.ink),
            onBackgroundVariant = Color(skin.soft),
            surface = Color(skin.bg),
            onSurface = Color(skin.ink),
            surfaceVariant = Color(skin.rowFill),
            onSurfaceSecondary = Color(skin.soft),
            onSurfaceVariantSummary = Color(skin.soft),
            onSurfaceVariantActions = Color(skin.soft),
            surfaceContainer = Color(skin.solidTop),
            onSurfaceContainer = Color(skin.ink),
            onSurfaceContainerVariant = Color(skin.soft),
            dividerLine = Color(skin.hair),
        )
    }
}

/** 把 EGUI 的三档 `EgSkin` 转成 Miuix 配色。 */
fun EgSkin.toMiuixColors(): Colors = EgTokens.miuixColors(this)

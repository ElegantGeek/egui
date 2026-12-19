// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 设计语言的 Miuix / Compose 重画版组件。

package com.elegantgeek.egui.ext

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** EGUI 设计 token 的 Miuix 强调色。 */
val eguiAccent: Color
    @Composable get() = Color(LocalEgSkin.current.accent)

/** 圆角卡片（EGUI `CARD_DP=28` 层级），承载若干设置行 / 开关行。 */
@Composable
fun EgSectionCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = EgTokens.CardCorner,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = cornerRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        if (title != null) {
            Text(
                text = title,
                modifier = Modifier.padding(
                    start = EgTokens.CardHeaderPadding,
                    end = EgTokens.CardHeaderPadding,
                    top = 14.dp,
                    bottom = 6.dp,
                ),
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                fontSize = EgTokens.Caption,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(modifier = Modifier.padding(vertical = 4.dp), content = content)
    }
}

/** 圆角组条（EGUI `GROUP_DP=24` 层级）。 */
@Composable
fun EgGroupCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    cornerRadius: Dp = EgTokens.GroupCorner,
    content: @Composable ColumnScope.() -> Unit,
) = EgSectionCard(modifier = modifier, cornerRadius = cornerRadius, title = title, content = content)

/** 左侧状态点（8dp / 9dp）。 */
@Composable
fun EgStatusDot(
    color: Color = Color(LocalEgSkin.current.accent),
    size: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(end = EgTokens.DotGap)
            .size(size)
            .background(color, CircleShape),
    )
}

/** 设置行：状态点 + 标题（可带副标题）+ 右侧状态文字，基于 Miuix `BasicComponent`。 */
@Composable
fun EgSettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    status: String? = null,
    showDot: Boolean = true,
    dotColor: Color? = null,
    statusColor: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val skin = LocalEgSkin.current
    BasicComponent(
        modifier = modifier.heightIn(min = EgTokens.RowHeight),
        title = title,
        summary = subtitle,
        startAction = if (showDot) {
            { EgStatusDot(color = dotColor ?: Color(skin.accent)) }
        } else {
            null
        },
        endActions = if (status != null) {
            {
                Text(
                    text = status,
                    modifier = Modifier.padding(end = 12.dp),
                    color = statusColor ?: Color(skin.soft),
                    fontSize = EgTokens.Label,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            null
        },
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        onClick = onClick,
    )
}

/** 开关行：整条可点，右侧状态文字 + Miuix `Switch`，基于 `SwitchPreference`。 */
@Composable
fun EgSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    SwitchPreference(
        checked = checked,
        onCheckedChange = onCheckedChange,
        title = title,
        modifier = modifier.heightIn(min = EgTokens.RowHeight),
        summary = subtitle ?: if (checked) "已开启" else "未开启",
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        enabled = enabled,
    )
}

/** 卡片内小标题 / 标签。 */
@Composable
fun EgSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.padding(top = EgTokens.SectionLabelTop, bottom = 6.dp),
        color = Color(LocalEgSkin.current.soft),
        fontSize = EgTokens.Label,
        fontWeight = FontWeight.Bold,
    )
}

/** 主 / 次按钮条：玻璃感底色 + 强调色文字（或 Miuix primary 实心），圆角取高度一半。 */
@Composable
fun EgActionBar(
    primaryText: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryText: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    primaryEnabled: Boolean = true,
) {
    val skin = LocalEgSkin.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (secondaryText != null) {
            TextButton(
                text = secondaryText,
                onClick = { onSecondaryClick?.invoke() },
                modifier = Modifier.weight(1f).height(EgTokens.RowHeight),
                cornerRadius = 26.dp,
                colors = ButtonDefaults.textButtonColors(
                    color = Color(skin.ghostButtonFill),
                    textColor = Color(skin.accent),
                ),
            )
        }
        TextButton(
            text = primaryText,
            onClick = onPrimaryClick,
            modifier = Modifier.weight(1f).height(EgTokens.RowHeight),
            enabled = primaryEnabled,
            cornerRadius = 26.dp,
            colors = ButtonDefaults.textButtonColorsPrimary(),
        )
    }
}

/** 圆角横幅卡片（展示 token / 色板 / 说明信息）。 */
@Composable
fun EgInfoCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = EgTokens.CardCorner,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = cornerRadius,
        insideMargin = PaddingValues(EgTokens.CardPadding),
        content = content,
    )
}

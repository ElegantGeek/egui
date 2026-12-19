// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// 「EGUI 扩展」演示页：Miuix 化的 Compose 组件 + AndroidView 嵌入的 egui-native 原生组件。

package com.elegantgeek.egui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.elegantgeek.egui.EgThemeMode
import com.elegantgeek.egui.ext.EgActionBar
import com.elegantgeek.egui.ext.EgGroupCard
import com.elegantgeek.egui.ext.EgInfoCard
import com.elegantgeek.egui.ext.EgNativeGhostButton
import com.elegantgeek.egui.ext.EgNativeRow
import com.elegantgeek.egui.ext.EgNativeStarGlassButton
import com.elegantgeek.egui.ext.EgNativeToggleRow
import com.elegantgeek.egui.ext.EgSectionCard
import com.elegantgeek.egui.ext.EgSectionLabel
import com.elegantgeek.egui.ext.EgSettingRow
import com.elegantgeek.egui.ext.EgStarGlassButton
import com.elegantgeek.egui.ext.EgSwitchRow
import com.elegantgeek.egui.ext.EgTokens
import com.elegantgeek.egui.ext.EguiTheme
import com.elegantgeek.egui.ext.LocalEgSkin
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun EguiExtPage(padding: PaddingValues = PaddingValues(0.dp)) {
    val appState = LocalAppState.current
    val mode = when (appState.colorMode) {
        1, 4 -> EgThemeMode.LIGHT
        2, 5, 6 -> EgThemeMode.DARK
        else -> EgThemeMode.SYSTEM
    }
    EguiTheme(mode = mode) {
        val skin = LocalEgSkin.current
        val colors = MiuixTheme.colorScheme
        var wifi by remember { mutableStateOf(true) }
        var notifications by remember { mutableStateOf(false) }
        var nativeToggle by remember { mutableStateOf(true) }
        var totalClicks by remember { mutableIntStateOf(0) }
        var starClicks by remember { mutableIntStateOf(0) }
        var nativeStarClicks by remember { mutableIntStateOf(0) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = EgTokens.PageSide,
                    end = EgTokens.PageSide,
                    top = 24.dp,
                    bottom = EgTokens.PageBottom,
                ),
                verticalArrangement = Arrangement.spacedBy(EgTokens.CardGap),
            ) {
                item(key = "header") {
                    Text(
                        text = "EGUI 扩展",
                        color = colors.onBackground,
                        fontSize = EgTokens.PageTitle,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "egui-ext（Miuix 化 Compose 组件）+ egui-native（AndroidView 嵌入）",
                        modifier = Modifier.padding(top = 4.dp),
                        color = colors.onSurfaceVariantSummary,
                        fontSize = EgTokens.Caption,
                    )
                }

                item(key = "tokens") {
                    EgInfoCard {
                        EgSectionLabel("设计 Token · 单一强调色")
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(
                                Color(skin.bg),
                                Color(skin.ink),
                                Color(skin.soft),
                                Color(skin.faint),
                                Color(skin.accent),
                            ).forEach { c ->
                                Box(
                                    Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(c),
                                )
                            }
                        }
                        Text(
                            text = "圆角 28 · 24 · 16 ｜ 行高 52dp ｜ 开关 180ms ｜ 强调色 #${Integer.toHexString(skin.accent)}",
                            modifier = Modifier.padding(top = 10.dp),
                            color = colors.onSurfaceVariantSummary,
                            fontSize = EgTokens.Small,
                        )
                    }
                }

                item(key = "pref") {
                    EgSectionCard(title = "Miuix 化 · 设置行 / 开关行") {
                        EgSettingRow(
                            title = "Wi-Fi",
                            subtitle = "已连接 EG-5G",
                            status = if (wifi) "已开启" else "未开启",
                            dotColor = if (wifi) Color(skin.accent) else Color(skin.faint),
                            statusColor = if (wifi) Color(skin.accent) else Color(skin.faint),
                            onClick = { wifi = !wifi },
                        )
                        EgSwitchRow(
                            title = "通知",
                            subtitle = "设置行与开关行均由 Miuix 组件重画",
                            checked = notifications,
                            onCheckedChange = { notifications = it },
                        )
                    }
                }

                item(key = "buttons") {
                    EgInfoCard {
                        EgSectionLabel("Miuix 化 · 按钮（TextButton，药丸圆角）")
                        Text(
                            text = "已点击 $totalClicks 次",
                            modifier = Modifier.padding(bottom = 10.dp),
                            color = colors.onSurfaceVariantSummary,
                            fontSize = EgTokens.Caption,
                        )
                        EgActionBar(
                            primaryText = "主操作",
                            onPrimaryClick = { totalClicks++ },
                            secondaryText = "次要按钮",
                            onSecondaryClick = { totalClicks++ },
                        )
                    }
                }

                item(key = "star-compose") {
                    EgInfoCard {
                        EgSectionLabel("Miuix 化 · 星芒玻璃球（Compose Canvas 重画）")
                        Box(
                            modifier = Modifier.fillMaxWidth().height(168.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EgStarGlassButton(
                                size = EgTokens.StarButtonSize,
                                onClick = { starClicks++ },
                            )
                        }
                        Text(
                            text = "按压缩放 0.93 / 星芒 1.08（EGUI 弹簧 token）· 点击 $starClicks 次",
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.onSurfaceVariantSummary,
                            fontSize = EgTokens.Small,
                            fontWeight = FontWeight.Normal,
                        )
                    }
                }

                item(key = "native") {
                    EgSectionCard(title = "原生保留 · AndroidView 嵌入 egui-native") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EgNativeStarGlassButton(
                                size = 96.dp,
                                skin = skin,
                                onClick = { nativeStarClicks++ },
                            )
                        }
                        Text(
                            text = "EgStarGlassButton 原生版（Canvas 自绘）· 点击 $nativeStarClicks 次",
                            modifier = Modifier.padding(start = 18.dp, bottom = 8.dp),
                            color = colors.onSurfaceVariantSummary,
                            fontSize = EgTokens.Small,
                        )
                        EgNativeRow(
                            title = "EgRow · 原生设置行",
                            subtitle = "52dp 固定高度",
                            trailing = "已连接",
                            skin = skin,
                        )
                        EgNativeToggleRow(
                            title = "EgToggleRow · 原生开关行",
                            checked = nativeToggle,
                            onCheckedChange = { nativeToggle = it },
                            subtitle = "长按也可切换",
                            skin = skin,
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                            EgNativeGhostButton(
                                text = "EgGhostButton · 原生按钮",
                                skin = skin,
                                onClick = { nativeToggle = !nativeToggle },
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }

                item(key = "kept") {
                    EgGroupCard(title = "保留在 egui-native 的原生自绘 / 手势组件") {
                        Text(
                            text = "EgGlassPanel · EgLiquidGlass · EgCardDeck · EgDock · EgSwipeRow · EgSplitGroup · EgMorphView · EgShell · EgPage 等复杂原生 View 绘制与手势状态机完整保留在 egui-native（含测试与 docs），未改写绘制逻辑。",
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            color = colors.onSurfaceVariantSummary,
                            fontSize = EgTokens.Caption,
                        )
                    }
                }
            }
        }
    }
}

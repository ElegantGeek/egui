// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGM（MCP 服务）状态面板：纯 UI 组件。不含任何真实服务接入（无网络 / 端口 / 进程 / 线程），
// 全部可见文案由调用方通过 [EgEgmPanelTexts] 注入，组件只做渲染与回调。

package com.elegantgeek.egui.ext

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 一个 EGM 暴露的工具。name 为技术标识符，由调用方原样传入。 */
@Immutable
data class EgEgmTool(
    val name: String,
    val description: String,
    val readOnly: Boolean = true,
)

/** EGM 面板的展示状态。组件不读取或改变真实服务状态，只渲染本状态。 */
@Immutable
data class EgEgmPanelState(
    val running: Boolean = false,
    val host: String = "",
    val port: Int? = null,
    val adbCommand: String = "",
    val connectionHint: String? = null,
    val tools: List<EgEgmTool> = emptyList(),
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val error: String? = null,
    val statusMessage: String? = null,
    val lastRefreshed: String? = null,
)

/** EGM 面板可见文案；不传时默认使用 [EgStrings.egmPanelTexts] 内置中英文文案，可传自定义覆盖。 */
@Immutable
data class EgEgmPanelTexts(
    val statusLabel: String,
    val runningText: String,
    val stoppedText: String,
    val loadingText: String,
    val startAction: String,
    val stopAction: String,
    val refreshAction: String,
    val lastRefreshedLabel: String,
    val hostLabel: String,
    val portLabel: String,
    val adbSectionTitle: String,
    val adbEmptyText: String,
    val toolsTitle: String,
    val readOnlyBadge: String,
    val toolsEmptyText: String,
    val errorLabel: String,
)

/**
 * EGM MCP 服务状态面板（纯 UI）。
 *
 * 组件不持有真实服务实例：状态来自 [state]，启动 / 停止 / 刷新通过回调上抛，
 * 真实连接、端口监听与工具发现均由调用方实现。
 *
 * @param state 面板展示状态。
 * @param texts 面板文案；传 null（默认）时按 [LocalEgLanguage] 使用 SDK 内置中英文文案。
 * @param onStart 启动服务回调。
 * @param onStop 停止服务回调。
 * @param onRefresh 刷新回调。
 * @param modifier 外部布局修饰符。
 */
@Composable
fun EgEgmPanel(
    state: EgEgmPanelState,
    texts: EgEgmPanelTexts? = null,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolvedTexts = texts ?: EgStrings.egmPanelTexts(LocalEgLanguage.current)
    BoxWithConstraints(modifier = modifier) {
        val isWide = maxWidth >= EgPanelWideThreshold
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatusCard(
                        state = state,
                        texts = resolvedTexts,
                        onStart = onStart,
                        onStop = onStop,
                        onRefresh = onRefresh,
                        modifier = Modifier.weight(1f),
                    )
                    AddressCard(
                        state = state,
                        texts = resolvedTexts,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                StatusCard(
                    state = state,
                    texts = resolvedTexts,
                    onStart = onStart,
                    onStop = onStop,
                    onRefresh = onRefresh,
                )
                AddressCard(state = state, texts = resolvedTexts)
            }
            if (!state.statusMessage.isNullOrBlank()) {
                StatusBar(prefix = resolvedTexts.statusLabel, message = state.statusMessage, isError = false)
            }
            if (!state.error.isNullOrBlank()) {
                StatusBar(prefix = resolvedTexts.errorLabel, message = state.error, isError = true)
            }
            ToolsCard(state = state, texts = resolvedTexts)
        }
    }
}

/** 空地址 / 端口的占位符（纯符号，不承载自然语言文案）。 */
internal const val PlaceholderDash = "—"

@Composable
private fun StatusCard(
    state: EgEgmPanelState,
    texts: EgEgmPanelTexts,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusText = when {
        state.isLoading -> texts.loadingText
        state.running -> texts.runningText
        else -> texts.stoppedText
    }
    val dotColor = if (state.running) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = texts.statusLabel,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(modifier = Modifier.weight(1f))
                TextButton(
                    text = texts.refreshAction,
                    onClick = onRefresh,
                    enabled = !state.isBusy,
                    minHeight = 36.dp,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = statusText,
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (!state.lastRefreshed.isNullOrBlank()) {
                Text(
                    text = "${texts.lastRefreshedLabel} ${state.lastRefreshed}",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (state.running) {
                TextButton(
                    text = texts.stopAction,
                    onClick = onStop,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        textColor = MiuixTheme.colorScheme.onErrorContainer,
                    ),
                )
            } else {
                TextButton(
                    text = texts.startAction,
                    onClick = onStart,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun AddressCard(
    state: EgEgmPanelState,
    texts: EgEgmPanelTexts,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AddressRow(label = texts.hostLabel, value = state.host.ifBlank { PlaceholderDash })
            AddressRow(
                label = texts.portLabel,
                value = state.port?.toString() ?: PlaceholderDash,
            )
            Text(
                text = texts.adbSectionTitle,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = state.adbCommand.ifBlank { texts.adbEmptyText },
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (!state.connectionHint.isNullOrBlank()) {
                Text(
                    text = state.connectionHint,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun AddressRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ToolsCard(
    state: EgEgmPanelState,
    texts: EgEgmPanelTexts,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = texts.toolsTitle,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            when {
                state.isLoading -> Text(
                    text = texts.loadingText,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                state.tools.isEmpty() -> Text(
                    text = texts.toolsEmptyText,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                else -> state.tools.forEach { tool -> ToolRow(tool, texts) }
            }
        }
    }
}

@Composable
private fun ToolRow(
    tool: EgEgmTool,
    texts: EgEgmPanelTexts,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = tool.name,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.size(8.dp))
            if (tool.readOnly) {
                Text(
                    text = texts.readOnlyBadge,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Text(
            text = tool.description,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatusBar(
    prefix: String,
    message: String,
    isError: Boolean,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (prefix.isBlank()) message else "$prefix $message",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            style = MiuixTheme.textStyles.body2,
            color = if (isError) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface,
        )
    }
}

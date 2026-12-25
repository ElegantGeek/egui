// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGLC 日志查看面板：纯 UI 组件。不含任何真实日志 SDK 接入（无文件读写、无进程线程、无 JNI），
// 全部可见文案由调用方通过 [EgEglcPanelTexts] 注入，组件只做渲染、状态派生与回调。

package com.elegantgeek.egui.ext

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** EGLC 日志级别。显示名与配色由调用方 / 主题派生，枚举本身不承载可见文案。 */
@Immutable
enum class EgEglcLogLevel {
    Trace,
    Debug,
    Info,
    Warn,
    Error,
    Fatal,
}

/** 一条日志记录。时间、级别标签等均为调用方已备好的展示文本。 */
@Immutable
data class EgEglcLogEntry(
    val id: String,
    val time: String,
    val level: EgEglcLogLevel,
    val source: String? = null,
    val message: String,
    val details: String? = null,
)

/** 日志统计项。所有字段均为调用方已格式化好的显示文本，组件不做单位 / 时间换算。 */
@Immutable
data class EgEglcPanelStats(
    val records: String,
    val bytes: String,
    val segments: String,
    val dropped: String,
    val queued: String,
    val failedWrites: String,
    val oldest: String,
    val newest: String,
)

/** EGLC 面板的展示状态。过滤结果由 [visibleEntries] 纯派生，供渲染与单测共用。 */
@Immutable
data class EgEglcPanelState(
    val stats: EgEglcPanelStats? = null,
    val entries: List<EgEglcLogEntry> = emptyList(),
    val query: String = "",
    val levelFilter: EgEglcLogLevel? = null,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val error: String? = null,
    val statusMessage: String? = null,
    val showClearConfirm: Boolean = false,
) {
    /** 按关键字（不区分大小写，匹配 message / source / details）与级别过滤后的可见记录。 */
    val visibleEntries: List<EgEglcLogEntry>
        get() {
            val keyword = query.trim().lowercase()
            return entries.filter { entry ->
                (levelFilter == null || entry.level == levelFilter) &&
                    (keyword.isEmpty() || entry.matchesKeyword(keyword))
            }
        }
}

/** [EgEglcLogEntry] 内部关键字匹配：全部为空安全、不区分大小写。 */
private fun EgEglcLogEntry.matchesKeyword(keyword: String): Boolean =
    message.lowercase().contains(keyword) ||
        source?.lowercase()?.contains(keyword) == true ||
        details?.lowercase()?.contains(keyword) == true

/** EGLC 面板全部可见文案；字段无默认英文文案，调用方必须按目标语言提供。 */
@Immutable
data class EgEglcPanelTexts(
    val statsTitle: String,
    val labelRecords: String,
    val labelBytes: String,
    val labelSegments: String,
    val labelDropped: String,
    val labelQueued: String,
    val labelFailedWrites: String,
    val labelOldest: String,
    val labelNewest: String,
    val searchPlaceholder: String,
    val levelAll: String,
    val levelLabels: Map<EgEglcLogLevel, String>,
    val actionsTitle: String,
    val actionRefresh: String,
    val actionExport: String,
    val actionClear: String,
    val listTitle: String,
    val emptyText: String,
    val noMatchText: String,
    val loadingText: String,
    val errorLabel: String,
    val statusLabel: String,
    val clearDialogTitle: String,
    val clearDialogSummary: String,
    val clearDialogCancel: String,
    val clearDialogConfirm: String,
)

/**
 * EGLC 日志查看面板（纯 UI）。
 *
 * 组件不持有真实日志数据源：输入状态来自 [state]，用户操作通过回调上抛，
 * 刷新 / 导出 / 清空等真实动作由调用方实现。
 *
 * @param state 面板展示状态。
 * @param texts 面板全部可见文案。
 * @param onQueryChange 搜索关键字变化回调。
 * @param onLevelFilterChange 级别筛选变化回调；传入 null 表示清除级别筛选。
 * @param onRefresh 刷新按钮回调。
 * @param onExport 导出按钮回调。
 * @param onClearRequest 清空按钮回调（由调用方弹出确认弹窗）。
 * @param onClearDismiss 清空确认弹窗取消 / 外部关闭回调。
 * @param onClearConfirm 清空确认回调。
 * @param modifier 外部布局修饰符。
 */
@Composable
fun EgEglcPanel(
    state: EgEglcPanelState,
    texts: EgEglcPanelTexts,
    onQueryChange: (String) -> Unit,
    onLevelFilterChange: (EgEglcLogLevel?) -> Unit,
    onRefresh: () -> Unit,
    onExport: () -> Unit,
    onClearRequest: () -> Unit,
    onClearDismiss: () -> Unit,
    onClearConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val isWide = maxWidth >= EgPanelWideThreshold
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.stats?.let { stats ->
                StatsCard(stats = stats, texts = texts, isWide = isWide)
            }
            FilterCard(
                state = state,
                texts = texts,
                onQueryChange = onQueryChange,
                onLevelFilterChange = onLevelFilterChange,
            )
            ActionsCard(
                texts = texts,
                isBusy = state.isBusy,
                onRefresh = onRefresh,
                onExport = onExport,
                onClearRequest = onClearRequest,
            )
            if (!state.statusMessage.isNullOrBlank()) {
                InfoBar(prefix = texts.statusLabel, message = state.statusMessage, isError = false)
            }
            if (!state.error.isNullOrBlank()) {
                InfoBar(prefix = texts.errorLabel, message = state.error, isError = true)
            }
            LogListCard(
                state = state,
                texts = texts,
            )
        }
    }

    GlassDialog(
        onDismissRequest = onClearDismiss,
        show = state.showClearConfirm,
        backdrop = null,
        title = texts.clearDialogTitle,
        summary = texts.clearDialogSummary,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassDialogButton(
                onClick = onClearDismiss,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = texts.clearDialogCancel, style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = onClearConfirm,
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Destructive,
            ) {
                Text(text = texts.clearDialogConfirm, style = MiuixTheme.textStyles.button)
            }
        }
    }
}

/** 宽屏断点（dp）：达到该宽度时统计项 / 状态卡按两列排布。 */
internal val EgPanelWideThreshold = 600.dp

@Composable
private fun StatsCard(
    stats: EgEglcPanelStats,
    texts: EgEglcPanelTexts,
    isWide: Boolean,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = texts.statsTitle,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            val rows = listOf(
                texts.labelRecords to stats.records,
                texts.labelBytes to stats.bytes,
                texts.labelSegments to stats.segments,
                texts.labelDropped to stats.dropped,
                texts.labelQueued to stats.queued,
                texts.labelFailedWrites to stats.failedWrites,
                texts.labelOldest to stats.oldest,
                texts.labelNewest to stats.newest,
            )
            if (isWide) {
                rows.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        pair.forEachIndexed { index, row ->
                            StatRow(
                                label = row.first,
                                value = row.second,
                                modifier = Modifier.weight(1f).padding(end = if (index == 0) 12.dp else 0.dp),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            } else {
                rows.forEach { row ->
                    StatRow(label = row.first, value = row.second)
                }
            }
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
private fun FilterCard(
    state: EgEglcPanelState,
    texts: EgEglcPanelTexts,
    onQueryChange: (String) -> Unit,
    onLevelFilterChange: (EgEglcLogLevel?) -> Unit,
) {
    val textState = rememberTextFieldState(initialText = state.query)
    LaunchedEffect(state.query) {
        if (textState.text != state.query) {
            textState.setTextAndPlaceCursorAtEnd(state.query)
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text }
            .distinctUntilChanged()
            .collect { onQueryChange(it.toString()) }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextField(
                state = textState,
                modifier = Modifier.fillMaxWidth(),
                label = texts.searchPlaceholder,
                useLabelAsPlaceholder = true,
                enabled = !state.isBusy,
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LevelChip(
                    label = texts.levelAll,
                    selected = state.levelFilter == null,
                    enabled = !state.isBusy,
                    onClick = { onLevelFilterChange(null) },
                )
                EgEglcLogLevel.entries.forEach { level ->
                    LevelChip(
                        label = texts.levelLabels[level] ?: level.name,
                        selected = state.levelFilter == level,
                        enabled = !state.isBusy,
                        onClick = { onLevelFilterChange(level) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    TextButton(
        text = label,
        onClick = onClick,
        enabled = enabled,
        colors = if (selected) {
            ButtonDefaults.textButtonColors(
                color = MiuixTheme.colorScheme.primaryContainer,
                textColor = MiuixTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            ButtonDefaults.textButtonColors()
        },
        minHeight = 36.dp,
    )
}

@Composable
private fun ActionsCard(
    texts: EgEglcPanelTexts,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onExport: () -> Unit,
    onClearRequest: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = texts.actionsTitle,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = texts.actionRefresh,
                    onClick = onRefresh,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = texts.actionExport,
                    onClick = onExport,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                )
            }
            TextButton(
                text = texts.actionClear,
                onClick = onClearRequest,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(
                    color = MiuixTheme.colorScheme.errorContainer,
                    textColor = MiuixTheme.colorScheme.onErrorContainer,
                ),
            )
        }
    }
}

@Composable
private fun InfoBar(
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

@Composable
private fun LogListCard(
    state: EgEglcPanelState,
    texts: EgEglcPanelTexts,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = texts.listTitle,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            when {
                state.isLoading -> CenterMessage(text = texts.loadingText, loading = true)
                state.entries.isEmpty() -> CenterMessage(text = texts.emptyText, loading = false)
                state.visibleEntries.isEmpty() -> CenterMessage(text = texts.noMatchText, loading = false)
                else -> state.visibleEntries.forEach { entry -> LogEntryRow(entry, texts) }
            }
        }
    }
}

@Composable
private fun CenterMessage(text: String, loading: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            InfiniteProgressIndicator()
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun LogEntryRow(
    entry: EgEglcLogEntry,
    texts: EgEglcPanelTexts,
) {
    val levelColor = when (entry.level) {
        EgEglcLogLevel.Error, EgEglcLogLevel.Fatal -> MiuixTheme.colorScheme.error
        EgEglcLogLevel.Warn -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = texts.levelLabels[entry.level] ?: entry.level.name,
                style = MiuixTheme.textStyles.footnote1,
                color = levelColor,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = entry.time,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Text(
            text = entry.message,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!entry.source.isNullOrBlank()) {
            Text(
                text = entry.source,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!entry.details.isNullOrBlank()) {
            Text(
                text = entry.details,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGLC log viewer: Miuix statistics, recent records, export/share and clear.
// All EGLC I/O runs on Dispatchers.Default; Compose state is updated on Main.

@file:OptIn(ExperimentalScrollBarApi::class)

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elegantgeek.egui.app.log.EgLog
import com.elegantgeek.egui.app.log.EgLogMcpStatus
import com.elegantgeek.egui.app.log.EgLogRecord
import com.elegantgeek.egui.app.log.EgLogStats
import com.elegantgeek.egui.app.log.formatLogTimestamp
import com.elegantgeek.egui.i18n.tr
import component.BackNavigationIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme
import utils.AdaptiveTopAppBar
import utils.BlurredBar
import utils.pageContentPadding
import utils.pageScrollModifiers
import utils.rememberBlurBackdrop

@Composable
fun LogPage(
    padding: PaddingValues,
) {
    val appState = LocalAppState.current
    val isWideScreen = LocalIsWideScreen.current
    val navigator = LocalNavigator.current
    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var stats by remember { mutableStateOf(EgLogStats()) }
    var records by remember { mutableStateOf(emptyList<EgLogRecord>()) }
    var mcpStatus by remember { mutableStateOf(EgLogMcpStatus()) }
    var lastExportPath by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    suspend fun refreshOnDefault() {
        val (nextStats, page, nextMcp) = withContext(Dispatchers.Default) {
            Triple(EgLog.stats(), EgLog.recent(limit = 100), EgLog.mcpStatus())
        }
        stats = nextStats
        records = page.items
        mcpStatus = nextMcp
        page.error?.let { error ->
            status = tr("Query failed: $error", "查询失败：$error")
        }
        nextStats.error?.let { error ->
            status = tr("Logger unavailable: $error", "日志组件不可用：$error")
        }
    }

    fun launchAction(block: suspend () -> Unit) {
        if (busy) return
        scope.launch {
            busy = true
            try {
                block()
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        EgLog.event("ui.log.open", "start", "log_page_open")
        busy = true
        try {
            refreshOnDefault()
        } finally {
            busy = false
        }
    }

    Scaffold(
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    title = tr("Logs", "日志"),
                    showTopAppBar = appState.showTopAppBar,
                    isWideScreen = isWideScreen,
                    scrollBehavior = topAppBarScrollBehavior,
                    color = barColor,
                    navigationIcon = {
                        BackNavigationIcon(onClick = { navigator.pop() })
                    },
                )
            }
        },
    ) { innerPadding ->
        val contentPadding = pageContentPadding(innerPadding, padding)
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.pageScrollModifiers(
                    appState.enableScrollEndHaptic,
                    appState.showTopAppBar,
                    topAppBarScrollBehavior,
                ),
                overscrollEffect = null,
                contentPadding = contentPadding,
            ) {
                item(key = "logsStatsTitle") {
                    SmallTitle(text = tr("Statistics", "统计"))
                }
                item(key = "logsStats") {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatRow(tr("Logger", "日志状态"), if (EgLog.isAvailable()) tr("Active", "正常") else tr("Unavailable", "不可用"))
                            StatRow(tr("Records", "记录数"), stats.records.toString())
                            StatRow(tr("Size", "占用"), tr("${stats.bytes} bytes", "${stats.bytes} 字节"))
                            StatRow(tr("Segments", "分段数"), stats.segments.toString())
                            StatRow(tr("Queued", "排队中"), stats.queued.toString())
                            StatRow(tr("Dropped", "已丢弃"), stats.dropped.toString())
                            StatRow(tr("Failed writes", "写入失败"), stats.failedWrites.toString())
                            StatRow(tr("Last failure", "最近失败"), stats.lastFailure.ifBlank { tr("None", "无") })
                            StatRow(tr("Oldest", "最早记录"), formatLogTimestamp(stats.oldestNs))
                            StatRow(tr("Newest", "最新记录"), formatLogTimestamp(stats.newestNs))
                            Text(
                                text = stats.dir.ifBlank { "—" },
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            StatRow(
                                tr("MCP", "MCP 服务"),
                                when {
                                    mcpStatus.running -> tr("Running", "运行中")
                                    mcpStatus.error != null -> tr("Unavailable", "不可用")
                                    else -> tr("Stopped", "未启动")
                                },
                            )
                            Text(
                                text = if (mcpStatus.running) mcpStatus.url else "—",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            if (mcpStatus.running) {
                                Text(
                                    text = tr(
                                        "ADB: adb forward tcp:17321 tcp:${mcpStatus.port}",
                                        "ADB：adb forward tcp:17321 tcp:${mcpStatus.port}",
                                    ),
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }

                item(key = "logsActionsTitle") {
                    SmallTitle(text = tr("Actions", "操作"))
                }
                item(key = "logsActions") {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TextButton(
                                    text = tr("Refresh", "刷新"),
                                    onClick = {
                                        launchAction {
                                            refreshOnDefault()
                                            status = tr("Refreshed", "已刷新")
                                        }
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    text = tr("Export JSONL", "导出 JSONL"),
                                    onClick = {
                                        launchAction {
                                            val result = withContext(Dispatchers.Default) {
                                                EgLog.exportDefault()
                                            }
                                            if (result.ok) {
                                                lastExportPath = result.path
                                                EgLog.event("log.export", "end", "export", mapOf("count" to result.count))
                                                refreshOnDefault()
                                                status = tr(
                                                    "Exported ${result.count} records\n${result.path}",
                                                    "已导出 ${result.count} 条记录\n${result.path}",
                                                )
                                            } else {
                                                val error = result.error ?: "error"
                                                status = tr("Export failed: $error", "导出失败：$error")
                                            }
                                        }
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            TextButton(
                                text = tr("Share", "分享"),
                                onClick = {
                                    launchAction {
                                        var path = lastExportPath
                                        if (path.isBlank()) {
                                            val result = withContext(Dispatchers.Default) {
                                                EgLog.exportDefault()
                                            }
                                            if (result.ok) {
                                                path = result.path
                                                lastExportPath = path
                                            } else {
                                                val error = result.error ?: "error"
                                                status = tr("Export failed: $error", "导出失败：$error")
                                            }
                                        }
                                        if (path.isNotBlank()) {
                                            val shared = EgLog.shareFile(path, tr("Share logs", "分享日志"))
                                            if (shared) {
                                                EgLog.event("log.share", "end", "share")
                                            }
                                            status = if (shared) {
                                                tr("Share sheet opened", "已打开系统分享")
                                            } else {
                                                tr("No share target available", "没有可用的分享目标")
                                            }
                                            refreshOnDefault()
                                        }
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TextButton(
                                text = tr("Clear logs", "清空日志"),
                                onClick = { showClearDialog = true },
                                enabled = !busy && (stats.records > 0L || records.isNotEmpty()),
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.textButtonColors(
                                    color = MiuixTheme.colorScheme.errorContainer,
                                    textColor = MiuixTheme.colorScheme.onErrorContainer,
                                ),
                            )
                        }
                    }
                }

                if (status.isNotBlank()) {
                    item(key = "logsStatus") {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                        ) {
                            Text(
                                text = status,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                item(key = "logsRecentTitle") {
                    SmallTitle(text = tr("Recent records", "最近日志"))
                }
                if (records.isEmpty()) {
                    item(key = "logsEmpty") {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                        ) {
                            Text(
                                text = tr("No records yet", "暂无日志记录"),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    records.forEach { record ->
                        item(key = "log-${record.seq}-${record.tsNs}") {
                            LogRecordCard(record)
                        }
                    }
                }
                item(key = "logsBottomSpacer") { Spacer(modifier = Modifier.height(12.dp)) }
            }
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(lazyListState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding = contentPadding,
                topAppBarScrollBehavior = topAppBarScrollBehavior.takeIf { appState.showTopAppBar },
            )
        }
    }

    GlassDialog(
        show = showClearDialog,
        backdrop = backdrop,
        title = tr("Clear logs?", "清空日志？"),
        summary = tr(
            "All EGLC segments will be deleted from this device. This cannot be undone.",
            "将删除本机上的全部 EGLC 日志分段，且无法恢复。",
        ),
        onDismissRequest = { showClearDialog = false },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassDialogButton(
                onClick = { showClearDialog = false },
                modifier = Modifier.weight(1f),
            ) {
                Text(text = tr("Cancel", "取消"), style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    showClearDialog = false
                    launchAction {
                        val result = withContext(Dispatchers.Default) {
                            EgLog.clearAll()
                        }
                        if (result.ok) {
                            lastExportPath = ""
                            EgLog.event("log.clear", "end", "clear", mapOf("removed" to result.removed))
                            refreshOnDefault()
                            status = tr("Cleared ${result.removed} segments", "已清空 ${result.removed} 个分段")
                        } else {
                            val error = result.error ?: "error"
                            status = tr("Clear failed: $error", "清空失败：$error")
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text(text = tr("Clear", "清空"), style = MiuixTheme.textStyles.button)
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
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
private fun LogRecordCard(record: EgLogRecord) {
    val levelColor = when (record.level) {
        "fatal", "error" -> MiuixTheme.colorScheme.error
        "warn" -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = record.level.uppercase(),
                    style = MiuixTheme.textStyles.footnote1,
                    color = levelColor,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = formatLogTimestamp(record.tsNs),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Text(
                text = record.action,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (record.message.isNotBlank()) {
                Text(
                    text = record.message,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (record.fields.isNotBlank() && record.fields != "{}") {
                Text(
                    text = record.fields,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
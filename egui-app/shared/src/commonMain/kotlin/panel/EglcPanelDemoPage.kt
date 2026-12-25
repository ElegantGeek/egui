// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGLC 面板 Demo：纯内存假数据 + 纯 UI 演示，不接入真实日志 SDK，无文件读写 / 后台任务。

@file:OptIn(ExperimentalScrollBarApi::class)

package panel

import LocalAppState
import LocalIsWideScreen
import com.elegantgeek.egui.ext.EgEglcLogEntry
import com.elegantgeek.egui.ext.EgEglcLogLevel
import com.elegantgeek.egui.ext.EgEglcPanel
import com.elegantgeek.egui.ext.EgEglcPanelState
import com.elegantgeek.egui.ext.EgEglcPanelStats
import com.elegantgeek.egui.ext.EgEglcPanelTexts
import com.elegantgeek.egui.i18n.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme
import utils.AdaptiveTopAppBar
import utils.BlurredBar
import utils.pageContentPadding
import utils.pageScrollModifiers
import utils.rememberBlurBackdrop

/** EGLC 面板文案（双语，供组件与单测共用）。 */
fun eglcPanelTexts(): EgEglcPanelTexts = EgEglcPanelTexts(
    statsTitle = tr("Statistics", "统计"),
    labelRecords = tr("Records", "记录数"),
    labelBytes = tr("Size", "占用"),
    labelSegments = tr("Segments", "分段数"),
    labelDropped = tr("Dropped", "已丢弃"),
    labelQueued = tr("Queued", "排队中"),
    labelFailedWrites = tr("Failed writes", "写入失败"),
    labelOldest = tr("Oldest", "最早记录"),
    labelNewest = tr("Newest", "最新记录"),
    searchPlaceholder = tr("Search logs", "搜索日志"),
    levelAll = tr("All", "全部"),
    levelLabels = mapOf(
        EgEglcLogLevel.Trace to tr("Trace", "追踪"),
        EgEglcLogLevel.Debug to tr("Debug", "调试"),
        EgEglcLogLevel.Info to tr("Info", "信息"),
        EgEglcLogLevel.Warn to tr("Warn", "警告"),
        EgEglcLogLevel.Error to tr("Error", "错误"),
        EgEglcLogLevel.Fatal to tr("Fatal", "致命"),
    ),
    actionsTitle = tr("Actions", "操作"),
    actionRefresh = tr("Refresh", "刷新"),
    actionExport = tr("Export", "导出"),
    actionClear = tr("Clear logs", "清空日志"),
    listTitle = tr("Recent records", "最近日志"),
    emptyText = tr("No records yet", "暂无日志记录"),
    noMatchText = tr("No records match the filter", "没有匹配筛选条件的记录"),
    loadingText = tr("Loading…", "加载中…"),
    errorLabel = tr("Error", "错误"),
    statusLabel = tr("Status", "状态"),
    clearDialogTitle = tr("Clear logs?", "清空日志？"),
    clearDialogSummary = tr(
        "All sample records will be removed in this demo. This cannot be undone.",
        "本演示将移除全部示例记录，且无法恢复。",
    ),
    clearDialogCancel = tr("Cancel", "取消"),
    clearDialogConfirm = tr("Clear", "清空"),
)

/** 页面顶部说明卡文案。 */
fun eglcPanelDemoIntro(): String = tr(
    "This panel is a pure UI component. The records below are in-memory sample data; no real EGLC logger, file export or clearing is performed.",
    "本面板为纯 UI 组件；下方记录均为内存示例数据，不接入真实 EGLC 日志，也不会写入文件或清空真实日志。",
)

/** 示例日志：覆盖 Trace → Fatal 全部级别。 */
fun eglcPanelDemoEntries(): List<EgEglcLogEntry> = listOf(
    EgEglcLogEntry(
        id = "1",
        time = "09:12:40",
        level = EgEglcLogLevel.Trace,
        source = tr("ui.deck", "ui.deck"),
        message = tr("Deck gesture dispatched", "牌堆手势已派发"),
        details = null,
    ),
    EgEglcLogEntry(
        id = "2",
        time = "09:30:12",
        level = EgEglcLogLevel.Debug,
        source = tr("egui.state", "egui.state"),
        message = tr("State snapshot recorded", "状态快照已记录"),
        details = null,
    ),
    EgEglcLogEntry(
        id = "3",
        time = "10:05:51",
        level = EgEglcLogLevel.Info,
        source = tr("egui.panel", "egui.panel"),
        message = tr("Panel rendered successfully", "面板渲染完成"),
        details = null,
    ),
    EgEglcLogEntry(
        id = "4",
        time = "10:42:08",
        level = EgEglcLogLevel.Info,
        source = tr("egui.theme", "egui.theme"),
        message = tr("Theme color resolved", "主题色已解析"),
        details = null,
    ),
    EgEglcLogEntry(
        id = "5",
        time = "11:18:33",
        level = EgEglcLogLevel.Warn,
        source = tr("egui.blur", "egui.blur"),
        message = tr("Backdrop shader unavailable", "模糊着色器不可用"),
        details = tr("Falling back to opaque surface", "回退到不透明背景"),
    ),
    EgEglcLogEntry(
        id = "6",
        time = "11:47:02",
        level = EgEglcLogLevel.Error,
        source = tr("egui.panel", "egui.panel"),
        message = tr("Dialog action dropped", "对话框动作被丢弃"),
        details = tr("Confirm callback was not delivered", "确认回调未送达"),
    ),
    EgEglcLogEntry(
        id = "7",
        time = "11:59:26",
        level = EgEglcLogLevel.Fatal,
        source = tr("egui.render", "egui.render"),
        message = tr("Render pass interrupted", "渲染过程被中断"),
        details = null,
    ),
    EgEglcLogEntry(
        id = "8",
        time = "12:00:01",
        level = EgEglcLogLevel.Debug,
        source = tr("egui.search", "egui.search"),
        message = tr("Search query parsed", "搜索关键字已解析"),
        details = null,
    ),
)

/** 示例统计数据（字段均为已格式化好的展示文本）。 */
fun eglcPanelDemoStats(): EgEglcPanelStats = EgEglcPanelStats(
    records = "42",
    bytes = tr("12.4 KB", "12.4 KB"),
    segments = "6",
    dropped = "0",
    queued = "3",
    failedWrites = "0",
    oldest = "09:12:40",
    newest = "12:00:01",
)

/** 清空后的归零统计数据。 */
fun eglcPanelDemoEmptyStats(): EgEglcPanelStats = EgEglcPanelStats(
    records = "0",
    bytes = tr("0 KB", "0 KB"),
    segments = "0",
    dropped = "0",
    queued = "0",
    failedWrites = "0",
    oldest = "—",
    newest = "—",
)

/** EGLC 面板演示页：说明卡 + 纯 UI 面板，状态全部驻留内存。 */
@Composable
fun EglcPanelDemoPage(
    padding: PaddingValues,
) {
    val appState = LocalAppState.current
    val isWideScreen = LocalIsWideScreen.current
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val contentUnderTopBar by remember(lazyListState) {
        computedStateOf { lazyListState.canScrollBackward }
    }
    val scope = rememberCoroutineScope()

    var stats by remember { mutableStateOf(eglcPanelDemoStats()) }
    var entries by remember { mutableStateOf(eglcPanelDemoEntries()) }
    var query by remember { mutableStateOf("") }
    var levelFilter by remember { mutableStateOf<EgEglcLogLevel?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface

    Scaffold(
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    title = tr("EGLC Panel", "EGLC 面板"),
                    showTopAppBar = appState.showTopAppBar,
                    isWideScreen = isWideScreen,
                    scrollBehavior = topAppBarScrollBehavior,
                    isContentScrolled = contentUnderTopBar,
                    color = barColor,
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
                item(key = "eglcIntro") {
                    SmallTitle(text = tr("Demo note", "演示说明"))
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = eglcPanelDemoIntro(),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                    }
                }
                item(key = "eglcPanel") {
                    EgEglcPanel(
                        state = EgEglcPanelState(
                            stats = stats,
                            entries = entries,
                            query = query,
                            levelFilter = levelFilter,
                            isBusy = isBusy,
                            error = error,
                            statusMessage = statusMessage,
                            showClearConfirm = showClearConfirm,
                        ),
                        texts = eglcPanelTexts(),
                        onQueryChange = { query = it },
                        onLevelFilterChange = { levelFilter = it },
                        onRefresh = {
                            scope.launch {
                                isBusy = true
                                delay(500)
                                stats = eglcPanelDemoStats()
                                error = null
                                statusMessage = tr("Refreshed", "已刷新")
                                isBusy = false
                            }
                        },
                        onExport = {
                            scope.launch {
                                isBusy = true
                                delay(300)
                                statusMessage = tr(
                                    "Exported ${entries.size} records (demo only, nothing written to file)",
                                    "已导出 ${entries.size} 条记录（仅演示，未写入文件）",
                                )
                                isBusy = false
                            }
                        },
                        onClearRequest = { showClearConfirm = true },
                        onClearDismiss = { showClearConfirm = false },
                        onClearConfirm = {
                            showClearConfirm = false
                            scope.launch {
                                isBusy = true
                                delay(300)
                                entries = emptyList()
                                stats = eglcPanelDemoEmptyStats()
                                statusMessage = tr("Cleared", "已清空")
                                isBusy = false
                            }
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    )
                }
                item(key = "eglcSpacer") { Spacer(modifier = Modifier.height(12.dp)) }
            }
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(lazyListState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding = contentPadding,
                topAppBarScrollBehavior = topAppBarScrollBehavior.takeIf { appState.showTopAppBar },
            )
        }
    }
}

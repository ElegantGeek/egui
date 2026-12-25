// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGM 面板 Demo：纯内存假数据 + 纯 UI 演示，不接入真实 MCP 服务，无网络 / 端口 / 进程操作。

@file:OptIn(ExperimentalScrollBarApi::class)

package panel

import LocalAppState
import LocalIsWideScreen
import com.elegantgeek.egui.ext.EgEgmPanel
import com.elegantgeek.egui.ext.EgEgmPanelState
import com.elegantgeek.egui.ext.EgEgmPanelTexts
import com.elegantgeek.egui.ext.EgEgmTool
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

/** EGM 面板文案（双语，供组件与单测共用）。 */
fun egmPanelTexts(): EgEgmPanelTexts = EgEgmPanelTexts(
    statusLabel = tr("Status", "状态"),
    runningText = tr("Running", "运行中"),
    stoppedText = tr("Stopped", "未启动"),
    loadingText = tr("Loading…", "加载中…"),
    startAction = tr("Start", "启动"),
    stopAction = tr("Stop", "停止"),
    refreshAction = tr("Refresh", "刷新"),
    lastRefreshedLabel = tr("Last refreshed", "最近刷新"),
    hostLabel = tr("Host", "监听地址"),
    portLabel = tr("Port", "端口"),
    adbSectionTitle = tr("ADB forwarding", "ADB 转发"),
    adbEmptyText = tr("Not running", "未运行"),
    toolsTitle = tr("Tools", "工具"),
    readOnlyBadge = tr("Read-only", "只读"),
    toolsEmptyText = tr("No tools available", "暂无可用工具"),
    errorLabel = tr("Error", "错误"),
)

/** 页面顶部说明卡文案。 */
fun egmPanelDemoIntro(): String = tr(
    "This panel is a pure UI component. The host, port and tools below are in-memory sample data; no real MCP server is started, no port is listened on and no connection is made.",
    "本面板为纯 UI 组件；下方地址、端口与工具均为内存示例数据，不会启动真实 MCP 服务，也不会监听端口或建立连接。",
)

/** 示例工具清单（name 为技术标识符，描述双语）。 */
fun egmPanelDemoTools(): List<EgEgmTool> = listOf(
    EgEgmTool(
        name = "triage",
        description = tr("Prioritize the most recent logs", "对最新日志排序"),
        readOnly = true,
    ),
    EgEgmTool(
        name = "query_logs",
        description = tr("Search logs by keyword and level", "按关键字和级别搜索日志"),
        readOnly = true,
    ),
    EgEgmTool(
        name = "sessions",
        description = tr("List active log sessions", "列出当前日志会话"),
        readOnly = true,
    ),
    EgEgmTool(
        name = "stats",
        description = tr("Return logger statistics", "读取日志统计"),
        readOnly = true,
    ),
    EgEgmTool(
        name = "share_logs",
        description = tr("Export a log snapshot", "导出日志快照"),
        readOnly = false,
    ),
)

/** EGM 面板演示页：说明卡 + 纯 UI 面板，状态全部驻留内存。 */
@Composable
fun EgmPanelDemoPage(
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

    var running by remember { mutableStateOf(false) }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf<Int?>(null) }
    var adbCommand by remember { mutableStateOf("") }
    var tools by remember { mutableStateOf(emptyList<EgEgmTool>()) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var lastRefreshed by remember { mutableStateOf<String?>(null) }

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface

    Scaffold(
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    title = tr("EGM Panel", "EGM 面板"),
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
                item(key = "egmIntro") {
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
                                text = egmPanelDemoIntro(),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                    }
                }
                item(key = "egmPanel") {
                    EgEgmPanel(
                        state = EgEgmPanelState(
                            running = running,
                            host = host,
                            port = port,
                            adbCommand = adbCommand,
                            connectionHint = tr(
                                "Start the local service to expose the MCP tools to an external client.",
                                "启动本地服务后，外部客户端即可连接这些 MCP 工具。",
                            ),
                            tools = tools,
                            isBusy = isBusy,
                            error = error,
                            statusMessage = statusMessage,
                            lastRefreshed = lastRefreshed,
                        ),
                        texts = egmPanelTexts(),
                        onStart = {
                            scope.launch {
                                isBusy = true
                                delay(500)
                                running = true
                                host = "127.0.0.1"
                                port = 17321
                                adbCommand = tr(
                                    "adb forward tcp:17321 tcp:17321",
                                    "adb forward tcp:17321 tcp:17321",
                                )
                                tools = egmPanelDemoTools()
                                lastRefreshed = tr("Just now", "刚刚")
                                error = null
                                statusMessage = tr("Service started", "服务已启动")
                                isBusy = false
                            }
                        },
                        onStop = {
                            scope.launch {
                                isBusy = true
                                delay(500)
                                running = false
                                host = ""
                                port = null
                                adbCommand = ""
                                tools = emptyList()
                                statusMessage = tr("Service stopped", "服务已停止")
                                isBusy = false
                            }
                        },
                        onRefresh = {
                            scope.launch {
                                isBusy = true
                                delay(500)
                                lastRefreshed = tr("Just now", "刚刚")
                                statusMessage = tr("Refreshed", "已刷新")
                                isBusy = false
                            }
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    )
                }
                item(key = "egmSpacer") { Spacer(modifier = Modifier.height(12.dp)) }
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

// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI built-in localization: Chinese / English strings and CompositionLocal language switch.

package com.elegantgeek.egui.ext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/** EGUI 内置语言：中文 / English。 */
enum class EgLanguage(val code: String) {
    Chinese("zh"),
    English("en"),
}

/** 当前 EGUI 文案语言；默认中文。宿主用 [EgLanguageProvider] 或 `EgTheme(language = ...)` 切换。 */
val LocalEgLanguage = staticCompositionLocalOf { EgLanguage.Chinese }

/** 提供 EGUI 内置文案语言（中英文互换只需切换 [language]）。 */
@Composable
fun EgLanguageProvider(language: EgLanguage, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalEgLanguage provides language, content = content)
}

/** EGUI 内置中英文文案（面板、弹窗默认按钮等）；业务内容文案仍由宿主按当前语言传入。 */
object EgStrings {
    fun cancel(language: EgLanguage): String = when (language) {
        EgLanguage.Chinese -> "取消"
        EgLanguage.English -> "Cancel"
    }

    fun confirm(language: EgLanguage): String = when (language) {
        EgLanguage.Chinese -> "确认"
        EgLanguage.English -> "Confirm"
    }

    fun eglcPanelTexts(language: EgLanguage): EgEglcPanelTexts = when (language) {
        EgLanguage.Chinese -> EgEglcPanelTexts(
            statsTitle = "统计",
            labelRecords = "记录数",
            labelBytes = "占用",
            labelSegments = "分段数",
            labelDropped = "已丢弃",
            labelQueued = "队列中",
            labelFailedWrites = "写入失败",
            labelOldest = "最早记录",
            labelNewest = "最新记录",
            searchPlaceholder = "搜索日志（关键字）",
            levelAll = "全部",
            levelLabels = mapOf(
                EgEglcLogLevel.Trace to "Trace",
                EgEglcLogLevel.Debug to "Debug",
                EgEglcLogLevel.Info to "Info",
                EgEglcLogLevel.Warn to "Warn",
                EgEglcLogLevel.Error to "Error",
                EgEglcLogLevel.Fatal to "Fatal",
            ),
            actionsTitle = "操作",
            actionRefresh = "刷新",
            actionExport = "导出为 JSONL 文件",
            actionClear = "清空日志",
            listTitle = "日志列表",
            emptyText = "暂无日志",
            noMatchText = "没有匹配的日志",
            loadingText = "加载中…",
            errorLabel = "错误",
            statusLabel = "状态",
        )

        EgLanguage.English -> EgEglcPanelTexts(
            statsTitle = "Statistics",
            labelRecords = "Records",
            labelBytes = "Size",
            labelSegments = "Segments",
            labelDropped = "Dropped",
            labelQueued = "Queued",
            labelFailedWrites = "Failed writes",
            labelOldest = "Oldest",
            labelNewest = "Newest",
            searchPlaceholder = "Search logs (keyword)",
            levelAll = "All",
            levelLabels = mapOf(
                EgEglcLogLevel.Trace to "Trace",
                EgEglcLogLevel.Debug to "Debug",
                EgEglcLogLevel.Info to "Info",
                EgEglcLogLevel.Warn to "Warn",
                EgEglcLogLevel.Error to "Error",
                EgEglcLogLevel.Fatal to "Fatal",
            ),
            actionsTitle = "Actions",
            actionRefresh = "Refresh",
            actionExport = "Export as JSONL",
            actionClear = "Clear logs",
            listTitle = "Logs",
            emptyText = "No logs yet",
            noMatchText = "No matching logs",
            loadingText = "Loading…",
            errorLabel = "Error",
            statusLabel = "Status",
        )
    }

    fun egmPanelTexts(language: EgLanguage): EgEgmPanelTexts = when (language) {
        EgLanguage.Chinese -> EgEgmPanelTexts(
            statusLabel = "状态",
            runningText = "运行中",
            stoppedText = "已停止",
            loadingText = "加载中…",
            startAction = "启动",
            stopAction = "停止",
            refreshAction = "刷新",
            lastRefreshedLabel = "最近刷新",
            hostLabel = "主机",
            portLabel = "端口",
            adbSectionTitle = "ADB 转发",
            adbEmptyText = "服务未启动，无转发命令",
            toolsTitle = "已注册工具",
            readOnlyBadge = "只读",
            toolsEmptyText = "暂无已注册工具",
            errorLabel = "错误",
        )

        EgLanguage.English -> EgEgmPanelTexts(
            statusLabel = "Status",
            runningText = "Running",
            stoppedText = "Stopped",
            loadingText = "Loading…",
            startAction = "Start",
            stopAction = "Stop",
            refreshAction = "Refresh",
            lastRefreshedLabel = "Last refreshed",
            hostLabel = "Host",
            portLabel = "Port",
            adbSectionTitle = "ADB forwarding",
            adbEmptyText = "Service stopped, no forwarding command",
            toolsTitle = "Registered tools",
            readOnlyBadge = "Read-only",
            toolsEmptyText = "No tools registered",
            errorLabel = "Error",
        )
    }
}

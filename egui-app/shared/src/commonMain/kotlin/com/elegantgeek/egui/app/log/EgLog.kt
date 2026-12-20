// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGLC Kotlin facade contract (Android actual lives in androidMain).

package com.elegantgeek.egui.app.log

/** Snapshot of EGLC stats + queue health. */
data class EgLogStats(
    val records: Long = 0L,
    val bytes: Long = 0L,
    val segments: Long = 0L,
    val dropped: Long = 0L,
    val oldestNs: Long = 0L,
    val newestNs: Long = 0L,
    val queued: Long = 0L,
    val failedWrites: Long = 0L,
    val lastFailure: String = "",
    val lastFailureNs: Long = 0L,
    val dir: String = "",
    val error: String? = null,
)

/** A single EGLC record as returned by query/recent. */
data class EgLogRecord(
    val seq: Long,
    val tsNs: Long,
    val ts: String,
    val kind: String,
    val level: String,
    val phase: String,
    val action: String,
    val message: String,
    val fields: String,
    val session: String,
    val file: String,
    val line: Int,
    val durationNs: Long,
)

/** One page from EGLC query/recent. */
data class EgLogPage(
    val items: List<EgLogRecord> = emptyList(),
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val count: Int = 0,
    val error: String? = null,
)

data class EgLogExportResult(
    val ok: Boolean = false,
    val path: String = "",
    val count: Long = 0L,
    val error: String? = null,
)

data class EgLogClearResult(
    val ok: Boolean = false,
    val removed: Long = 0L,
    val error: String? = null,
)

/** Snapshot of the embedded loopback MCP server hosted by the log plugin. */
data class EgLogMcpStatus(
    val running: Boolean = false,
    val port: Int = 0,
    val url: String = "",
    val error: String? = null,
)

expect object EgLog {
    fun isAvailable(): Boolean

    fun event(
        action: String,
        phase: String = "info",
        message: String = "",
        fields: Map<String, Any?> = emptyMap(),
    )

    fun diag(
        level: String,
        target: String,
        message: String = "",
        fields: Map<String, Any?> = emptyMap(),
    )

    /** Writes a fatal event + diagnostic with the exception class/stack, then flushes. Never throws. */
    fun crash(threadName: String, throwable: Throwable)

    fun stats(): EgLogStats

    fun recent(limit: Int = 100, keyword: String = ""): EgLogPage

    fun query(
        kind: String = "",
        minLevel: String = "",
        actionPrefix: String = "",
        keyword: String = "",
        cursor: String = "",
        limit: Int = 100,
        newestFirst: Boolean = true,
    ): EgLogPage

    fun exportDefault(): EgLogExportResult

    fun clearAll(): EgLogClearResult

    fun flush(): Boolean

    /** Opens the system share sheet for an exported JSONL file. */
    fun shareFile(path: String, title: String = ""): Boolean

    /** Current loopback MCP endpoint (http://127.0.0.1:<port>/mcp) hosted by the log plugin. */
    fun mcpStatus(): EgLogMcpStatus
}

expect fun formatLogTimestamp(ns: Long): String
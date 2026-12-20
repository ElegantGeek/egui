// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGLC Android facade: private filesDir/eglc, JNI bridge, crash handler, export/share/MCP.

package com.elegantgeek.egui.app.log

import android.content.Context
import com.elegantgeek.egui.app.debug.EgDebugSink
import com.elegantgeek.egui.app.debug.EgDebugTrace
import dev.eg.eglc.share.EgShare
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val APP_ID = "com.elegantgeek.egui.app"
private const val HOST_NAME = "EGUI"
private const val PROCESS_TAG = "main"
private const val QUEUE_CAPACITY = 1024
private const val MCP_HOST = "127.0.0.1"
private const val MCP_PATH = "/mcp"
private const val DEFAULT_MCP_PORT = 17321
private const val MCP_PORT_ENV = "EGUI_MCP_PORT"

@Volatile
private var appContext: Context? = null

@Volatile
private var logDir: File? = null

@Volatile
private var initialized = false

@Volatile
private var crashHandlerInstalled = false

@Volatile
private var mcpPort = 0

/** Preferred port: EGUI_MCP_PORT env override (0 = OS-assigned), else the build constant. */
private fun resolvePreferredMcpPort(): Int {
    val parsed = System.getenv(MCP_PORT_ENV)?.trim()?.toIntOrNull()
    return if (parsed != null && parsed in 0..65535) parsed else DEFAULT_MCP_PORT
}

private object EgLogDebugSink : EgDebugSink {
    override fun event(
        action: String,
        phase: String,
        message: String,
        fields: Map<String, Any?>,
    ) {
        EgLog.event(action, phase, message, fields)
    }

    override fun diag(
        level: String,
        target: String,
        message: String,
        fields: Map<String, Any?>,
    ) {
        EgLog.diag(level, target, message, fields)
    }

    override fun flush() {
        EgLog.flush()
    }
}

/** Called from MainActivity.onCreate before any UI composes. Idempotent and never throws. */
fun initEgLog(context: Context, appVersion: String) {
    runCatching {
        val app = context.applicationContext
        appContext = app
        val dir = File(app.filesDir, "eglc")
        logDir = dir
        if (!initialized && EgLogNative.loaded) {
            initialized = EgLogNative.nativeInit(
                dir.absolutePath,
                APP_ID,
                appVersion,
                HOST_NAME,
                PROCESS_TAG,
                QUEUE_CAPACITY,
            )
        }
        EgDebugTrace.installSink(EgLogDebugSink)
        if (initialized && mcpPort <= 0) {
            runCatching {
                val preferred = resolvePreferredMcpPort()
                val actual = EgLogNative.nativeStartMcp(preferred)
                if (actual > 0) {
                    mcpPort = actual
                }
            }
        }
        if (initialized && !crashHandlerInstalled) {
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                runCatching { EgLog.crash(thread.name, error) }
                if (previous != null) {
                    previous.uncaughtException(thread, error)
                } else {
                    android.os.Process.killProcess(android.os.Process.myPid())
                }
            }
            crashHandlerInstalled = true
        }
    }
}

/** Stops the log plugin's loopback MCP server. Called from MainActivity.onDestroy. Never throws. */
fun shutdownEgLog() {
    runCatching {
        if (EgLogNative.loaded) {
            EgLogNative.nativeStopMcp()
        }
    }
    mcpPort = 0
}

private fun fieldsJson(fields: Map<String, Any?>): String = runCatching {
    val obj = JSONObject()
    fields.forEach { (key, value) ->
        when (value) {
            null -> obj.put(key, JSONObject.NULL)
            is Boolean, is Number, is String -> obj.put(key, value)
            else -> obj.put(key, value.toString())
        }
    }
    obj.toString()
}.getOrElse { "{}" }

private fun parseRecord(obj: JSONObject): EgLogRecord = EgLogRecord(
    seq = obj.optLong("seq", 0L),
    tsNs = obj.optLong("ts_ns", 0L),
    ts = obj.optString("ts", ""),
    kind = obj.optString("kind", ""),
    level = obj.optString("level", ""),
    phase = obj.optString("phase", ""),
    action = obj.optString("action", ""),
    message = obj.optString("message", ""),
    fields = obj.optJSONObject("fields")?.toString() ?: obj.optString("fields", "{}"),
    session = obj.optString("session", ""),
    file = obj.optString("file", ""),
    line = obj.optInt("line", 0),
    durationNs = obj.optLong("duration_ns", 0L),
)

private fun parsePage(json: String): EgLogPage = runCatching {
    val obj = JSONObject(json)
    val error = if (obj.has("error") && !obj.isNull("error")) obj.optString("error") else null
    val array: JSONArray = obj.optJSONArray("items") ?: JSONArray()
    val items = buildList {
        for (i in 0 until array.length()) {
            array.optJSONObject(i)?.let { add(parseRecord(it)) }
        }
    }
    EgLogPage(
        items = items,
        nextCursor = if (obj.isNull("next_cursor")) null else obj.optString("next_cursor", ""),
        hasMore = obj.optBoolean("has_more", false),
        count = obj.optInt("count", items.size),
        error = error,
    )
}.getOrElse { error ->
    EgLogPage(error = error.message ?: "parse_error")
}

actual object EgLog {
    actual fun isAvailable(): Boolean = initialized && EgLogNative.loaded

    actual fun event(
        action: String,
        phase: String,
        message: String,
        fields: Map<String, Any?>,
    ) {
        if (!initialized || !EgLogNative.loaded) return
        runCatching { EgLogNative.nativeEvent(action, phase, message, fieldsJson(fields)) }
    }

    actual fun diag(
        level: String,
        target: String,
        message: String,
        fields: Map<String, Any?>,
    ) {
        if (!initialized || !EgLogNative.loaded) return
        runCatching { EgLogNative.nativeDiag(level, target, message, fieldsJson(fields)) }
    }

    actual fun crash(threadName: String, throwable: Throwable) {
        if (!initialized || !EgLogNative.loaded) return
        runCatching {
            val exception = throwable.javaClass.name
            val stack = runCatching { throwable.stackTraceToString() }
                .getOrElse { throwable.toString() }
                .take(12_000)
            val fields = mapOf(
                "thread" to threadName,
                "exception" to exception,
                "stack" to stack,
            )
            EgLogNative.nativeEvent("app.crash", "fail", exception, fieldsJson(fields))
            EgLogNative.nativeDiag("fatal", "app.crash", exception, fieldsJson(fields))
            EgLogNative.nativeFlush()
        }
    }

    actual fun stats(): EgLogStats {
        if (!initialized || !EgLogNative.loaded) {
            return EgLogStats(error = "native_unavailable", dir = logDir?.absolutePath.orEmpty())
        }
        return runCatching {
            val obj = JSONObject(EgLogNative.nativeStats())
            val error = if (obj.has("error") && !obj.isNull("error")) obj.optString("error") else null
            EgLogStats(
                records = obj.optLong("records", 0L),
                bytes = obj.optLong("bytes", 0L),
                segments = obj.optLong("segments", 0L),
                dropped = obj.optLong("dropped", 0L),
                oldestNs = obj.optLong("oldest_ns", 0L),
                newestNs = obj.optLong("newest_ns", 0L),
                queued = obj.optLong("queued", 0L),
                failedWrites = obj.optLong("failed_writes", 0L),
                lastFailure = obj.optString("last_failure", ""),
                lastFailureNs = obj.optLong("last_failure_ns", 0L),
                dir = obj.optString("dir", logDir?.absolutePath.orEmpty()),
                error = error,
            )
        }.getOrElse { error ->
            EgLogStats(error = error.message ?: "parse_error", dir = logDir?.absolutePath.orEmpty())
        }
    }

    actual fun recent(limit: Int, keyword: String): EgLogPage {
        if (!initialized || !EgLogNative.loaded) return EgLogPage(error = "native_unavailable")
        return runCatching { parsePage(EgLogNative.nativeRecent(limit, keyword)) }
            .getOrElse { error -> EgLogPage(error = error.message ?: "query_failed") }
    }

    actual fun query(
        kind: String,
        minLevel: String,
        actionPrefix: String,
        keyword: String,
        cursor: String,
        limit: Int,
        newestFirst: Boolean,
    ): EgLogPage {
        if (!initialized || !EgLogNative.loaded) return EgLogPage(error = "native_unavailable")
        return runCatching {
            parsePage(
                EgLogNative.nativeQuery(
                    kind,
                    minLevel,
                    actionPrefix,
                    keyword,
                    cursor,
                    limit,
                    newestFirst,
                ),
            )
        }.getOrElse { error -> EgLogPage(error = error.message ?: "query_failed") }
    }

    actual fun exportDefault(): EgLogExportResult {
        if (!initialized || !EgLogNative.loaded) {
            return EgLogExportResult(error = "native_unavailable")
        }
        return runCatching {
            val obj = JSONObject(EgLogNative.nativeExportDefault(HOST_NAME))
            val ok = obj.optBoolean("ok", false)
            EgLogExportResult(
                ok = ok,
                path = obj.optString("path", ""),
                count = obj.optLong("count", 0L),
                error = if (ok) null else obj.optString("error", "export_failed"),
            )
        }.getOrElse { error -> EgLogExportResult(error = error.message ?: "export_failed") }
    }

    actual fun clearAll(): EgLogClearResult {
        if (!initialized || !EgLogNative.loaded) return EgLogClearResult(error = "native_unavailable")
        return runCatching {
            val obj = JSONObject(EgLogNative.nativeClear())
            val ok = obj.optBoolean("ok", false)
            EgLogClearResult(
                ok = ok,
                removed = obj.optLong("removed", 0L),
                error = if (ok) null else obj.optString("error", "clear_failed"),
            )
        }.getOrElse { error -> EgLogClearResult(error = error.message ?: "clear_failed") }
    }

    actual fun flush(): Boolean {
        if (!initialized || !EgLogNative.loaded) return false
        return runCatching { EgLogNative.nativeFlush() }.getOrDefault(false)
    }

    actual fun shareFile(path: String, title: String): Boolean {
        val context = appContext ?: return false
        if (path.isBlank()) return false
        val file = File(path)
        if (!file.isFile) return false
        return runCatching {
            EgShare.share(context, file, title.ifBlank { "EGUI Logs" })
        }.getOrDefault(false)
    }

    actual fun mcpStatus(): EgLogMcpStatus {
        if (!initialized || !EgLogNative.loaded) {
            return EgLogMcpStatus(error = "native_unavailable")
        }
        val port = runCatching { EgLogNative.nativeMcpPort() }.getOrElse { -1 }
        if (port > 0) {
            mcpPort = port
            return EgLogMcpStatus(
                running = true,
                port = port,
                url = "http://$MCP_HOST:$port$MCP_PATH",
            )
        }
        return EgLogMcpStatus(
            running = false,
            port = 0,
            url = "",
            error = if (port < 0) "status_failed" else null,
        )
    }
}

actual fun formatLogTimestamp(ns: Long): String {
    if (ns <= 0L) return "—"
    return runCatching {
        val seconds = ns / 1_000_000_000L
        val nanos = (ns % 1_000_000_000L).toInt()
        DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochSecond(seconds, nanos.toLong()))
    }.getOrElse { ns.toString() }
}
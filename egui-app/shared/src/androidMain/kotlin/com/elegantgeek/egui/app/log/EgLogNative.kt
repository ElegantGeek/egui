// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// JNI declarations for the EGLC Rust core (libegui_log_jni.so).

package com.elegantgeek.egui.app.log

internal object EgLogNative {
    val loaded: Boolean = runCatching { System.loadLibrary("egui_log_jni") }.isSuccess

    external fun nativeInit(
        dir: String,
        appId: String,
        appVersion: String,
        hostName: String,
        processTag: String,
        queueCapacity: Int,
    ): Boolean

    external fun nativeEvent(
        action: String,
        phase: String,
        message: String,
        fieldsJson: String,
    ): Boolean

    external fun nativeDiag(
        level: String,
        target: String,
        message: String,
        fieldsJson: String,
    ): Boolean

    external fun nativeQuery(
        kind: String,
        minLevel: String,
        actionPrefix: String,
        keyword: String,
        cursor: String,
        limit: Int,
        newestFirst: Boolean,
    ): String

    external fun nativeRecent(limit: Int, keyword: String): String

    external fun nativeStats(): String

    external fun nativeExportDefault(hostName: String): String

    external fun nativeFlush(): Boolean

    external fun nativeClear(): String

    external fun nativeClose(): Boolean

    external fun nativeEnvironment(): String

    /** Starts the loopback MCP server; returns actual port (>0) or a negative error code. */
    external fun nativeStartMcp(preferredPort: Int): Int

    /** Stops the loopback MCP server and releases its port. */
    external fun nativeStopMcp(): Boolean

    /** Returns the running MCP server port, or 0 when stopped. */
    external fun nativeMcpPort(): Int
}
// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// Neutral debug trace boundary: app/navigation/deck code emits here, the EGLC
// debug plugin registers a sink from initEgLog, and default is a no-op.

package com.elegantgeek.egui.app.debug

/** A debug sink receives structured UI/deck/lifecycle trace events. */
interface EgDebugSink {
    fun event(
        action: String,
        phase: String = "info",
        message: String = "",
        fields: Map<String, Any?> = emptyMap(),
    ) {
    }

    fun diag(
        level: String,
        target: String,
        message: String = "",
        fields: Map<String, Any?> = emptyMap(),
    ) {
    }

    fun flush() {}
}

/**
 * Neutral in-app trace facade. It has no EGLC types in this package so app,
 * navigation and egui SDK code stay independent from the embedded debug plugin.
 */
object EgDebugTrace {
    private var sink: EgDebugSink? = null

    fun installSink(newSink: EgDebugSink?) {
        sink = newSink
    }

    fun event(
        action: String,
        phase: String = "info",
        message: String = "",
        fields: Map<String, Any?> = emptyMap(),
    ) {
        runCatching { sink?.event(action, phase, message, fields) }
    }

    fun diag(
        level: String,
        target: String,
        message: String = "",
        fields: Map<String, Any?> = emptyMap(),
    ) {
        runCatching { sink?.diag(level, target, message, fields) }
    }

    fun flush() {
        runCatching { sink?.flush() }
    }
}
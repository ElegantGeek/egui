// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package component

import com.elegantgeek.egui.i18n.tr

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.preference.ArrowPreference

fun LazyListScope.snackbarSection(snackbarHostState: SnackbarHostState) {
    item(key = "snackbar") {
        val scope = rememberCoroutineScope()
        var actionTitle by remember { mutableStateOf(tr("Action")) }
        SmallTitle(text = tr("Show Snackbar"))
        Card(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            ArrowPreference(
                title = tr("Short (4s)"),
                onClick = {
                    scope.launch {
                        snackbarHostState.showSnackbar(tr("This message stays for 4 seconds."))
                    }
                },
            )
            ArrowPreference(
                title = tr("Long (10s)"),
                onClick = {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = tr("This is a longer message that stays for 10 seconds."),
                            duration = SnackbarDuration.Long,
                        )
                    }
                },
            )
            ArrowPreference(
                title = tr("Custom (2s)"),
                onClick = {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = tr("This message uses a custom 2-second duration."),
                            duration = SnackbarDuration.Custom(2000L),
                        )
                    }
                },
            )
            ArrowPreference(
                title = actionTitle,
                onClick = {
                    scope.launch {
                        actionTitle = tr("Action: Alive")
                        val result = snackbarHostState.showSnackbar(
                            message = tr("This message has an action button."),
                            actionLabel = tr("Undo"),
                            duration = SnackbarDuration.Short,
                        )
                        actionTitle = when (result) {
                            SnackbarResult.ActionPerformed -> tr("Action: Undo")
                            else -> tr("Action: Expired")
                        }
                    }
                },
            )
            ArrowPreference(
                title = tr("Dismissible"),
                onClick = {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = tr("Tap the close button to dismiss this message."),
                            withDismissAction = true,
                            duration = SnackbarDuration.Long,
                        )
                    }
                },
            )
            ArrowPreference(
                title = tr("Indefinite"),
                onClick = {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = tr("This message stays until you dismiss it manually."),
                            withDismissAction = true,
                            duration = SnackbarDuration.Indefinite,
                        )
                    }
                },
            )
            ArrowPreference(
                title = tr("Action + Close"),
                onClick = {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = tr("This message has both an action and a close button."),
                            actionLabel = tr("Undo"),
                            withDismissAction = true,
                            duration = SnackbarDuration.Long,
                        )
                    }
                },
            )
        }
        SmallTitle(text = tr("Queue Actions"))
        Card(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            ArrowPreference(
                title = tr("Dismiss Oldest"),
                onClick = { scope.launch { snackbarHostState.oldestSnackbarData()?.dismiss() } },
            )
            ArrowPreference(
                title = tr("Dismiss Newest"),
                onClick = { scope.launch { snackbarHostState.newestSnackbarData()?.dismiss() } },
            )
        }
    }
}

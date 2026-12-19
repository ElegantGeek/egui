// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package component

import com.elegantgeek.egui.i18n.tr

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.menu.OverlayDropdownMenu
import top.yukonga.miuix.kmp.menu.OverlayIconCascadingDropdownMenu
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.menu.WindowDropdownMenu
import top.yukonga.miuix.kmp.menu.WindowIconCascadingDropdownMenu
import top.yukonga.miuix.kmp.menu.WindowIconDropdownMenu
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

fun LazyListScope.textMenuSection() {
    item(key = "textMenus") {
        var overlaySelection by remember { mutableStateOf(tr("Name")) }
        var windowSelection by remember { mutableStateOf(tr("Name")) }
        val overlayEntry = remember(overlaySelection) {
            menuSelectionEntry(overlaySelection) { overlaySelection = it }
        }
        val windowEntry = remember(windowSelection) {
            menuSelectionEntry(windowSelection) { windowSelection = it }
        }

        SmallTitle(text = tr("Text menus"))
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            OverlayDropdownMenu(
                entry = overlayEntry,
                title = tr("OverlayDropdownMenu"),
                summary = tr("Selected: $overlaySelection"),
            )
            WindowDropdownMenu(
                entry = windowEntry,
                title = tr("WindowDropdownMenu"),
                summary = tr("Selected: $windowSelection"),
            )
        }
    }
}

fun LazyListScope.iconMenuSection() {
    item(key = "iconMenus") {
        var overlaySelection by remember { mutableStateOf(tr("Name")) }
        var windowSelection by remember { mutableStateOf(tr("Name")) }
        val overlayEntry = remember(overlaySelection) {
            menuSelectionEntry(overlaySelection) { overlaySelection = it }
        }
        val windowEntry = remember(windowSelection) {
            menuSelectionEntry(windowSelection) { windowSelection = it }
        }

        SmallTitle(text = tr("Icon Menus"))
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            BasicComponent(
                title = tr("Overlay Icon Menu"),
                summary = tr("Icon-triggered menu in an overlay"),
                endActions = {
                    OverlayIconDropdownMenu(entry = overlayEntry) {
                        MenuMoreIcon(contentDescription = tr("Open overlay icon menu"))
                    }
                },
            )
            BasicComponent(
                title = tr("Window Icon Menu"),
                summary = tr("Icon-triggered menu in a separate window"),
                endActions = {
                    WindowIconDropdownMenu(entry = windowEntry) {
                        MenuMoreIcon(contentDescription = tr("Open window icon menu"))
                    }
                },
            )
        }
    }

    item(key = "cascadingMenus") {
        var overlaySelection by remember { mutableStateOf(tr("Name")) }
        var windowSelection by remember { mutableStateOf(tr("Name")) }
        val overlayEntry = remember(overlaySelection) {
            cascadingMenuEntry(overlaySelection) { overlaySelection = it }
        }
        val windowEntry = remember(windowSelection) {
            cascadingMenuEntry(windowSelection) { windowSelection = it }
        }

        SmallTitle(text = tr("Cascading Menus"))
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            BasicComponent(
                title = tr("Overlay Cascading Menu"),
                summary = tr("Icon-triggered overlay menu with submenus"),
                endActions = {
                    OverlayIconCascadingDropdownMenu(entry = overlayEntry) {
                        MenuMoreIcon(contentDescription = tr("Open overlay cascading menu"))
                    }
                },
            )
            BasicComponent(
                title = tr("Window Cascading Menu"),
                summary = tr("Icon-triggered window menu with submenus"),
                endActions = {
                    WindowIconCascadingDropdownMenu(entry = windowEntry) {
                        MenuMoreIcon(contentDescription = tr("Open window cascading menu"))
                    }
                },
            )
        }
    }
}

private fun menuSelectionEntry(
    selected: String,
    onSelect: (String) -> Unit,
): DropdownEntry = DropdownEntry(
    items = listOf(
        DropdownItem(
            text = tr("Name"),
            selected = selected == tr("Name"),
            onClick = { onSelect(tr("Name")) },
        ),
        DropdownItem(
            text = tr("Newest"),
            selected = selected == tr("Newest"),
            onClick = { onSelect(tr("Newest")) },
        ),
        DropdownItem(
            text = tr("Size (disabled)"),
            enabled = false,
        ),
    ),
)

private fun cascadingMenuEntry(
    selected: String,
    onSelect: (String) -> Unit,
): DropdownEntry = DropdownEntry(
    items = listOf(
        DropdownItem(
            text = tr("Sort by"),
            summary = tr("Open sorting options"),
            children = menuSelectionEntry(selected, onSelect).items,
        ),
        DropdownItem(
            text = tr("Favorites"),
            selected = selected == tr("Favorites"),
            onClick = { onSelect(tr("Favorites")) },
        ),
        DropdownItem(
            text = tr("Archive (disabled)"),
            enabled = false,
        ),
    ),
)

@Composable
private fun MenuMoreIcon(contentDescription: String) {
    Icon(
        painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
        contentDescription = contentDescription,
        modifier = Modifier.size(24.dp),
        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}

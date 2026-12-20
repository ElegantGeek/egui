// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(ExperimentalScrollBarApi::class)

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import component.CardItem
import component.groupedCardItems
import misc.VersionInfo
import navigation.Route
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.nav.transition.NavTransitionCorners
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.elegantgeek.egui.i18n.tr
import utils.AdaptiveTopAppBar
import utils.BlurredBar
import utils.pageContentPadding
import utils.pageScrollModifiers
import utils.rememberBlurBackdrop

private val NavigationBarDisplayModeOptions: List<String> get() = listOf(tr("IconAndText"), tr("IconOnly"), tr("IconWithSelectedLabel"))
private val SidebarStyleOptions: List<String> get() = listOf(tr("Original"), tr("Glass"))
private val FloatingNavigationBarStyleOptions: List<String> get() = listOf(tr("Original"), tr("Glass"))
private val FloatingNavigationBarPositionOptions: List<String> get() = listOf(tr("Center"), tr("Start"), tr("End"))
private val FloatingToolbarPositionOptions: List<String>
    get() = listOf(tr("TopStart"), tr("CenterStart"), tr("BottomStart"), tr("TopEnd"), tr("CenterEnd"), tr("BottomEnd"), tr("TopCenter"), tr("BottomCenter"))
private val FloatingToolbarOrientationOptions: List<String> get() = listOf(tr("Horizontal"), tr("Vertical"))
private val FabPositionOptions: List<String> get() = listOf(tr("Start"), tr("Center"), tr("End"), tr("EndOverlay"))
private val TopAppBarStyleOptions: List<String> get() = listOf(tr("Original"), tr("Glass"))

@Composable
fun SettingsPage(
    padding: PaddingValues,
) {
    val appState = LocalAppState.current
    val isWideScreen = LocalIsWideScreen.current
    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()

    Scaffold(
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    title = tr("Settings"),
                    showTopAppBar = appState.showTopAppBar,
                    isWideScreen = isWideScreen,
                    scrollBehavior = topAppBarScrollBehavior,
                    color = barColor,
                    subtitle = "v${VersionInfo.VERSION_NAME} (${VersionInfo.VERSION_CODE})",
                )
            }
        },
    ) { innerPadding ->
        SettingsContent(
            contentPadding = pageContentPadding(innerPadding, padding),
            topAppBarScrollBehavior = topAppBarScrollBehavior,
            backdrop = backdrop,
        )
    }
}

@Composable
private fun SettingsContent(
    contentPadding: PaddingValues,
    topAppBarScrollBehavior: ScrollBehavior,
    backdrop: LayerBackdrop?,
) {
    val appState = LocalAppState.current
    val isWideScreen = LocalIsWideScreen.current
    val updateAppState = LocalUpdateAppState.current
    val navigator = LocalNavigator.current
    val lazyListState = rememberLazyListState()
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
            groupedCardItems(
                keyPrefix = "settingsUi",
                outerTopPadding = 12.dp,
                outerBottomPadding = 12.dp,
                items = buildList {
                    add(
                        CardItem("language") {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("Language"),
                                items = listOf(tr("Follow System"), "简体中文", "English"),
                                selectedIndex = appState.language,
                                onSelectedIndexChange = { updateAppState { state -> state.copy(language = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("fpsMonitor") {
                            SwitchPreference(
                                title = tr("Show FPS Monitor"),
                                checked = appState.showFPSMonitor,
                                onCheckedChange = { updateAppState { state -> state.copy(showFPSMonitor = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("themeSettings") {
                            ArrowPreference(
                                title = tr("Theme Settings"),
                                modifier = Modifier.navTransitionSource(
                                    Route.ThemeSettings,
                                    containerColor = MiuixTheme.colorScheme.surfaceContainer,
                                    corners = NavTransitionCorners(0.dp, 0.dp, CardDefaults.CornerRadius, CardDefaults.CornerRadius),
                                    sourceKey = "themeSettings",
                                ),
                                onClick = { navigator.push(Route.ThemeSettings) },
                            )
                        },
                    )
                },
            )
            item(key = "settingsLayoutTitle") { SmallTitle(tr("Layout")) }
            groupedCardItems(
                keyPrefix = "settingsLayout",
                outerTopPadding = 0.dp,
                outerBottomPadding = 12.dp,
                items = buildList {
                    val showNavigationBarOptions = appState.showNavigationBar && !isWideScreen
                    val showFloatingNavigationBarOptions = showNavigationBarOptions && appState.useFloatingNavigationBar
                    add(
                        CardItem("showTopAppBar") {
                            SwitchPreference(
                                title = tr("Show TopAppBar"),
                                checked = appState.showTopAppBar,
                                onCheckedChange = { updateAppState { state -> state.copy(showTopAppBar = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("topAppBarStyle", visible = appState.showTopAppBar) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("TopAppBar Style"),
                                items = TopAppBarStyleOptions,
                                selectedIndex = appState.topAppBarStyle,
                                onSelectedIndexChange = { updateAppState { state -> state.copy(topAppBarStyle = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("showNavigationBar") {
                            SwitchPreference(
                                title = if (isWideScreen) tr("Show NavigationRail") else tr("Show NavigationBar"),
                                checked = appState.showNavigationBar,
                                onCheckedChange = { updateAppState { state -> state.copy(showNavigationBar = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("sidebarStyle", visible = appState.showNavigationBar && isWideScreen) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("Sidebar Style"),
                                items = SidebarStyleOptions,
                                selectedIndex = appState.navigationRailStyle,
                                onSelectedIndexChange = { updateAppState { state -> state.copy(navigationRailStyle = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("navigationBadge", visible = appState.showNavigationBar) {
                            SwitchPreference(
                                title = tr("Show Navigation Badge"),
                                checked = appState.showNavigationBarBadge,
                                onCheckedChange = { updateAppState { state -> state.copy(showNavigationBarBadge = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("navigationBarMode", visible = showNavigationBarOptions && !appState.useFloatingNavigationBar) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("NavigationBar Mode"),
                                items = NavigationBarDisplayModeOptions,
                                selectedIndex = appState.navigationBarMode,
                                onSelectedIndexChange = { updateAppState { state -> state.copy(navigationBarMode = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("useFloatingNavigationBar", visible = showNavigationBarOptions) {
                            SwitchPreference(
                                title = tr("Use FloatingNavigationBar"),
                                checked = appState.useFloatingNavigationBar,
                                onCheckedChange = { updateAppState { state -> state.copy(useFloatingNavigationBar = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("floatingNavigationBarStyle", visible = showFloatingNavigationBarOptions) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("FloatingNavigationBar Style"),
                                items = FloatingNavigationBarStyleOptions,
                                selectedIndex = appState.floatingNavigationBarStyle,
                                onSelectedIndexChange = {
                                    updateAppState { state -> state.copy(floatingNavigationBarStyle = it) }
                                },
                            )
                        },
                    )
                    add(
                        CardItem("floatingNavigationBarPosition", visible = showFloatingNavigationBarOptions && appState.floatingNavigationBarStyle == 0) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("FloatingNavigationBar Position"),
                                items = FloatingNavigationBarPositionOptions,
                                selectedIndex = appState.floatingNavigationBarPosition,
                                onSelectedIndexChange = {
                                    updateAppState { state -> state.copy(floatingNavigationBarPosition = it) }
                                },
                            )
                        },
                    )
                    add(
                        CardItem("showFloatingToolbar") {
                            SwitchPreference(
                                title = tr("Show FloatingToolbar"),
                                checked = appState.showFloatingToolbar,
                                onCheckedChange = { updateAppState { state -> state.copy(showFloatingToolbar = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("floatingToolbarPosition", visible = appState.showFloatingToolbar) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("FloatingToolbar Position"),
                                items = FloatingToolbarPositionOptions,
                                selectedIndex = appState.floatingToolbarPosition,
                                onSelectedIndexChange = { updateAppState { state -> state.copy(floatingToolbarPosition = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("floatingToolbarOrientation", visible = appState.showFloatingToolbar) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("FloatingToolbar Orientation"),
                                items = FloatingToolbarOrientationOptions,
                                selectedIndex = appState.floatingToolbarOrientation,
                                onSelectedIndexChange = { updateAppState { state -> state.copy(floatingToolbarOrientation = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("floatingToolbarStyle", visible = appState.showFloatingToolbar) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("FloatingToolbar Style"),
                                items = TopAppBarStyleOptions,
                                selectedIndex = appState.floatingToolbarStyle,
                                onSelectedIndexChange = { updateAppState { state -> state.copy(floatingToolbarStyle = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("showFloatingActionButton") {
                            SwitchPreference(
                                title = tr("Show FloatingActionButton"),
                                checked = appState.showFloatingActionButton,
                                onCheckedChange = { updateAppState { state -> state.copy(showFloatingActionButton = it) } },
                            )
                        },
                    )
                    add(
                        CardItem("floatingActionButtonPosition", visible = appState.showFloatingActionButton) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("FloatingActionButton Position"),
                                items = FabPositionOptions,
                                selectedIndex = appState.floatingActionButtonPosition,
                                onSelectedIndexChange = {
                                    updateAppState { state -> state.copy(floatingActionButtonPosition = it) }
                                },
                            )
                        },
                    )
                    add(
                        CardItem("floatingActionButtonStyle", visible = appState.showFloatingActionButton) {
                            GlassDropdownPreference(
                                backdrop = backdrop,
                                title = tr("FloatingActionButton Style"),
                                items = TopAppBarStyleOptions,
                                selectedIndex = appState.floatingActionButtonStyle,
                                onSelectedIndexChange = { updateAppState { state -> state.copy(floatingActionButtonStyle = it) } },
                            )
                        },
                    )
                },
            )
            item(key = "settingsAboutTitle") { SmallTitle(tr("Other")) }
            groupedCardItems(
                keyPrefix = "settingsAbout",
                animateItems = false,
                outerTopPadding = 0.dp,
                outerBottomPadding = 0.dp,
                items = listOf(
                    CardItem("logs") {
                        ArrowPreference(
                            title = tr("Logs", "日志"),
                            summary = tr("View, export and clear EGLC logs", "查看、导出与清空 EGLC 日志"),
                            modifier = Modifier.navTransitionSource(Route.Logs, containerColor = MiuixTheme.colorScheme.surfaceContainer, sourceKey = "logs"),
                            onClick = { navigator.push(Route.Logs) },
                        )
                    },
                    CardItem("about") {
                        ArrowPreference(
                            title = tr("About"),
                            summary = tr("About this example App"),
                            modifier = Modifier.navTransitionSource(Route.About, containerColor = MiuixTheme.colorScheme.surfaceContainer, sourceKey = "about"),
                            onClick = { navigator.push(Route.About) },
                        )
                    },
                ),
            )
            item(key = "settingsBottomSpacer") { Spacer(modifier = Modifier.height(12.dp)) }
        }
        VerticalScrollBar(
            adapter = rememberScrollBarAdapter(lazyListState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            trackPadding = contentPadding,
            topAppBarScrollBehavior = topAppBarScrollBehavior.takeIf { appState.showTopAppBar },
        )
    }
}

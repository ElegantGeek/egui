// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBarPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import navigation.CrossActivityTransition
import navigation.Navigator
import navigation.Route
import panel.EglcPanelDemoPage
import panel.EgmPanelDemoPage
import top.yukonga.miuix.kmp.basic.FabPosition
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.FloatingToolbarDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.DecorationMaintenance
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Wallpaper
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import com.elegantgeek.egui.ext.EgNavItem
import com.elegantgeek.egui.ext.EgNavigationBar
import com.elegantgeek.egui.ext.EgPopupDeckHost
import com.elegantgeek.egui.ext.LocalEgPopupDeck
import com.elegantgeek.egui.ext.rememberEgPopupDeckState
import com.elegantgeek.egui.i18n.tr
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import ui.isInDarkTheme
import utils.FPSMonitor
import utils.LocalAppPageInsets
import utils.LocalTopAppBarCenterObstructionStart
import utils.LocalTopAppBarTitleAlpha
import utils.LocalTopLayer
import utils.TopLayerHost
import utils.TopLayerState
import utils.isInMultiWindowMode
import utils.rememberAppPageInsets
import utils.rememberBlurBackdrop
import utils.shouldShowSplitPane
import kotlin.math.abs

private object UIConstants {
    const val MAIN_PAGE_INDEX = 0
    const val ICON_PAGE_INDEX = 1
    const val COLOR_PAGE_INDEX = 2
    const val TEXT_STYLE_PAGE_INDEX = 3
    const val EGUI_PAGE_INDEX = 4
    const val SETTINGS_PAGE_INDEX = 5
    const val PAGE_COUNT = 6
    const val GITHUB_URL = "https://github.com/elegantgeek/egui"

    val PAGE_TITLES: List<String> get() = listOf(
        tr("Home"),
        tr("Icon"),
        tr("Color"),
        tr("TextStyle"),
        tr("EGUI"),
        tr("Settings"),
    )
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator found!") }
val LocalIsWideScreen = compositionLocalOf { false }
val LocalMainPagerState = staticCompositionLocalOf<MainPagerState> { error("LocalMainPagerState not provided") }
private val DefaultTopAppBarTitleAlpha: () -> Float = { 1f }
private val DefaultTopAppBarCenterObstructionStart: () -> Dp = { Dp.Unspecified }

@Composable
fun AppContent(
    padding: PaddingValues,
) {
    val appState = LocalAppState.current

    val pagerState = rememberPagerState(pageCount = { UIConstants.PAGE_COUNT })
    val mainPagerState = rememberMainPagerState(pagerState)
    LaunchedEffect(mainPagerState) {
        snapshotFlow { mainPagerState.pagerState.currentPage }
            .collect { _ -> mainPagerState.syncPage() }
    }

    // Explicit Route type preserves the sealed hierarchy for save/restore.
    val backStack = rememberNavBackStack<Route>(Route.Main)
    val navigator = remember { Navigator(backStack) }

    // 全宽度统一的分页目的地：底部悬浮玻璃导航栏是唯一导航形态。
    val navigationItems = remember(appState.language) {
        listOf(
            EgNavItem(label = UIConstants.PAGE_TITLES[0], icon = MiuixIcons.Symbol.HomeScreen.toImageVector()),
            EgNavItem(label = UIConstants.PAGE_TITLES[1], icon = MiuixIcons.Symbol.Photos.toImageVector()),
            EgNavItem(label = UIConstants.PAGE_TITLES[2], icon = MiuixIcons.Symbol.DecorationMaintenance.toImageVector()),
            EgNavItem(label = UIConstants.PAGE_TITLES[3], icon = MiuixIcons.Symbol.Book.toImageVector()),
            EgNavItem(label = UIConstants.PAGE_TITLES[4], icon = MiuixIcons.Symbol.Layers.toImageVector()),
            EgNavItem(label = UIConstants.PAGE_TITLES[5], icon = MiuixIcons.Symbol.AppSettings.toImageVector()),
        )
    }

    val egPopupDeck = rememberEgPopupDeckState()
    MainScreenBackHandler(mainPagerState, navigator)

    val isWideScreen = shouldShowSplitPane()
    // 宽屏只影响页面内容自适应；导航栏在任何宽度都是同一条底部悬浮玻璃导航栏。
    val pageInsets = rememberAppPageInsets(
        hostPadding = padding,
        startAlreadyReserved = false,
        overlayStart = { 0.dp },
        searchTop = { 0.dp },
    )
    val topLayer = remember { TopLayerState() }
    val popupBackdrop = rememberBlurBackdrop()
    val isDarkTheme = isInDarkTheme()

    CompositionLocalProvider(
        LocalEgPopupDeck provides egPopupDeck,
        LocalNavigator provides navigator,
        LocalMainPagerState provides mainPagerState,
        LocalIsWideScreen provides isWideScreen,
        LocalTopAppBarTitleAlpha provides DefaultTopAppBarTitleAlpha,
        LocalTopAppBarCenterObstructionStart provides DefaultTopAppBarCenterObstructionStart,
        LocalAppPageInsets provides pageInsets,
    ) {
        // Match platform screen corners; multi-window has no outer screen corner.
        val navCornerRadius = if (isInMultiWindowMode()) 0.dp else rememberNavSystemCornerRadius()
        val isCrossActivityStyle = appState.navTransitionStyle == 1
        val backdropColor = MiuixTheme.colorScheme.surface
        val effects = remember(
            appState.enableCornerClip,
            navCornerRadius,
            appState.enableDim,
            appState.blockInputDuringTransition,
            isCrossActivityStyle,
            backdropColor,
            isDarkTheme,
        ) {
            NavDisplayEffects(
                enableCornerClip = appState.enableCornerClip,
                // Fallback radius for platforms without screen corners.
                cornerClipRadius = if (isCrossActivityStyle && navCornerRadius <= 0.dp) 32.dp else navCornerRadius,
                cornerClipMode = if (isCrossActivityStyle) NavCornerClipMode.All else NavCornerClipMode.Leading,
                // Card rounds all corners; slide rounds the leading edge.
                // Card uses platform scrim amounts; slide uses 0.5.
                dimAmount = when {
                    !appState.enableDim -> 0f
                    isCrossActivityStyle -> if (isDarkTheme) 0.8f else 0.2f
                    else -> 0.5f
                },
                blockInputDuringTransition = appState.blockInputDuringTransition,
                backdropColor = backdropColor,
            )
        }

        // Swipe direction is physical; mirror it for RTL.
        val swipeBackDirection = when {
            !appState.enableSwipeBack -> NavSwipeDirection.None
            LocalLayoutDirection.current == LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
            else -> NavSwipeDirection.LeftToRight
        }

        val navTransition = when {
            appState.navTransitionStyle == 2 -> NavTransitions.Expansion
            isCrossActivityStyle -> CrossActivityTransition
            else -> NavTransitions.MiuixDefault
        }

        // Keep overlays above page content.
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
        ) {
            CompositionLocalProvider(LocalTopLayer provides topLayer) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (popupBackdrop != null) {
                                    Modifier.layerBackdrop(popupBackdrop)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        AppNavHost(
                            modifier = Modifier.fillMaxSize(),
                            backStack = backStack,
                            navigator = navigator,
                            transition = navTransition,
                            effects = effects,
                            swipeBackDirection = swipeBackDirection,
                            padding = pageInsets.safeInsets.asPaddingValues(),
                            navigationItems = navigationItems,
                            mainPagerState = mainPagerState,
                        )
                    }
                    TopLayerHost(topLayer)
                    EgPopupDeckHost(
                        state = egPopupDeck,
                        backdrop = popupBackdrop,
                    )
                    // 牌堆与底部导航栏同层（固定交互规则，不是设置项）：牌堆覆盖页面时，底部悬浮导航栏仍作为同级浮层
                    // 显示在最上方，可正常点击切页，不会被牌堆遮罩 / 模糊盖住。仅「悬浮牌堆」态（未铺满）渲染这层副本：
                    // 卡片上拉展开为完整窗口期间（拖动展开、松手展开动画、展开态保持、收起回牌堆过渡）隐藏，
                    // 收起回到牌堆后恢复；平时仍由页面 Scaffold 的 bottomBar 承担，保持页面内容区原有底部留白不变。
                    if (
                        backStack.lastOrNull() is Route.Main &&
                        egPopupDeck.isShowing &&
                        !egPopupDeck.isExpansionActive
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                // 整个导航栏条带（含悬浮胶囊两侧留白）都由同级导航层接管触摸，
                                // 避免点在胶囊边缘漏给下方牌堆而被当成“点空白收起”。
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {},
                                ),
                        ) {
                            // 这层位于牌堆遮罩之上：backdrop = null 使用稳定的实底回退外观，不依赖底层页面模糊采样。
                            EgNavigationBar(
                                items = navigationItems,
                                selectedIndex = mainPagerState.selectedPage,
                                onSelect = { mainPagerState.animateToPage(it) },
                                backdrop = null,
                            )
                        }
                    }
                    // 牌堆返回键：放在内容之后注册以优先消费。展开态先收起完整窗口；普通态只关闭最上卡片；无卡片时交还下层/系统返回。
                    val popupBackEnabled by remember { computedStateOf { egPopupDeck.canHandleBack } }
                    val popupBackEventState = rememberNavigationEventState(NavigationEventInfo.None)
                    NavigationBackHandler(
                        state = popupBackEventState,
                        isBackEnabled = popupBackEnabled,
                        onBackCompleted = { egPopupDeck.handleBack() },
                    )
                }
            }
        }
    }

    CapturedAnimatedVisibility(
        visible = appState.showFPSMonitor,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        FPSMonitor(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .captionBarPadding(),
        )
    }
}

@Composable
private fun AppNavHost(
    backStack: NavBackStack,
    navigator: Navigator,
    transition: NavTransition,
    effects: NavDisplayEffects,
    swipeBackDirection: NavSwipeDirection,
    padding: PaddingValues,
    navigationItems: List<EgNavItem>,
    mainPagerState: MainPagerState,
    modifier: Modifier = Modifier,
) {
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { navigator.pop() },
        transition = transition,
        effects = effects,
    ) {
        entry<Route.Main>(swipeDismiss = swipeBackDirection) {
            CompositionLocalProvider(
                LocalTopAppBarTitleAlpha provides DefaultTopAppBarTitleAlpha,
                LocalTopAppBarCenterObstructionStart provides DefaultTopAppBarCenterObstructionStart,
            ) {
                Home(
                    navigationItems = navigationItems,
                    mainPagerState = mainPagerState,
                )
            }
        }
        entry<Route.Component>(swipeDismiss = swipeBackDirection) { route ->
            ComponentPage(demo = route.demo, padding = padding)
        }
        entry<Route.PullToRefresh>(swipeDismiss = swipeBackDirection) {
            PullToRefreshPage(padding = padding)
        }
        entry<Route.About>(swipeDismiss = swipeBackDirection) {
            AboutPage(padding = padding)
        }
        entry<Route.ThemeSettings>(swipeDismiss = swipeBackDirection) {
            ThemeSettingsPage(padding = padding)
        }
        entry<Route.License>(swipeDismiss = swipeBackDirection) {
            LicensePage(padding = padding)
        }
        entry<Route.EglcPanel>(swipeDismiss = swipeBackDirection) {
            EglcPanelDemoPage(padding = padding)
        }
        entry<Route.EgmPanel>(swipeDismiss = swipeBackDirection) {
            EgmPanelDemoPage(padding = padding)
        }
        entry<Route.Navigation>(swipeDismiss = swipeBackDirection) { route ->
            val index = remember(route) {
                backStack.filter { it is Route.Navigation || it is Route.ExpansionDetail }.indexOf(route) + 1
            }
            NavTestPage(
                index = index,
                padding = padding,
                route = route,
            )
        }
        entry<Route.MultiScaffold>(swipeDismiss = swipeBackDirection) {
            MultiScaffoldTestPage(padding = padding)
        }
        entry<Route.NestedNav>(swipeDismiss = swipeBackDirection) {
            NestedNavTestPage(padding = padding)
        }
        entry<Route.ExpansionDetail>(transition = NavTransitions.Expansion, swipeDismiss = swipeBackDirection) { route ->
            val index = remember(route) {
                backStack.filter { it is Route.Navigation || it is Route.ExpansionDetail }.indexOf(route) + 1
            }
            NavTestPage(index = index, padding = padding, route = route)
        }
        entry<Route.OverscrollLoadMore>(swipeDismiss = swipeBackDirection) {
            OverscrollLoadMorePage(padding = padding)
        }
    }
}

@Composable
private fun Home(
    navigationItems: List<EgNavItem>,
    mainPagerState: MainPagerState,
) {
    val appState = LocalAppState.current
    val backdrop = rememberBlurBackdrop()
    val pagerContent = remember(mainPagerState.pagerState) {
        movableContentOf<PaddingValues, Modifier> { pagerPadding, pagerModifier ->
            AppPager(
                padding = pagerPadding,
                pagerState = mainPagerState.pagerState,
                modifier = pagerModifier,
            )
        }
    }
    // 所有屏幕宽度共用同一套底部悬浮玻璃导航栏；宽屏只由 EgNavigationBar 内部做最大宽度 / 边距 / insets 适配。
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = LocalAppPageInsets.current.safeInsets,
        bottomBar = {
            EgNavigationBar(
                items = navigationItems,
                selectedIndex = mainPagerState.selectedPage,
                onSelect = { mainPagerState.animateToPage(it) },
                backdrop = backdrop,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                show = appState.showFloatingActionButton,
                style = appState.floatingActionButtonStyle,
                backdrop = backdrop,
            )
        },
        floatingActionButtonPosition = appState.floatingActionButtonPosition.toFabPosition(),
        floatingToolbar = {
            FloatingToolbar(
                showFloatingToolbar = appState.showFloatingToolbar,
                floatingToolbarOrientation = appState.floatingToolbarOrientation,
                style = appState.floatingToolbarStyle,
                backdrop = backdrop,
            )
        },
        floatingToolbarPosition = appState.floatingToolbarPosition.toToolbarPosition(),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
            pagerContent(
                innerPadding,
                Modifier.imePadding(),
            )
        }
    }
}

@Composable
private fun FloatingActionButton(
    show: Boolean,
    style: Int,
    backdrop: Backdrop? = null,
) {
    if (show) {
        val uriHandler = LocalUriHandler.current
        if (style == 1) {
            GlassFloatingActionButton(
                onClick = {
                    uriHandler.openUri(UIConstants.GITHUB_URL)
                },
                backdrop = backdrop,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Link),
                    tint = MiuixTheme.colorScheme.onPrimary,
                    contentDescription = "GitHub",
                )
            }
        } else {
            FloatingActionButton(
                onClick = {
                    uriHandler.openUri(UIConstants.GITHUB_URL)
                },
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Link),
                    tint = MiuixTheme.colorScheme.onPrimary,
                    contentDescription = "GitHub",
                )
            }
        }
    }
}

@Composable
private fun FloatingToolbar(
    showFloatingToolbar: Boolean,
    floatingToolbarOrientation: Int,
    style: Int,
    backdrop: Backdrop? = null,
) {
    CapturedAnimatedVisibility(
        visible = showFloatingToolbar,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val toolbarContent: @Composable () -> Unit = {
            AnimatedContent(
                targetState = floatingToolbarOrientation,
            ) { orientation ->
                val iconTint = if (style == 1) {
                    MiuixTheme.colorScheme.onSurface
                } else {
                    MiuixTheme.colorScheme.onPrimary
                }
                val content = @Composable {
                    IconButton(onClick = { /* Action 1 */ }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                            contentDescription = tr("Edit"),
                            tint = iconTint,
                        )
                    }
                    IconButton(onClick = { /* Action 2 */ }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                            contentDescription = tr("Delete"),
                            tint = iconTint,
                        )
                    }
                    IconButton(onClick = { /* Action 3 */ }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                            contentDescription = tr("More"),
                            tint = iconTint,
                        )
                    }
                }
                when (orientation) {
                    0 -> Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) { content() }

                    else -> Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) { content() }
                }
            }
        }
        if (style == 1) {
            GlassFloatingToolbar(
                backdrop = backdrop,
                cornerRadius = 20.dp,
            ) {
                toolbarContent()
            }
        } else {
            FloatingToolbar(
                color = MiuixTheme.colorScheme.primary,
                cornerRadius = 20.dp,
            ) {
                toolbarContent()
            }
        }
    }
}

private fun Int.toFabPosition(): FabPosition = when (this) {
    0 -> FabPosition.Start
    1 -> FabPosition.Center
    2 -> FabPosition.End
    else -> FabPosition.EndOverlay
}

private fun Int.toToolbarPosition(): ToolbarPosition = when (this) {
    0 -> ToolbarPosition.TopStart
    1 -> ToolbarPosition.CenterStart
    2 -> ToolbarPosition.BottomStart
    3 -> ToolbarPosition.TopEnd
    4 -> ToolbarPosition.CenterEnd
    5 -> ToolbarPosition.BottomEnd
    6 -> ToolbarPosition.TopCenter
    else -> ToolbarPosition.BottomCenter
}

@Composable
fun AppPager(
    padding: PaddingValues,
    pagerState: PagerState,
    modifier: Modifier = Modifier,
) {
    val appState = LocalAppState.current
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    val nativeConnection = PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal)
    HorizontalPager(
        state = pagerState,
        modifier = modifier.pagerGestureOverride(
            pagerState = pagerState,
            flingBehavior = flingBehavior,
            mode = appState.pagerInterceptionMode,
            enabled = appState.enablePageUserScroll,
        ),
        userScrollEnabled = appState.enablePageUserScroll &&
            appState.pagerInterceptionMode != PagerInterceptionMode.CrossAxis.ordinal,
        pageNestedScrollConnection = if (
            appState.pagerInterceptionMode == PagerInterceptionMode.CrossAxis.ordinal
        ) {
            PagerGestureNestedScrollConnection
        } else {
            nativeConnection
        },
        verticalAlignment = Alignment.Top,
        flingBehavior = flingBehavior,
        beyondViewportPageCount = 1,
        pageContent = { page ->
            // Pages out of view keep the last page insets while a pager drag is in flight.
            val hidden = remember(pagerState, page) {
                computedStateOf {
                    abs(page - pagerState.currentPage - pagerState.currentPageOffsetFraction) >= 1f
                }
            }
            val insets = LocalAppPageInsets.current
            val pageInsets = remember(insets, hidden) { insets.whenHidden { hidden.value } }
            val frozenConstraints = remember(hidden) { Modifier.keepConstraintsWhile { hidden.value } }
            CompositionLocalProvider(LocalAppPageInsets provides pageInsets) {
                Box(modifier = frozenConstraints) {
                    AppPage(page = page, padding = padding)
                }
            }
        },
    )
}

/** Measures with the last constraints seen while [frozen] was false. */
private fun Modifier.keepConstraintsWhile(frozen: () -> Boolean): Modifier {
    var last: Constraints? = null
    return layout { measurable, constraints ->
        val held = last
        val used = if (held != null && frozen()) held else constraints.also { last = it }
        val placeable = measurable.measure(used)
        layout(constraints.constrainWidth(placeable.width), constraints.constrainHeight(placeable.height)) {
            placeable.place(0, 0)
        }
    }
}

@Composable
private fun AppPage(
    page: Int,
    padding: PaddingValues,
) {
    val language = LocalAppState.current.language
    key(language) {
        when (page) {
            UIConstants.MAIN_PAGE_INDEX -> MainPage(padding = padding)
            UIConstants.ICON_PAGE_INDEX -> IconsPage(padding = padding)
            UIConstants.COLOR_PAGE_INDEX -> ColorPage(padding = padding)
            UIConstants.TEXT_STYLE_PAGE_INDEX -> TextStylePage(padding = padding)
            UIConstants.EGUI_PAGE_INDEX -> EguiPage(padding = padding)
            else -> SettingsPage(padding = padding)
        }
    }
}

@Composable
private fun MainScreenBackHandler(
    mainState: MainPagerState,
    navigator: Navigator,
) {
    val isPagerBackHandlerEnabled by remember {
        computedStateOf {
            navigator.current() is Route.Main && navigator.backStackSize() == 1 && mainState.selectedPage != 0
        }
    }

    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)

    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = isPagerBackHandlerEnabled,
        onBackCompleted = {
            mainState.animateToPage(0)
        },
    )
}

@Stable
class MainPagerState(
    val pagerState: PagerState,
    private val coroutineScope: CoroutineScope,
) {
    var selectedPage by mutableIntStateOf(pagerState.currentPage)
        private set

    var isNavigating by mutableStateOf(false)
        private set

    private var navJob: Job? = null

    fun animateToPage(targetIndex: Int) {
        if (targetIndex == selectedPage) return

        navJob?.cancel()

        selectedPage = targetIndex
        isNavigating = true

        navJob = coroutineScope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.springAnimateToPage(targetIndex)
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != targetIndex) {
                        selectedPage = pagerState.currentPage
                    }
                }
            }
        }
    }

    fun syncPage() {
        if (!isNavigating && selectedPage != pagerState.currentPage) {
            selectedPage = pagerState.currentPage
        }
    }
}

@Composable
fun rememberMainPagerState(
    pagerState: PagerState,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
): MainPagerState = remember(pagerState, coroutineScope) {
    MainPagerState(pagerState, coroutineScope)
}

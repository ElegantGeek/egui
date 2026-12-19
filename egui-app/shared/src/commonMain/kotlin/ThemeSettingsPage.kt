// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(ExperimentalScrollBarApi::class)

import com.elegantgeek.egui.i18n.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import component.BackNavigationIcon
import component.CardItem
import component.groupedCardItems
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import ui.fixedKeyColorController
import ui.isInDarkTheme
import ui.keyColorFor
import ui.KeyColors
import utils.AdaptiveTopAppBar
import utils.BlurredBar
import utils.pageContentPadding
import utils.pageScrollModifiers
import utils.rememberBlurBackdrop
import kotlin.math.roundToInt

private val KeyColorOptions: List<String> get() = KeyColors.map { tr(it.first) }
private val NavTransitionStyleOptions: List<String> get() = listOf(tr("EGUI"), tr("AOSP"), tr("Expansion"))
private val PagerGestureModeOptions: List<String> get() = listOf(tr("Default"), tr("Cross-Axis"))
private val DensityScaleKeyPoints = listOf(80f, 90f, 100f, 110f)

@Composable
fun ThemeSettingsPage(
    padding: PaddingValues,
) {
    val appState = LocalAppState.current
    val updateAppState = LocalUpdateAppState.current
    val isWideScreen = LocalIsWideScreen.current
    val navigator = LocalNavigator.current
    val onPredictiveBackChange = LocalOnPredictiveBackChange.current
    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()

    val isSystem = appState.colorMode == 0
    val isDark = when (appState.colorMode) {
        2 -> true
        1 -> false
        else -> isInDarkTheme()
    }

    Scaffold(
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    title = tr("Theme Settings"),
                    showTopAppBar = appState.showTopAppBar,
                    isWideScreen = isWideScreen,
                    scrollBehavior = topAppBarScrollBehavior,
                    color = barColor,
                    navigationIcon = {
                        BackNavigationIcon(onClick = { navigator.pop() })
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.pageScrollModifiers(
                    appState.enableScrollEndHaptic,
                    appState.showTopAppBar,
                    topAppBarScrollBehavior,
                ),
                overscrollEffect = null,
                contentPadding = pageContentPadding(innerPadding, padding),
            ) {
                item(key = "themePreview") {
                    val previewKeyColor = keyColorFor(appState.seedIndex)
                    val lightPreviewColors = rememberFixedKeyColorPreviewColors(previewKeyColor, dark = false)
                    val darkPreviewColors = rememberFixedKeyColorPreviewColors(previewKeyColor, dark = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ThemeModePreview(
                            title = tr("Light Mode"),
                            dark = false,
                            wide = isWideScreen,
                            previewColors = lightPreviewColors,
                            isSelected = !isDark,
                            onClick = {
                                updateAppState { state ->
                                    state.copy(colorMode = 1)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ThemeModePreview(
                            title = tr("Dark Mode"),
                            dark = true,
                            wide = isWideScreen,
                            previewColors = darkPreviewColors,
                            isSelected = isDark,
                            onClick = {
                                updateAppState { state ->
                                    state.copy(colorMode = 2)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item(key = "followSystem") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        SwitchPreference(
                            title = tr("Follow System"),
                            checked = isSystem,
                            onCheckedChange = { followSystem ->
                                updateAppState { state ->
                                    val newMode = if (followSystem) 0 else if (isDark) 2 else 1
                                    state.copy(colorMode = newMode)
                                }
                            },
                        )
                    }
                }

                item(key = "themeColorTitle") {
                    SmallTitle(text = tr("Theme"))
                }

                groupedCardItems(
                    keyPrefix = "themeColor",
                    outerTopPadding = 0.dp,
                    outerBottomPadding = 12.dp,
                    items = buildList {
                        add(
                            CardItem("themeColor") {
                                GlassDropdownPreference(
                                    backdrop = backdrop,
                                    title = tr("Theme Color", "主题色"),
                                    items = KeyColorOptions,
                                    selectedIndex = appState.seedIndex,
                                    onSelectedIndexChange = { updateAppState { state -> state.copy(seedIndex = it) } },
                                )
                            },
                        )
                    },
                )

                item(key = "appearanceTitle") {
                    SmallTitle(text = tr("Appearance & Interaction"))
                }

                groupedCardItems(
                    keyPrefix = "themeAppearance",
                    outerTopPadding = 0.dp,
                    outerBottomPadding = 12.dp,
                    items = buildList {
                        if (isRuntimeShaderSupported()) {
                            add(
                                CardItem("squircle") {
                                    SwitchPreference(
                                        title = tr("Enable Squircle Shapes"),
                                        checked = appState.enableSquircle,
                                        onCheckedChange = { updateAppState { state -> state.copy(enableSquircle = it) } },
                                    )
                                },
                            )
                            add(
                                CardItem("blur") {
                                    SwitchPreference(
                                        title = tr("Enable Blur Effect"),
                                        checked = appState.enableBlur,
                                        onCheckedChange = { updateAppState { state -> state.copy(enableBlur = it) } },
                                    )
                                },
                            )
                        }
                        add(
                            CardItem("scrollEndHaptic") {
                                SwitchPreference(
                                    title = tr("Enable Scroll End Haptic"),
                                    checked = appState.enableScrollEndHaptic,
                                    onCheckedChange = { updateAppState { state -> state.copy(enableScrollEndHaptic = it) } },
                                )
                            },
                        )
                        add(
                            CardItem("pageUserScroll") {
                                SwitchPreference(
                                    title = tr("Enable Page User Scroll"),
                                    checked = appState.enablePageUserScroll,
                                    onCheckedChange = { updateAppState { state -> state.copy(enablePageUserScroll = it) } },
                                )
                            },
                        )
                        add(
                            CardItem("pagerGestureMode", visible = appState.enablePageUserScroll) {
                                GlassDropdownPreference(
                                    backdrop = backdrop,
                                    title = tr("Pager Gesture Mode"),
                                    items = PagerGestureModeOptions,
                                    selectedIndex = appState.pagerInterceptionMode,
                                    onSelectedIndexChange = { updateAppState { state -> state.copy(pagerInterceptionMode = it) } },
                                )
                            },
                        )
                        add(
                            CardItem("densityScale") {
                                GlobalScalePreference(
                                    densityScale = appState.densityScale,
                                    backdrop = backdrop,
                                    onDensityScaleChange = { nextScale ->
                                        updateAppState { state -> state.copy(densityScale = nextScale) }
                                    },
                                )
                            },
                        )
                    },
                )

                item(key = "themeNavigationTitle") {
                    SmallTitle(text = tr("Navigation"))
                }

                groupedCardItems(
                    keyPrefix = "themeNavigation",
                    outerTopPadding = 0.dp,
                    outerBottomPadding = 12.dp,
                    items = buildList {
                        add(
                            CardItem("transitionStyle") {
                                GlassDropdownPreference(
                                    backdrop = backdrop,
                                    title = tr("Transition Style"),
                                    items = NavTransitionStyleOptions,
                                    selectedIndex = appState.navTransitionStyle,
                                    onSelectedIndexChange = { updateAppState { state -> state.copy(navTransitionStyle = it) } },
                                )
                            },
                        )
                        add(
                            CardItem("cornerClip") {
                                SwitchPreference(
                                    title = tr("Enable Corner Clip"),
                                    summary = tr("Clip the top scene with rounded corners during transitions"),
                                    checked = appState.enableCornerClip,
                                    onCheckedChange = { updateAppState { state -> state.copy(enableCornerClip = it) } },
                                )
                            },
                        )
                        add(
                            CardItem("dim") {
                                SwitchPreference(
                                    title = tr("Enable Dim"),
                                    summary = tr("Dim the scene behind during transitions"),
                                    checked = appState.enableDim,
                                    onCheckedChange = { updateAppState { state -> state.copy(enableDim = it) } },
                                )
                            },
                        )
                        add(
                            CardItem("blockInput") {
                                SwitchPreference(
                                    title = tr("Block Input During Transition"),
                                    summary = tr("Block touch input on the non-target scene"),
                                    checked = appState.blockInputDuringTransition,
                                    onCheckedChange = { updateAppState { state -> state.copy(blockInputDuringTransition = it) } },
                                )
                            },
                        )
                        add(
                            CardItem("swipeBack") {
                                SwitchPreference(
                                    title = tr("Enable Swipe Back"),
                                    summary = tr("Swipe a pushed page to pop it; direction follows layout"),
                                    checked = appState.enableSwipeBack,
                                    onCheckedChange = { updateAppState { state -> state.copy(enableSwipeBack = it) } },
                                )
                            },
                        )
                        add(
                            CardItem("predictiveBack", visible = onPredictiveBackChange != null) {
                                SwitchPreference(
                                    title = tr("Predictive Back"),
                                    summary = tr("Enable predictive back gesture animation"),
                                    checked = appState.enablePredictiveBack,
                                    onCheckedChange = { checked ->
                                        updateAppState { state -> state.copy(enablePredictiveBack = checked) }
                                        onPredictiveBackChange?.invoke(checked)
                                    },
                                )
                            },
                        )
                    },
                )

                item(key = "themeSettingsBottomSpacer") { Spacer(modifier = Modifier.height(12.dp)) }
            }
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(lazyListState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding = pageContentPadding(innerPadding, padding),
                topAppBarScrollBehavior = topAppBarScrollBehavior.takeIf { appState.showTopAppBar },
            )
        }
    }
}

@Composable
private fun ThemeModePreview(
    title: String,
    dark: Boolean,
    wide: Boolean,
    previewColors: Colors?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.RadioButton
            selected = isSelected
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(
                    width = 3.dp,
                    color = if (isSelected) MiuixTheme.colorScheme.primary else Color.Transparent,
                    cornerRadius = 26.dp,
                )
                .padding(6.dp),
        ) {
            ThemeModeIllustration(dark = dark, wide = wide, previewColors = previewColors)
        }
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ThemeModeIllustration(
    dark: Boolean,
    wide: Boolean,
    previewColors: Colors?,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(if (wide) 2f else 1f)
            .squircleClip(20.dp)
            .drawWithCache {
                val bgBrush = if (previewColors == null) Brush.verticalGradient(ThemeIllustrationGradientColors) else null
                val bgColor = previewColors?.background ?: Color.Unspecified
                val defaultPanelColor = if (dark) ThemeIllustrationDarkPanelColor else ThemeIllustrationLightPanelColor
                val defaultLineColor = if (dark) ThemeIllustrationDarkLineColor else ThemeIllustrationLightLineColor
                // 主题色：首行用强调容器色，其余用中性表面容器色。
                val accentPanelColor = previewColors?.secondaryContainerVariant ?: defaultPanelColor
                val accentLineColor = previewColors?.onSecondaryContainerVariant ?: defaultLineColor
                val panelColor = previewColors?.surfaceContainer ?: defaultPanelColor
                val lineColor = previewColors?.onSurfaceContainer ?: defaultLineColor
                onDrawBehind {
                    if (bgBrush != null) drawRect(brush = bgBrush) else drawRect(color = bgColor)
                    val illustrationWidth = size.width * if (wide) 0.7f else 1f
                    val start = (size.width - illustrationWidth) / 2f
                    val unitX = illustrationWidth / 680f
                    val unitY = size.height / 680f
                    val cornerUnit = minOf(unitX, unitY)
                    val panelSize = Size(584f * unitX, 176f * unitY)
                    val panelCorner = CornerRadius(44f * cornerUnit)
                    val lineCorner = CornerRadius(12f * cornerUnit)
                    val lineX = start + 112f * unitX
                    val lineH = 24f * unitY
                    for (i in ThemeIllustrationRowTops.indices) {
                        val top = ThemeIllustrationRowTops[i]
                        val rowLineColor = if (i == 0) accentLineColor else lineColor
                        drawRoundRect(
                            color = if (i == 0) accentPanelColor else panelColor,
                            topLeft = Offset(start + 48f * unitX, top * unitY),
                            size = panelSize,
                            cornerRadius = panelCorner,
                        )
                        for (j in ThemeIllustrationLineOffsets.indices) {
                            drawRoundRect(
                                color = rowLineColor,
                                topLeft = Offset(lineX, (top + ThemeIllustrationLineOffsets[j]) * unitY),
                                size = Size(ThemeIllustrationLineWidths[j] * unitX, lineH),
                                cornerRadius = lineCorner,
                            )
                        }
                    }
                }
            },
    )
}

/**
 * 固定主题色下的亮 / 暗预览配色：与 [ThemeController] 解析保持一致，不读取系统壁纸动态色。
 */
@Composable
private fun rememberFixedKeyColorPreviewColors(keyColor: Color, dark: Boolean): Colors {
    val controller = remember(keyColor, dark) {
        fixedKeyColorController(if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight, keyColor)
    }
    return controller.currentColors()
}

private val ThemeIllustrationGradientColors = listOf(Color(0xFF406EFF), Color(0xFF55B9FA))
private val ThemeIllustrationLightPanelColor = Color.White.copy(alpha = 0.2f)
private val ThemeIllustrationDarkPanelColor = Color.Black.copy(alpha = 0.2f)
private val ThemeIllustrationLightLineColor = Color(0xFF285ABC).copy(alpha = 0.6f)
private val ThemeIllustrationDarkLineColor = Color.White.copy(alpha = 0.35f)
private val ThemeIllustrationRowTops = floatArrayOf(148f, 356f)
private val ThemeIllustrationLineOffsets = floatArrayOf(52f, 100f)
private val ThemeIllustrationLineWidths = floatArrayOf(460f, 312f)

@Composable
private fun GlobalScalePreference(
    densityScale: Float,
    backdrop: LayerBackdrop?,
    onDensityScaleChange: (Float) -> Unit,
) {
    var densityScaleDraft by remember { mutableFloatStateOf((densityScale * 100f).roundToInt().toFloat()) }
    var showDensityScaleDialog by remember { mutableStateOf(false) }
    val densityScaleTextState = rememberTextFieldState()

    LaunchedEffect(densityScale) {
        densityScaleDraft = (densityScale * 100f).roundToInt().toFloat()
    }

    fun updateDensityScale(percent: Float) {
        val nextPercent = percent.roundToInt().coerceIn(
            (MIN_DENSITY_SCALE * 100f).roundToInt(),
            (MAX_DENSITY_SCALE * 100f).roundToInt(),
        )
        val nextScale = normalizeDensityScale(nextPercent / 100f)
        densityScaleDraft = nextScale * 100f
        onDensityScaleChange(nextScale)
    }

    ArrowPreference(
        title = tr("Global Scale"),
        endActions = {
            Text(
                text = formatDensityScalePercent(densityScaleDraft),
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        bottomAction = {
            Slider(
                value = densityScaleDraft.coerceIn(
                    MIN_DENSITY_SCALE * 100f,
                    MAX_DENSITY_SCALE * 100f,
                ),
                onValueChange = { value ->
                    densityScaleDraft = value
                },
                modifier = Modifier.fillMaxWidth(),
                valueRange = (MIN_DENSITY_SCALE * 100f)..(MAX_DENSITY_SCALE * 100f),
                onValueChangeFinished = {
                    updateDensityScale(densityScaleDraft)
                },
                showKeyPoints = true,
                keyPoints = DensityScaleKeyPoints,
                magnetThreshold = 0.01f,
                hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            )
        },
        onClick = {
            densityScaleTextState.setTextAndPlaceCursorAtEnd(densityScaleDraft.roundToInt().toString())
            showDensityScaleDialog = true
        },
        holdDownState = showDensityScaleDialog,
    )
    DensityScaleDialog(
        show = showDensityScaleDialog,
        backdrop = backdrop,
        textState = densityScaleTextState,
        currentPercent = { densityScaleDraft },
        onDismiss = { showDensityScaleDialog = false },
        onConfirm = { percent ->
            updateDensityScale(percent)
            showDensityScaleDialog = false
        },
    )
}

@Composable
private fun DensityScaleDialog(
    show: Boolean,
    backdrop: LayerBackdrop?,
    textState: TextFieldState,
    currentPercent: () -> Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    GlassDialog(
        show = show,
        backdrop = backdrop,
        title = tr("Global Scale"),
        summary = tr("Adjust overall UI density scale"),
        onDismissRequest = onDismiss,
    ) {
        val focusRequester = remember { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current
        LaunchedEffect(show) {
            if (show) {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
        GlassTextField(
            state = textState,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            inputTransformation = DigitsOnlyTransformation.maxLengthReject(3),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            trailingIcon = {
                Text(
                    text = "%",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = tr("Cancel"), style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    val percent = textState.text.toString().toIntOrNull()?.toFloat() ?: currentPercent()
                    onConfirm(percent)
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text(text = tr("Confirm"), style = MiuixTheme.textStyles.button)
            }
        }
    }
}

private val DigitsOnlyTransformation = InputTransformation {
    if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
}

private fun formatDensityScalePercent(value: Float): String = "${value.roundToInt()}%"

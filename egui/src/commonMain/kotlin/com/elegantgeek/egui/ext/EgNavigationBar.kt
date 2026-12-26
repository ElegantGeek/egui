// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(InternalGraphicsResourceApi::class, InternalNavigationBarApi::class)

package com.elegantgeek.egui.ext

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.glassPressScale
import top.yukonga.miuix.kmp.internal.InternalNavigationBarApi
import top.yukonga.miuix.kmp.internal.navigationBarBottomPadding
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.internal.InternalGraphicsResourceApi
import top.yukonga.miuix.kmp.material.internal.rememberGraphicsResourceGeneration
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/**
 * EGUI 导航栏的唯一目的地条目模型（对应唯一的 [EgNavigationBar]）。
 *
 * 只承载业务语义数据：图标、标签与可访问性描述；不包含任何样式或交互配置。
 *
 * @property icon 该目的地显示的矢量图标。
 * @property label 图标下方的标签文字（同时作为默认可访问性描述）。
 * @property contentDescription 可访问性描述；为 `null` 时回退为 [label]。
 */
@Immutable
data class EgNavItem(
    val icon: ImageVector,
    val label: String,
    val contentDescription: String? = null,
)

// ---- 视觉与布局锁定值（对齐上游 Miuix 0.9.5 玻璃导航栏默认值，不向调用方暴露）----

private val EgNavBarHeight: Dp = 54.dp
private val EgNavBarIconSize: Dp = 25.dp
private val EgNavBarLabelSize: Dp = 11.dp
private val EgNavBarLargeLabelSize: Dp = 16.dp
private val EgNavBarContentPaddingVertical: Dp = 6.dp
private val EgNavBarLabelSpacing: Dp = 0.dp
private val EgNavBarIndicatorPaddingVertical: Dp = 3.dp
private val EgNavBarContentPaddingHorizontal: Dp = 8.dp
private val EgNavBarIndicatorOverhang: Dp = 5.dp
private const val EgNavBarPressedAlpha: Float = 0.6f
private val EgNavBarShape: GlassShape = GlassShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50))

// ---- EGUI 默认底部悬浮导航栏：任何宽度保持同一条底部悬浮形态，只做最大宽度与边距适配 ----

private val NavigationBarMaxWidth: Dp = 480.dp
private val NavigationBarHorizontalMargin: Dp = 16.dp

/**
 * EGUI 默认导航栏：液态玻璃质感的底部悬浮导航栏（基于 Miuix 玻璃材质拼造的 EGUI 组件）。
 *
 * 视觉、交互与形态固定（上游 Miuix 玻璃导航栏的胶囊材质、`GlassMotion` 弹簧、
 * 拖动指示器与按下反馈对齐保留），不提供任何样式、形状、高度、颜色、对齐或显示模式参数；
 * 颜色固定跟随 `MiuixTheme` 主题主色（`colorScheme.primary`），选中项与指示器都取主题主色。
 * 任何屏幕宽度（手机 / 平板 / 折叠屏 / 桌面）下都保持底部悬浮形态，
 * 内部仅做最大宽度（480dp）居中、16dp 水平边距与系统栏 insets 适配。
 *
 * 本组件是 EGUI 插件层提供的默认导航栏；上游 Miuix 的原生导航组件（`NavigationBar` /
 * `NavigationRail` / `GlassNavigationBar` / `GlassNavigationRail`）完整保留、互不冲突，宿主按需选用即可。
 *
 * 使用方只需提供目的地列表、当前选中下标与选中回调；玻璃采样源由 [backdrop] 传入：
 * 宿主用 miuix-blur 的 `rememberLayerBackdrop` 记录页面层并加到内容上，再把同一 backdrop 传入本组件
 * （`null` 时退回主题 `surfaceContainer` 实底的固定回退外观，用于牌堆同层这类无法采样的浮层）。
 *
 * @param items 目的地列表，按显示顺序排列。
 * @param selectedIndex 当前选中目的地的下标（越界时收敛到有效范围）。
 * @param onSelect 指针松手或键盘 / 无障碍激活时回调最终下标；被取消的手势不会触发。
 * @param modifier 标准 Compose 修饰符（仅用于宿主布局接入，不能改变导航栏样式 / 形态）。
 * @param backdrop 玻璃采样源 `Backdrop`；`null` 时使用实色回退。
 */
@Composable
fun EgNavigationBar(
    items: List<EgNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
) {
    if (items.isEmpty()) return
    val index = selectedIndex.coerceIn(0, items.lastIndex)
    val iconGeneration = rememberGraphicsResourceGeneration()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val selectedColor = MiuixTheme.colorScheme.primary
    val unselectedColor = MiuixTheme.colorScheme.onBackground
    val indicatorColor = MiuixTheme.colorScheme.primary.copy(alpha = if (isDark) 0.12f else 0.06f)
    val indicatorPressedColor = MiuixTheme.colorScheme.primary.copy(alpha = if (isDark) 0.26f else 0.16f)
    val stroke: EdgeStroke = GlassEdgeStrokes.forTheme(isDark = isDark)
    val materialTint = MiuixTheme.colorScheme.surfaceContainerHigh
    val material: GlassMaterial = remember(isDark, materialTint) {
        // 对齐 EGUI 固定主题色体系：液态玻璃本体 + surfaceContainerHigh 第三层着色（60%）。
        GlassMaterials.puredThinGlass(isDark = isDark).copy(
            third = GlassColorLayer(materialTint.copy(alpha = 0.6f), GlassColorBlendMode.SrcOver),
        )
    }

    val labelSize = with(density) {
        if (fontScale >= 1.6f) EgNavBarLargeLabelSize.toSp() else EgNavBarLabelSize.toSp()
    }
    val contentStart = with(density) { EgNavBarContentPaddingHorizontal.toPx() }
    val contentInset = with(density) { EgNavBarContentPaddingHorizontal.toPx() }
    val overhang = with(density) { EgNavBarIndicatorOverhang.toPx() }

    val barWidthState = remember { mutableIntStateOf(0) }
    val pressedIndexState = remember { mutableIntStateOf(-1) }
    val dragging = remember { mutableStateOf(false) }
    var settleGeneration by remember { mutableIntStateOf(0) }

    val scope = rememberCoroutineScope()
    val left = remember { Animatable(0f) }
    val right = remember { Animatable(0f) }
    fun animateIndicator(
        newLeft: Float,
        newRight: Float,
        leftSpring: SpringSpec<Float> = GlassMotion.edgeSpring(newLeft <= left.value),
        rightSpring: SpringSpec<Float> = GlassMotion.edgeSpring(newLeft > left.value),
    ) {
        if (left.targetValue == newLeft && right.targetValue == newRight) return
        // Shared springs preserve velocity when the target changes.
        scope.launch { left.animateTo(newLeft, leftSpring) }
        scope.launch { right.animateTo(newRight, rightSpring) }
    }

    // Settle after composition commits the selection returned by onSelect. The even split waits for
    // the bar's size, so its first "no slot yet" result is revisited once it is known.
    LaunchedEffect(index, settleGeneration, items.size, contentStart, contentInset, overhang) {
        snapshotFlow { barWidthState.intValue }.collectLatest { currentBarWidth ->
            if (dragging.value) return@collectLatest
            if (currentBarWidth <= contentStart + contentInset) return@collectLatest
            val slotWidth = ((currentBarWidth - contentStart - contentInset) / items.size).coerceAtLeast(0f)
            val targetLeft = contentStart - overhang + index * slotWidth
            val targetRight = contentStart + overhang + (index + 1) * slotWidth
            if (right.value <= left.value) {
                left.snapTo(targetLeft)
                right.snapTo(targetRight)
            } else {
                animateIndicator(targetLeft, targetRight)
            }
        }
    }
    val chipPressed by remember { computedStateOf { pressedIndexState.intValue >= 0 } }

    val onSelectState by rememberUpdatedState(onSelect)
    val cutout = WindowInsets.displayCutout
    val navBars = WindowInsets.navigationBars
    val horizontalInsets = remember(cutout, navBars) {
        cutout.union(navBars).only(WindowInsetsSides.Horizontal)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(horizontalInsets),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = NavigationBarMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = NavigationBarHorizontalMargin),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(navigationBarBottomPadding(enabled = true))
                    .heightIn(min = EgNavBarHeight)
                    .glassPanel(
                        backdrop = backdrop,
                        shape = EgNavBarShape,
                        style = GlassDefaults.Style,
                        alpha = 1f,
                        material = material,
                        stroke = stroke,
                        shadow = GlassShadows.Float,
                        shading = false,
                        fallback = if (backdrop == null || !isRuntimeShaderSupported()) {
                            Modifier
                                .clip(EgNavBarShape)
                                .background(MiuixTheme.colorScheme.surfaceContainer)
                        } else {
                            null
                        },
                    )
                    .onSizeChanged { barWidthState.intValue = it.width }
                    .pointerInput(
                        items.size,
                        contentStart,
                        contentInset,
                        overhang,
                        layoutDirection,
                    ) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val selectionWidth = size.width.toFloat()
                            if (selectionWidth <= contentStart + contentInset) return@awaitEachGesture
                            // Freeze hit regions until release; only the indicator previews selection.
                            val selectionSlotWidth = (selectionWidth - contentStart - contentInset) / items.size
                            fun logicalX(x: Float) = if (layoutDirection == LayoutDirection.Rtl) size.width - x else x
                            fun indexAt(x: Float): Int = ((x - contentStart) / selectionSlotWidth)
                                .toInt()
                                .coerceIn(0, items.lastIndex)

                            val minLeft = contentStart - overhang
                            val downX = logicalX(down.position.x)
                            var selectionX = downX
                            var current = indexAt(downX)
                            pressedIndexState.intValue = current
                            dragging.value = true
                            val pressedLeft = minLeft + current * selectionSlotWidth
                            animateIndicator(pressedLeft, pressedLeft + selectionSlotWidth + overhang * 2f)
                            var grabOffset = Float.NaN
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.isConsumed) break
                                    if (!change.pressed) {
                                        if (change.changedToUp()) {
                                            val releaseDelta = change.position.x - change.previousPosition.x
                                            selectionX += if (layoutDirection == LayoutDirection.Rtl) -releaseDelta else releaseDelta
                                            onSelectState(indexAt(selectionX))
                                            change.consume()
                                        }
                                        break
                                    }
                                    // The layout can still resize externally while a pointer is held.
                                    val width = size.width.toFloat()
                                    val chipW = ((width - contentStart - contentInset) / items.size)
                                        .coerceAtLeast(0f) + overhang * 2f
                                    // Overshoot the destinations slightly so the rendered edge squeezes.
                                    val travelStart = contentStart - contentInset
                                    val maxLeft = (width - chipW).coerceAtLeast(travelStart)
                                    val x = logicalX(change.position.x)
                                    // Both positions use the current local coordinates, so their
                                    // delta excludes movement caused by the capsule's placement.
                                    val pointerDelta = change.position.x - change.previousPosition.x
                                    val delta = if (layoutDirection == LayoutDirection.Rtl) -pointerDelta else pointerDelta
                                    selectionX += delta
                                    if (grabOffset.isNaN()) {
                                        if (abs(selectionX - downX) < viewConfiguration.touchSlop) {
                                            pressedIndexState.intValue = indexAt(selectionX)
                                            continue
                                        }
                                        // Preserve the press anchor, not the unfinished animation's lag.
                                        grabOffset = downX - pressedLeft
                                    }
                                    val chipLeft = (x - grabOffset).coerceIn(travelStart, maxLeft)
                                    val next = indexAt(selectionX)
                                    val target = egDragTarget(chipLeft, chipW, travelStart, width, delta, next != current)
                                    animateIndicator(target.left, target.right, target.leftSpring, target.rightSpring)
                                    current = next
                                    pressedIndexState.intValue = next
                                    change.consume()
                                }
                            } finally {
                                pressedIndexState.intValue = -1
                                dragging.value = false
                                settleGeneration++
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                EgNavBarIndicator(
                    pressed = chipPressed,
                    height = EgNavBarHeight - EgNavBarIndicatorPaddingVertical * 2,
                    color = indicatorColor,
                    pressedColor = indicatorPressedColor,
                    modifier = Modifier
                        .matchParentSize()
                        .padding(vertical = EgNavBarIndicatorPaddingVertical)
                        .layout { measurable, constraints ->
                            // Both edges are clamped on every frame, not just at the target. Keep the
                            // spring alive so the other edge still rebounds.
                            val bounds = if (right.value <= left.value && constraints.maxWidth > contentStart + contentInset) {
                                val slotWidth = ((constraints.maxWidth - contentStart - contentInset) / items.size).coerceAtLeast(0f)
                                val targetLeft = contentStart - overhang + index * slotWidth
                                val targetRight = contentStart + overhang + (index + 1) * slotWidth
                                egIndicatorBounds(
                                    targetLeft,
                                    targetRight,
                                    constraints.maxWidth.toFloat(),
                                    contentStart - overhang,
                                    contentInset - overhang,
                                )
                            } else {
                                egIndicatorBounds(
                                    left.value,
                                    right.value,
                                    constraints.maxWidth.toFloat(),
                                    contentStart - overhang,
                                    contentInset - overhang,
                                )
                            }
                            val start = bounds.x.fastRoundToInt()
                            val width = (bounds.y.fastRoundToInt() - start).coerceAtLeast(0)
                            val placeable = measurable.measure(
                                constraints.copy(minWidth = width, maxWidth = width),
                            )
                            layout(constraints.maxWidth, placeable.height) {
                                placeable.placeRelative(IntOffset(start, 0))
                            }
                        },
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .padding(horizontal = EgNavBarContentPaddingHorizontal),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val pressedIndexProvider = remember { { pressedIndexState.intValue } }
                    items.forEachIndexed { position, item ->
                        key(item) {
                            EgNavBarItemContent(
                                item = item,
                                position = position,
                                selected = position == index,
                                pressedIndexProvider = pressedIndexProvider,
                                selectedColor = selectedColor,
                                unselectedColor = unselectedColor,
                                labelSize = labelSize,
                                height = EgNavBarHeight,
                                onSelect = onSelectState,
                                iconGeneration = iconGeneration,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.EgNavBarItemContent(
    item: EgNavItem,
    position: Int,
    selected: Boolean,
    pressedIndexProvider: () -> Int,
    selectedColor: Color,
    unselectedColor: Color,
    labelSize: TextUnit,
    height: Dp,
    onSelect: (Int) -> Unit,
    iconGeneration: Any?,
) {
    val tintState = animateColorAsState(
        targetValue = if (selected) selectedColor else unselectedColor,
        animationSpec = GlassMotion.navContent(),
        label = "egNavigationTint",
    )
    val tintProducer = remember { ColorProducer { tintState.value } }
    val isPressed by remember(position) {
        computedStateOf { pressedIndexProvider() == position }
    }
    val pressAlpha = animateFloatAsState(
        targetValue = if (isPressed) {
            EgNavBarPressedAlpha
        } else {
            1f
        },
        animationSpec = GlassMotion.navContentFloat(),
        label = "egNavigationPress",
    )
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = height)
            .graphicsLayer { this.alpha = pressAlpha.value }
            .padding(
                horizontal = EgNavBarIndicatorOverhang,
                vertical = EgNavBarContentPaddingVertical,
            )
            .semantics(mergeDescendants = true) {
                this.role = Role.Tab
                this.selected = selected
                (item.contentDescription ?: item.label).let {
                    this.contentDescription = it
                }
                onClick {
                    onSelect(position)
                    true
                }
            }
            .onKeyEvent { event ->
                val activationKey = event.key == Key.Enter ||
                    event.key == Key.NumPadEnter ||
                    event.key == Key.Spacebar
                if (activationKey) {
                    if (event.type == KeyEventType.KeyUp) onSelect(position)
                    true
                } else {
                    false
                }
            }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(EgNavBarLabelSpacing),
        ) {
            // Recreate the icon's draw cache and its tint layer after resume.
            key(iconGeneration) {
                Icon(
                    painter = rememberVectorPainter(item.icon),
                    tint = tintProducer,
                    contentDescription = null,
                    modifier = Modifier.size(EgNavBarIconSize),
                )
            }
            val baseLabelStyle = MiuixTheme.textStyles.footnote2
            val labelTextStyle = remember(baseLabelStyle, labelSize) {
                baseLabelStyle.copy(fontSize = labelSize)
            }
            Text(
                text = item.label,
                color = tintProducer,
                style = labelTextStyle,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 选中目的地下方的指示器胶囊（移植自上游玻璃导航栏指示器，仅保留本导航栏使用的路径）。
 *
 * 只做玻璃之上的着色与按压反馈：尺寸与位置由调用方决定。
 */
@Composable
private fun EgNavBarIndicator(
    pressed: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = EgNavBarHeight - EgNavBarIndicatorPaddingVertical * 2,
    color: Color,
    pressedColor: Color,
) {
    val density = LocalDensity.current
    val scale = animateFloatAsState(
        targetValue = if (pressed) {
            glassPressScale(with(density) { height.toPx() }, density.density)
        } else {
            1f
        },
        animationSpec = if (pressed) GlassMotion.pressDown() else GlassMotion.pressUp(),
        label = "egNavigationIndicatorPress",
    )
    val fill = animateColorAsState(
        targetValue = if (pressed) pressedColor else color,
        animationSpec = if (pressed) GlassMotion.navPressEnter() else GlassMotion.navPressExit(),
        label = "egNavigationIndicatorFill",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
            }
            .clip(CircleShape)
            .drawBehind { drawRect(fill.value) },
    )
}

// ---- 拖拽几何（移植自上游 `miuix-glass/.../EgDragTarget.kt`，仅保留底部栏使用的两条）----

/** Unscaled drag-target bounds, in pixels, before the indicator's press transform. */
private data class EgDragTarget(
    val left: Float,
    val right: Float,
    val following: Boolean,
    val movingRight: Boolean,
) {
    val leftSpring: SpringSpec<Float>
        get() = if (following) GlassMotion.navDragFollow() else GlassMotion.edgeSpring(!movingRight)

    val rightSpring: SpringSpec<Float>
        get() = if (following) GlassMotion.navDragFollow() else GlassMotion.edgeSpring(movingRight)
}

/**
 * Computes same-item drag-trail and cross-item edge-spring targets.
 *
 * The chip travels within [minLeft]..[maxRight], which reaches slightly past the destinations so
 * [egIndicatorBounds] can squeeze it at either end. The 60px trail cap is intentionally not
 * density-scaled. Raw spring targets may extend beyond the travel; rendered edges are limited.
 * Stretch is disabled when the leading target reaches the travel's boundary.
 */
private fun egDragTarget(
    left: Float,
    width: Float,
    minLeft: Float,
    maxRight: Float,
    delta: Float,
    changedItem: Boolean,
): EgDragTarget {
    val start = left.coerceIn(minLeft, (maxRight - width).coerceAtLeast(minLeft))
    val end = start + width
    val trail = if (changedItem) 0f else (abs(delta) * 4f).coerceAtMost(60f)
    return EgDragTarget(
        left = if (delta > 0f && end < maxRight) start - trail else start,
        right = if (delta < 0f && start > minLeft) end + trail else end,
        following = !changedItem,
        movingRight = delta > 0f,
    )
}

/** Limits rendered edges to the outermost items without stopping the underlying spring. */
private fun egIndicatorBounds(
    left: Float,
    right: Float,
    containerWidth: Float,
    inset: Float,
    endInset: Float = inset,
): androidx.compose.ui.geometry.Offset {
    val min = inset.coerceIn(0f, containerWidth.coerceAtLeast(0f) / 2f)
    val max = (containerWidth - endInset.coerceAtLeast(0f)).coerceAtLeast(min)
    val start = left.coerceIn(min, max)
    return androidx.compose.ui.geometry.Offset(start, right.coerceIn(start, max))
}
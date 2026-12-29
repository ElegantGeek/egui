// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/** 整页切页转场时长（毫秒，取值区间 280–320）。 */
internal const val EgTabTransitionDurationMs: Int = 300

/** 旧页退出时反向视差平移的屏宽占比（1/4 屏宽）。 */
internal const val EgTabExitParallaxFraction: Float = 0.25f

/** 旧页退后缩放目标值（1 → 0.96）。 */
internal const val EgTabExitScale: Float = 0.96f

/** 新页入场起始缩放值（0.98 → 1）。 */
internal const val EgTabEnterStartScale: Float = 0.98f

private val EgTabEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

/**
 * EGUI 提供的完整页面级 Miuix 风格切页转场：旧页反向 1/4 屏宽视差平移并轻微缩小（1 → 0.96），
 * 新页整页宽度从方向侧滑入并轻微缩放（0.98 → 1），约 300ms `CubicBezierEasing(0.2, 0, 0, 1)`；
 * 外层与每页均为 `MiuixTheme.colorScheme.background` 不透明底，全流程无透明度淡变 → 无黑闪、
 * 无文字重影、无尺寸抖动。
 *
 * 性能实现（0.22.0）：
 * - 访问过的页面常驻组合缓存（`visited` + `key(index)`），切回不销毁重建，保留页面滚动位置 / 状态；
 * - 转场只改 `graphicsLayer` 的 `translationX` / `scaleX` / `scaleY`，不再使用布局型转场，
 *   页面不会在动画期间反复 measure / place；
 * - 转场期间与缓存非活跃页统一 `clearAndSetSemantics {}` 并移出屏外，避免 Compose 无障碍
 *   逐语义节点广播 `TYPE_WINDOW_CONTENT_CHANGED` 形成 Binder 事件风暴；
 * - 快速连点只重启一条 300ms 转场，始终最多两页参与动画，不叠层、不闪退。
 *
 * 标准宿主接法：
 * ```kotlin
 * EgTabContent(selectedIndex = selectedTab) { tab ->
 *     when (tab) {
 *         0 -> PageA()
 *         1 -> PageB()
 *         else -> PageC()
 *     }
 * }
 * ```
 * 宿主禁止再用裸 `when (selectedTab)` 直切页面内容，切页必须经过本组件，保证转场一致、尺寸稳定不跳动。
 * 需要进入页面时刷新的数据，由页面内部 `LaunchedEffect` / 宿主状态驱动，不依赖销毁重建。
 *
 * @param selectedIndex 当前选中 Tab 的索引；索引前进 / 后退自动决定横移方向。
 * @param modifier 外层修饰符。
 * @param content 按当前页索引渲染页面内容。
 */
@Composable
fun EgTabContent(
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.background
    val host = remember { EgTabHostState(selectedIndex) }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex == host.current) return@LaunchedEffect
        val from = host.current
        val target = selectedIndex
        host.from = from
        host.current = target
        host.direction = egTabSlideDirection(from, target)
        if (target !in host.visited) host.visited.add(target)
        host.progress.snapTo(0f)
        host.progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = EgTabTransitionDurationMs,
                easing = EgTabEasing,
            ),
        )
        // 只有当前这次转场真正跑完才清 from；被新的 selectedIndex 取消时下一次 LaunchedEffect 会重新接管。
        if (host.current == target) {
            host.from = null
            host.progress.snapTo(1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { host.widthPx = it.width }
            .clipToBounds()
            .background(pageBackground),
    ) {
        host.visited.forEach { pageIndex ->
            key(pageIndex) {
                val fromIndex = host.from
                val isCurrent = pageIndex == host.current
                val settledActive = fromIndex == null && isCurrent
                val z = if (isCurrent) 1f else 0f
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(z)
                        .then(
                            if (settledActive) {
                                Modifier
                            } else {
                                Modifier
                                    .clearAndSetSemantics { }
                                    .focusProperties { canFocus = false }
                            },
                        )
                        .graphicsLayer {
                            val width = host.widthPx.toFloat().coerceAtLeast(1f)
                            val from = host.from
                            val p = if (from == null) 1f else host.progress.value
                            val dir = host.direction
                            when {
                                isCurrent -> {
                                    if (from == null) {
                                        // 稳态当前页：恒等变换。
                                        translationX = 0f
                                        scaleX = 1f
                                        scaleY = 1f
                                        alpha = 1f
                                    } else {
                                        // 新页：整页屏宽从方向侧滑入，0.98 → 1 轻微放大覆盖旧页。
                                        translationX = egTabEnterTranslationX(dir, width, p)
                                        val s = egTabEnterScaleAt(p)
                                        scaleX = s
                                        scaleY = s
                                        alpha = 1f
                                    }
                                }

                                pageIndex == from -> {
                                    // 旧页：反向 1/4 屏宽视差退后并缩到 0.96。
                                    translationX = egTabExitTranslationX(dir, width, p)
                                    val s = egTabExitScaleAt(p)
                                    scaleX = s
                                    scaleY = s
                                    alpha = 1f
                                }

                                else -> {
                                    // 非活跃缓存页：移出屏外并隐藏，保留组合 / 状态但不参与绘制与命中。
                                    translationX = if (pageIndex < host.current) -width else width
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = 0f
                                }
                            }
                            transformOrigin = TransformOrigin.Center
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(pageBackground),
                    ) {
                        content(pageIndex)
                    }
                }
            }
        }
    }
}

/**
 * 持久切页宿主状态：常驻缓存已访问页面，转场只维护 single from/current 与一条进度动画。
 */
private class EgTabHostState(initialIndex: Int) {
    var current by mutableStateOf(initialIndex)
    var from by mutableStateOf<Int?>(null)
    var direction by mutableIntStateOf(1)
    var widthPx by mutableIntStateOf(0)
    val visited = mutableStateListOf(initialIndex)
    val progress = Animatable(1f)
}

/**
 * Tab 切页方向：`target >= initial` 前进返回 +1，后退返回 -1；相等按前进处理。
 * 供 [EgTabContent] 转场与单测共用，保证方向判断单一来源。
 */
internal fun egTabSlideDirection(initial: Int, target: Int): Int =
    if (target >= initial) 1 else -1

/**
 * 新页初始横向偏移（px）：整页宽度从方向侧滑入。前进 +1 从右侧 +fullWidth 滑入；后退 -1 从左侧 -fullWidth 滑入。
 * 供 [EgTabContent] 转场与单测共用，保证偏移计算单一来源。
 */
internal fun egTabEnterOffsetPx(dir: Int, widthPx: Int): Int = dir * widthPx

/**
 * 旧页退出横向偏移（px）：反向 1/4 屏宽视差平移。前进 +1 旧页向左 -width/4 退；后退 -1 旧页向右 +width/4 退。
 * 供 [EgTabContent] 转场与单测共用，保证偏移计算单一来源。
 */
internal fun egTabExitOffsetPx(dir: Int, widthPx: Int): Int =
    -dir * (widthPx * EgTabExitParallaxFraction).roundToInt()

/** 新页转场中横向偏移（px）：p=0 屏外整宽，p=1 归 0；只在 graphicsLayer 内使用，不触发布局。 */
internal fun egTabEnterTranslationX(dir: Int, widthPx: Float, progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return dir * widthPx * (1f - p)
}

/** 旧页转场中横向偏移（px）：p=0 归 0，p=1 反向 1/4 屏宽视差。 */
internal fun egTabExitTranslationX(dir: Int, widthPx: Float, progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return -dir * widthPx * EgTabExitParallaxFraction * p
}

/** 新页转场缩放：0.98 → 1 线性。 */
internal fun egTabEnterScaleAt(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return EgTabEnterStartScale + (1f - EgTabEnterStartScale) * p
}

/** 旧页转场缩放：1 → 0.96 线性。 */
internal fun egTabExitScaleAt(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return 1f - (1f - EgTabExitScale) * p
}

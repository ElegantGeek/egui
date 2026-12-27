// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 切页转场时长（毫秒，取值区间 220–260）。 */
internal const val EgTabTransitionDurationMs: Int = 240

/** 新页从方向侧滑入的横向距离（dp，取值区间 16–24）。 */
internal const val EgTabSlideDistanceDp: Int = 20

/**
 * EGUI 提供的不透明页面覆盖式 Tab 转场：旧页静止不透明作底（`ExitTransition.None`），
 * 新页带不透明 `MiuixTheme.colorScheme.background` 从方向侧滑入约 20dp / 240ms，
 * 无交叉淡变、无透明度与缩放过渡、无整体尺寸变换，不黑闪不叠影。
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
    val slideDistancePx = with(LocalDensity.current) { EgTabSlideDistanceDp.dp.roundToPx() }

    Box(modifier = modifier.fillMaxSize().background(pageBackground)) {
        AnimatedContent(
            targetState = selectedIndex,
            modifier = Modifier.fillMaxSize(),
            label = "EgTabContent",
            contentKey = { it },
            transitionSpec = {
                val dir = egTabSlideDirection(initialState, targetState)
                slideInHorizontally(
                    animationSpec = tween(
                        durationMillis = EgTabTransitionDurationMs,
                        easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f),
                    ),
                    initialOffsetX = { egTabSlideStartOffsetPx(dir, slideDistancePx) },
                ) togetherWith ExitTransition.None
            },
        ) { index ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(pageBackground)
                    .zIndex(if (index == selectedIndex) 1f else 0f),
            ) {
                content(index)
            }
        }
    }
}

/**
 * Tab 切页方向：`target >= initial` 前进返回 +1，后退返回 -1；相等按前进处理。
 * 供 [EgTabContent] 转场与单测共用，保证方向判断单一来源。
 */
internal fun egTabSlideDirection(initial: Int, target: Int): Int =
    if (target >= initial) 1 else -1

/**
 * 新页初始横向偏移（px）：前进 +1 从右侧 +distance 滑入；后退 -1 从左侧 -distance 滑入。
 * 供 [EgTabContent] 转场与单测共用，保证偏移计算单一来源。
 */
internal fun egTabSlideStartOffsetPx(dir: Int, distancePx: Int): Int = dir * distancePx

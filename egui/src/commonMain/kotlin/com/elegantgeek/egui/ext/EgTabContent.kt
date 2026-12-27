// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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

/**
 * EGUI 提供的完整页面级 Miuix 风格切页转场：旧页反向 1/4 屏宽视差平移并轻微缩小（1 → 0.96），
 * 新页整页宽度从方向侧滑入并轻微缩放（0.98 → 1），约 300ms `CubicBezierEasing(0.2, 0, 0, 1)`；
 * 外层与每页均为 `MiuixTheme.colorScheme.background` 不透明底，全流程无透明度淡变 → 无黑闪、
 * 无文字重影、无尺寸抖动。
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

    Box(modifier = modifier.fillMaxSize().background(pageBackground)) {
        AnimatedContent(
            targetState = selectedIndex,
            modifier = Modifier.fillMaxSize(),
            label = "EgTabContent",
            contentKey = { it },
            transitionSpec = {
                val dir = egTabSlideDirection(initialState, targetState)
                val easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
                val enter = slideInHorizontally(
                    animationSpec = tween(
                        durationMillis = EgTabTransitionDurationMs,
                        easing = easing,
                    ),
                    initialOffsetX = { fullWidth -> egTabEnterOffsetPx(dir, fullWidth) },
                ) + scaleIn(
                    initialScale = EgTabEnterStartScale,
                    animationSpec = tween(
                        durationMillis = EgTabTransitionDurationMs,
                        easing = easing,
                    ),
                )
                val exit = slideOutHorizontally(
                    animationSpec = tween(
                        durationMillis = EgTabTransitionDurationMs,
                        easing = easing,
                    ),
                    targetOffsetX = { fullWidth -> egTabExitOffsetPx(dir, fullWidth) },
                ) + scaleOut(
                    targetScale = EgTabExitScale,
                    animationSpec = tween(
                        durationMillis = EgTabTransitionDurationMs,
                        easing = easing,
                    ),
                )
                enter togetherWith exit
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

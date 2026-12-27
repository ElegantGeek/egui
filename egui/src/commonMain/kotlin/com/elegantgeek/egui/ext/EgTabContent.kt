// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 底部 Tab 切页内容转场：EGUI 提供的默认页面切换动画（淡入淡出 + 轻微缩放 / 微横移，约 240ms，克制 Q 弹）。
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
    AnimatedContent(
        targetState = selectedIndex,
        modifier = modifier,
        label = "EgTabContent",
        contentKey = { it },
        transitionSpec = {
            val dir = egTabSlideDirection(initialState, targetState)
            val enter = fadeIn(tween(220, delayMillis = 30)) +
                scaleIn(initialScale = 0.965f, animationSpec = tween(240)) +
                slideInHorizontally(tween(240)) { w -> dir * (w / 14) }
            val exit = fadeOut(tween(150)) +
                scaleOut(targetScale = 0.985f, animationSpec = tween(150))
            (enter togetherWith exit).using(SizeTransform(clip = false))
        },
    ) { index ->
        Box(Modifier.fillMaxSize()) {
            content(index)
        }
    }
}

/**
 * Tab 切页方向：`target >= initial` 前进返回 +1，后退返回 -1；相等按前进处理。
 * 供 [EgTabContent] 转场与单测共用，保证方向判断单一来源。
 */
internal fun egTabSlideDirection(initial: Int, target: Int): Int =
    if (target >= initial) 1 else -1

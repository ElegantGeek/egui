// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.ext

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem

/**
 * EGUI 导航栏的目的地条目模型。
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

// ---- EGUI 默认底部悬浮导航栏：上游 Miuix GlassNavigationBar 薄封装 ----
// 视觉、交互、液态玻璃材质、指示器、拖拽、按下反馈、无障碍与 insets 全部直接使用上游
// `GlassNavigationBar` 默认实现，EGUI 只做条目映射与最大宽度 / 水平边距适配，不复制或改写上游内部。

private val NavigationBarMaxWidth = 480.dp
private val NavigationBarHorizontalMargin = 16.dp

/**
 * EGUI 默认导航栏：直接封装上游 Miuix `GlassNavigationBar` 的底部悬浮液态玻璃导航栏。
 *
 * 必须作为 **overlay** 使用：放在根级全屏 `Box` 中、全屏内容层之后，并传入
 * `Modifier.align(Alignment.BottomCenter)` 贴底；全屏内容层挂 `layerBackdrop(backdrop)`
 * 作为玻璃采样源。禁止放进 `Scaffold(bottomBar = ...)`：`bottomBar` 是占位布局槽，
 * 会把内容压到导航栏上方，导致导航栏不是真悬浮、玻璃采样不到导航栏背后的页面内容。
 * 页面底部只保留一份 `NavClearance + WindowInsets.navigationBars` 的滚动余量，不要再叠加
 * `Scaffold` 的 `innerPadding` 造成双重留白。
 *
 * 除最大宽度（480dp）居中与 16dp 水平边距外，不覆盖任何上游参数：胶囊形状、玻璃材质、
 * 指示器颜色与弹簧、拖拽 / 按压 / 无障碍行为、底部 insets 与显隐能力均与上游 0.9.5 一致。
 * 宿主用 `rememberLayerBackdrop` 记录全屏内容层并把同一个 [backdrop] 传入；
 * `null` 时走上游 `GlassNavigationBar` 自带的 `surfaceContainer` 实色回退。
 *
 * @param items 目的地列表，按显示顺序排列。
 * @param selectedIndex 当前选中目的地的下标（越界时收敛到有效范围）。
 * @param onSelect 选中回调，最终下标由上游组件在指针松手或键盘 / 无障碍激活时回调。
 * @param modifier 标准 Compose 修饰符（仅用于宿主布局接入）。
 * @param backdrop 玻璃采样源 `Backdrop`；`null` 时上游组件使用实色回退。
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
    val navItems = remember(items) {
        items.map { item ->
            GlassNavigationItem(
                icon = item.icon,
                label = item.label,
                contentDescription = item.contentDescription,
            )
        }
    }
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = NavigationBarMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = NavigationBarHorizontalMargin),
        ) {
            GlassNavigationBar(
                items = navItems,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

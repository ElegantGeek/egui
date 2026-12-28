// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// 牌堆专用的无语义布局 token：仅尺寸 / 圆角 / 时长；颜色与文字层级一律取自 Miuix 主题。

package com.elegantgeek.egui.ext

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 牌堆（[EgPopupDeck]）仍在使用的纯几何 / 时长 token。
 *
 * 这里不保留任何 [androidx.compose.ui.graphics.Color] 或 [androidx.compose.ui.unit.TextUnit]
 * 语义值：颜色读 `MiuixTheme.colorScheme`，文字层级读 `MiuixTheme.textStyles`。
 */
object EgTokens {
    /** 弹出卡片圆角（dp）。 */
    val PopupCorner: Dp = 28.dp

    /** 底部 Cancel / Confirm 按钮高度（dp）。 */
    val PopupButtonHeight: Dp = 50.dp

    /** 顶部小横条触控 / 留白高度（dp）；横条本身不再响应上滑手势，仅保留视觉与右上角关闭按钮区域。 */
    val PopupHandleTouchHeight: Dp = 44.dp

    /** 顶部小横条视觉尺寸（dp）。 */
    val PopupHandleVisualWidth: Dp = 36.dp
    val PopupHandleVisualHeight: Dp = 4.dp

    /** 卡片右上角玻璃关闭按钮直径（dp）。 */
    val PopupCloseButtonSize: Dp = 30.dp

    /** 进入动画时长（毫秒）。 */
    const val POPUP_ENTER_MS: Int = 320

    /** 退出动画时长（毫秒）。 */
    const val POPUP_EXIT_MS: Int = 180
}

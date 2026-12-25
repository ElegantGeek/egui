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

    /** 进入动画时长（毫秒）。 */
    const val POPUP_ENTER_MS: Int = 320

    /** 退出动画时长（毫秒）。 */
    const val POPUP_EXIT_MS: Int = 180
}

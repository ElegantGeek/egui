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

    /** 卡片顶部 macOS 窗口栏高度（dp）：左侧放红 / 黄 / 绿交通灯控制按钮，无小横条。 */
    val PopupWindowBarHeight: Dp = 42.dp

    /** macOS 交通灯圆点直径（dp，1:1 复刻 12pt）。 */
    val PopupTrafficLightSize: Dp = 16.dp

    /** 单个交通灯按钮的触控盒子边长（dp）。 */
    val PopupTrafficLightHitSize: Dp = 28.dp

    /** 牌堆卡片宽高比（宽 / 高，扑克牌竖版比例 ≈ 0.70）；卡片按此比例做长，正文在卡内纵向滚动。 */
    const val PopupCardAspectRatio: Float = 0.70f

    /** 进入动画时长（毫秒）。 */
    const val POPUP_ENTER_MS: Int = 320

    /** 绿色 + 交通灯程序化放大动画时长（毫秒，与旧横条拖动提交展开同一 420ms 曲线）。 */
    const val POPUP_EXPAND_MS: Int = 420

    /** 退出动画时长（毫秒）。 */
    const val POPUP_EXIT_MS: Int = 180
}

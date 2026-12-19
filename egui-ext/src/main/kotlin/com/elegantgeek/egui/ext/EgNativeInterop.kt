// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// 不能 Miuix 化的原生 View（egui-native 的 Canvas / 手势组件）用 AndroidView 包进 Compose。

package com.elegantgeek.egui.ext

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.elegantgeek.egui.EgDimens
import com.elegantgeek.egui.EgGhostButton
import com.elegantgeek.egui.EgRow
import com.elegantgeek.egui.EgSkin
import com.elegantgeek.egui.EgStarGlassButton as EgNativeStarGlassButton
import com.elegantgeek.egui.EgToggleRow

/** 原生 `EgStarGlassButton`（Canvas + Choreographer 弹簧 + AGSL 无依赖）→ Compose。 */
@Composable
fun EgNativeStarGlassButton(
    modifier: Modifier = Modifier,
    size: Dp = EgTokens.StarButtonSize,
    enabled: Boolean = true,
    skin: EgSkin = LocalEgSkin.current,
    onClick: () -> Unit = {},
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val diameterDp = size.value
    AndroidView(
        modifier = modifier.size(size),
        factory = { ctx ->
            EgNativeStarGlassButton(ctx, skin).apply {
                this.diameterDp = diameterDp
                setOnClickListener { currentOnClick() }
            }
        },
        update = { view ->
            view.skin = skin
            view.diameterDp = diameterDp
            view.isEnabled = enabled
            view.setOnClickListener { currentOnClick() }
        },
    )
}

/** 原生 `EgRow` 设置行 → Compose。 */
@Composable
fun EgNativeRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: String = "",
    showDot: Boolean = true,
    skin: EgSkin = LocalEgSkin.current,
    onClick: (() -> Unit)? = null,
) {
    val currentOnClick by rememberUpdatedState(onClick)
    AndroidView(
        modifier = modifier.fillMaxWidth().height(EgTokens.RowHeight),
        factory = { ctx ->
            EgRow(ctx, skin, title, subtitle).apply {
                dotVisible = showDot
                setTrailing(trailing, if (showDot) skin.accent else skin.soft)
                setOnClickListener { currentOnClick?.invoke() }
            }
        },
        update = { view ->
            view.skin = skin
            view.title = title
            view.subtitle = subtitle
            view.trailing = trailing
            view.dotVisible = showDot
            view.setTrailing(trailing, if (showDot) skin.accent else skin.soft)
            view.setOnClickListener { currentOnClick?.invoke() }
        },
    )
}

/** 原生 `EgToggleRow` 开关行 → Compose。 */
@Composable
fun EgNativeToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    withSwitch: Boolean = true,
    skin: EgSkin = LocalEgSkin.current,
) {
    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    AndroidView(
        modifier = modifier.fillMaxWidth().height(EgTokens.RowHeight),
        factory = { ctx ->
            EgToggleRow(ctx, skin, title, checked, subtitle, withSwitch).apply {
                onChanged = { currentOnCheckedChange(it) }
            }
        },
        update = { view ->
            view.skin = skin
            view.title = title
            view.subtitle = subtitle
            view.onChanged = { currentOnCheckedChange(it) }
            view.setCheckedSilently(checked)
        },
    )
}

/** 原生 `EgGhostButton` → Compose。 */
@Composable
fun EgNativeGhostButton(
    text: String,
    modifier: Modifier = Modifier,
    skin: EgSkin = LocalEgSkin.current,
    onClick: () -> Unit = {},
) {
    val currentOnClick by rememberUpdatedState(onClick)
    AndroidView(
        modifier = modifier.fillMaxWidth().height(48.dp),
        factory = { ctx ->
            EgGhostButton(ctx).apply {
                this.text = text
                setOnClickListener { currentOnClick() }
            }
        },
        update = { view ->
            view.skin = skin
            view.text = text
            view.setOnClickListener { currentOnClick() }
        },
    )
}

/** 默认原生星芒按钮边长（dp），便于 demo 读取。 */
val NativeStarDefaultSize: Dp = EgDimens.STAR_BUTTON_DP.dp

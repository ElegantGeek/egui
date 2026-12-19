// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 星芒玻璃球 —— Compose Canvas 重画版（保留 EGUI 星芒几何比例与弹簧手感 token）。

package com.elegantgeek.egui.ext

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.elegantgeek.egui.EgSkin
import kotlin.math.max

/** 按 EGUI `STAR_BEZIER_K` 生成四芒星路径（与 `EgStarGlass.starCubics` 同几何）。 */
fun eguiStarPath(center: Offset, radius: Float, bezierK: Float = EgTokens.StarBezierK): Path {
    val tips = listOf(
        Offset(center.x, center.y - radius),
        Offset(center.x + radius, center.y),
        Offset(center.x, center.y + radius),
        Offset(center.x - radius, center.y),
    )
    return Path().apply {
        moveTo(tips[0].x, tips[0].y)
        for (i in 0 until 4) {
            val from = tips[i]
            val to = tips[(i + 1) % 4]
            val c1 = Offset(
                from.x + (center.x - from.x) * bezierK,
                from.y + (center.y - from.y) * bezierK,
            )
            val c2 = Offset(
                to.x + (center.x - to.x) * bezierK,
                to.y + (center.y - to.y) * bezierK,
            )
            cubicTo(c1.x, c1.y, c2.x, c2.y, to.x, to.y)
        }
        close()
    }
}

/**
 * Miuix / Compose 版星芒玻璃球按钮：
 * 球缩 0.93 + 星胀 1.08 的弹簧捏合手感，尺寸 / 比例 / 时长全部来自 EGUI token。
 */
@Composable
fun EgStarGlassButton(
    modifier: Modifier = Modifier,
    size: Dp = EgTokens.StarButtonSize,
    enabled: Boolean = true,
    skin: EgSkin = LocalEgSkin.current,
    tint: Color? = null,
    contentDescriptionText: String = "星芒玻璃按钮",
    onClick: () -> Unit = {},
) {
    var pressed by remember { mutableStateOf(false) }
    val orbScale by animateFloatAsState(
        targetValue = if (pressed && enabled) EgTokens.StarPressScale else 1f,
        animationSpec = spring(dampingRatio = 0.505f, stiffness = 300f),
        label = "egui-orb",
    )
    val glyphScale by animateFloatAsState(
        targetValue = if (pressed && enabled) EgTokens.StarPressGlyphScale else 1f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 460f),
        label = "egui-glyph",
    )
    val night = skin.night
    val ballColors = if (night) {
        listOf(Color(0xFF9AA7B4), Color(0xFF3D4650), Color(0xFF12161B))
    } else {
        listOf(Color(0xFFFFFFFF), Color(0xFFDCE3EA), Color(0xFF9AA7B4))
    }
    val starColors = tint?.let {
        listOf(it.copy(alpha = 1f), it.copy(alpha = 0.85f), it.copy(alpha = 0.6f))
    } ?: if (night) {
        listOf(Color(0xFFF7F9FB), Color(0xFFB9C4CE), Color(0xFF7C8792))
    } else {
        listOf(Color(0xFFFFFFFF), Color(0xFFDDE4EA), Color(0xFF9EAAB6))
    }
    Canvas(
        modifier = modifier
            .size(width = size, height = size)
            .graphicsLayer { alpha = if (enabled) 1f else EgTokens.StarDisabledAlpha }
            .pointerInput(enabled) {
                if (enabled) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            val released = tryAwaitRelease()
                            pressed = false
                            if (released) onClick()
                        },
                    )
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = contentDescriptionText
                onClick {
                    if (enabled) onClick()
                    enabled
                }
            },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val minDim = this.size.minDimension
        val ballR = minDim * EgTokens.StarBallRatio
        val rim = max(EgTokens.StarRimMin.toPx(), minDim * EgTokens.StarRimRatio)
        // 落影
        drawCircle(
            color = Color.Black.copy(alpha = if (night) 0.45f else 0.16f),
            radius = ballR * orbScale,
            center = Offset(cx, cy + ballR * 0.06f),
        )
        // 球体：冷灰玻璃渐变
        drawCircle(
            brush = Brush.radialGradient(
                colors = ballColors,
                center = Offset(cx - ballR * 0.32f, cy - ballR * 0.38f),
                radius = ballR * 1.5f,
            ),
            radius = ballR * orbScale,
            center = Offset(cx, cy),
        )
        // 外缘描边
        drawCircle(
            color = Color.White.copy(alpha = if (night) 0.30f else 0.80f),
            radius = ballR * orbScale,
            center = Offset(cx, cy),
            style = Stroke(width = rim),
        )
        // 四芒星
        val glyphR = minDim * EgTokens.StarGlyphRatio / 2f * glyphScale
        drawPath(
            path = eguiStarPath(Offset(cx, cy), glyphR),
            brush = Brush.radialGradient(
                colors = starColors,
                center = Offset(cx, cy),
                radius = glyphR,
            ),
        )
    }
}

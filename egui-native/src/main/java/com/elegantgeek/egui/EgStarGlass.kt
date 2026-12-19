package com.elegantgeek.egui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import kotlin.math.max

/**
 * 星芒玻璃球渲染器：冷灰透明玻璃球 + 暖白中心 → 银灰翼尖的四芒星。
 *
 * 这里只有"怎么画"，没有"什么时候画"和"按下去怎么动"：
 * - 按钮 [EgStarGlassButton] 负责触摸、弹簧、禁用；
 * - [EgDock] 的星芒球和它共用同一套绘制，所以两处外观是同一个东西；
 * - [EgSparkle] 只取其中的星芒部分（`drawStar`），保持旧 API 可用。
 *
 * 玻璃不是贴图，全部是代码画的渐变：
 * 1. 通透冷灰底（径向）
 * 2. 左上云雾反射 / 左侧贴壁纵向反光 / 右侧弧面反光 / 底部内腔雾光（四个旋转压扁的径向光斑）
 * 3. 玻璃内部大弧带（描边弧）
 * 4. 左下沉降阴影 + 内缘暗角 + 上左内腔反光
 * 5. 内侧柔和折射脊（扫描渐变描边，一圈明暗有强弱变化）
 * 6. 两段折射亮弧 + 两条内壁复线
 * 7. 按压暗层（0..16% 黑）
 * 8. 外缘渐变描边（上亮 → 中灰 → 下亮）+ 顶部外缘高光弧
 * 9. 星芒：柔光晕 + 四段三次贝塞尔（K = 0.275）+ 底晕 + 暖白→银灰径向渐变 + 中心亮核
 *
 * 日夜两套调色板（[Palette]）：夜间照参考 runtime 的数值；白天把玻璃底和描边加深、
 * 翼尖压深一档，否则暖白星在浅色底上会糊成一片。
 */
object EgStarGlass {

    // ---- 比例常量（不是魔法数：都带名字，且有单测锁住关系） ----
    private const val RAD_TO_DEG = 57.29578f
    private const val SHADOW_BLUR_RATIO = 0.18f
    private const val SHADOW_DY_RATIO = 0.045f
    private const val HALO_RADIUS_RATIO = 1.48f
    private const val STAR_BODY_RADIUS_RATIO = 1.04f
    private const val STAR_CORE_RADIUS_RATIO = 0.52f
    private const val TOP_ARC_WIDTH_RATIO = 0.75f
    private const val TOP_ARC_MIN_DP = 0.7f
    private const val GLOW_ALPHA = 0.55f
    /** 落影颜色：rgba(2,7,12,.48)。 */
    private const val SHADOW_COLOR = 0x7A02070C
    private const val SHADOW_SOFT = 0x3D02070C

    private val CLOUD_STOPS = floatArrayOf(0f, 0.32f, 0.64f, 1f)
    private val LEFT_STOPS = floatArrayOf(0f, 0.48f, 1f)
    private val SWEEP_STOPS = floatArrayOf(0f, 0.48f, 1f)
    private val HAZE_STOPS = floatArrayOf(0f, 0.50f, 1f)
    private val EDGE_STOPS = floatArrayOf(0f, 0.42f, 0.76f, 1f)
    private val HALO_STOPS = floatArrayOf(0f, 0.26f, 0.60f, 1f)

    // 两个复用画笔：只做参数承载，所有状态在每次使用前显式重设
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG)

    // ---- 纯几何：单测直接覆盖 ----

    /**
     * 四芒星的四段三次贝塞尔，按「上尖 → 右尖 → 下尖 → 左尖 → 上尖」的顺序，
     * 每段 8 个数：`x0, y0, c1x, c1y, c2x, c2y, x1, y1`，共 32 个数。
     *
     * [k] 是参考 runtime 的 K：两个控制点各自沿出发翼尖的轴线往里收 `k × half`。
     * 顶段（上尖 → 右尖）的两个控制点是 `(cx, cy - c)` 和 `(cx + c, cy)`，
     * 四段依次转过 90°，所以四根翼尖都是尖的、四条边都向中心深凹。
     */
    @JvmOverloads
    fun starCubics(cx: Float, cy: Float, half: Float, k: Float = EgDimens.STAR_BEZIER_K): FloatArray {
        val c = half * k
        return floatArrayOf(
            // 上尖 → 右尖
            cx, cy - half, cx, cy - c, cx + c, cy, cx + half, cy,
            // 右尖 → 下尖
            cx + half, cy, cx + c, cy, cx, cy + c, cx, cy + half,
            // 下尖 → 左尖
            cx, cy + half, cx, cy + c, cx - c, cy, cx - half, cy,
            // 左尖 → 上尖
            cx - half, cy, cx - c, cy, cx, cy - c, cx, cy - half
        )
    }

    /** 四芒星 Path：与 [starCubics] 一一对应。 */
    @JvmOverloads
    fun starPath(cx: Float, cy: Float, half: Float, k: Float = EgDimens.STAR_BEZIER_K): Path {
        val c = starCubics(cx, cy, half, k)
        val p = Path()
        p.moveTo(c[0], c[1])
        var i = 0
        while (i < c.size) {
            p.cubicTo(c[i + 2], c[i + 3], c[i + 4], c[i + 5], c[i + 6], c[i + 7])
            i += 8
        }
        p.close()
        return p
    }

    // ---- 整颗球 ----

    /**
     * 画一颗星芒玻璃球。
     *
     * 坐标以 [cx] / [cy] 为球心，[size] 是"控件边长"（球 + 四周留影都在里面），
     * 球体半径 = size × [EgDimens.STAR_BALL_RATIO]，星芒外接直径 = size × [EgDimens.STAR_GLYPH_RATIO]。
     *
     * @param orbScale 球体整体缩放（含星）。按压缩到 0.93，静止 1。
     * @param glyphScale 星芒缩放。按下 1.08（松手时再叠脉冲 1 + pulse² × 0.025）。
     * @param pressAlpha 按压暗层不透明度 0..0.16；> 0.02 时星芒光晕按"按压态"提亮。
     * @param glyphTint 星芒染色。null = 暖白中心 → 银灰翼尖；非空 = 由此色生成的三段渐变（Dock 管理态传强调色）。
     * @param dropShadow 是否画球体落影。Dock 的球贴着视图顶边，不画，否则上半截影会被裁掉。
     */
    @JvmOverloads
    fun draw(
        context: Context,
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        skin: EgSkin,
        orbScale: Float = 1f,
        glyphScale: Float = 1f,
        pressAlpha: Float = 0f,
        glyphTint: Int? = null,
        dropShadow: Boolean = true
    ) {
        if (size <= 0f) return
        val p = if (skin.night) NIGHT else DAY
        val r = size * EgDimens.STAR_BALL_RATIO
        val sw = max(context.egDp(EgDimens.STAR_RIM_MIN_DP), size * EgDimens.STAR_RIM_RATIO)
        val orbR = r - sw / 2f

        val save = canvas.save()
        // 球体缩放：绕球心缩放，整颗球（含星与描边）一起缩
        canvas.translate(cx, cy)
        canvas.scale(orbScale, orbScale)
        canvas.translate(-cx, -cy)

        if (dropShadow) drawDropShadow(canvas, cx, cy, orbR, r)

        val clip = Path().apply { addCircle(cx, cy, orbR, Path.Direction.CW) }
        val clipSave = canvas.save()
        canvas.clipPath(clip)

        drawGlassFill(canvas, cx, cy, orbR, p)
        drawGlassDepth(canvas, cx, cy, orbR, p)

        // 按压暗层：按下时球内罩 16% 的黑（玻璃亮度整体压下去，手感"陷进去"）
        if (pressAlpha > 0.0005f) {
            fill.reset()
            fill.isAntiAlias = true
            fill.color = EgColor.argb((pressAlpha.coerceIn(0f, 1f) * 255f).toInt(), 0, 0, 0)
            canvas.drawRect(cx - orbR, cy - orbR, cx + orbR, cy + orbR, fill)
        }
        canvas.restoreToCount(clipSave)

        drawRim(context, canvas, cx, cy, orbR, sw, p)

        val half = size * EgDimens.STAR_GLYPH_RATIO * glyphScale / 2f
        drawStar(canvas, cx, cy, half, skin, activePress = pressAlpha > 0.02f, tint = glyphTint)

        canvas.restoreToCount(save)
    }

    // ---- 星芒（EgSparkle 也走这里） ----

    /**
     * 只画星芒（柔光晕 + 星体 + 亮核），不画球。
     *
     * @param half 外接半径（px）：星芒尖端到中心的距离。
     * @param activePress 按压态：柔光晕更亮。
     * @param tint 非空时整颗星染成该色的渐变（中心提亮 45%、翼尖压暗 14%）。
     */
    @JvmOverloads
    fun drawStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        half: Float,
        skin: EgSkin,
        activePress: Boolean = false,
        tint: Int? = null
    ) {
        if (half <= 0f) return
        val p = if (skin.night) NIGHT else DAY
        val save = canvas.save()
        canvas.translate(cx, cy)

        // 1. 暖白柔光晕（染色时用染色系的淡光）
        val halo = if (tint != null) intArrayOf(
            EgColor.withAlpha(tint, if (activePress) 0.42f else 0.34f),
            EgColor.withAlpha(tint, 0.18f),
            EgColor.withAlpha(tint, 0.05f),
            0
        ) else intArrayOf(
            if (activePress) p.haloActive else p.haloIdle,
            p.halo2,
            p.halo3,
            0
        )
        fill.reset()
        fill.isAntiAlias = true
        fill.shader = RadialGradient(0f, 0f, half * HALO_RADIUS_RATIO, halo, HALO_STOPS, Shader.TileMode.CLAMP)
        canvas.drawCircle(0f, 0f, half * HALO_RADIUS_RATIO, fill)
        fill.shader = null

        val path = starPath(0f, 0f, half)

        // 2. 浅色主题下先垫一层错位的冷灰影：暖白星在亮底上要靠它"浮"起来
        if (tint == null && EgColor.alpha(p.starShadow) > 0) {
            canvas.save()
            canvas.translate(0f, half * 0.06f)
            fill.color = p.starShadow
            canvas.drawPath(path, fill)
            canvas.restore()
        }

        // 3. 星体底晕
        fill.color = if (tint != null) EgColor.withAlpha(tint, 0.30f) else p.starBase
        canvas.drawPath(path, fill)

        // 4. 星体本体：中心暖白 → 翼尖银灰。染色时换成 中心提亮 → 本色 → 压暗
        val bodyColors: IntArray
        val bodyStops: FloatArray
        if (tint != null) {
            bodyColors = intArrayOf(
                EgColor.mix(tint, 0xFFFFFFFF.toInt(), 0.45f),
                EgColor.mix(tint, 0xFFFFFFFF.toInt(), 0.18f),
                tint,
                EgColor.scale(tint, 0.86f)
            )
            bodyStops = floatArrayOf(0f, 0.32f, 0.80f, 1f)
        } else {
            bodyColors = p.starBody
            bodyStops = p.starBodyStops
        }
        fill.shader = RadialGradient(0f, -half * 0.02f, half * STAR_BODY_RADIUS_RATIO, bodyColors, bodyStops, Shader.TileMode.CLAMP)
        canvas.drawPath(path, fill)

        // 5. 中心暖白亮核
        fill.shader = RadialGradient(0f, 0f, half * STAR_CORE_RADIUS_RATIO, p.starCore, p.starCoreStops, Shader.TileMode.CLAMP)
        canvas.drawPath(path, fill)
        fill.shader = null

        canvas.restoreToCount(save)
    }

    // ---- 内部绘制 ----

    private fun drawDropShadow(canvas: Canvas, cx: Float, cy: Float, orbR: Float, r: Float) {
        val blur = r * SHADOW_BLUR_RATIO
        val outR = orbR + blur
        val sy = cy + r * SHADOW_DY_RATIO
        fill.reset()
        fill.isAntiAlias = true
        fill.shader = RadialGradient(
            cx, sy, outR,
            intArrayOf(SHADOW_COLOR, SHADOW_COLOR, SHADOW_SOFT, 0x0002070C),
            floatArrayOf(0f, orbR / outR, (orbR + blur * 0.5f) / outR, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, sy, outR, fill)
        fill.shader = null
    }

    /** 玻璃的"内容层"：底色 + 四团反光。 */
    private fun drawGlassFill(canvas: Canvas, cx: Float, cy: Float, orbR: Float, p: Palette) {
        // 1. 通透冷灰底：中心偏上一点亮，边缘沉下去
        fill.reset()
        fill.isAntiAlias = true
        fill.shader = RadialGradient(cx, cy - orbR * 0.12f, orbR * 1.20f, p.base, p.baseStops, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, orbR, fill)
        fill.shader = null

        // 2. 左上大片云雾反射（上左侧那团亮雾）
        drawBlob(canvas, cx - orbR * 0.31f, cy - orbR * 0.27f, -0.66f, 1.18f, 0.74f, orbR * 0.78f, orbR * 0.76f, p.cloud, CLOUD_STOPS)
        // 2b. 左侧贴壁的纵向反光带
        drawBlob(canvas, cx - orbR * 0.52f, cy - orbR * 0.04f, -0.16f, 0.36f, 0.94f, orbR * 0.72f, orbR * 0.72f, p.left, LEFT_STOPS)
        // 3. 右侧 / 右下弧面反光
        drawBlob(canvas, cx + orbR * 0.34f, cy + orbR * 0.10f, 0.62f, 0.58f, 1.02f, orbR * 0.74f, orbR * 0.74f, p.sweep, SWEEP_STOPS)
        // 3b. 底部内腔雾光
        drawBlob(canvas, cx + orbR * 0.06f, cy + orbR * 0.42f, 0.12f, 1.18f, 0.52f, orbR * 0.72f, orbR * 0.72f, p.haze, HAZE_STOPS)
    }

    /** 一个"旋转 + 压扁"的径向光斑：参考 runtime 里所有反光团都是这个画法。 */
    private fun drawBlob(
        canvas: Canvas,
        x: Float,
        y: Float,
        rotateRad: Float,
        sx: Float,
        sy: Float,
        radius: Float,
        drawRadius: Float,
        colors: IntArray,
        stops: FloatArray
    ) {
        val save = canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rotateRad * RAD_TO_DEG)
        canvas.scale(sx, sy)
        fill.reset()
        fill.isAntiAlias = true
        fill.shader = RadialGradient(0f, 0f, radius, colors, stops, Shader.TileMode.CLAMP)
        canvas.drawCircle(0f, 0f, drawRadius, fill)
        canvas.restoreToCount(save)
    }

    /** 玻璃的"厚度层"：弧带、沉降阴影、暗角、折射脊、亮弧、复线。全在球内。 */
    private fun drawGlassDepth(canvas: Canvas, cx: Float, cy: Float, orbR: Float, p: Palette) {
        val box = RectF(cx - orbR, cy - orbR, cx + orbR, cy + orbR)

        // 4. 玻璃内部大弧带：一根很淡的反射弧，制造球壁厚度
        strokeArc(canvas, box, orbR * 0.67f, -2.48f, -0.46f, orbR * 0.25f, p.bandColor, p.bandGlow, orbR * 0.11f)

        // 5. 左下沉降阴影：下半部比上半部暗一档
        fill.reset()
        fill.isAntiAlias = true
        fill.shader = RadialGradient(
            cx - orbR * 0.28f, cy + orbR * 0.48f, orbR * 1.30f,
            p.dark, p.darkStops, Shader.TileMode.CLAMP
        )
        canvas.drawRect(cx - orbR, cy - orbR, cx + orbR, cy + orbR, fill)

        // 6. 内缘暗角：只在最外一圈压暗，中心保持通透
        fill.shader = RadialGradient(cx, cy, orbR, p.vig, p.vigStops, Shader.TileMode.CLAMP)
        canvas.drawRect(cx - orbR, cy - orbR, cx + orbR, cy + orbR, fill)
        fill.shader = null

        // 7. 球壁厚度：内侧一圈有强弱变化的柔和折射脊（扫描渐变描边，0 = 顶部）
        val ridge = SweepGradient(cx, cy, p.ridgeColors, p.ridgeStops)
        ridge.setLocalMatrix(Matrix().apply { setRotate(-90f, cx, cy) })
        // 柔光：同一圈更宽、更淡的描边，近似参考里的 shadowBlur
        stroke.reset()
        stroke.isAntiAlias = true
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.color = EgColor.withAlpha(p.ridgeGlow, GLOW_ALPHA)
        stroke.strokeWidth = orbR * 0.038f + orbR * 0.14f
        canvas.drawCircle(cx, cy, orbR * 0.905f, stroke)
        stroke.shader = ridge
        stroke.strokeWidth = orbR * 0.038f
        canvas.drawCircle(cx, cy, orbR * 0.905f, stroke)
        stroke.shader = null

        // 7b. 上左内腔反光：补一点局部亮度
        fill.reset()
        fill.isAntiAlias = true
        fill.shader = RadialGradient(
            cx - orbR * 0.68f, cy - orbR * 0.70f, orbR * 0.36f,
            p.edgeGlow, EDGE_STOPS, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx - orbR * 0.68f, cy - orbR * 0.70f, orbR * 0.36f, fill)
        fill.shader = null

        // 8. 两段很淡的折射亮弧 + 两条内壁复线：只做玻璃壁的内外层次
        strokeArc(canvas, box, orbR * 0.905f, PI * 1.02f, PI * 1.70f, orbR * 0.050f, p.arcA, p.arcAGlow, orbR * 0.085f)
        strokeArc(canvas, box, orbR * 0.895f, 0.18f, 2.48f, orbR * 0.045f, p.arcB, p.arcBGlow, orbR * 0.08f)
        strokeArc(canvas, box, orbR * 0.845f, 0.72f, 2.52f, orbR * 0.016f, p.hairA, p.hairAGlow, orbR * 0.038f)
        strokeArc(canvas, box, orbR * 0.86f, PI * 1.06f, PI * 1.58f, orbR * 0.015f, p.hairB, p.hairBGlow, orbR * 0.035f)
    }

    /** 圆弧描边（角度用弧度）：先画一圈更宽更淡的柔光，再画主体。 */
    private fun strokeArc(
        canvas: Canvas,
        box: RectF,
        radius: Float,
        startRad: Float,
        endRad: Float,
        width: Float,
        color: Int,
        glow: Int,
        spread: Float
    ) {
        val oval = RectF(box.centerX() - radius, box.centerY() - radius, box.centerX() + radius, box.centerY() + radius)
        val startDeg = startRad * RAD_TO_DEG
        val sweepDeg = (endRad - startRad) * RAD_TO_DEG
        stroke.reset()
        stroke.isAntiAlias = true
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.color = EgColor.withAlpha(glow, GLOW_ALPHA)
        stroke.strokeWidth = width + spread * 2f
        canvas.drawArc(oval, startDeg, sweepDeg, false, stroke)
        stroke.color = color
        stroke.strokeWidth = width
        canvas.drawArc(oval, startDeg, sweepDeg, false, stroke)
    }

    /** 外缘渐变描边 + 顶部外缘高光弧。 */
    private fun drawRim(context: Context, canvas: Canvas, cx: Float, cy: Float, orbR: Float, sw: Float, p: Palette) {
        stroke.reset()
        stroke.isAntiAlias = true
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.BUTT

        // 外圈柔光：比描边宽一圈、淡一点
        stroke.color = EgColor.withAlpha(p.rimGlow, GLOW_ALPHA)
        stroke.strokeWidth = sw + orbR * 0.09f
        canvas.drawCircle(cx, cy, orbR, stroke)

        // 单层外缘渐变描边：上亮 → 中灰 → 下亮
        stroke.shader = LinearGradient(cx, cy - orbR, cx, cy + orbR, p.rimColors, p.rimStops, Shader.TileMode.CLAMP)
        stroke.strokeWidth = sw
        canvas.drawCircle(cx, cy, orbR, stroke)

        // 顶部外缘高光弧：只覆盖 1.08π → 1.64π（左 → 顶 → 右上）
        stroke.shader = null
        stroke.color = p.topArc
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = max(context.egDp(TOP_ARC_MIN_DP), sw * TOP_ARC_WIDTH_RATIO)
        val oval = RectF(cx - orbR, cy - orbR, cx + orbR, cy + orbR)
        canvas.drawArc(oval, PI * 1.08f * RAD_TO_DEG, 0.56f * PI * RAD_TO_DEG, false, stroke)
        stroke.style = Paint.Style.FILL
    }

    private const val PI = 3.1415927f

    // ---- 两套调色板 ----

    private class Palette(
        val base: IntArray, val baseStops: FloatArray,
        val cloud: IntArray, val left: IntArray, val sweep: IntArray, val haze: IntArray,
        val bandColor: Int, val bandGlow: Int,
        val dark: IntArray, val darkStops: FloatArray,
        val vig: IntArray, val vigStops: FloatArray,
        val ridgeColors: IntArray, val ridgeStops: FloatArray, val ridgeGlow: Int,
        val edgeGlow: IntArray,
        val arcA: Int, val arcAGlow: Int, val arcB: Int, val arcBGlow: Int,
        val hairA: Int, val hairAGlow: Int, val hairB: Int, val hairBGlow: Int,
        val rimColors: IntArray, val rimStops: FloatArray, val rimGlow: Int,
        val topArc: Int,
        val haloIdle: Int, val haloActive: Int, val halo2: Int, val halo3: Int,
        val starBase: Int, val starShadow: Int,
        val starBody: IntArray, val starBodyStops: FloatArray,
        val starCore: IntArray, val starCoreStops: FloatArray
    )

    /** 夜间：照参考 runtime 的数值逐条翻译（rgba 已换算成 ARGB）。 */
    private val NIGHT = Palette(
        base = intArrayOf(0x3CE8F3FC, 0x2DB8CADB, 0x20768EA3, 0x14374A5D),
        baseStops = floatArrayOf(0f, 0.34f, 0.70f, 1f),
        cloud = intArrayOf(0x80FAFDFF.toInt(), 0x54E0EFFB, 0x24C0D6E7, 0x00A0B8CA),
        left = intArrayOf(0x30E8F4FF, 0x13CCE0F1, 0x00BED4E8),
        sweep = intArrayOf(0x33D0E6F7, 0x16ACC6DC, 0x0096B4CC),
        haze = intArrayOf(0x3BD4E8F7, 0x1ABAD2E6, 0x00AAC4DA),
        bandColor = 0x0DDCECFA, bandGlow = 0x17DAECFA,
        dark = intArrayOf(0x13080F16, 0x08080F16, 0x00070D14),
        darkStops = floatArrayOf(0f, 0.52f, 1f),
        vig = intArrayOf(0x00080E16, 0x0B080E16, 0x26060B12),
        vigStops = floatArrayOf(0f, 0.84f, 1f),
        ridgeColors = intArrayOf(
            0x42F8FCFF, 0x1AE8F4FE, 0x00D2E4F4, 0x05E0F0FC, 0x0BF4FAFF,
            0x0EE0EFFB, 0x00D0E2F1, 0x36EEF7FF, 0x42F8FCFF
        ),
        ridgeStops = floatArrayOf(0f, 0.12f, 0.25f, 0.37f, 0.50f, 0.62f, 0.75f, 0.87f, 1f),
        ridgeGlow = 0x57E0F0FC,
        edgeGlow = intArrayOf(0x29F4FAFF, 0x14E2F1FD, 0x06CDE2F3, 0x00C8DEF0),
        arcA = 0x18F6FBFF, arcAGlow = 0x52F2FAFF,
        arcB = 0x11ECF8FF, arcBGlow = 0x47E8F6FF,
        hairA = 0x1BFFFFFF, hairAGlow = 0x33F5FBFF,
        hairB = 0x16FFFFFF, hairBGlow = 0x2EF5FBFF,
        rimColors = intArrayOf(0xD1F4FAFF.toInt(), 0x85BECCD9.toInt(), 0x6B98A8B5, 0x9ECAD9E5.toInt(), 0xCCF2FAFF.toInt()),
        rimStops = floatArrayOf(0f, 0.22f, 0.50f, 0.76f, 1f),
        rimGlow = 0x6BDEF0FF,
        topArc = 0x33FFFFFF,
        haloIdle = 0x61FFF5E0, haloActive = 0x75FFF6E1, halo2 = 0x33FFF2DA, halo3 = 0x0EFFF0D6,
        starBase = 0x4CF7F4ED, starShadow = 0,
        starBody = intArrayOf(0xFFFFFCF6.toInt(), 0xFEFFF7ED.toInt(), 0xF9F6F2EA.toInt(), 0xF0DCDEE0.toInt(), 0xDBBCC5CF.toInt()),
        starBodyStops = floatArrayOf(0f, 0.30f, 0.58f, 0.82f, 1f),
        starCore = intArrayOf(0x94FFFFFF.toInt(), 0x24FFFCF6, 0x00FFFFFF),
        starCoreStops = floatArrayOf(0f, 0.45f, 1f)
    )

    /**
     * 白天：玻璃底和描边加深（不然白底上看不出球），翼尖压到冷银灰，
     * 星芒下面垫一层错位的冷灰影，暖白星才浮得起来。
     */
    private val DAY = Palette(
        base = intArrayOf(0xB8ECF4FC.toInt(), 0x9ECEDBE8.toInt(), 0x859EB2C6.toInt(), 0x756C8298),
        baseStops = floatArrayOf(0f, 0.34f, 0.70f, 1f),
        cloud = intArrayOf(0xB8FFFFFF.toInt(), 0x6BECF5FD, 0x29D6E4F0, 0x00D0E0EE),
        left = intArrayOf(0x5CFFFFFF, 0x24E4F0FB, 0x00D2E2F0),
        sweep = intArrayOf(0x57E2F0FC, 0x24C2D8EC, 0x00A8C2DA),
        haze = intArrayOf(0x6BDCEBFA, 0x2EC0D4E6, 0x00AEC4D8),
        bandColor = 0x1AFFFFFF, bandGlow = 0x29FFFFFF,
        dark = intArrayOf(0x241E3042, 0x0F1E3042, 0x00182A3A),
        darkStops = floatArrayOf(0f, 0.52f, 1f),
        vig = intArrayOf(0x00182838, 0x12182838, 0x3D122030),
        vigStops = floatArrayOf(0f, 0.84f, 1f),
        ridgeColors = intArrayOf(
            0xD9FFFFFF.toInt(), 0x57E8F4FE, 0x00D2E4F4, 0x0FE0F0FC, 0x24F4FAFF,
            0x29E0EFFB, 0x00D0E2F1, 0xB2FFFFFF.toInt(), 0xD9FFFFFF.toInt()
        ),
        ridgeStops = floatArrayOf(0f, 0.12f, 0.25f, 0.37f, 0.50f, 0.62f, 0.75f, 0.87f, 1f),
        ridgeGlow = 0x8CFFFFFF.toInt(),
        edgeGlow = intArrayOf(0x6BFFFFFF, 0x36EAF4FE, 0x0FD4E4F4, 0x00D8E8F4),
        arcA = 0x4CFFFFFF, arcAGlow = 0x66FFFFFF,
        arcB = 0x38FFFFFF, arcBGlow = 0x4CFFFFFF,
        hairA = 0x61FFFFFF, hairAGlow = 0x4CFFFFFF,
        hairB = 0x4CFFFFFF, hairBGlow = 0x3DFFFFFF,
        rimColors = intArrayOf(0xFFFFFFFF.toInt(), 0xEBB0C0D2.toInt(), 0xB854687E.toInt(), 0xD1788EA4.toInt(), 0xDB384A60.toInt()),
        rimStops = floatArrayOf(0f, 0.22f, 0.50f, 0.76f, 1f),
        rimGlow = 0x8CD2E2F4.toInt(),
        topArc = 0xBFFFFFFF.toInt(),
        haloIdle = 0x80FFF6E2.toInt(), haloActive = 0x9EFFF7E4.toInt(), halo2 = 0x42FFF2DA, halo3 = 0x12FFF0D6,
        starBase = 0x3D5A6E84, starShadow = 0x4C1E3042,
        starBody = intArrayOf(0xFFFFFCF6.toInt(), 0xFEFFF6EB.toInt(), 0xFBF3EDE1.toInt(), 0xF7A8B4C4.toInt(), 0xF5708094.toInt()),
        starBodyStops = floatArrayOf(0f, 0.30f, 0.58f, 0.82f, 1f),
        starCore = intArrayOf(0xD9FFFFFF.toInt(), 0x38FFFCF6, 0x00FFFFFF),
        starCoreStops = floatArrayOf(0f, 0.45f, 1f)
    )
}
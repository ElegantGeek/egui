package com.elegantgeek.egui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build

/**
 * 一块"真玻璃"的着色器。
 *
 * 拿背后那张已经模糊过、压小过的屏幕快照，按圆角矩形的 SDF 做边缘折射，
 * 再加轻微色散：R / G / B 三个通道沿径向各自偏一点，边缘就有一道彩色薄边。
 * 最后把容器色按 alpha 混进去，玻璃才有实体感而不是一层薄膜。
 *
 * 约束：
 * - 只有 API 33+ 有 [RuntimeShader]（AGSL）。33 以下返回 null，调用方退回渐变绘制。
 * - 编不出来（厂商 ROM 裁了 AGSL、shader 语法被拒）同样返回 null，不抛异常。
 * - 同一个尺寸 / 圆角 / 背景组合要缓存，别每帧重建；重建一次约 1–3ms，
 *   在拖动帧里做就会掉帧。各组件内部已经按 key 缓存。
 */
object EgLiquidGlass {

    /**
     * 推荐的折射强度（dp）：大卡片 5.5，胶囊条 10，圆球 8。
     * 这个常量是 **dp**，而 [build] 收的是 **px**，调用时自己 `context.egDp(...)` 换算。
     */
    const val DEFAULT_REFRACTION_DP = 5.5f

    /** 推荐的色散强度（dp），一般是折射的 6% 左右，再大边缘就出彩条。同样是 dp。 */
    const val DEFAULT_DISPERSION_DP = 0.35f

    /** API 33 以上才可能编出 AGSL。 */
    val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private const val SRC = """
uniform shader backdrop;
uniform float2 size;
uniform float radius;
uniform float4 tint;
uniform float refraction;
uniform float dispersion;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p - b) - (b - r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 c = size * 0.5;
    float d = sdRoundRect(fragCoord, c, radius);
    float2 dir = normalize(fragCoord - c + float2(0.0001));
    // 只把背景朝镜片中心弯，永远不采样到裁片之外。
    float edge = 1.0 - smoothstep(-refraction * 1.25, 0.0, d);

    float2 uv = fragCoord - dir * refraction * edge;
    float disp = dispersion * edge;
    half4 cr = backdrop.eval(uv + dir * disp);
    half4 cg = backdrop.eval(uv);
    half4 cb = backdrop.eval(uv - dir * disp);
    half3 bg = half3(cr.r, cg.g, cb.b);

    half3 col = mix(bg, tint.rgb, half(tint.a));

    // 顶部的湿润高光：越靠上越亮，且只在朝光方向出现。
    float up = clamp(1.0 - fragCoord.y / size.y, 0.0, 1.0);
    float spec = pow(max(0.0, dot(dir, normalize(float2(-0.35, -1.0)))), 3.0) * 0.10 * (0.30 + 0.70 * up);
    col += half(spec);

    // 内侧一圈极细的亮边，代替描边。
    col += half(smoothstep(-1.5, 0.0, d) * 0.025);

    // 底部压一点暗，玻璃有厚度。
    float shade = smoothstep(size.y * 0.55, size.y, fragCoord.y) * 0.06;
    col *= half(1.0 - shade);

    return half4(col, 1.0);
}
"""

    /**
     * 编一块玻璃着色器。
     *
     * @param backdrop 局部背景图（就该是这个玻璃块背后的那一块，不是整屏）。
     * @param width 玻璃块宽（px）。
     * @param height 玻璃块高（px）。
     * @param radiusPx 圆角（px）；圆球直接传 width/2。
     * @param tint 容器色（含 alpha），决定玻璃里混多少底色。
     * @param refractionPx 折射强度（**px**，不是 dp），传 `context.egDp(EgLiquidGlass.DEFAULT_REFRACTION_DP)`。
     * @param dispersionPx 色散强度（**px**），传 `context.egDp(EgLiquidGlass.DEFAULT_DISPERSION_DP)`。
     *
     * 这两个参数故意 **不给默认值**：它们收 px，而常量是 dp，给了默认值就等于埋一个
     * "在 3 倍屏上折射只有 1/3 强度"的静默 bug。
     */
    fun build(
        backdrop: Bitmap,
        width: Float,
        height: Float,
        radiusPx: Float,
        tint: Int,
        refractionPx: Float,
        dispersionPx: Float
    ): Shader? {
        if (!isSupported || width <= 0f || height <= 0f) return null
        if (backdrop.width <= 0 || backdrop.height <= 0) return null
        return runCatching {
            val shader = RuntimeShader(SRC)
            val bitmapShader = BitmapShader(backdrop, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val m = Matrix()
            m.setScale(width / backdrop.width.toFloat(), height / backdrop.height.toFloat())
            bitmapShader.setLocalMatrix(m)
            shader.setInputShader("backdrop", bitmapShader)
            shader.setFloatUniform("size", width, height)
            shader.setFloatUniform("radius", radiusPx)
            shader.setColorUniform("tint", tint)
            shader.setFloatUniform("refraction", refractionPx)
            shader.setFloatUniform("dispersion", dispersionPx)
            shader
        }.getOrNull()
    }
}
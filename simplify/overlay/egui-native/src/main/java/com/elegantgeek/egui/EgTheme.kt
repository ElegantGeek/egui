package com.elegantgeek.egui

import android.content.Context
import android.content.res.Configuration

/** 主题三档：浅色 / 深色 / 跟随系统。 */
enum class EgThemeMode {
    LIGHT,
    DARK,
    SYSTEM;

    companion object {
        /**
         * 把持久化的字符串还原成模式，未知值一律跟随系统。
         * 建议业务层的偏好存 `mode.name`。
         */
        fun fromKey(key: String?): EgThemeMode = when (key?.lowercase()) {
            "light" -> LIGHT
            "dark", "night" -> DARK
            else -> SYSTEM
        }
    }
}

/**
 * 一套完整的配色。框架里所有绘制只读这个对象，不再各自算颜色。
 *
 * 全应用只有一个强调色（默认绿），其余状态一律退到灰阶；
 * 这样"选中 / 启用 / 主操作"在视觉上是同一件事，不会出现三种彩色抢注意力。
 *
 * 用 [of] 拿到具体配色，用 [EgTheme.skin] 从 Context + [EgThemeMode] 一次拿到。
 */
class EgSkin internal constructor(
    /** 是否夜间。所有绘制分支只看这一个布尔。 */
    val night: Boolean,
    /** 页面底色。 */
    val bg: Int,
    /** 主文字色。 */
    val ink: Int,
    /** 次要文字色。 */
    val soft: Int,
    /** 最弱的文字 / 占位色。 */
    val faint: Int,
    /** 唯一强调色。 */
    val accent: Int,
    /** 玻璃渐变上端。 */
    val glassTop: Int,
    /** 玻璃渐变下端。 */
    val glassBottom: Int,
    /** 顶边高光。 */
    val highlight: Int,
    /** 分隔线毛色，几乎只是"气口"。 */
    val hair: Int,
    /** 玻璃实体底渐变上端（近不透明）。 */
    val solidTop: Int,
    /** 玻璃实体底渐变下端。 */
    val solidBottom: Int,
    /** 行底色（设置行长条的浅填充）。 */
    val rowFill: Int
) {

    /** 强调整色按比例压透明度，用于"管理态选中"那种很淡的绿色罩层。 */
    fun accentWash(fraction: Float = 0.10f): Int = EgColor.withAlpha(accent, fraction)

    /** 主按钮的透明玻璃底。 */
    val accentButtonFill: Int get() = if (night) 0x20FFFFFF else 0x12000000

    /** 次要按钮的透明玻璃底，比主按钮更淡。 */
    val ghostButtonFill: Int get() = if (night) 0x1CFFFFFF else 0x0E000000

    /** 卡片投影色。 */
    val shadow: Int get() = if (night) 0x66000000 else 0x33000000

    override fun toString(): String =
        "EgSkin(night=$night, accent=#${Integer.toHexString(accent)})"

    companion object {

        /** 默认浅色 / 深色强调色，与来源 App 3.0 一致。 */
        const val ACCENT_LIGHT = 0xFF12A45C.toInt()
        const val ACCENT_DARK = 0xFF3AD67F.toInt()

        /**
         * 造一套配色。
         * @param accent 传 null 用默认绿；传具体色值时浅色档照用，深色档会自动提亮一档。
         */
        fun of(night: Boolean, accent: Int? = null): EgSkin {
            val a = accent ?: if (night) ACCENT_DARK else ACCENT_LIGHT
            return if (night) {
                EgSkin(
                    night = true,
                    bg = 0xFF000000.toInt(),
                    ink = 0xFFF2F2F4.toInt(),
                    soft = 0xFF9A9AA0.toInt(),
                    faint = 0xFF5C5C62.toInt(),
                    accent = a,
                    glassTop = 0xB81C1C1F.toInt(),
                    glassBottom = 0xA8141416.toInt(),
                    highlight = 0x33FFFFFF,
                    hair = 0x0DFFFFFF,
                    solidTop = 0xFF1A1B1F.toInt(),
                    solidBottom = 0xFF111216.toInt(),
                    rowFill = 0x0DFFFFFF
                )
            } else {
                EgSkin(
                    night = false,
                    bg = 0xFFFFFFFF.toInt(),
                    ink = 0xFF0D0D0F.toInt(),
                    soft = 0xFF6E6E73.toInt(),
                    faint = 0xFFB5B5BA.toInt(),
                    accent = a,
                    glassTop = 0xBEF3F5F8.toInt(),
                    glassBottom = 0xAAE7EBF0.toInt(),
                    highlight = 0xAAFFFFFF.toInt(),
                    hair = 0x0A000000,
                    solidTop = 0xFFFFFFFF.toInt(),
                    solidBottom = 0xFFF7F8FA.toInt(),
                    rowFill = 0xFFF4F4F6.toInt()
                )
            }
        }
    }
}

/** 从 Context 解析主题。三档模式 → 具体 isNight → 配色。 */
object EgTheme {

    /** [mode] 为 SYSTEM 时读系统 uiMode，否则直接按模式。 */
    fun isNight(context: Context, mode: EgThemeMode = EgThemeMode.SYSTEM): Boolean = when (mode) {
        EgThemeMode.LIGHT -> false
        EgThemeMode.DARK -> true
        EgThemeMode.SYSTEM -> {
            val ui = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            ui == Configuration.UI_MODE_NIGHT_YES
        }
    }

    /** 一步拿到配色。 */
    fun skin(context: Context, mode: EgThemeMode = EgThemeMode.SYSTEM, accent: Int? = null): EgSkin =
        EgSkin.of(isNight(context, mode), accent)
}

/** dp → px。 */
fun Context.egDp(value: Float): Float = value * resources.displayMetrics.density

/** dp → px（取整）。 */
fun Context.egDpi(value: Float): Int = (value * resources.displayMetrics.density).toInt()
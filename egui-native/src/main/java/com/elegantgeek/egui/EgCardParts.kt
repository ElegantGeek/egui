package com.elegantgeek.egui

import android.content.Context
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 卡片抬头：状态点 + 标题（可带副标题）+ 右上角关闭键。
 *
 * 标题区右侧固定留 40dp 给关闭键，否则长标题会顶到那颗球上。
 */
class EgCardHeader @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    subtitle: String? = null,
    onClose: (() -> Unit)? = null
) : FrameLayout(context) {

    var skin: EgSkin = skin
        set(value) {
            field = value
            titleView.setTextColor(value.ink)
            subtitleView.setTextColor(value.soft)
            dot.background = egRoundBackground(context, value.accent, 99f)
            closeButton.skin = value
        }

    private val dot = egDot(context, skin.accent, 9f)

    val titleView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.CARD_TITLE_SP)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    val subtitleView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.LABEL_SP)
        maxLines = 2
        setPadding(0, context.egDpi(3f), 0, 0)
        visibility = if (subtitle.isNullOrEmpty()) GONE else VISIBLE
    }

    private val closeButton = EgCloseButton(context, skin) { onClose?.invoke() }

    var title: CharSequence
        get() = titleView.text
        set(value) {
            titleView.text = value
        }

    var subtitle: CharSequence?
        get() = subtitleView.text
        set(value) {
            subtitleView.text = value
            subtitleView.visibility = if (value.isNullOrEmpty()) GONE else VISIBLE
        }

    init {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, context.egDpi(40f), 0)
        }
        dot.layoutParams = LinearLayout.LayoutParams(context.egDpi(9f), context.egDpi(9f)).apply {
            rightMargin = context.egDpi(10f)
        }
        row.addView(dot)
        val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        titleView.text = title
        subtitleView.text = subtitle
        titles.addView(titleView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        titles.addView(subtitleView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        row.addView(titles, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(
            closeButton,
            LayoutParams(context.egDpi(30f), context.egDpi(30f), Gravity.TOP or Gravity.END)
        )
    }
}

/**
 * 卡片底部悬浮按钮条：靠右、药丸按钮、永远压在正文之上。
 *
 * 放进 [EgCardDeck.push] 的 `footer` 参数里，正文会自动为它留出 76dp 的空隙。
 *
 * ```kotlin
 * val bar = EgFloatingBar(context, skin).apply {
 *     addGhost("取消") { deck.closeTop() }
 *     addAccent("保存") { save() }
 * }
 * deck.push(body, footer = bar)
 * ```
 */
class EgFloatingBar constructor(
    context: Context,
    skin: EgSkin
) : LinearLayout(context) {

    var skin: EgSkin = skin
        set(value) {
            field = value
            for (i in 0 until childCount) {
                when (val c = getChildAt(i)) {
                    is EgAccentButton -> c.skin = value
                    is EgGhostButton -> c.skin = value
                }
            }
        }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** 加一个主按钮（透明玻璃底 + 强调色文字）。 */
    fun addAccent(text: CharSequence, onClick: () -> Unit): EgAccentButton {
        val b = EgAccentButton(context).apply {
            this.skin = this@EgFloatingBar.skin
            this.text = text
            setOnClickListener { onClick() }
        }
        addView(b, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            leftMargin = context.egDpi(10f)
        })
        return b
    }

    /** 加一个次要按钮。 */
    fun addGhost(text: CharSequence, onClick: () -> Unit): EgGhostButton {
        val b = EgGhostButton(context).apply {
            this.skin = this@EgFloatingBar.skin
            this.text = text
            setOnClickListener { onClick() }
        }
        addView(b, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            leftMargin = context.egDpi(10f)
        })
        return b
    }
}
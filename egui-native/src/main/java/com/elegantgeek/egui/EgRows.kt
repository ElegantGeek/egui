package com.elegantgeek.egui

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 设置行长条：左侧状态点 + 标题（可带副标题）+ 右侧状态文字。
 *
 * **固定 52dp 高**，整卡所有行等高——有没有状态点、有没有副标题都不改变外框，
 * 否则一列长条会像被狗啃过。
 *
 * ```kotlin
 * val row = EgRow(context, skin, "Wi-Fi", "已连接 EG-5G").apply {
 *     setDotColor(skin.accent)
 *     setTrailing("已开启", skin.accent)
 *     setOnClickListener { ... }
 * }
 * ```
 */
open class EgRow @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    subtitle: String? = null
) : LinearLayout(context) {

    var skin: EgSkin = skin
        set(value) {
            field = value
            refreshColors()
            onSkinChanged()
        }

    /**
     * 换肤钩子：子类如果有内嵌控件（比如 [EgToggleRow] 里的小开关），
     * 在这里把自己的子控件也刷一遍。父类不算这笔账，因为父类不知道自己被谁继承。
     */
    protected open fun onSkinChanged() {}

    /** 左侧状态点。null 表示不显示（也就不占位）。 */
    protected val dot = egDot(context, skin.faint, 8f)

    protected val titleView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.ROW_TITLE_SP)
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    protected val subtitleView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.SMALL_SP)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        visibility = GONE
        setPadding(0, context.egDpi(4f), 0, 0)
    }

    /** 右侧状态 / 动作文字。 */
    val trailingView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.LABEL_SP)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        setPadding(context.egDpi(12f), context.egDpi(4f), 0, context.egDpi(4f))
    }

    /** 标题文字。 */
    var title: CharSequence
        get() = titleView.text
        set(value) {
            titleView.text = value
            contentDescription = buildDescription()
        }

    /** 副标题；空串等价于隐藏。 */
    var subtitle: CharSequence?
        get() = subtitleView.text
        set(value) {
            subtitleView.text = value
            subtitleView.visibility = if (value.isNullOrEmpty()) GONE else VISIBLE
            contentDescription = buildDescription()
        }

    /** 右侧文字。 */
    var trailing: CharSequence
        get() = trailingView.text
        set(value) {
            trailingView.text = value
            trailingView.visibility = if (value.isEmpty()) GONE else VISIBLE
            contentDescription = buildDescription()
        }

    /** 是否显示左侧状态点。 */
    var dotVisible: Boolean = true
        set(value) {
            field = value
            dot.visibility = if (value) VISIBLE else GONE
        }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.egDpi(18f), 0, context.egDpi(16f), 0)
        minimumHeight = context.egDpi(EgDimens.ROW_HEIGHT_DP)
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, context.egDpi(EgDimens.ROW_HEIGHT_DP))
        isClickable = true
        isFocusable = true
        setBackground(egRowBackground(context, skin))

        dot.layoutParams = LayoutParams(context.egDpi(8f), context.egDpi(8f)).apply {
            rightMargin = context.egDpi(EgDimens.DOT_GAP_DP)
        }
        addView(dot)

        val labels = LinearLayout(context).apply { orientation = VERTICAL }
        labels.addView(titleView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        labels.addView(subtitleView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(labels, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(trailingView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        titleView.text = title
        this.subtitle = subtitle
        refreshColors()
    }

    /** 改状态点颜色（启用=强调色，未启用=灰）。 */
    fun setDotColor(color: Int) {
        dot.background = egRoundBackground(context, color, 99f)
    }

    /** 改右侧文字与其颜色，一步到位。 */
    fun setTrailing(text: CharSequence, color: Int) {
        trailing = text
        trailingView.setTextColor(color)
    }

    /** 主题切换后重刷所有颜色（不重建视图，避免丢焦点）。 */
    protected open fun refreshColors() {
        titleView.setTextColor(skin.ink)
        subtitleView.setTextColor(skin.faint)
        trailingView.setTextColor(skin.soft)
        setBackground(egRowBackground(context, skin))
        contentDescription = buildDescription()
    }

    protected fun buildDescription(): String {
        val parts = mutableListOf<String>()
        if (titleView.text.isNotEmpty()) parts.add(titleView.text.toString())
        if (subtitleView.visibility == VISIBLE && subtitleView.text.isNotEmpty()) parts.add(subtitleView.text.toString())
        if (trailingView.visibility == VISIBLE && trailingView.text.isNotEmpty()) parts.add(trailingView.text.toString())
        return parts.joinToString("，")
    }
}

/**
 * 开关行：整条点击 / 长按都能切，右侧写"已开启 / 未开启"。
 *
 * @param withSwitch true 时右侧再挂一个小开关（[EgToggle]）；默认 false，
 *   只靠状态点和文字表达，符合"一行只表达一件事"的密度。
 */
class EgToggleRow @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    checked: Boolean = false,
    subtitle: String? = null,
    private val withSwitch: Boolean = false
) : EgRow(context, skin, title, subtitle) {

    var checked: Boolean = checked
        private set

    var onChanged: ((Boolean) -> Unit)? = null

    private val switchView: EgToggle? = if (withSwitch) {
        EgToggle(context).apply { this.skin = this@EgToggleRow.skin }
    } else null

    init {
        isClickable = true
        if (switchView != null) {
            switchView.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                leftMargin = context.egDpi(10f)
            }
            switchView.onChange = { on ->
                applyState(on, notify = false)
                onChanged?.invoke(on)
            }
            addView(switchView)
        }
        applyState(checked, notify = false)
        setOnClickListener { toggle() }
        setOnLongClickListener {
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            toggle()
            true
        }
    }

    /** 从外部同步状态（不回调 [onChanged]）。 */
    fun setCheckedSilently(value: Boolean) = applyState(value, notify = false)

    /** 换肤时把内嵌开关的配色一起刷掉，否则整行变了、开关还是旧色。 */
    override fun onSkinChanged() {
        switchView?.skin = skin
    }

    private fun toggle() = applyState(!checked, notify = true)

    private fun applyState(value: Boolean, notify: Boolean) {
        checked = value
        setDotColor(if (value) skin.accent else skin.faint)
        setTrailing(
            if (value) "已开启" else "未开启",
            if (value) skin.accent else skin.faint
        )
        if (switchView != null && switchView.checked != value) {
            switchView.setChecked(value, animate = true)
        }
        if (notify) onChanged?.invoke(value)
    }
}

/**
 * 组内子条：左侧状态点 + 两行文字（主 + "→ 目标"）+ 右侧动作。
 *
 * 和高 52dp 的 [EgRow] 是两种东西：子条表达"一条记录"，行表达"一个设置项"。
 * 最小高度 72dp，允许标题折行。
 */
open class EgChildRow @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    subtitle: String? = null
) : LinearLayout(context) {

    var skin: EgSkin = skin
        set(value) {
            field = value
            refreshColors()
        }

    private val dot = egDot(context, skin.faint, 9f)

    val titleView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.BODY_SP)
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    val subtitleView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.CAPTION_SP)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding(0, context.egDpi(2f), 0, 0)
    }

    val actionView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.LABEL_SP)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(context.egDpi(10f), context.egDpi(6f), context.egDpi(2f), context.egDpi(6f))
        isClickable = true
        isFocusable = true
    }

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
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.egDpi(18f), context.egDpi(10f), context.egDpi(16f), context.egDpi(10f))
        minimumHeight = context.egDpi(EgDimens.CHILD_ROW_HEIGHT_DP)

        dot.layoutParams = LayoutParams(context.egDpi(9f), context.egDpi(9f)).apply {
            rightMargin = context.egDpi(EgDimens.DOT_GAP_DP)
        }
        addView(dot)

        val labels = LinearLayout(context).apply { orientation = VERTICAL }
        labels.addView(titleView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        labels.addView(subtitleView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(labels, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(actionView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            leftMargin = context.egDpi(8f)
        })

        titleView.text = title
        this.subtitle = subtitle
        refreshColors()
    }

    fun setDotColor(color: Int) {
        dot.background = egRoundBackground(context, color, 99f)
    }

    /** 右侧动作文字 + 颜色 + 点击。 */
    fun setAction(text: CharSequence, color: Int, onClick: (() -> Unit)? = null) {
        actionView.text = text
        actionView.setTextColor(color)
        actionView.visibility = if (text.isEmpty()) GONE else VISIBLE
        actionView.setOnClickListener { onClick?.invoke() }
    }

    protected open fun refreshColors() {
        titleView.setTextColor(skin.ink)
        subtitleView.setTextColor(skin.soft)
    }
}

/** 小标题：11.5sp、加字距、灰色，用来切分卡片里的段落。 */
class EgSectionLabel @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    text: String = ""
) : TextView(context) {

    init {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.LABEL_SP)
        setTextColor(skin.soft)
        letterSpacing = 0.12f
        setPadding(0, context.egDpi(EgDimens.SECTION_LABEL_TOP_DP), 0, context.egDpi(5f))
    }
}
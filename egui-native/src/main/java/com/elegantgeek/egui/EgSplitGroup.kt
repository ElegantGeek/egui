package com.elegantgeek.egui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout

/**
 * 一条会"从中间裂开"的组条。
 *
 * 收起态只显示一条 [headerHeightDp] 高的玻璃长条（组头）；
 * [expand] 时组头淡出、高度收为 0，[children] 里的子卡各自作为独立玻璃卡向下铺开；
 * [collapse] 反着来，子卡收回去、组头长回来。
 *
 * 设计取舍：**展开后不再保留组头**，也不留"展开/收起"按钮。
 * 子卡自己负责点击 / 长按，长条不再提供滑动编辑——一条长条的层级只在"组"这一层。
 *
 * ```kotlin
 * val group = EgSplitGroup(context, skin, initialOpen = false)
 * group.setHeader(headerRow)          // headerRow 可以是 EgGroupRow
 * group.children.addView(childCard)   // 子卡：EgGlassPanel + EgChildRow
 * group.onOpenChanged = { open -> remember(open) }
 * ```
 */
class EgSplitGroup @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    /** 初始是否展开。页面刷新时用它恢复用户上次的展开状态。 */
    initialOpen: Boolean = false,
    /** 组头高度。 */
    private val headerHeightDp: Float = EgDimens.GROUP_HEADER_HEIGHT_DP
) : LinearLayout(context) {

    var skin: EgSkin = skin
        set(value) {
            field = value
            headerCard.skin = value
        }

    /** 组头那块玻璃。要给它塞背景快照就设 `headerCard.backdrop`。 */
    val headerCard: EgGlassPanel = EgGlassPanel(context, EgRadii.GROUP_DP, EgDimens.ROW_ELEVATION_DP).apply {
        this.skin = this@EgSplitGroup.skin
    }

    /** 子卡容器：直接往里 addView 你的玻璃子卡。 */
    val children: LinearLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        visibility = GONE
    }

    /** 当前是否展开。 */
    var isOpen: Boolean = initialOpen
        private set

    /** 展开 / 收起完成（或开始）时回调真实状态。 */
    var onOpenChanged: ((Boolean) -> Unit)? = null

    /** 动画进行中。手上有动画时不要再触发第二次，否则高度会打架。 */
    val isAnimating: Boolean
        get() = animating

    private var animating = false
    private var animator: ValueAnimator? = null

    init {
        orientation = VERTICAL
        addView(headerCard, LayoutParams(LayoutParams.MATCH_PARENT, context.egDpi(headerHeightDp)))
        addView(children, LayoutParams(LayoutParams.MATCH_PARENT, 0))
        applyInstant(initialOpen)
    }

    private fun headerHeightPx(): Int = context.egDpi(headerHeightDp)

    /** 设置组头内容。重复调用会替换。 */
    fun setHeader(view: View) {
        headerCard.removeAllViews()
        headerCard.addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /** 往子容器里加一条子卡，自动带 [gapDp] 的竖直间距（最后一条也会带，调用方自己决定）。 */
    @JvmOverloads
    fun addChild(view: View, gapDp: Float = EgDimens.ROW_GAP_DP) {
        children.addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.egDpi(gapDp)
        })
    }

    /** 裂开：组头让位给子卡。 */
    fun expand() {
        if (isOpen || animating) return
        isOpen = true
        animating = true
        onOpenChanged?.invoke(true)

        headerCard.visibility = VISIBLE
        headerCard.alpha = 1f
        headerCard.layoutParams = headerCard.layoutParams.apply { height = headerHeightPx() }
        children.visibility = VISIBLE
        children.alpha = 0.62f
        children.layoutParams = children.layoutParams.apply { height = 0 }
        requestLayout()

        post {
            val w = width.takeIf { it > 0 } ?: parentWidth()
            children.measure(
                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            )
            val full = children.measuredHeight
            if (!isOpen) return@post
            animator?.cancel()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = EgDurations.GROUP_SPLIT_OPEN_MS
                interpolator = EgEase.split()
                addUpdateListener {
                    val t = it.animatedValue as Float
                    headerCard.alpha = 1f - t
                    headerCard.layoutParams = headerCard.layoutParams.apply {
                        height = (headerHeightPx() * (1f - t)).toInt()
                    }
                    children.alpha = 0.62f + 0.38f * t
                    children.layoutParams = children.layoutParams.apply {
                        height = (full * t).toInt()
                    }
                    requestLayout()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (animator === animation) {
                            headerCard.visibility = GONE
                            headerCard.layoutParams = headerCard.layoutParams.apply { height = 0 }
                            children.alpha = 1f
                            children.layoutParams = children.layoutParams.apply {
                                height = ViewGroup.LayoutParams.WRAP_CONTENT
                            }
                            requestLayout()
                            animating = false
                            animator = null
                        }
                    }
                })
                start()
            }
        }
    }

    /** 合上：子卡收回，组头长回来。 */
    fun collapse() {
        if (!isOpen || animating) return
        animating = true
        onOpenChanged?.invoke(false)

        val w = width.takeIf { it > 0 } ?: parentWidth()
        children.measure(
            MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        val full = children.height.takeIf { it > 0 } ?: children.measuredHeight
        headerCard.visibility = VISIBLE
        headerCard.alpha = 0f
        headerCard.layoutParams = headerCard.layoutParams.apply { height = 0 }
        children.visibility = VISIBLE
        children.alpha = 1f
        children.layoutParams = children.layoutParams.apply { height = full }
        requestLayout()

        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = EgDurations.GROUP_SPLIT_CLOSE_MS
            interpolator = EgEase.split()
            addUpdateListener {
                val t = it.animatedValue as Float
                headerCard.alpha = t
                headerCard.layoutParams = headerCard.layoutParams.apply {
                    height = (headerHeightPx() * t).toInt()
                }
                children.alpha = 1f - 0.38f * t
                children.layoutParams = children.layoutParams.apply {
                    height = (full * (1f - t)).toInt()
                }
                requestLayout()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator === animation) {
                        isOpen = false
                        headerCard.alpha = 1f
                        headerCard.layoutParams = headerCard.layoutParams.apply {
                            height = headerHeightPx()
                        }
                        children.visibility = GONE
                        children.alpha = 1f
                        children.layoutParams = children.layoutParams.apply { height = 0 }
                        requestLayout()
                        animating = false
                        animator = null
                    }
                }
            })
            start()
        }
    }

    /** 立即展开 / 收起，不带动画。页面重建时用。 */
    fun toggle(open: Boolean, animate: Boolean = true) {
        if (open == isOpen) return
        if (!animate) {
            animator?.cancel()
            animator = null
            animating = false
            isOpen = open
            applyInstant(open)
            onOpenChanged?.invoke(open)
            return
        }
        if (open) expand() else collapse()
    }

    /** 打断进行中的动画（页面即将销毁 / 重建时调）。 */
    fun cancelAnimation() {
        animator?.cancel()
        animator = null
        animating = false
    }

    private fun applyInstant(open: Boolean) {
        if (open) {
            headerCard.visibility = GONE
            headerCard.alpha = 0f
            headerCard.layoutParams = headerCard.layoutParams.apply { height = 0 }
            children.visibility = VISIBLE
            children.alpha = 1f
            children.layoutParams = children.layoutParams.apply {
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
        } else {
            headerCard.visibility = VISIBLE
            headerCard.alpha = 1f
            headerCard.layoutParams = headerCard.layoutParams.apply { height = headerHeightPx() }
            children.visibility = GONE
            children.alpha = 1f
            children.layoutParams = children.layoutParams.apply { height = 0 }
        }
        requestLayout()
    }

    private fun parentWidth(): Int {
        val p = parent as? View
        if (p != null && p.width > 0) return p.width
        return resources.displayMetrics.widthPixels - context.egDpi(EgDimens.PAGE_SIDE_DP * 2)
    }
}

/**
 * 组头长条的内容：状态点 + 标题 + 右侧提示（"展开 / 收起"）。
 *
 * 抽成独立类是因为三条页面用的是同一个结构，之前每个页面各写一遍，
 * 结果三条的字号、间距、点击区都不一致。
 */
class EgGroupRow @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    hint: String = "展开"
) : LinearLayout(context) {

    var skin: EgSkin = skin
        set(value) {
            field = value
            refresh()
        }

    private val dot = egDot(context, skin.faint, 8f)
    private val titleView = android.widget.TextView(context).apply {
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, EgType.GROUP_TITLE_SP)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
    }

    /** 右侧提示文字（"展开" / "收起"）。 */
    val hintView = android.widget.TextView(context).apply {
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, EgType.LABEL_SP)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        gravity = android.view.Gravity.CENTER
        setPadding(context.egDpi(10f), 0, 0, 0)
        isClickable = false
        isFocusable = false
    }

    var title: CharSequence
        get() = titleView.text
        set(value) {
            titleView.text = value
        }

    var hint: CharSequence
        get() = hintView.text
        set(value) {
            hintView.text = value
            hintView.visibility = if (value.isEmpty()) GONE else VISIBLE
        }

    init {
        orientation = HORIZONTAL
        gravity = android.view.Gravity.CENTER_VERTICAL
        minimumHeight = context.egDpi(EgDimens.GROUP_HEADER_HEIGHT_DP)
        setPadding(context.egDpi(18f), context.egDpi(14f), context.egDpi(16f), context.egDpi(14f))
        isClickable = true
        isFocusable = true

        dot.layoutParams = LayoutParams(context.egDpi(8f), context.egDpi(8f)).apply {
            rightMargin = context.egDpi(EgDimens.DOT_GAP_DP)
        }
        addView(dot)
        titleView.text = title
        addView(titleView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        this.hint = hint
        addView(hintView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        refresh()
    }

    /** 状态点颜色：组内有启用项就是强调色，否则灰。 */
    fun setDotColor(color: Int) {
        dot.background = egRoundBackground(context, color, 99f)
    }

    private fun refresh() {
        titleView.setTextColor(skin.ink)
        hintView.setTextColor(skin.accent)
    }
}
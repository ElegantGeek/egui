package com.elegantgeek.egui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * 一页内容：滚动容器 + 竖向内容列 + 页面抬头。
 *
 * 它只负责"页面的骨架"：抬头是 32sp 大标题 + 右侧一行元信息（总数 / 已选），
 * 下面是你自己 add 进来的玻璃卡。底部自动留 150dp，最后一条内容不会被 Dock 压住。
 *
 * ```kotlin
 * val page = EgPage(context, skin, "规则", "12 条 / 9 启用")
 * page.addCard(groupRow)
 * page.addCard(singleCard)
 * ```
 */
class EgPage @JvmOverloads constructor(
    context: Context,
    skin: EgSkin,
    title: String = "",
    meta: String = ""
) : ScrollView(context) {

    var skin: EgSkin = skin
        set(value) {
            field = value
            setBackgroundColor(value.bg)
            titleView?.setTextColor(value.ink)
            metaView?.setTextColor(value.soft)
        }

    /** 竖向内容列，直接往里 addView 也行。 */
    val column: LinearLayout = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    /** 顶部额外内边距（状态栏高度），由 [EgShell] 或页面自己设置。 */
    var topInsetPx: Int = 0
        set(value) {
            field = value
            applyPadding()
        }

    /** 本页里所有玻璃卡，用来在页面渲染后统一灌背景快照。 */
    private val glassCards = mutableListOf<EgGlassPanel>()

    private var headerRow: LinearLayout? = null
    private var titleView: TextView? = null
    private var metaView: TextView? = null

    var title: CharSequence
        get() = titleView?.text ?: ""
        set(value) {
            titleView?.text = value
        }

    var meta: CharSequence
        get() = metaView?.text ?: ""
        set(value) {
            metaView?.text = value
            metaView?.visibility = if (value.isEmpty()) View.GONE else View.VISIBLE
        }

    init {
        isFillViewport = true
        clipToPadding = false
        overScrollMode = OVER_SCROLL_NEVER
        setBackgroundColor(skin.bg)
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        applyPadding()
        if (title.isNotEmpty()) setHeader(title, meta)
    }

    private fun applyPadding() {
        setPadding(0, topInsetPx, 0, context.egDpi(EgDimens.PAGE_BOTTOM_DP))
    }

    /**
     * 设置页面抬头。重复调用只改文字，不重建。
     * 标题下不写描述——描述该进卡片，不该占页面。
     */
    fun setHeader(title: CharSequence, meta: CharSequence = "") {
        if (headerRow == null) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.BOTTOM
                setPadding(
                    context.egDpi(EgDimens.PAGE_SIDE_DP),
                    context.egDpi(EgDimens.PAGE_HEADER_TOP_DP),
                    context.egDpi(EgDimens.PAGE_SIDE_DP),
                    0
                )
            }
            val t = TextView(context).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.PAGE_TITLE_SP)
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(skin.ink)
            }
            row.addView(t, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val m = TextView(context).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, EgType.META_SP)
                setTextColor(skin.soft)
                gravity = Gravity.END
                setPadding(context.egDpi(10f), 0, 0, context.egDpi(7f))
                isSingleLine = true
            }
            row.addView(m, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            column.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            headerRow = row
            titleView = t
            metaView = m
        }
        this.title = title
        this.meta = meta
    }

    /** 加一张卡片，带 [gapDp] 底部间距。传入 [EgGlassPanel] 会自动登记以便灌背景。 */
    @JvmOverloads
    fun addCard(view: View, gapDp: Float = EgDimens.CARD_GAP_DP): View {
        if (view is EgGlassPanel) registerGlass(view)
        column.addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = context.egDpi(EgDimens.PAGE_SIDE_DP)
            rightMargin = context.egDpi(EgDimens.PAGE_SIDE_DP)
            bottomMargin = context.egDpi(gapDp)
        })
        return view
    }

    /** 加一个小标题段落。 */
    fun addSection(text: String, leftMarginDp: Float = EgDimens.PAGE_SIDE_DP) {
        column.addView(EgSectionLabel(context, skin, text), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = context.egDpi(leftMarginDp)
            rightMargin = context.egDpi(leftMarginDp)
        })
    }

    /** 加一段竖直空白。 */
    fun addGap(dp: Float) {
        column.addView(View(context), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.egDpi(dp)))
    }

    /** 登记一张玻璃卡，让它参与 [attachBackdrop]。 */
    fun registerGlass(panel: EgGlassPanel) {
        if (!glassCards.contains(panel)) glassCards.add(panel)
    }

    /** 清空登记表（整页重建前调，避免旧视图被持有）。 */
    fun clearGlassRegistry() {
        glassCards.clear()
    }

    /**
     * 把整页快照裁给每一张已登记的玻璃卡。
     * 调用时机：布局完成之后。传 null 表示清掉玻璃底（页面还没准备好）。
     */
    fun attachBackdrop(full: Bitmap?) {
        if (full == null) return
        val stageW = width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val stageH = height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val origin = IntArray(2)
        getLocationOnScreen(origin)
        for (card in glassCards) {
            if (card.width <= 0 || card.height <= 0) continue
            val loc = IntArray(2)
            card.getLocationOnScreen(loc)
            card.backdrop = EgBackdrop.crop(
                full,
                loc[0] - origin[0], loc[1] - origin[1],
                card.width, card.height,
                stageW, stageH
            )
            card.invalidate()
        }
    }

    /** 拍这一页自己的快照（先把自己页面上的玻璃卡隐掉，避免把卡片内容拍进玻璃底）。 */
    fun captureBackdrop(): Bitmap? {
        if (glassCards.isEmpty()) return EgBackdrop.capture(this)
        val alphas = glassCards.map { it.alpha }
        for (card in glassCards) card.alpha = 0f
        val full = EgBackdrop.capture(this)
        glassCards.forEachIndexed { i, card -> card.alpha = alphas.getOrElse(i) { 1f } }
        return full
    }
}
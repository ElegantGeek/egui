package com.elegantgeek.egui

import android.content.Context
import android.graphics.Bitmap
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout

/**
 * 整套骨架：页面 + 牌堆 + Dock 的一次性装配。
 *
 * 层次（自下而上）：`content`（页面） → `deck`（牌堆 / 舞台） → `dock`（胶囊 + 星芒球） → `morph`（过场层）。
 *
 * 它负责三件容易被写错的事：
 * 1. **页只拍一次背景**：切页后 280ms 拍一张页面快照，同时喂给 Dock 和所有玻璃卡，
 *    所以一屏十块玻璃也只有一次模糊成本；
 * 2. **切页不出现空白帧**：新页从侧边压进来、旧页只位移退出，不参与 alpha 动画；
 * 3. **球的隐现**：有卡片时球藏起来、胶囊居中；牌堆收进球里球再出现。
 *
 * ```kotlin
 * val shell = EgShell(context)
 * shell.setPages(listOf(rulesPage, marksPage, settingsPage))
 * shell.dock.labels = listOf("规则", "标记", "设置")
 * shell.onBallTap = { shell.openCard(editorBody, footer = bar) }
 * setContentView(shell)
 * ```
 */
class EgShell @JvmOverloads constructor(
    context: Context,
    skin: EgSkin = EgTheme.skin(context)
) : FrameLayout(context) {

    var skin: EgSkin = skin
        set(value) {
            field = value
            setBackgroundColor(value.bg)
            dock.skin = value
            deck.skin = value
            morph.skin = value
            pages.forEach { it.skin = value }
        }

    /** 页面容器。切页动画只在这个容器里发生。 */
    val content = FrameLayout(context)

    /** 牌堆。 */
    val deck = EgCardDeck(context)

    /** 底部导航。 */
    val dock = EgDock(context)

    /** 可选的球 → 卡过场层。牌堆自己已经会做"从球长出来"的属性动画，这一层留给自定义过场。 */
    val morph = EgMorphView(context)

    /** 点星芒球、且牌堆是空的时候回调——在这里 push 一张"本页主卡"。 */
    var onBallTap: (() -> Unit)? = null

    /** 切页完成回调。 */
    var onPageChanged: ((Int) -> Unit)? = null

    /**
     * 牌堆张数变化（对外通道）。
     *
     * [EgCardDeck.onCountChanged] 已经被本类用来控制星芒球显隐，**对外请用这个**，
     * 不要直接覆盖 deck 的那个回调，否则球会不再消失。
     */
    var onDeckCountChanged: ((Int) -> Unit)? = null

    /** 状态栏高度，页面抬头据此下移。 */
    var topInsetPx: Int = 0

    /** 当前页序号。 */
    var pageIndex: Int = 0
        private set

    private var pages: List<EgPage> = emptyList()
    private var lastRenderedPage = 0
    private var currentPage: EgPage? = null

    init {
        setBackgroundColor(skin.bg)
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(deck, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(dock, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        addView(morph, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        deck.anchorProvider = { dock.ballCenterOnScreen() }
        deck.onEmpty = {
            dock.ballHidden = false
            dock.resetBar()
        }
        deck.onCountChanged = { count ->
            if (count == 0) dock.ballHidden = false
            onDeckCountChanged?.invoke(count)
        }

        dock.skin = skin
        dock.index = 0
        dock.onSelect = { i -> showPage(i) }
        dock.onBallTap = {
            when {
                deck.isCollapsed -> expandDeck()
                deck.cards.isEmpty() -> onBallTap?.invoke()
                else -> Unit
            }
        }
    }

    /** 设置页面列表。第一页立即显示。 */
    fun setPages(list: List<EgPage>) {
        pages = list
        pages.forEach {
            it.skin = skin
            it.topInsetPx = topInsetPx
        }
        pageIndex = 0
        lastRenderedPage = 0
        currentPage = null
        content.removeAllViews()
        if (list.isNotEmpty()) showPage(0, animate = false)
    }

    /** 取第 i 页（越界返回 null）。 */
    fun pageAt(i: Int): EgPage? = pages.getOrNull(i)

    /**
     * 切页。[animate]=false 用于首次进入或同页刷新。
     */
    @JvmOverloads
    fun showPage(i: Int, animate: Boolean = true) {
        val target = pages.getOrNull(i) ?: return
        if (i == pageIndex && currentPage === target && animate) return
        val samePage = currentPage === target
        val dir = if (i >= lastRenderedPage) 1f else -1f
        val olds = (0 until content.childCount).map { content.getChildAt(it) }
        target.topInsetPx = topInsetPx

        pageIndex = i
        dock.index = i
        currentPage = target

        if (olds.isEmpty() || !animate || samePage) {
            if (samePage) return
            content.addView(target, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            target.translationX = 0f
            for (old in olds) if (old.parent === content) content.removeView(old)
        } else {
            // 新页从侧边盖住旧页，旧页只位移退出——不参与 alpha，避免整页离屏图层掉帧
            target.translationX = context.egDp(26f) * dir
            content.addView(target, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            target.animate().translationX(0f)
                .setDuration(EgDurations.PAGE_SWITCH_MS)
                .setInterpolator(EgEase.entrance())
                .start()
            for (old in olds) {
                old.animate().translationX(-context.egDp(18f) * dir)
                    .setDuration(EgDurations.PAGE_SWITCH_MS)
                    .withEndAction { if (old.parent === content) content.removeView(old) }
                    .start()
            }
        }
        lastRenderedPage = i
        onPageChanged?.invoke(i)
        scheduleBackdropCapture(target)
    }

    /** 页面内容变了（开关、主题、数据刷新）但仍是同一页：直接刷新文字与背景。 */
    fun refreshCurrentPage(recreateOnSamePage: Boolean = false) {
        val p = currentPage ?: return
        if (recreateOnSamePage) {
            content.removeAllViews()
            currentPage = null
            showPage(pageIndex, animate = false)
        } else {
            scheduleBackdropCapture(p)
        }
    }

    /**
     * 切页 / 刷新后延迟一拍再拍背景：等布局稳定、页面动画大致落位。
     * 一页只拍一次，Dock 与所有玻璃卡共用。
     */
    private fun scheduleBackdropCapture(page: EgPage) {
        EgAfterLayout.cancelAll()
        postDelayed({
            if (currentPage !== page || page.parent !== content) return@postDelayed
            val full = page.captureBackdrop() ?: return@postDelayed
            dock.backdrop = full
            deck.refreshBackdrops(full)
            page.attachBackdrop(full)
        }, 280)
    }

    /** 立刻重拍一次背景（窗口尺寸变化后调）。 */
    fun refreshBackdrops() {
        val p = currentPage ?: return
        val full = p.captureBackdrop() ?: return
        dock.backdrop = full
        deck.refreshBackdrops(full)
        p.attachBackdrop(full)
    }

    /**
     * 打开一张卡：推进牌堆，同时把星芒球藏起来、胶囊居中。
     * 球在 [EgDurations.CARD_EXPAND_MS] 之后才淡出完，卡片就是从那个点长出来的。
     */
    @JvmOverloads
    fun openCard(body: View, footer: View? = null, scrollBody: Boolean = true): EgGlassPanel {
        dock.ballHidden = true
        return deck.push(body, footer, scrollBody)
    }

    /** 收起整副牌（卡片留着，可以再展开）。 */
    fun collapseDeck() {
        deck.collapseAll()
    }

    /** 从球里重新展开牌堆。 */
    fun expandDeck() {
        if (deck.cards.isEmpty()) return
        dock.ballHidden = true
        deck.restore()
    }

    /** 当前页面快照（给外部做自定义过场用）。 */
    fun captureBackdrop(): Bitmap? = currentPage?.captureBackdrop()

    /** 页面 / 浮层销毁前调，清掉排队的一次性任务。 */
    fun dispose() {
        EgAfterLayout.cancelAll()
        morph.cancel()
    }
}
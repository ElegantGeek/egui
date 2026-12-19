package com.elegantgeek.egui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlin.math.abs
import kotlin.math.min

/**
 * 牌堆。
 *
 * 一个全屏容器，铺在页面之上、Dock 之下。往里 [push] 卡片：
 * - 第一张从星芒球的位置长出来（[anchorProvider] 给球心）；
 * - 之后的卡从后层升上来，不是再长一遍；
 * - 前卡可以横着拖走（左 = 下一张，右 = 翻回上一张），松手按速度 + 位移吸附；
 * - 点空白把整副牌收回球里，再点球 [restore]。
 *
 * 三个性能红线：
 * 1. **拖动帧里不要 `bringChildToFront`**，那会触发 requestLayout，30fps 都会卡；
 *    只在卡片增删 / 换序时重排（内部用 dirty 标志做）。
 * 2. 拖动帧里不 cancel 卡片属性动画、不重建 Paint / Shader。
 * 3. 玻璃背景一页只拍一次，所有卡共用；每张卡只裁自己那一块。
 */
class EgCardDeck(context: Context) : FrameLayout(context) {

    var skin: EgSkin = EgSkin.of(true)
        set(value) {
            field = value
            deckBackdropImage?.imageAlpha = if (value.night) 82 else 77
            stageScrim?.setBackgroundColor(scrimColor())
            entries.forEach { entry -> (entry.view as? EgGlassPanel)?.skin = value }
        }

    /** 当前页面的整页模糊快照。设置后会在 [push] 时给每张卡裁块。 */
    var backdrop: Bitmap? = null

    /** 卡片从哪儿长出来 / 收回到哪儿。一般返回 `dock.ballCenterOnScreen()`。 */
    var anchorProvider: (() -> PointF?)? = null

    /** 牌堆被关闭干净时的回调（球该重新露出来了）。 */
    var onEmpty: (() -> Unit)? = null

    /** 卡片数量变化。 */
    var onCountChanged: ((Int) -> Unit)? = null

    /** 卡片尺寸限制：最大宽度（dp）、留给上下的余量（dp）。 */
    var maxCardWidthDp: Float = 420f
    var cardHeightReserveDp: Float = 190f

    /** 卡片宽高比：1285 : 1660（竖版智能卡）。所有卡同尺寸，牌堆才不会一张高一张矮。 */
    var cardAspect: Float = 1285f / 1660f

    /** 横向滚动控件按下时临时锁住牌堆，避免拖类型条把整张卡拖走。 */
    var swipeLocked: Boolean = false

    /** 当前牌堆里的卡（从底到顶）。 */
    val cards: List<View> get() = entries.map { it.view }

    /** 牌堆可见（没有收进球里）。 */
    val isShowing: Boolean get() = visibility == VISIBLE && !collapsed

    /** 牌堆已收进球里。 */
    val isCollapsed: Boolean get() = collapsed

    private class Entry(val view: View)

    private val entries = mutableListOf<Entry>()

    /**
     * 右滑只能翻回"刚刚被划走的卡"。
     * 不记栈的话会把牌堆底部一张八百年没动过的卡当成"上一张"。
     */
    private val backStack = mutableListOf<Entry>()

    private var stage: FrameLayout? = null
    private var deckBackdropImage: ImageView? = null
    private var stageScrim: View? = null

    private var progress = 0f
    private var animator: ValueAnimator? = null
    private var zOrderDirty = true
    private var rightPrepared = false
    private var rightPrev: Entry? = null
    private var rightPrevIndex = 0
    private var collapsed = false
    private var collapseRunnable: Runnable? = null

    private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val dp10 = context.egDp(10f)
    private val dp12 = context.egDp(12f)

    init {
        visibility = GONE
        // 点卡片外面的空白 = 把整副牌收进球里
        isClickable = true
        setOnClickListener { collapseAll() }
    }

    // ---------- 卡片尺寸 ----------

    /**
     * 卡片尺寸：`width = min(89vw, maxCardWidth, (可用高度 - reserve) * aspect)`，
     * 高度按 [cardAspect] 反推。
     */
    fun cardSize(): Pair<Int, Int> {
        val stageW = width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val stageH = height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val byWidth = stageW * 0.89f
        val byLimit = context.egDp(maxCardWidthDp)
        val byHeight = (stageH - context.egDp(cardHeightReserveDp)) * cardAspect
        val w = min(min(byWidth, byLimit), byHeight).toInt().coerceAtLeast(1)
        val h = (w / cardAspect).toInt().coerceAtLeast(1)
        return w to h
    }

    // ---------- 舞台 ----------

    private fun scrimColor(): Int = if (skin.night) 0xE6000000.toInt() else 0x99000000.toInt()

    /**
     * 卡片不是直接浮在页面上，而是落在一层压暗、模糊过的舞台上。
     * 否则卡片后面透出列表文字，牌堆边缘会很脏。
     */
    private fun ensureStage() {
        if (stage != null) return
        val s = FrameLayout(context).apply {
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val bg = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            imageAlpha = if (skin.night) 82 else 77
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        s.addView(bg, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val scrim = View(context).apply {
            setBackgroundColor(scrimColor())
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        s.addView(scrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(s, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        stage = s
        deckBackdropImage = bg
        stageScrim = scrim
    }

    /** 换页后把舞台背景与所有卡的玻璃底刷新到新页面，否则卡里会透出上一页的内容。 */
    fun refreshBackdrops(full: Bitmap? = backdrop) {
        if (full == null) return
        backdrop = full
        deckBackdropImage?.setImageBitmap(full)
        val stageW = width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val stageH = height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        for (entry in entries) {
            val card = entry.view as? EgGlassPanel ?: continue
            val loc = IntArray(2)
            card.getLocationOnScreen(loc)
            val myLoc = IntArray(2)
            getLocationOnScreen(myLoc)
            card.backdrop = EgBackdrop.crop(
                full,
                loc[0] - myLoc[0], loc[1] - myLoc[1],
                card.width, card.height,
                stageW, stageH
            )
            card.invalidate()
        }
    }

    // ---------- 推入 / 关闭 ----------

    /**
     * 把一张卡推进牌堆。
     *
     * @param body 卡片正文。内部会自己包 ScrollView。
     * @param footer 底部悬浮按钮条（[EgFloatingBar]），null 表示没有。
     * @param scrollBody 正文是否可滚动。搜索类卡片要传 false，让头部固定、只有列表滚。
     * @return 刚推进去的那张玻璃卡。
     */
    @JvmOverloads
    fun push(body: View, footer: View? = null, scrollBody: Boolean = true): EgGlassPanel {
        val (w, h) = cardSize()
        val stageW = width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val stageH = height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val full = backdrop
        val cardLeft = (stageW - w) / 2
        val cardTop = ((stageH - h) / 2).coerceAtLeast(0)

        val content: View = if (scrollBody) {
            ScrollView(context).apply {
                isFillViewport = false
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                clipToPadding = false
                addView(body, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
        } else {
            body.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            body
        }

        val card = EgGlassPanel(context, EgRadii.CARD_DP, EgDimens.CARD_ELEVATION_DP).apply {
            skin = this@EgCardDeck.skin
            backdrop = EgBackdrop.crop(full, cardLeft, cardTop, w, h, stageW, stageH)
            addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
                // 正文在底部悬浮按钮上方结束，滚到末尾也不会钻到按钮底下
                if (footer != null) bottomMargin = context.egDpi(EgDimens.CARD_FOOTER_RESERVE_DP)
            })
            if (footer != null) {
                addView(footer, LayoutParams(LayoutParams.MATCH_PARENT, context.egDpi(EgDimens.CARD_FOOTER_HEIGHT_DP), Gravity.BOTTOM).apply {
                    leftMargin = context.egDpi(EgDimens.CARD_PADDING_DP)
                    rightMargin = context.egDpi(EgDimens.CARD_PADDING_DP)
                    bottomMargin = context.egDpi(20f)
                })
            }
            // 后层牌仍然显示内容，但只当背景：透明盾牌挡住后层的关闭键和滚动
            val shield = View(context).apply {
                isClickable = true
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setOnClickListener { }
            }
            addView(shield, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            tag = shield
            layoutParams = LayoutParams(w, h).apply { gravity = Gravity.CENTER }
            maxHeightPx = h
        }
        card.alpha = 0f

        val stacked = visibility == VISIBLE && entries.isNotEmpty()
        if (!stacked) {
            visibility = VISIBLE
            ensureStage()
            deckBackdropImage?.setImageBitmap(full)
        }
        backStack.clear()
        rightPrev = null
        addView(card)
        entries.add(Entry(card))
        zOrderDirty = true
        bindGestures(card)
        card.setOnClickListener { }

        if (stacked) {
            // 已经有卡片时再开一张：让它从后层升上来
            restack(animate = true)
            onCountChanged?.invoke(entries.size)
            return card
        }

        onCountChanged?.invoke(entries.size)
        card.post {
            growFromAnchor(card, cardLeft, cardTop, w, h)
        }
        return card
    }

    /** 球 → 卡：直接对真实卡片做同一条属性动画，内容和玻璃一起长大，没有"灰片换内容"的硬切。 */
    private fun growFromAnchor(card: EgGlassPanel, cardLeft: Int, cardTop: Int, w: Int, h: Int) {
        val anchor = anchorProvider?.invoke()
        val myLoc = IntArray(2)
        getLocationOnScreen(myLoc)
        val targetCenterX = myLoc[0] + cardLeft + w / 2f
        val targetCenterY = myLoc[1] + cardTop + h / 2f
        val ax = anchor?.x ?: targetCenterX
        val ay = anchor?.y ?: (targetCenterY + h / 2f)
        card.pivotX = w / 2f
        card.pivotY = h / 2f
        card.translationX = ax - targetCenterX
        card.translationY = ay - targetCenterY
        card.scaleX = 0.14f
        card.scaleY = 0.14f
        card.alpha = 0f
        card.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        card.animate()
            .translationX(0f).translationY(0f)
            .scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(EgDurations.CARD_EXPAND_MS)
            .setInterpolator(EgEase.entrance())
            .withEndAction {
                card.alpha = 1f
                card.translationX = 0f
                card.translationY = 0f
                card.scaleX = 1f
                card.scaleY = 1f
                card.setLayerType(View.LAYER_TYPE_NONE, null)
                restack(animate = false)
            }.start()
    }

    /** 关闭最上面一张。 */
    fun closeTop() {
        if (entries.isEmpty()) return
        if (entries.size == 1) {
            closeAll()
            return
        }
        val entry = entries.removeAt(entries.lastIndex)
        backStack.clear()
        rightPrev = null
        zOrderDirty = true
        entry.view.animate().scaleX(0.94f).scaleY(0.94f).alpha(0f)
            .setDuration(EgDurations.CARD_COLLAPSE_MS)
            .withEndAction { removeView(entry.view) }
            .start()
        restack(animate = true)
        onCountChanged?.invoke(entries.size)
    }

    /** 整副牌关掉（不是收进球，是真的销毁）。 */
    fun closeAll() {
        if (entries.isEmpty()) return
        animator?.cancel()
        animator = null
        collapseRunnable?.let { removeCallbacks(it) }
        collapseRunnable = null
        val closing = entries.toList()
        entries.clear()
        backStack.clear()
        rightPrev = null
        progress = 0f
        collapsed = false
        for (entry in closing) {
            entry.view.animate().cancel()
            entry.view.animate().alpha(0f).scaleX(0.96f).scaleY(0.96f)
                .setDuration(EgDurations.CARD_COLLAPSE_MS)
                .withEndAction { removeView(entry.view) }
                .start()
        }
        visibility = GONE
        removeView(stage)
        stage = null
        deckBackdropImage = null
        stageScrim = null
        onCountChanged?.invoke(0)
        onEmpty?.invoke()
    }

    /** 点空白：所有卡缩回星芒球，球重新露出来。卡片留着，可以 [restore]。 */
    fun collapseAll() {
        if (entries.isEmpty() || collapsed) return
        animator?.cancel()
        animator = null
        progress = 0f
        backStack.clear()
        rightPrev = null
        val anchor = anchorProvider?.invoke()
        for (entry in entries) {
            val v = entry.view
            val loc = IntArray(2)
            v.getLocationOnScreen(loc)
            if (anchor != null && (loc[0] != 0 || loc[1] != 0)) {
                v.pivotX = anchor.x - loc[0]
                v.pivotY = anchor.y - loc[1]
            }
            v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            // 所有卡同一时长、同一缓动收向球，不要错峰 delay，否则看起来是"散开"
            v.animate().scaleX(0.10f).scaleY(0.10f).alpha(0f)
                .setDuration(280)
                .setInterpolator(EgEase.decelerate())
                .start()
        }
        val finish = Runnable {
            entries.forEach { it.view.setLayerType(View.LAYER_TYPE_NONE, null) }
            visibility = GONE
            collapsed = true
            collapseRunnable = null
            onEmpty?.invoke()
        }
        collapseRunnable?.let { removeCallbacks(it) }
        collapseRunnable = finish
        postDelayed(finish, 320)
    }

    /** 从球里把牌堆展开（卡片原样回来）。 */
    fun restore() {
        if (entries.isEmpty()) return
        collapseRunnable?.let { removeCallbacks(it) }
        collapseRunnable = null
        collapsed = false
        visibility = VISIBLE
        zOrderDirty = true
        val anchor = anchorProvider?.invoke()
        for (entry in entries) {
            val v = entry.view
            v.animate().cancel()
            v.setLayerType(View.LAYER_TYPE_NONE, null)
            val loc = IntArray(2)
            v.getLocationOnScreen(loc)
            if (anchor != null) {
                v.pivotX = anchor.x - loc[0]
                v.pivotY = anchor.y - loc[1]
            }
            v.scaleX = 0.12f
            v.scaleY = 0.12f
            v.alpha = 0f
            v.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(320).start()
        }
        restack(animate = false)
    }

    // ---------- 手势 ----------

    private fun bindGestures(card: EgGlassPanel) {
        val gesture = DeckGesture(card)
        card.touchInterceptor = gesture::intercept
        card.touchHandler = gesture::handle
    }

    /**
     * 让某个横向滚动控件按下时锁住牌堆：长按类型条再左右拖，只滚类型条。
     * 返回 false，控件本身的滚动 / 点击照常。
     */
    fun lockDeckWhileTouching(vararg targets: View) {
        for (v in targets) {
            v.setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> swipeLocked = true
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> swipeLocked = false
                }
                false
            }
        }
    }

    private fun isTop(card: View): Boolean =
        entries.lastOrNull()?.view === card && visibility == VISIBLE

    private inner class DeckGesture(private val card: View) {
        private var downX = 0f
        private var downY = 0f
        private var startProgress = 0f
        private var dragging = false
        private var tracker: VelocityTracker? = null

        private fun recycleTracker() {
            tracker?.recycle()
            tracker = null
        }

        private fun begin(e: MotionEvent) {
            animator?.let {
                animator = null
                it.cancel()
            }
            // 只在新手势开始时取消一次卡片属性动画；拖动帧里不要 cancel
            for (entry in entries) {
                entry.view.animate().cancel()
                if (entry.view.layerType == View.LAYER_TYPE_HARDWARE) {
                    entry.view.setLayerType(View.LAYER_TYPE_NONE, null)
                }
            }
            downX = e.rawX
            downY = e.rawY
            startProgress = progress
            dragging = false
            recycleTracker()
            tracker = VelocityTracker.obtain().apply { addMovement(e) }
        }

        /** 卡片根布局先判断横向拖动；只要判定成拖牌就截住事件。 */
        fun intercept(e: MotionEvent): Boolean {
            if (swipeLocked) {
                // 起手点在横向控件上时，子控件可能中途不再收事件，
                // 根布局仍会收到 UP/CANCEL，必须在这里解锁。
                if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) {
                    swipeLocked = false
                    recycleTracker()
                    dragging = false
                }
                return false
            }
            if (!isTop(card)) {
                if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) {
                    recycleTracker()
                    dragging = false
                }
                return false
            }
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    begin(e)
                    return false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragging) return true
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (abs(dx) > slop && abs(dx) > abs(dy) * 1.15f) {
                        // 右滑只在真有"上一张"可回时才接管
                        if (dx > 0f && backStack.isEmpty()) return false
                        dragging = true
                        if (dx > 0f) prepareRight() else cancelRight()
                        return true
                    }
                    return false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return dragging
                else -> return false
            }
        }

        /** 被根布局截住后，后续 MOVE / UP 在这里统一处理。 */
        fun handle(e: MotionEvent): Boolean {
            if (swipeLocked || !dragging) return false
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(e)
                    val dx = e.rawX - downX
                    val w = card.width.takeIf { it > 0 } ?: cardSize().first
                    val p = (startProgress - dx / (w.toFloat() * 0.94f)).coerceIn(-1f, 1f)
                    if (p >= 0f) cancelRight() else if (abs(p) > 0.02f) prepareRight()
                    render(p, animate = false)
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    tracker?.addMovement(e)
                    var vx = 0f
                    tracker?.let {
                        it.computeCurrentVelocity(1000)
                        vx = it.xVelocity
                    }
                    val p = progress
                    val fling = abs(vx) > context.egDp(900f)
                    val target = when {
                        p > 0.24f || (fling && vx < 0f && p > 0.02f) -> 1f
                        p < -0.24f || (fling && vx > 0f && p < -0.02f) -> -1f
                        else -> 0f
                    }
                    recycleTracker()
                    dragging = false
                    settle(target)
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    recycleTracker()
                    dragging = false
                    settle(0f)
                    return true
                }
                else -> return true
            }
        }
    }

    // ---------- 位姿渲染 ----------

    /**
     * 右滑是往回翻：把"上一张"从牌堆里提到最上面一层，
     * 这样它是"从屏幕左侧被拉回来的完整一张"，而不是躲在当前卡下面露出一条边。
     */
    private fun prepareRight() {
        if (rightPrepared || entries.size < 2) return
        val prev = backStack.lastOrNull() ?: return
        val index = entries.indexOf(prev)
        if (index < 0 || index >= entries.size - 1) return
        rightPrev = prev
        rightPrevIndex = index
        entries.removeAt(index)
        entries.add(prev)
        zOrderDirty = true
        rightPrepared = true
    }

    private fun cancelRight() {
        if (!rightPrepared) return
        val prev = rightPrev
        if (prev != null) {
            val index = entries.indexOf(prev)
            if (index >= 0) entries.removeAt(index)
            entries.add(rightPrevIndex.coerceIn(0, entries.size), prev)
            zOrderDirty = true
        }
        rightPrev = null
        rightPrepared = false
        render(progress, animate = false)
    }

    private fun render(p: Float, animate: Boolean) {
        if (entries.isEmpty()) return
        progress = p
        val count = entries.size
        val w = entries.last().view.width.takeIf { it > 0 }?.toFloat() ?: cardSize().first.toFloat()
        val t = abs(p).coerceAtMost(1f)
        val rightPrevView = if (rightPrepared && p < 0f) rightPrev?.view else null

        for (i in entries.indices) {
            val v = entries[i].view
            val rel = (count - 1 - i).toFloat()
            if (rel > 2f) {
                // 隐藏卡也必须归零，否则下次入场会带着上一轮的位移
                v.translationX = 0f
                v.translationY = 0f
                v.translationZ = 0f
                v.scaleX = 1f
                v.scaleY = 1f
                v.rotationY = 0f
                v.alpha = 0f
                v.visibility = View.INVISIBLE
                v.isClickable = false
                (v.tag as? View)?.visibility = View.VISIBLE
                continue
            }
            v.visibility = View.VISIBLE
            v.cameraDistance = context.egDp(1180f)
            // 后卡以顶边为缩放锚点，-12 / -24dp 的顶边才是真正露出来的层叠
            v.pivotY = if (rel == 0f) v.height / 2f else 0f

            val slot = if (rel == 0f) (if (p < 0f) t else -t) else rel - t
            var pose = EgDeckPoseMath.pose(slot, w, dp10, dp12, leavingRight = rel == 0f && p < 0f)
            if (rightPrevView === v) {
                // 上一张从屏幕左侧外沿整张滑回前卡位
                val rt = abs(p).coerceIn(0f, 1f)
                pose = EgDeckPose(
                    x = -w * EgDeckPoseMath.LEAVE_RATIO * (1f - rt),
                    y = 0f,
                    scale = 1f,
                    alpha = 1f,
                    z = 120f
                )
            } else if (rightPrepared && p < 0f && rel == 1f) {
                // 旧当前卡留在原位，只轻微让开、压暗，形成"被上一张从左侧压回来"的层次
                val rt = abs(p).coerceIn(0f, 1f)
                pose = pose.copy(
                    x = w * 0.04f * rt,
                    y = 0f,
                    scale = 1f - 0.02f * rt,
                    alpha = 1f - 0.10f * rt
                )
            }

            if (animate) {
                v.animate()
                    .translationX(pose.x)
                    .translationY(pose.y)
                    .scaleX(pose.scale).scaleY(pose.scale)
                    .alpha(pose.alpha)
                    .setInterpolator(EgEase.standard())
                    .setDuration(EgDurations.DECK_SETTLE_MS).start()
            } else {
                v.translationX = pose.x
                v.translationY = pose.y
                v.scaleX = pose.scale
                v.scaleY = pose.scale
                v.alpha = pose.alpha
            }
            v.isClickable = rel == 0f && abs(p) < 0.03f
            (v.tag as? View)?.visibility = if (v.isClickable) View.GONE else View.VISIBLE
        }

        // 层级顺序只在增删 / 换序时更新；普通拖动帧不再重排
        if (zOrderDirty) {
            zOrderDirty = false
            entries.forEach { bringChildToFront(it.view) }
        }
    }

    /** 重排：统一卡片尺寸，再按槽位重新落位。 */
    fun restack(animate: Boolean) {
        animator?.let {
            animator = null
            it.cancel()
        }
        if (entries.isEmpty()) return
        // 窗口变化后新旧卡可能拿到不同尺寸；先统一回同一个舞台尺寸
        val (w, h) = cardSize()
        for (entry in entries) {
            val lp = entry.view.layoutParams
            if (lp.width != w || lp.height != h) {
                lp.width = w
                lp.height = h
                entry.view.layoutParams = lp
                (entry.view as? EgGlassPanel)?.maxHeightPx = h
            }
        }
        render(0f, animate)
        if (animate) {
            // 让动画自己结束，不做额外收尾
            postDelayed({ render(0f, animate = false) }, EgDurations.DECK_SETTLE_MS)
        }
    }

    private fun commit(target: Float) {
        val rightWasPrepared = rightPrepared
        progress = 0f
        rightPrepared = false
        rightPrev = null
        if (entries.size >= 2) {
            val top = entries.removeAt(entries.lastIndex)
            if (target > 0f) {
                // 左滑翻到下一张：把划走的当前前卡压到最底下，同时记进返回栈
                backStack.add(top)
                entries.add(0, top)
            } else {
                if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
                if (rightWasPrepared) {
                    entries.add(top)
                } else {
                    val prev = entries.removeAt(entries.lastIndex)
                    entries.add(top)
                    entries.add(prev)
                }
            }
        }
        zOrderDirty = true
        render(0f, animate = false)
    }

    private fun settle(target: Float) {
        animator?.let {
            animator = null
            it.cancel()
        }
        if (entries.size < 2) {
            cancelRight()
            progress = 0f
            render(0f, animate = false)
            return
        }
        if (target >= 0f) {
            cancelRight()
        } else if (backStack.isEmpty()) {
            cancelRight()
            progress = 0f
            render(0f, animate = false)
            return
        } else {
            if (!rightPrepared) prepareRight()
            if (!rightPrepared) {
                progress = 0f
                render(0f, animate = false)
                return
            }
        }

        val from = progress
        if (target == 0f && abs(from) < 0.01f) {
            progress = 0f
            render(0f, animate = false)
            return
        }
        if (target != 0f && abs(target - from) < 0.01f) {
            commit(target)
            return
        }
        val anim = ValueAnimator.ofFloat(from, target)
        anim.duration = maxOf(220L, (320f * abs(target - from)).toLong())
        anim.interpolator = android.view.animation.DecelerateInterpolator(3f)
        anim.addUpdateListener {
            progress = it.animatedValue as Float
            render(progress, animate = false)
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (animator !== anim) return
                animator = null
                if (target == 0f) {
                    cancelRight()
                    progress = 0f
                    render(0f, animate = false)
                } else {
                    commit(target)
                }
            }
        })
        animator = anim
        anim.start()
    }

    /** 把星芒球的外接方框转成 [EgMorphView.expand] 需要的起点矩形。 */
    fun anchorRect(radiusPx: Float): RectF {
        val a = anchorProvider?.invoke() ?: PointF(width / 2f, height.toFloat())
        return RectF(a.x - radiusPx, a.y - radiusPx, a.x + radiusPx, a.y + radiusPx)
    }

    /** 给自定义过场用：卡片的屏幕矩形。 */
    fun topCardRect(): RectF? {
        val v = entries.lastOrNull()?.view ?: return null
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        return RectF(loc[0].toFloat(), loc[1].toFloat(), (loc[0] + v.width).toFloat(), (loc[1] + v.height).toFloat())
    }
}
package com.elegantgeek.egui

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max

/**
 * 一条"左滑编辑"的手势壳。
 *
 * 手势分工（这套分工在来源 App 里被验证过，别改）：
 * - 轻点 → [onTap]
 * - 长按 460ms → [onLongPress]（只切换这一条，不动整组）
 * - 左滑过 36dp 松手 → [onEdit]
 * - 右滑 → 什么都不做，也不触发点击
 *
 * **不提供删除手势**。删除是危险操作，只应该出现在明确的管理态里，
 * 一条能滑掉的列表看起来方便，实际是误删来源。
 *
 * ```kotlin
 * val swipe = EgSwipeRow(context).apply {
 *     skin = skin
 *     editHintText = "编辑"
 *     onTap = { group.collapse() }
 *     onLongPress = { toggle(item) }
 *     onEdit = { openEditor(item) }
 *     bind(cardView)   // 被拖动的就是这张玻璃卡
 * }
 * ```
 */
class EgSwipeRow(context: Context) : FrameLayout(context) {

    var skin: EgSkin = EgSkin.of(false)
        set(value) {
            field = value
            editHint.setTextColor(value.accent)
        }

    var onTap: (() -> Unit)? = null

    var onLongPress: (() -> Unit)? = null

    /** 左滑松手（超过 [EgDimens.SWIPE_COMMIT_DP]）后触发。 */
    var onEdit: (() -> Unit)? = null

    /** 左滑时从右侧浮现的提示文字。 */
    var editHintText: CharSequence = "编辑"
        set(value) {
            field = value
            editHint.text = value
        }

    /** 左滑最大位移（dp）。 */
    var maxDragDp: Float = EgDimens.SWIPE_MAX_DP

    /** 松手判定的左滑阈值（dp）。 */
    var commitDp: Float = EgDimens.SWIPE_COMMIT_DP

    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    private val editHint = TextView(context).apply {
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        setPadding(0, 0, context.egDpi(24f), 0)
        alpha = 0f
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private var card: View? = null
    private var downRawX = 0f
    private var downRawY = 0f
    private var horizontal = false
    private var longFired = false
    private var lastDx = 0f

    private val longRunnable = Runnable {
        if (!horizontal && !longFired) {
            longFired = true
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onLongPress?.invoke()
        }
    }

    init {
        isClickable = true
        isFocusable = true
        isLongClickable = true
        addView(editHint, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /** 绑定被拖动的那张卡。重复调用会替换旧卡。 */
    fun bind(card: View) {
        if (this.card !== card) {
            this.card?.let { removeView(it) }
            this.card = card
            addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> prepareDown(ev)
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - downRawX
                val dy = ev.rawY - downRawY
                if (!horizontal && abs(dx) > slop && abs(dx) > abs(dy) * 1.25f) {
                    horizontal = true
                    removeCallbacks(longRunnable)
                    applyDrag(dx)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(longRunnable)
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                prepareDown(ev)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!horizontal) {
                    val dx = ev.rawX - downRawX
                    val dy = ev.rawY - downRawY
                    if (abs(dx) > slop && abs(dx) > abs(dy) * 1.25f) {
                        horizontal = true
                        removeCallbacks(longRunnable)
                        applyDrag(dx)
                        return true
                    }
                }
                if (horizontal) {
                    applyDrag(ev.rawX - downRawX)
                    return true
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longRunnable)
                if (horizontal) {
                    if (lastDx < -context.egDp(commitDp)) {
                        resetCard(false)
                        onEdit?.invoke()
                    } else {
                        resetCard(true)
                    }
                } else if (!longFired) {
                    performClick()
                }
                horizontal = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longRunnable)
                resetCard(true)
                horizontal = false
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        onTap?.invoke()
        return true
    }

    override fun performLongClick(): Boolean {
        if (longFired) return true
        removeCallbacks(longRunnable)
        longFired = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onLongPress?.invoke()
        return true
    }

    private fun prepareDown(ev: MotionEvent) {
        downRawX = ev.rawX
        downRawY = ev.rawY
        horizontal = false
        longFired = false
        lastDx = 0f
        removeCallbacks(longRunnable)
        postDelayed(longRunnable, EgGestures.LONG_PRESS_MS)
    }

    private fun applyDrag(dx: Float) {
        lastDx = dx
        val c = card ?: return
        if (dx < 0f) {
            val shift = max(dx, -context.egDp(maxDragDp))
            c.translationX = shift
            editHint.alpha = (-shift / context.egDp(EgDimens.SWIPE_HINT_DP)).coerceIn(0f, 1f)
        } else {
            // 右滑不承载任何动作
            c.translationX = 0f
            editHint.alpha = 0f
        }
    }

    private fun resetCard(animate: Boolean) {
        val c = card ?: return
        if (animate) {
            c.animate().translationX(0f).setDuration(EgDurations.SWIPE_RESET_MS).start()
            editHint.animate().alpha(0f).setDuration(EgDurations.SWIPE_RESET_MS).start()
        } else {
            c.translationX = 0f
            editHint.alpha = 0f
        }
    }
}
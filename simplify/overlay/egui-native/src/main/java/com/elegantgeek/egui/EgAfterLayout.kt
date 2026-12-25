package com.elegantgeek.egui

import android.os.Looper
import android.view.View
import android.view.ViewTreeObserver

/**
 * 一次性"下一帧布局后执行"队列。
 *
 * 为什么不用 `view.post`：post 的 runnable 可能跑在布局之前，`width` 还是 0；
 * 也不能在注册时把 `viewTreeObserver` 缓存下来——一旦 view 被 remove/re-add，
 * 旧 observer 已经 `!isAlive`，再 `removeOnGlobalLayoutListener` 会抛
 * `IllegalStateException`，在主线程上没人接就是整进程崩。
 *
 * 这里的规矩：
 * - 每次 add / remove 都重新取 `view.viewTreeObserver`，先判 `isAlive`；
 * - remove 全部包在 try/catch 里；
 * - 用 `OnAttachStateChangeListener` + `done` 标志保证只跑一次；
 * - view 已经 detach 就放弃 action，而不是跑在一条马上要消失的视图树上；
 * - observer 已死但 view 仍 attached 时，退回 `view.post` 再等一帧。
 *
 * 页面 / 浮层销毁前先调 [cancelAll]，否则残留任务会在下一帧拿到已销毁的位图。
 */
object EgAfterLayout {

    /** 需要看日志时接一个，默认静默。 */
    var logger: ((String) -> Unit)? = null

    private val pending = HashMap<View, Task>()
    private val fallbacks = HashMap<View, Runnable>()

    /**
     * 主线程调用；同一个 View 只保留最新一个任务，旧的先取消。
     * 非主线程调用会自己转回主线程。
     */
    fun run(view: View, action: () -> Unit) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            log("off-main post view=${name(view)}")
            view.post { run(view, action) }
            return
        }
        fallbacks.remove(view)?.let { old ->
            try {
                view.removeCallbacks(old)
            } catch (t: Throwable) {
                logError("remove fallback", t)
            }
        }
        pending.remove(view)?.cancel("replace")
        if (!view.isAttachedToWindow) {
            log("skip detached view=${name(view)}")
            return
        }
        val task = Task(view, action)
        pending[view] = task
        task.register()
    }

    /** hide / 销毁 / 整页重建时取消所有待执行任务。 */
    fun cancelAll() {
        if (pending.isEmpty() && fallbacks.isEmpty()) return
        val tasks = pending.values.toList()
        val posted = fallbacks.entries.map { it.key to it.value }
        pending.clear()
        fallbacks.clear()
        log("cancel all tasks=${tasks.size} posted=${posted.size}")
        tasks.forEach { it.cancel("cancelAll") }
        posted.forEach { (view, runnable) ->
            try {
                view.removeCallbacks(runnable)
            } catch (t: Throwable) {
                logError("cancel fallback", t)
            }
        }
    }

    /** 当前排队数，调试与单测用。 */
    fun pendingCount(): Int = pending.size

    /** 当前退回 post 的任务数，调试用。 */
    fun fallbackCount(): Int = fallbacks.size

    private fun name(view: View): String =
        "${view.javaClass.simpleName}@${Integer.toHexString(System.identityHashCode(view))}"

    private fun log(message: String) {
        logger?.invoke(message)
    }

    private fun logError(tag: String, t: Throwable) {
        logger?.invoke("$tag error=${t.javaClass.simpleName}: ${t.message?.take(120) ?: ""}")
    }

    private class Task(
        private val view: View,
        private val action: () -> Unit
    ) : ViewTreeObserver.OnGlobalLayoutListener, View.OnAttachStateChangeListener {

        private var done = false
        private var attachRegistered = false

        fun register() {
            if (!view.isAttachedToWindow) {
                finish(runAction = false, reason = "detached-before-add")
                return
            }
            try {
                view.addOnAttachStateChangeListener(this)
                attachRegistered = true
            } catch (t: Throwable) {
                logError("attach add", t)
            }

            val observer = observerNow()
            val alive = observer?.isAlive == true
            if (observer == null || !alive) {
                finish(runAction = false, reason = "observer-dead-before-add")
                postFallback("observer-dead")
                return
            }
            try {
                observer.addOnGlobalLayoutListener(this)
            } catch (t: Throwable) {
                logError("observer add", t)
                finish(runAction = false, reason = "add-failed")
                postFallback("add-failed")
                return
            }
            try {
                view.requestLayout()
            } catch (t: Throwable) {
                logError("requestLayout", t)
            }
        }

        override fun onGlobalLayout() {
            finish(runAction = true, reason = "global")
        }

        override fun onViewDetachedFromWindow(v: View) {
            finish(runAction = false, reason = "detached")
        }

        override fun onViewAttachedToWindow(v: View) {
            // 任务只在注册时启动，重新 attach 不复活旧 action。
        }

        fun cancel(reason: String) {
            finish(runAction = false, reason = reason)
        }

        private fun finish(runAction: Boolean, reason: String) {
            if (done) return
            done = true
            if (pending[view] === this) pending.remove(view)

            if (attachRegistered) {
                attachRegistered = false
                try {
                    view.removeOnAttachStateChangeListener(this)
                } catch (t: Throwable) {
                    logError("attach remove", t)
                }
            }

            val observer = observerNow()
            if (observer?.isAlive == true) {
                try {
                    observer.removeOnGlobalLayoutListener(this)
                } catch (t: Throwable) {
                    // 老实现正是崩在这里：observer 在 dispatch 期间死掉。
                    logError("observer remove", t)
                }
            }

            if (!runAction) return
            if (!view.isAttachedToWindow) {
                log("action skip detached view=${name(view)}")
                return
            }
            try {
                action()
            } catch (t: Throwable) {
                logError("action", t)
            }
        }

        /** 极少数 observer 已死但 view 仍 attached 的情况，退回 view.post 再等一帧。 */
        private fun postFallback(reason: String) {
            if (!view.isAttachedToWindow) return
            var posted: Runnable? = null
            val runnable = Runnable {
                if (fallbacks[view] === posted) fallbacks.remove(view)
                if (!view.isAttachedToWindow) return@Runnable
                try {
                    action()
                } catch (t: Throwable) {
                    logError("post fallback action", t)
                }
            }
            posted = runnable
            fallbacks[view] = runnable
            view.post(runnable)
        }

        private fun observerNow(): ViewTreeObserver? = try {
            view.viewTreeObserver
        } catch (t: Throwable) {
            logError("get observer", t)
            null
        }
    }
}
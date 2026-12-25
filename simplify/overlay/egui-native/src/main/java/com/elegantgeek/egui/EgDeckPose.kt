package com.elegantgeek.egui

/**
 * 牌堆里一张卡的位置与形态。全部是"槽位 → 形态"的纯函数结果。
 */
data class EgDeckPose(
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val alpha: Float = 1f,
    val z: Float = 100f
)

/**
 * 牌堆姿态计算。
 *
 * 规则（照参考稿的 slotPosition 逐点抄，不要凭感觉改）：
 * - 前卡：0 / 0 / 0° / 1 / 1；
 * - 第二张：+10dp / -12dp / ×0.98 / α0.88；
 * - 第三张：+20dp / -24dp / ×0.96 / α0.72；
 * - 再往后统一回到前卡形态（已经看不见了）；
 * - 槽位小于 0 表示前卡被横着拖向左侧画外，反之用 [leavingRight]。
 *
 * 因为纯函数，边界连续性可以单测：slot=1 与 slot=2 两侧必须严丝合缝。
 */
object EgDeckPoseMath {

    /** 前卡被拖出画外时，位移是卡片宽度的多少倍。 */
    const val LEAVE_RATIO = EgGestures.DECK_LEAVE_RATIO

    /**
     * @param slot 相对前卡的槽位。-1..0 是"前卡正在离场"，0 是前卡，1/2 是后两层。
     * @param widthPx 卡片宽度（px），离场位移按它算。
     * @param xStepPx 层叠横向步长（dp(10)）。
     * @param yStepPx 层叠纵向步长（dp(-12) 的绝对值）。
     * @param leavingRight 前卡往右离场（右滑翻回上一张）。
     */
    fun pose(
        slot: Float,
        widthPx: Float,
        xStepPx: Float,
        yStepPx: Float,
        leavingRight: Boolean = false
    ): EgDeckPose {
        if (slot < 0f) {
            val t = minOf(1f, -slot)
            return EgDeckPose(
                x = -t * widthPx * LEAVE_RATIO,
                y = 0f,
                scale = 1f - 0.09f * t,
                alpha = 1f - 0.78f * t,
                z = 100f
            )
        }
        if (leavingRight) {
            val t = minOf(1f, slot)
            return EgDeckPose(
                x = t * widthPx * LEAVE_RATIO,
                y = 0f,
                scale = 1f - 0.09f * t,
                alpha = 1f - 0.78f * t,
                z = 100f
            )
        }
        if (slot < 1f) {
            val t = slot
            return EgDeckPose(
                x = xStepPx * t,
                y = -yStepPx * t,
                scale = 1f - 0.02f * t,
                alpha = 1f - 0.12f * t,
                z = 100f - 10f * t
            )
        }
        if (slot < 2f) {
            val t = slot - 1f
            return EgDeckPose(
                x = xStepPx + xStepPx * t,
                y = -yStepPx - yStepPx * t,
                scale = 0.98f - 0.02f * t,
                alpha = 0.88f - 0.16f * t,
                z = 90f - 10f * t
            )
        }
        val t = (slot - 2f).coerceIn(0f, 1f)
        return EgDeckPose(
            x = 2 * xStepPx - 2 * xStepPx * t,
            y = -2 * yStepPx + 2 * yStepPx * t,
            scale = 0.96f + 0.04f * t,
            alpha = 0.72f + 0.28f * t,
            z = 80f + 20f * t
        )
    }
}
package com.elegantgeek.egui

/**
 * Dock 的纯几何计算：胶囊多宽、每格多宽、手指落在哪一格、镜片该在哪。
 *
 * 抽出来是因为这里最容易出错，而且全是不带 Android 的浮点运算，可以直接单测：
 * - 格子中心在"边界坐标"的 `i + 0.5`，**按下取格必须 floor 不能 round**，
 *   否则点第一格中心会被吸到第二格；
 * - 胶囊右移居中后，命中判定必须跟着位移走，否则点的位置和看到的格子错开；
 * - 胶囊两侧空白、底部留白都不该被 `coerceIn` 归到首格 / 末格。
 */
class EgDockGeometry(
    /** Dock 的可用宽度（通常是屏幕宽）。 */
    val stageWidth: Float,
    /** 左右安全边距。 */
    val sideMargin: Float = 22f,
    /** 星芒球直径。 */
    val ballDiameter: Float = 62f,
    /** 胶囊与球之间的间隙。 */
    val gap: Float = 12f,
    /** 当前格数（普通导航 3 格，管理条也可能是 3 格）。 */
    val itemCount: Int = 3,
    /** 球隐藏后胶囊是否右移居中（打开卡片时用）。 */
    val centered: Boolean = false
) {

    /** 胶囊宽度：总宽减两侧边距、球、间隙。 */
    val barWidth: Float = (stageWidth - sideMargin * 2 - ballDiameter - gap).coerceAtLeast(0f)

    /** 居中位移量（px）。 */
    val centerShiftPx: Float =
        if (!centered) 0f else ((stageWidth - barWidth) / 2f - sideMargin).coerceAtLeast(0f)

    /** 胶囊左边界。 */
    val barLeft: Float get() = sideMargin + centerShiftPx

    /** 胶囊右边界。 */
    val barRight: Float get() = barLeft + barWidth

    /** 每格宽度。 */
    val itemWidth: Float get() = if (itemCount <= 0) 0f else barWidth / itemCount

    /** 球的左边界。 */
    val ballLeft: Float get() = stageWidth - sideMargin - ballDiameter

    /**
     * 命中测试：横向必须在胶囊内、纵向必须在 [barHeight] 内，否则返回 -1。
     * 返回 -1 表示"这一下不该切页"——点两侧空白或底部留白都应该无反应。
     */
    fun cellAt(x: Float, y: Float, barHeight: Float): Int {
        if (y < 0f || y > barHeight) return -1
        if (x < barLeft || x > barRight) return -1
        return EgMath.cellAt(x, barLeft, itemWidth, itemCount)
    }

    /** 手指坐标 → 镜片位置（0..itemCount-1）。 */
    fun lensFractionAt(x: Float): Float = EgMath.lensFraction(x, barLeft, itemWidth, itemCount)

    /** 手指是否落在星芒球上（[slop] 给一点容错）。 */
    fun hitBall(x: Float, y: Float, ballHeight: Float, slop: Float = 4f): Boolean =
        x >= ballLeft - slop && y <= ballHeight + slop
}
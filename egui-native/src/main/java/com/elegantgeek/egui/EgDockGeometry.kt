package com.elegantgeek.egui

/**
 * Dock 的纯几何计算：胶囊多宽、每格多宽、手指落在哪一格、镜片该在哪。
 *
 * 抽出来是因为这里最容易出错，而且全是不带 Android 的浮点运算，可以直接单测：
 * - 格子中心在"边界坐标"的 `i + 0.5`，**按下取格必须 floor 不能 round**，
 *   否则点第一格中心会被吸到第二格；
 * - 胶囊两侧空白、底部留白都不该被 `coerceIn` 归到首格 / 末格。
 */
class EgDockGeometry(
    /** Dock 的可用宽度（通常是屏幕宽）。 */
    val stageWidth: Float,
    /** 左右安全边距。 */
    val sideMargin: Float = 22f,
    /** 当前格数（普通导航 3 格，管理条也可能是 3 格）。 */
    val itemCount: Int = 3
) {

    /** 胶囊宽度：总宽减两侧边距。 */
    val barWidth: Float = (stageWidth - sideMargin * 2).coerceAtLeast(0f)

    /** 胶囊左边界。 */
    val barLeft: Float get() = sideMargin

    /** 胶囊右边界。 */
    val barRight: Float get() = barLeft + barWidth

    /** 每格宽度。 */
    val itemWidth: Float get() = if (itemCount <= 0) 0f else barWidth / itemCount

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
}

package com.elegantgeek.egui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 星芒玻璃球的按压物理：弹簧积分（EgSpring）与共享按压状态（EgStarPressState）。
 * 这两块是纯 Kotlin，不碰 Android 类，所以能直接在 JVM 单测里跑。
 */
class EgStarPressTest {

    private val frame = 1f / 60f

    // ---------- EgSpring ----------

    @Test
    fun `弹簧会收敛到目标值`() {
        val s = EgSpring(1f, EgDurations.STAR_PRESS_STIFFNESS, EgDurations.STAR_PRESS_DAMPING)
        s.setTarget(EgDurations.STAR_PRESS_SCALE)
        var minValue = 1f
        repeat(240) {
            s.step(frame)
            if (s.value < minValue) minValue = s.value
        }
        assertEquals("按下弹簧最终停在 0.93", 0.93f, s.value, 0.001f)
        assertTrue("欠阻尼弹簧必须冲过目标再回来（回弹），最小值应低于 0.925", minValue < 0.925f)
        assertTrue("收敛后应报告已静止", s.isSettled())
    }

    @Test
    fun `松手弹簧回到 1 且带过冲`() {
        val s = EgSpring(0.93f, EgDurations.STAR_PRESS_STIFFNESS, EgDurations.STAR_PRESS_DAMPING)
        s.setTarget(1f)
        var maxValue = 0.93f
        repeat(240) {
            s.step(frame)
            if (s.value > maxValue) maxValue = s.value
        }
        assertEquals(1f, s.value, 0.001f)
        assertTrue("松手回弹要略微超过 1（过冲）再落回", maxValue > 1.005f)
    }

    @Test
    fun `星芒弹簧接近临界阻尼不过冲`() {
        val s = EgSpring(1f, EgDurations.STAR_GLYPH_STIFFNESS, EgDurations.STAR_GLYPH_DAMPING)
        s.setTarget(EgDurations.STAR_PRESS_GLYPH_SCALE)
        var maxValue = 1f
        repeat(240) {
            s.step(frame)
            if (s.value > maxValue) maxValue = s.value
        }
        assertEquals(1.08f, s.value, 0.001f)
        assertTrue("星芒弹簧阻尼比约 1，不该明显冲过 1.08", maxValue <= 1.0801f)
    }

    @Test
    fun `单帧 dt 被夹在 1 到 32 毫秒`() {
        val big = EgSpring(1f, 300f, 17.5f).apply { setTarget(0.93f); step(10f) }
        val cap = EgSpring(1f, 300f, 17.5f).apply { setTarget(0.93f); step(EgSpring.MAX_DT) }
        assertEquals("掉帧时最多按 32ms 积一步", cap.value, big.value, 1e-6f)
        assertEquals(cap.velocity, big.velocity, 1e-6f)

        val zero = EgSpring(1f, 300f, 17.5f).apply { setTarget(0.93f); step(0f) }
        val min = EgSpring(1f, 300f, 17.5f).apply { setTarget(0.93f); step(EgSpring.MIN_DT) }
        assertEquals(zero.value, min.value, 1e-6f)
    }

    @Test
    fun `snap 之后立刻静止`() {
        val s = EgSpring(1f, 300f, 17.5f)
        s.setTarget(0.8f)
        repeat(3) { s.step(frame) }
        assertFalse(s.isSettled())
        s.snap()
        assertEquals(0.8f, s.value, 0f)
        assertEquals(0f, s.velocity, 0f)
        assertTrue(s.isSettled())
    }

    // ---------- EgStarPressState ----------

    @Test
    fun `初始状态就是静止态`() {
        val st = EgStarPressState()
        assertFalse(st.pressed)
        assertEquals(1f, st.orbScale, 0f)
        assertEquals(1f, st.glyphScale, 0f)
        assertEquals(0f, st.dim, 0f)
        assertEquals(1f, st.pulseScale, 0f)
        assertTrue(st.isSettled)
    }

    @Test
    fun `按下后球缩到 0_93 星涨到 1_08 暗层 16 趴`() {
        val st = EgStarPressState()
        st.setPressed(true)
        var moving = true
        repeat(300) { moving = st.tick(frame) }
        assertFalse("静止后 tick 应报告不再动", moving)
        assertEquals(EgDurations.STAR_PRESS_SCALE, st.orbScale, 0.001f)
        assertEquals(EgDurations.STAR_PRESS_GLYPH_SCALE, st.glyphScale, 0.001f)
        assertEquals(EgDurations.STAR_PRESS_DIM, st.dim, 0.001f)
        assertTrue(st.isSettled)
    }

    @Test
    fun `松手后球回弹超过 1 再落回`() {
        val st = EgStarPressState()
        st.setPressed(true)
        repeat(300) { st.tick(frame) }
        st.setPressed(false)
        var maxOrb = 0.93f
        repeat(300) {
            st.tick(frame)
            if (st.orbScale > maxOrb) maxOrb = st.orbScale
        }
        assertTrue("松手回弹应过冲到 1 以上", maxOrb > 1.005f)
        assertEquals(1f, st.orbScale, 0.001f)
        assertEquals(1f, st.glyphScale, 0.001f)
        assertEquals(0f, st.dim, 0.001f)
    }

    @Test
    fun `松手脉冲让星芒弹一下再衰减回 1`() {
        val st = EgStarPressState()
        st.firePulse()
        assertEquals(1f + EgDurations.STAR_PULSE_SCALE, st.pulseScale, 1e-4f)
        assertFalse("脉冲未衰减完不算静止", st.isSettled)
        repeat(60) { st.tick(frame) }
        assertEquals(0f, st.pulse, 0f)
        assertEquals(1f, st.pulseScale, 0f)
        assertTrue(st.isSettled)
    }

    @Test
    fun `reset 立刻回到静止态`() {
        val st = EgStarPressState()
        st.setPressed(true)
        repeat(4) { st.tick(frame) }
        st.firePulse()
        st.reset()
        assertFalse(st.pressed)
        assertEquals(1f, st.orbScale, 0f)
        assertEquals(1f, st.glyphScale, 0f)
        assertEquals(0f, st.dim, 0f)
        assertEquals(1f, st.pulseScale, 0f)
        assertTrue(st.isSettled)
        assertFalse(st.tick(frame))
    }
}
package com.competra.domain.diary.azimuth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ConstantVelocityKalmanTest {

    @Test
    fun `converges to a constant velocity`() {
        val kalman = ConstantVelocityKalman()
        var last: FilteredPosition? = null
        for (t in 0..60) last = kalman.update(0.0, 3.0 * t, t * 1000L, 5.0)
        val f = last!!
        assertEquals(3.0, f.vy, 0.05)
        assertEquals(0.0, f.vx, 1e-9)
        assertEquals(180.0, f.y, 1.0)
    }

    @Test
    fun `smooths lateral noise`() {
        val kalman = ConstantVelocityKalman()
        var maxLateral = 0.0
        for (t in 0..120) {
            val noise = if (t % 2 == 0) 6.0 else -6.0
            val f = kalman.update(noise, 3.0 * t, t * 1000L, 8.0)
            if (t > 10) maxLateral = maxOf(maxLateral, abs(f.x))
        }
        assertTrue("боковой шум ±6 м должен сглаживаться, было $maxLateral", maxLateral < 3.0)
    }

    @Test
    fun `long gap restarts the filter at the new fix`() {
        val kalman = ConstantVelocityKalman()
        for (t in 0..10) kalman.update(0.0, 3.0 * t, t * 1000L, 5.0)
        val f = kalman.update(500.0, 500.0, 60_000L, 5.0)
        assertEquals(500.0, f.x, 1e-9)
        assertEquals(500.0, f.y, 1e-9)
        assertEquals(0.0, f.vy, 1e-9)
    }
}

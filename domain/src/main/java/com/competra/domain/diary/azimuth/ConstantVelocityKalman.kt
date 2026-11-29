package com.competra.domain.diary.azimuth

import kotlin.math.hypot

/**
 * Состояние фильтра после фикса: сглаженная позиция и скорость в плоских координатах, м и м/с.
 */
data class FilteredPosition(val x: Double, val y: Double, val vx: Double, val vy: Double) {
    /** Скорость, м/с. */
    val speed: Double get() = hypot(vx, vy)
}

/**
 * Фильтр Калмана с моделью «постоянная скорость» в плоских координатах (спека, раздел 5): две
 * независимые оси, состояние оси — позиция и скорость; шум измерения — `точность²`, шум процесса —
 * случайное ускорение [accelNoise]. Разрыв дольше [AzimuthDefaults.KALMAN_RESET_GAP_MS] перезапускает
 * фильтр. Порт — web `src/lib/azimuth.ts`: порядок арифметики одинаковый, чтобы цифры совпадали.
 */
class ConstantVelocityKalman(private val accelNoise: Double = AzimuthDefaults.KALMAN_ACCEL_NOISE_MPS2) {

    private val axisX = Axis()
    private val axisY = Axis()
    private var lastTimestampMs: Long? = null

    /** Сбрасывает фильтр — следующий фикс станет начальным. */
    fun reset() {
        lastTimestampMs = null
    }

    /** Обновляет фильтр фиксом ([x], [y]) с точностью [accuracyM] в момент [timestampMs]. */
    fun update(x: Double, y: Double, timestampMs: Long, accuracyM: Double): FilteredPosition {
        val r = accuracyM * accuracyM
        val last = lastTimestampMs
        val dtMs = if (last == null) -1L else timestampMs - last
        if (last == null || dtMs < 0 || dtMs > AzimuthDefaults.KALMAN_RESET_GAP_MS) {
            axisX.init(x, r)
            axisY.init(y, r)
        } else {
            val dt = dtMs / 1000.0
            if (dt > 0.0) {
                val q = accelNoise * accelNoise
                axisX.predict(dt, q)
                axisY.predict(dt, q)
            }
            axisX.correct(x, r)
            axisY.correct(y, r)
        }
        lastTimestampMs = timestampMs
        return FilteredPosition(axisX.pos, axisY.pos, axisX.vel, axisY.vel)
    }

    /** Одна ось: позиция, скорость и ковариация 2×2 (симметричная). */
    private class Axis {
        var pos = 0.0
        var vel = 0.0
        private var p00 = 0.0
        private var p01 = 0.0
        private var p11 = 0.0

        fun init(z: Double, r: Double) {
            pos = z
            vel = 0.0
            p00 = r
            p01 = 0.0
            p11 = AzimuthDefaults.KALMAN_INITIAL_VELOCITY_VARIANCE
        }

        fun predict(dt: Double, q: Double) {
            val dt2 = dt * dt
            pos += vel * dt
            val n00 = p00 + 2.0 * dt * p01 + dt2 * p11 + q * dt2 * dt2 / 4.0
            val n01 = p01 + dt * p11 + q * dt2 * dt / 2.0
            val n11 = p11 + q * dt2
            p00 = n00
            p01 = n01
            p11 = n11
        }

        fun correct(z: Double, r: Double) {
            val s = p00 + r
            val k0 = p00 / s
            val k1 = p01 / s
            val innovation = z - pos
            pos += k0 * innovation
            vel += k1 * innovation
            val n00 = (1.0 - k0) * p00
            val n01 = (1.0 - k0) * p01
            val n11 = p11 - k1 * p01
            p00 = n00
            p01 = n01
            p11 = n11
        }
    }
}

package com.competra.domain.diary.azimuth

import com.competra.domain.models.diary.azimuth.CoursePoint
import kotlin.math.hypot

/** Построение тестовых дистанций и треков в метрах вокруг точки старта. */
internal object AzimuthTestTracks {

    const val ORIGIN_LAT = 55.75
    const val ORIGIN_LON = 37.60
    const val STARTED_AT_MS = 1_790_000_000_000L

    val frame = LocalFrame(ORIGIN_LAT, ORIGIN_LON)

    /** Точка дистанции по смещению (x — на восток, y — на север) от старта, м. */
    fun point(label: String, x: Double, y: Double) = CoursePoint(label, frame.latitude(y), frame.longitude(x))

    /** Фикс по смещению от старта. */
    fun fix(x: Double, y: Double, tSec: Int, accuracy: Double = 5.0) =
        AzimuthFix(frame.latitude(y), frame.longitude(x), STARTED_AT_MS + tSec * 1000L, accuracy)

    /**
     * Позиции раз в секунду вдоль ломаной [waypoints] со скоростью [speed] м/с; первая позиция — в момент [fromSec].
     * Возвращает пары (секунда, x, y).
     */
    fun walk(
        waypoints: List<Pair<Double, Double>>,
        speed: Double,
        fromSec: Int = 0
    ): List<Triple<Int, Double, Double>> {
        val result = mutableListOf<Triple<Int, Double, Double>>()
        var t = fromSec
        result += Triple(t, waypoints.first().first, waypoints.first().second)
        var carry = 0.0
        for (i in 1 until waypoints.size) {
            val (x0, y0) = waypoints[i - 1]
            val (x1, y1) = waypoints[i]
            val length = hypot(x1 - x0, y1 - y0)
            var along = speed - carry
            while (along <= length) {
                t++
                val k = along / length
                result += Triple(t, x0 + (x1 - x0) * k, y0 + (y1 - y0) * k)
                along += speed
            }
            carry = length - (along - speed)
        }
        return result
    }

    /** Стоять на месте [seconds] секунд, начиная с [fromSec] (не включая). */
    fun stand(x: Double, y: Double, fromSec: Int, seconds: Int) =
        (1..seconds).map { Triple(fromSec + it, x, y) }
}

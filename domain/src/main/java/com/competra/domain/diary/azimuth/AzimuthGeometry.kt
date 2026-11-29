package com.competra.domain.diary.azimuth

import com.competra.domain.models.diary.azimuth.CoursePoint
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot

/** Радиус Земли для плоской проекции, м. */
const val EARTH_RADIUS_M = 6_371_000.0

private const val DEG_TO_RAD = PI / 180.0
private const val RAD_TO_DEG = 180.0 / PI

/** Градусы в радианы — тем же выражением, что и в web-порте (`src/lib/azimuth.ts`), чтобы цифры совпадали. */
fun degToRad(deg: Double): Double = deg * DEG_TO_RAD

/** Радианы в градусы. */
fun radToDeg(rad: Double): Double = rad * RAD_TO_DEG

/** Угол в диапазоне (−180°, 180°]. */
fun normalizeAngleDeg(deg: Double): Double {
    var a = deg % 360.0
    if (a > 180.0) a -= 360.0
    if (a <= -180.0) a += 360.0
    return a
}

/**
 * Плоская проекция вокруг точки ([originLat], [originLon]) — спека, раздел 4.1:
 * `x = (lon − lon₀) · cos(lat₀) · R`, `y = (lat − lat₀) · R` (углы в радианах). Ось x — на восток,
 * y — на север. Для перегонов до нескольких километров погрешность много меньше GPS.
 */
class LocalFrame(val originLat: Double, val originLon: Double) {

    private val cosLat = cos(degToRad(originLat))

    /** Восточная координата точки, м. */
    fun x(lon: Double): Double = degToRad(lon - originLon) * cosLat * EARTH_RADIUS_M

    /** Северная координата точки, м. */
    fun y(lat: Double): Double = degToRad(lat - originLat) * EARTH_RADIUS_M

    /** Широта по северной координате. */
    fun latitude(y: Double): Double = originLat + radToDeg(y / EARTH_RADIUS_M)

    /** Долгота по восточной координате. */
    fun longitude(x: Double): Double = originLon + radToDeg(x / (EARTH_RADIUS_M * cosLat))
}

/** Расстояние между двумя точками в плоской проекции вокруг первой, м. */
fun planarDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val frame = LocalFrame(lat1, lon1)
    return hypot(frame.x(lon2), frame.y(lat2))
}

/**
 * Перегон по прямой A → B в проекции вокруг A (спека, раздел 4.2).
 *
 * @property lengthMeters Длина `|AB|`.
 * @property bearingDeg Направление перегона от севера по часовой, [0°, 360°).
 */
class LegGeometry(fromLat: Double, fromLon: Double, toLat: Double, toLon: Double) {

    private val frame = LocalFrame(fromLat, fromLon)
    private val bx = frame.x(toLon)
    private val by = frame.y(toLat)

    val lengthMeters: Double = hypot(bx, by)

    val bearingDeg: Double = (radToDeg(atan2(bx, by)) + 360.0) % 360.0

    /** Продвижение `s = (AP · AB) / |AB|` — сколько пройдено вдоль линии, м. */
    fun progress(lat: Double, lon: Double): Double {
        if (lengthMeters == 0.0) return 0.0
        return (frame.x(lon) * bx + frame.y(lat) * by) / lengthMeters
    }

    /** Отклонение от линии со знаком, м: `+` — справа по ходу, `−` — слева. */
    fun deviation(lat: Double, lon: Double): Double {
        if (lengthMeters == 0.0) return 0.0
        return (frame.x(lon) * by - frame.y(lat) * bx) / lengthMeters
    }

    companion object {
        /** Перегон между двумя точками дистанции. */
        fun of(from: CoursePoint, to: CoursePoint): LegGeometry =
            LegGeometry(from.latitude, from.longitude, to.latitude, to.longitude)
    }
}

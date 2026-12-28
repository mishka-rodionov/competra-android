package com.competra.domain.diary.azimuth

import com.competra.domain.diary.TrackPoint
import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import com.competra.domain.models.diary.azimuth.CoursePoint
import kotlin.math.abs

/**
 * Точка сглаженного трека.
 *
 * @property index Индекс точки в исходном треке.
 */
data class SmoothedTrackPoint(
    val index: Int,
    val timestampMs: Long,
    val lat: Double,
    val lon: Double
)

/**
 * Точка профиля перегона.
 *
 * @property progressMeters Продвижение `s`.
 * @property deviationMeters Отклонение `d` со знаком (`+` — справа).
 * @property isSearch После пересечения перпендикуляра через КП — поиск КП.
 */
data class LegProfilePoint(
    val trackIndex: Int,
    val timestampMs: Long,
    val progressMeters: Double,
    val deviationMeters: Double,
    val isSearch: Boolean
)

/**
 * Профиль перегона: график `d` от `s` (спека, раздел 7.3).
 *
 * @property fromLat Фактическое начало перегона (КП или место после пропуска).
 */
data class LegProfile(
    val legIndex: Int,
    val lengthMeters: Double,
    val fromLat: Double,
    val fromLon: Double,
    val toLat: Double,
    val toLon: Double,
    val points: List<LegProfilePoint>
)

/** Уровень раскраски трека по отклонению. */
enum class DeviationLevel {
    /** В коридоре: `|d| ≤ W`. */
    INSIDE,

    /** До двух ширин: `W < |d| ≤ 2W`. */
    NEAR,

    /** Дальше двух ширин. */
    FAR,

    /** Поиск КП или вне перегона (у КП, до старта). */
    NONE
}

/** Кусок трека одного уровня; соседние куски делят граничную точку, чтобы линия не рвалась. */
data class DeviationChunk(val level: DeviationLevel, val points: List<TrackPoint>)

/**
 * Пересчёт профиля перегонов и раскраски трека из сохранённого трека (спека, раздел 5): тот же
 * фильтр Калмана, что во время бега, но с постоянной точностью [AzimuthDefaults.ANALYSIS_GPS_ACCURACY_M].
 * Трек режется на перегоны по сохранённым смещениям перегонов ([AzimuthLegResult.startOffsetSeconds]).
 *
 * Порт — web `src/lib/azimuth.ts`; общие тестовые примеры — `domain/src/test/resources/azimuth/fixtures.json`
 * и `competra-web-ts/scripts/azimuth-fixtures.json`: цифры и картинка должны совпадать.
 */
object AzimuthTrackAnalysis {

    /** Сглаживает трек фильтром Калмана в проекции вокруг первой точки. */
    fun smooth(
        track: List<TrackPoint>,
        accuracyM: Double = AzimuthDefaults.ANALYSIS_GPS_ACCURACY_M
    ): List<SmoothedTrackPoint> {
        if (track.isEmpty()) return emptyList()
        val frame = LocalFrame(track.first().lat, track.first().lon)
        val kalman = ConstantVelocityKalman()
        return track.mapIndexed { index, point ->
            val f = kalman.update(frame.x(point.lon), frame.y(point.lat), point.timestampMs, accuracyM)
            SmoothedTrackPoint(index, point.timestampMs, frame.latitude(f.y), frame.longitude(f.x))
        }
    }

    /**
     * Профили перегонов. Перегон без смещений (старые данные) пропускается. Начало перегона — КП
     * дистанции, а после пропущенного КП — сглаженная позиция в момент начала перегона.
     */
    fun profiles(
        points: List<CoursePoint>,
        legs: List<AzimuthLegResult>,
        smoothed: List<SmoothedTrackPoint>,
        workoutStartedAtMs: Long
    ): List<LegProfile> {
        val sorted = legs.sortedBy { it.legIndex }
        return sorted.mapNotNull { leg ->
            val startOffset = leg.startOffsetSeconds ?: return@mapNotNull null
            val endOffset = leg.endOffsetSeconds ?: return@mapNotNull null
            val to = points.getOrNull(leg.legIndex + 1) ?: return@mapNotNull null
            val course = points[leg.legIndex]
            val startMs = workoutStartedAtMs + startOffset * 1000L
            val endMs = workoutStartedAtMs + endOffset * 1000L
            val previousSkipped = sorted.any { it.legIndex == leg.legIndex - 1 && it.isSkipped }
            val origin = if (previousSkipped) positionAt(smoothed, startMs) else null
            val fromLat = origin?.lat ?: course.latitude
            val fromLon = origin?.lon ?: course.longitude
            val geometry = LegGeometry(fromLat, fromLon, to.latitude, to.longitude)
            var search = false
            val profile = smoothed
                .filter { it.timestampMs in startMs..endMs }
                .map { p ->
                    val s = geometry.progress(p.lat, p.lon)
                    if (s >= geometry.lengthMeters) search = true
                    LegProfilePoint(p.index, p.timestampMs, s, geometry.deviation(p.lat, p.lon), search)
                }
            LegProfile(leg.legIndex, geometry.lengthMeters, fromLat, fromLon, to.latitude, to.longitude, profile)
        }
    }

    /** Последняя сглаженная точка не позже [timestampMs] (или первая, если трек начался позже). */
    private fun positionAt(smoothed: List<SmoothedTrackPoint>, timestampMs: Long): SmoothedTrackPoint? =
        smoothed.lastOrNull { it.timestampMs <= timestampMs } ?: smoothed.firstOrNull()

    /** Уровень отклонения точки профиля при полуширине коридора [corridorHalfWidthMeters]. */
    fun levelOf(point: LegProfilePoint, corridorHalfWidthMeters: Int): DeviationLevel {
        if (point.isSearch) return DeviationLevel.NONE
        val absD = abs(point.deviationMeters)
        return when {
            absD <= corridorHalfWidthMeters -> DeviationLevel.INSIDE
            absD <= 2.0 * corridorHalfWidthMeters -> DeviationLevel.NEAR
            else -> DeviationLevel.FAR
        }
    }

    /**
     * Раскраска сглаженного трека по `|d|`: зелёный в коридоре, жёлтый до 2W, красный дальше, серый —
     * поиск КП и вне перегонов (спека, 7.3).
     */
    fun coloring(
        smoothed: List<SmoothedTrackPoint>,
        profiles: List<LegProfile>,
        corridorHalfWidthMeters: Int
    ): List<DeviationChunk> {
        if (smoothed.size < 2) return emptyList()
        val levels = Array(smoothed.size) { DeviationLevel.NONE }
        for (profile in profiles) {
            for (p in profile.points) levels[p.trackIndex] = levelOf(p, corridorHalfWidthMeters)
        }
        val chunks = mutableListOf<DeviationChunk>()
        var current = mutableListOf(smoothed[0].toTrackPoint())
        var level = levels[0]
        for (i in 1 until smoothed.size) {
            val point = smoothed[i].toTrackPoint()
            if (levels[i] != level) {
                current += point
                chunks += DeviationChunk(level, current)
                current = mutableListOf(point)
                level = levels[i]
            } else {
                current += point
            }
        }
        if (current.size > 1) chunks += DeviationChunk(level, current)
        return chunks
    }

    private fun SmoothedTrackPoint.toTrackPoint() = TrackPoint(lat, lon, timestampMs)
}

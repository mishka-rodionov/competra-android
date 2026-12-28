package com.competra.domain.diary.healthconnect

import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.TrackCodec
import com.competra.domain.diary.TrackPoint
import com.competra.domain.diary.fileimport.ImportDefaults
import com.competra.domain.diary.fileimport.ImportedWorkoutBuilder
import com.competra.domain.models.diary.DeviceWorkout
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutLap
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutSourceLink
import com.competra.domain.models.sensors.HeartRateSample

/** Итог сборки одной сессии. */
sealed interface HcBuildResult {
    /** Тренировка собрана. */
    data class Built(val workout: DeviceWorkout) : HcBuildResult

    /** Пропущена: у записи нет длительности (решение 2 раздела 12 — пропускаются только такие). */
    data class Skipped(val sessionId: String) : HcBuildResult
}

/**
 * Тренировка дневника из записей Health Connect (спека `watch-sync.md`, раздел 5.3):
 *
 * - длительность — конец − начало − паузы (сегменты `PAUSE`, обрезанные по сессии, без двойного счёта);
 * - пульс — только записи того же приложения (`dataOrigin`), что и сессия, внутри сессии, не чаще отсчёта в секунду,
 *   вне 25–240 — шум; средний и максимальный — по отсчётам;
 * - маршрут → трек; дистанция — из суммы записей того же источника, иначе по треку; набор — только из записей
 *   источника (`ElevationGainedRecord`): по высотам GPS-точек он сильно завышен (проверка Polar 01.12.2026, спека,
 *   раздел 13.3), поэтому без записи набор пустой;
 * - круги (`laps`): два и больше, темп — по времени в движении круга; средний пульс — по отсчётам круга;
 * - каденс и мощность — только у своих видов спорта (бег / ориентирование и велосипед);
 * - вид спорта и заметка — [HealthConnectMapping].
 */
object HealthConnectWorkoutBuilder {

    /** Названия сессий, которые повторяют вид спорта и в заметку не идут. */
    private val GENERIC_TITLES = setOf(
        "бег", "running", "run", "велосипед", "велоспорт", "cycling", "biking", "ride", "лыжи", "skiing",
        "беговые лыжи", "ходьба", "walking", "walk", "поход", "hiking", "тренировка", "workout",
        "спортивное ориентирование", "ориентирование", "orienteering", "спорт в зале", "силовая тренировка",
        "strength training"
    )

    /** Собрать тренировку из [data]. */
    fun build(data: HcSessionData): HcBuildResult {
        val session = data.session
        val start = session.startMs
        val end = session.endMs
        val elapsed = ((end - start) / 1000L).toInt()
        val paused = pausedSeconds(session.pauses, start, end)
        val duration = elapsed - paused
        if (elapsed <= 0 || duration <= 0) return HcBuildResult.Skipped(session.id)

        val sport = HealthConnectMapping.sportType(session.exerciseType, session.title)
        val samples = heartRate(data.heartRate, session.packageName, start, end)
        val aggregates = HeartRateCodec.aggregates(samples)

        val points = (session.route as? HcRoute.Points)?.points.orEmpty()
            .filter { it.timeMs in start..end && it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
            .sortedBy { it.timeMs }
        val track = points.map { TrackPoint(lat = it.latitude, lon = it.longitude, timestampMs = it.timeMs) }
        val withDistance = sport.hasDistance
        val distance = data.distanceMeters?.takeIf { it > 0 }
            ?: track.takeIf { it.size >= 2 }?.let { ImportedWorkoutBuilder.trackLength(it) }?.takeIf { it > 0 }
        // Только от источника: набор по высотам GPS-точек без барометра завышен в разы.
        val elevation = data.elevationGainMeters?.takeIf { it >= 0 }

        val cadenceSpm = data.stepsCadence?.takeIf { it > 0 && (sport == SportType.RUNNING || sport == SportType.ORIENTEERING) }
        val cadenceRpm = data.cyclingCadence?.takeIf { it > 0 && sport == SportType.CYCLING }
        val power = data.powerWatts?.takeIf { it > 0 && sport == SportType.CYCLING }

        return HcBuildResult.Built(
            DeviceWorkout(
                link = WorkoutSourceLink(WorkoutSource.HEALTH_CONNECT, session.id),
                sourceApp = HealthConnectMapping.appName(session.packageName, data.appLabel),
                sourceAppKey = HealthConnectMapping.appKey(session.packageName),
                sportType = sport,
                sportName = HealthConnectMapping.typeLabel(session.exerciseType),
                startedAt = start,
                durationSeconds = duration,
                elapsedSeconds = elapsed,
                distanceMeters = distance?.takeIf { withDistance }?.let { round(it) },
                elevationGainMeters = elevation?.takeIf { withDistance }?.let { round(it) },
                trackEncoded = track.takeIf { withDistance && it.isNotEmpty() }?.let { TrackCodec.encode(start, it) },
                trackPointsCount = if (withDistance) track.size else 0,
                routeConsentRequired = withDistance && session.route == HcRoute.ConsentRequired,
                heartRateEncoded = aggregates?.let { HeartRateCodec.encode(start, samples) },
                avgHeartRate = aggregates?.avgBpm,
                maxHeartRate = aggregates?.maxBpm,
                cadenceSpm = cadenceSpm?.let { round(it) },
                cadenceRpm = cadenceRpm?.let { round(it) },
                powerWatts = power?.let { round(it) },
                laps = laps(session.laps, session.pauses, start, end, samples),
                notes = notes(session, sport)
            )
        )
    }

    /** Секунды пауз внутри сессии: отрезки обрезаются по сессии и склеиваются, чтобы не считать дважды. */
    internal fun pausedSeconds(pauses: List<HcInterval>, startMs: Long, endMs: Long): Int {
        val clipped = pauses.map { HcInterval(maxOf(it.startMs, startMs), minOf(it.endMs, endMs)) }
            .filter { it.endMs > it.startMs }
            .sortedBy { it.startMs }
        var total = 0L
        var currentStart = Long.MIN_VALUE
        var currentEnd = Long.MIN_VALUE
        for (pause in clipped) {
            if (pause.startMs > currentEnd) {
                if (currentEnd > currentStart) total += currentEnd - currentStart
                currentStart = pause.startMs
                currentEnd = pause.endMs
            } else {
                currentEnd = maxOf(currentEnd, pause.endMs)
            }
        }
        if (currentEnd > currentStart) total += currentEnd - currentStart
        return (total / 1000L).toInt()
    }

    /** Пульс источника сессии внутри неё: не чаще отсчёта в секунду (последний за секунду), без шума. */
    private fun heartRate(
        samples: List<HcHeartRateSample>,
        packageName: String,
        startMs: Long,
        endMs: Long
    ): List<HeartRateSample> {
        val result = ArrayList<HeartRateSample>()
        var lastSecond = Long.MIN_VALUE
        samples.asSequence()
            .filter { it.packageName == packageName && it.timeMs in startMs..endMs && HeartRateCodec.isValidBpm(it.bpm) }
            .sortedBy { it.timeMs }
            .forEach { sample ->
                val second = Math.floorDiv(sample.timeMs - startMs, 1000L)
                val value = HeartRateSample(timestampMs = sample.timeMs, bpm = sample.bpm)
                if (second == lastSecond) result[result.lastIndex] = value else result += value
                lastSecond = second
            }
        return result
    }

    private fun laps(raw: List<HcLap>, pauses: List<HcInterval>, startMs: Long, endMs: Long, heartRate: List<HeartRateSample>): List<WorkoutLap> {
        val sorted = raw.filter { it.endMs > it.startMs }.sortedBy { it.startMs }
        if (sorted.size < ImportDefaults.MIN_LAPS) return emptyList()
        return sorted.mapIndexed { index, lap ->
            val lapStart = maxOf(lap.startMs, startMs)
            val lapEnd = minOf(lap.endMs, endMs).coerceAtLeast(lapStart)
            val moving = ((lapEnd - lapStart) / 1000L).toInt() - pausedSeconds(pauses, lapStart, lapEnd)
            val distance = lap.lengthMeters?.takeIf { it > 0 }
            val bpm = heartRate.filter { it.timestampMs >= lapStart && it.timestampMs < lapEnd }.map { it.bpm }
            WorkoutLap(
                lapIndex = index,
                startOffsetSeconds = Math.floorDiv(lapStart - startMs, 1000L).toInt(),
                endOffsetSeconds = Math.floorDiv(lapEnd - startMs, 1000L).toInt(),
                distanceMeters = distance?.let { round(it) },
                avgHeartRate = if (bpm.isEmpty()) null else round(bpm.sum().toDouble() / bpm.size),
                avgPaceSecPerKm = distance?.takeIf { moving > 0 }?.let { round(moving / (it / 1000.0)) },
                isManual = false
            )
        }
    }

    /**
     * Заметка: название сессии, если оно не повторяет вид спорта; у «Другого» — исходный вид, если названия нет.
     * Заметка сессии у источника — следующей строкой.
     */
    private fun notes(session: HcExerciseSession, sport: SportType): String? {
        val title = session.title?.trim()?.takeIf { it.isNotEmpty() && it.lowercase() !in GENERIC_TITLES }
        val first = title ?: HealthConnectMapping.typeLabel(session.exerciseType).takeIf { sport == SportType.OTHER }
        val extra = session.notes?.trim()?.takeIf { it.isNotEmpty() }
        return listOfNotNull(first, extra).joinToString("\n").takeIf { it.isNotEmpty() }?.take(MAX_NOTES)
    }

    private fun round(value: Double): Int = Math.round(value).toInt()

    /** Длина заметки тренировки на сервере. */
    private const val MAX_NOTES = 1000
}

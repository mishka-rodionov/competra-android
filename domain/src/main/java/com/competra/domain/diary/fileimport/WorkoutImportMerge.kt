package com.competra.domain.diary.fileimport

import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.TrackCodec
import com.competra.domain.models.diary.BikeDetails
import com.competra.domain.models.diary.RunDetails
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.WorkoutWithDetails
import kotlin.math.abs

/**
 * Дубли импортированной тренировки и сборка записи дневника из черновика (спека, раздел 6.4).
 *
 * **Дубль** — выполненная тренировка того же вида спорта с началом в пределах ±3 минут и длительностью ±10 %.
 * Для тренировки-старта ([WorkoutSource.COMPETITION]) — пересечение по времени с окном «старт − 30 мин … финиш
 * + 30 мин», как серверное правило раздела 5.2: часы включают в стартовом коридоре, а выключают после финиша. Часы
 * часто пишут ориентирование бегом, поэтому старт находится и для бега. Порт в веб — `src/lib/workoutImport.ts`.
 */
object WorkoutImportDuplicates {

    /** Ближайший по началу дубль среди [existing] для черновика с выбранным видом спорта [sport]; `null` — дубля нет. */
    fun find(imported: ImportedWorkout, sport: SportType, existing: Iterable<Workout>): Workout? =
        existing
            .filter { isDuplicate(imported, sport, it) }
            .minByOrNull { abs((it.startedAt ?: 0L) - imported.startedAt) }

    /** [candidate] — дубль черновика [imported] с видом спорта [sport]. */
    fun isDuplicate(imported: ImportedWorkout, sport: SportType, candidate: Workout): Boolean {
        if (candidate.isDeleted || candidate.status != WorkoutStatus.COMPLETED) return false
        val start = candidate.startedAt ?: return false
        if (candidate.source == WorkoutSource.COMPETITION) {
            if (sport != SportType.ORIENTEERING && sport != SportType.RUNNING) return false
            val windowStart = start - ImportDefaults.RACE_WINDOW_MS
            val windowEnd = start + (candidate.durationSeconds ?: 0) * 1000L + ImportDefaults.RACE_WINDOW_MS
            val importedEnd = imported.startedAt + maxOf(imported.elapsedSeconds, imported.durationSeconds) * 1000L
            return imported.startedAt <= windowEnd && importedEnd >= windowStart
        }
        if (candidate.sportType != sport) return false
        if (abs(start - imported.startedAt) > ImportDefaults.DUPLICATE_START_TOLERANCE_MS) return false
        val duration = candidate.durationSeconds?.takeIf { it > 0 } ?: return false
        return abs(imported.durationSeconds - duration) <= duration * ImportDefaults.DUPLICATE_DURATION_TOLERANCE
    }
}

/**
 * Новая тренировка дневника из черновика: `source = FILE`, выполнена. У «Силы / ОФП» трека, дистанции и набора нет
 * (как при ручном вводе), пульс остаётся.
 */
fun ImportedWorkout.toNewWorkout(
    sport: SportType,
    rpe: Int?,
    plannedSessionId: Long?,
    workoutType: WorkoutType?
): WorkoutWithDetails {
    val withDistance = sport.hasDistance
    return WorkoutWithDetails(
        workout = Workout(
            sportType = sport,
            status = WorkoutStatus.COMPLETED,
            startedAt = startedAt,
            durationSeconds = durationSeconds,
            distanceMeters = distanceMeters.takeIf { withDistance },
            elevationGainMeters = elevationGainMeters.takeIf { withDistance },
            trackEncoded = trackEncoded.takeIf { withDistance },
            hrEncoded = heartRateEncoded,
            avgHeartRate = avgHeartRate,
            maxHeartRate = maxHeartRate,
            plannedSessionId = plannedSessionId,
            workoutType = workoutType,
            rpe = rpe?.takeIf { it in 1..10 },
            source = WorkoutSource.FILE
        ),
        runDetails = cadenceFor(SportType.RUNNING)?.takeIf { sport == SportType.RUNNING }?.let { RunDetails(workoutId = 0, cadenceSpm = it) },
        bikeDetails = if (sport == SportType.CYCLING && (avgCadence != null || avgPowerWatts != null)) {
            BikeDetails(workoutId = 0, cadenceRpm = avgCadence, powerWatts = avgPowerWatts)
        } else {
            null
        },
        laps = laps
    )
}

/**
 * «Заменить трек и пульс из файла»: в дубль [existing] переносится всё измеренное — трек, пульс, круги, каденс и
 * мощность, длительность, дистанция и набор. RPE, заметка, тип и привязка к плану сохраняются; если их не было —
 * берутся [rpe], [plannedSessionId] и [workoutTypeFromPlan] с экрана проверки. У тренировки-старта время начала,
 * длительность, дистанция и набор остаются от результатов соревнования (ими управляет сервер), а трек и пульс
 * пересчитываются от её начала — точки до старта по чипу получают отрицательное смещение. Источник становится
 * [WorkoutSource.FILE], у тренировки-старта остаётся [WorkoutSource.COMPETITION].
 */
fun ImportedWorkout.replaceInto(
    existing: WorkoutWithDetails,
    rpe: Int?,
    plannedSessionId: Long?,
    workoutTypeFromPlan: WorkoutType?
): WorkoutWithDetails {
    val old = existing.workout
    val isRace = old.source == WorkoutSource.COMPETITION
    val start = if (isRace) old.startedAt ?: startedAt else startedAt
    val shiftSeconds = Math.floorDiv(startedAt - start, 1000L).toInt()
    val withDistance = old.sportType.hasDistance
    val track = trackEncoded?.takeIf { withDistance }?.let { TrackCodec.encode(start, TrackCodec.decode(startedAt, it)) }
    val heartRate = heartRateEncoded?.let { HeartRateCodec.encode(start, HeartRateCodec.decode(startedAt, it)) }
    val updated = old.copy(
        startedAt = start,
        durationSeconds = if (isRace) old.durationSeconds ?: durationSeconds else durationSeconds,
        distanceMeters = if (!withDistance) old.distanceMeters else if (isRace) old.distanceMeters ?: distanceMeters else distanceMeters ?: old.distanceMeters,
        elevationGainMeters = if (!withDistance) old.elevationGainMeters else if (isRace) old.elevationGainMeters ?: elevationGainMeters else elevationGainMeters ?: old.elevationGainMeters,
        trackEncoded = track ?: old.trackEncoded,
        hrEncoded = heartRate ?: old.hrEncoded,
        avgHeartRate = if (heartRate != null) avgHeartRate else old.avgHeartRate,
        maxHeartRate = if (heartRate != null) maxHeartRate else old.maxHeartRate,
        rpe = old.rpe ?: rpe?.takeIf { it in 1..10 },
        plannedSessionId = old.plannedSessionId ?: plannedSessionId,
        workoutType = old.workoutType ?: workoutTypeFromPlan,
        source = if (isRace) WorkoutSource.COMPETITION else WorkoutSource.FILE
    )
    val cadence = cadenceFor(old.sportType)
    return existing.copy(
        workout = updated,
        runDetails = if (old.sportType == SportType.RUNNING && cadence != null) {
            RunDetails(workoutId = old.id, cadenceSpm = cadence)
        } else {
            existing.runDetails
        },
        bikeDetails = if (old.sportType == SportType.CYCLING && (cadence != null || avgPowerWatts != null)) {
            BikeDetails(
                workoutId = old.id,
                cadenceRpm = cadence ?: existing.bikeDetails?.cadenceRpm,
                powerWatts = avgPowerWatts ?: existing.bikeDetails?.powerWatts
            )
        } else {
            existing.bikeDetails
        },
        laps = if (laps.isEmpty()) existing.laps else laps.map {
            it.copy(startOffsetSeconds = it.startOffsetSeconds + shiftSeconds, endOffsetSeconds = it.endOffsetSeconds + shiftSeconds)
        }
    )
}

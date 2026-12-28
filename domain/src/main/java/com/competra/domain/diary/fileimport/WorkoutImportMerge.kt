package com.competra.domain.diary.fileimport

import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.TrackCodec
import com.competra.domain.models.diary.BikeDetails
import com.competra.domain.models.diary.DeviceWorkout
import com.competra.domain.models.diary.RunDetails
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.WorkoutLap
import com.competra.domain.models.diary.WorkoutSourceLink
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
    fun isDuplicate(imported: ImportedWorkout, sport: SportType, candidate: Workout): Boolean =
        isDuplicate(imported.startedAt, imported.durationSeconds, imported.elapsedSeconds, sport, candidate)

    /**
     * Общее правило дублей файлов (4а) и часов (`watch-sync.md`, раздел 6) по началу [startedAt], длительности без
     * пауз [durationSeconds] и полному времени [elapsedSeconds]. [sameSport] — какие виды считать одним: у файла —
     * только выбранный, у часов бег и ориентирование взаимозаменяемы (часы часто пишут ориентирование бегом).
     */
    fun isDuplicate(
        startedAt: Long,
        durationSeconds: Int,
        elapsedSeconds: Int,
        sport: SportType,
        candidate: Workout,
        sameSport: (SportType, SportType) -> Boolean = { a, b -> a == b }
    ): Boolean {
        if (candidate.isDeleted || candidate.status != WorkoutStatus.COMPLETED) return false
        val start = candidate.startedAt ?: return false
        if (candidate.source == WorkoutSource.COMPETITION) {
            if (sport != SportType.ORIENTEERING && sport != SportType.RUNNING) return false
            val windowStart = start - ImportDefaults.RACE_WINDOW_MS
            val windowEnd = start + (candidate.durationSeconds ?: 0) * 1000L + ImportDefaults.RACE_WINDOW_MS
            val importedEnd = startedAt + maxOf(elapsedSeconds, durationSeconds) * 1000L
            return startedAt <= windowEnd && importedEnd >= windowStart
        }
        if (!sameSport(candidate.sportType, sport)) return false
        if (abs(start - startedAt) > ImportDefaults.DUPLICATE_START_TOLERANCE_MS) return false
        val duration = candidate.durationSeconds?.takeIf { it > 0 } ?: return false
        return abs(durationSeconds - duration) <= duration * ImportDefaults.DUPLICATE_DURATION_TOLERANCE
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
        runDetails = cadenceFor(
            SportType.RUNNING
        )?.takeIf { sport == SportType.RUNNING }?.let { RunDetails(workoutId = 0, cadenceSpm = it) },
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
    val track = trackEncoded?.takeIf { withDistance }?.let { TrackCodec.encode(
        start,
        TrackCodec.decode(startedAt, it)
    ) }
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
            it.copy(
                startOffsetSeconds = it.startOffsetSeconds + shiftSeconds,
                endOffsetSeconds = it.endOffsetSeconds + shiftSeconds
            )
        }
    )
}

// ====== Тренировки с часов (спека `watch-sync.md`, раздел 6) ======

/** Что делать с тренировкой с часов, пришедшей в дневник (`watch-sync.md`, раздел 6). */
sealed interface DeviceMergeDecision {
    /** Та же запись уже в дневнике (связь `(source, externalId)`) — обновить данные источника. */
    data class UpdateLinked(val existing: WorkoutWithDetails) : DeviceMergeDecision

    /** Тренировку с этой записью спортсмен удалил — не импортировать снова (надгробие). */
    data object Dismissed : DeviceMergeDecision

    /**
     * Дубль введённой вручную тренировки или тренировки-старта (или записанной до источников) — дописать недостающее:
     * трек, пульс, круги, дистанцию; RPE, заметку, привязку и результат старта оставить.
     */
    data class AutoFill(val existing: WorkoutWithDetails) : DeviceMergeDecision

    /** Дубль тренировки телефона — сами не объединяем, спрашиваем в карточке (решение 3 раздела 12). */
    data class AskUser(val existing: WorkoutWithDetails) : DeviceMergeDecision

    /**
     * Та же тренировка из другого канала (файл, другая запись Health Connect, облако) — оставить одну: добавить связь,
     * а данные заменить, только если [replaceData] (с часов пришло больше точек; облако производителя не заменяется).
     */
    data class OtherChannel(val existing: WorkoutWithDetails, val replaceData: Boolean) : DeviceMergeDecision

    /** Дубля нет — новая тренировка. */
    data object CreateNew : DeviceMergeDecision
}

/**
 * Правило дублей и порядок объединения тренировок с часов (`watch-sync.md`, раздел 6). Общее для каналов: Health
 * Connect на телефоне, позже облака — на сервере (порт).
 */
object DeviceWorkoutMerge {

    /** Бег и ориентирование — один вид для дублей: часы записывают ориентирование бегом. */
    private fun sameSport(a: SportType, b: SportType): Boolean =
        a == b || (a == SportType.RUNNING || a == SportType.ORIENTEERING) && (b == SportType.RUNNING || b == SportType.ORIENTEERING)

    /**
     * Решение для [device] среди тренировок дневника [existing] (включая мягко удалённые) и записей, которые спортсмен
     * удалил раньше ([dismissed] — надгробия, пережившие удаление тренировки из Room).
     */
    fun decide(
        device: DeviceWorkout,
        existing: List<WorkoutWithDetails>,
        dismissed: Set<WorkoutSourceLink>
    ): DeviceMergeDecision {
        if (device.link in dismissed) return DeviceMergeDecision.Dismissed
        existing.firstOrNull { device.link in it.sourceLinks }?.let { linked ->
            return if (linked.workout.isDeleted) DeviceMergeDecision.Dismissed else DeviceMergeDecision.UpdateLinked(
                linked
            )
        }
        val duplicate = existing
            .filter {
                WorkoutImportDuplicates.isDuplicate(
                    device.startedAt, device.durationSeconds, device.elapsedSeconds, device.sportType, it.workout, ::sameSport
                )
            }
            .minByOrNull { abs((it.workout.startedAt ?: 0L) - device.startedAt) }
            ?: return DeviceMergeDecision.CreateNew
        return when (duplicate.workout.source) {
            WorkoutSource.APP -> DeviceMergeDecision.AskUser(duplicate)
            null, WorkoutSource.MANUAL, WorkoutSource.COMPETITION -> DeviceMergeDecision.AutoFill(duplicate)
            WorkoutSource.FILE, WorkoutSource.HEALTH_CONNECT ->
                DeviceMergeDecision.OtherChannel(
                    duplicate,
                    replaceData = device.measuredPoints() > duplicate.measuredPoints()
                )
            WorkoutSource.POLAR -> DeviceMergeDecision.OtherChannel(duplicate, replaceData = false)
        }
    }

    /** По умолчанию в «Объединить» берётся трек, где больше точек. */
    fun deviceTrackHasMorePoints(device: DeviceWorkout, existing: WorkoutWithDetails): Boolean =
        device.trackPointsCount > existing.trackPointsCount()

    /** По умолчанию в «Объединить» берётся пульс, где больше отсчётов. */
    fun deviceHeartRateHasMoreSamples(device: DeviceWorkout, existing: WorkoutWithDetails): Boolean =
        device.heartRateSamplesCount() > existing.heartRateSamplesCount()
}

private fun WorkoutWithDetails.trackPointsCount(): Int =
    workout.trackEncoded?.let { TrackCodec.decode(workout.startedAt ?: 0L, it).size } ?: 0

private fun WorkoutWithDetails.heartRateSamplesCount(): Int =
    workout.hrEncoded?.let { HeartRateCodec.decode(workout.startedAt ?: 0L, it).size } ?: 0

private fun DeviceWorkout.heartRateSamplesCount(): Int = heartRateEncoded?.let { HeartRateCodec.decode(startedAt, it).size } ?: 0

/** Сколько измерений у тренировки — точки трека и отсчёты пульса: «пришло больше точек». */
private fun WorkoutWithDetails.measuredPoints(): Int = trackPointsCount() + heartRateSamplesCount()

private fun DeviceWorkout.measuredPoints(): Int = trackPointsCount + heartRateSamplesCount()

private fun DeviceWorkout.runDetailsFor(sport: SportType, workoutId: Long): RunDetails? =
    cadenceSpm?.takeIf { sport == SportType.RUNNING || sport == SportType.ORIENTEERING }?.let { RunDetails(
        workoutId = workoutId,
        cadenceSpm = it
    ) }

private fun DeviceWorkout.bikeDetailsFor(sport: SportType, workoutId: Long): BikeDetails? =
    if (sport == SportType.CYCLING && (cadenceRpm != null || powerWatts != null)) {
        BikeDetails(workoutId = workoutId, cadenceRpm = cadenceRpm, powerWatts = powerWatts)
    } else {
        null
    }

/** Новая тренировка дневника с часов: выполнена, `source = HEALTH_CONNECT`, связь с записью источника. */
fun DeviceWorkout.toNewWorkout(): WorkoutWithDetails = WorkoutWithDetails(
    workout = Workout(
        sportType = sportType,
        status = WorkoutStatus.COMPLETED,
        startedAt = startedAt,
        durationSeconds = durationSeconds,
        distanceMeters = distanceMeters,
        elevationGainMeters = elevationGainMeters,
        notes = notes,
        trackEncoded = trackEncoded,
        hrEncoded = heartRateEncoded,
        avgHeartRate = avgHeartRate,
        maxHeartRate = maxHeartRate,
        source = link.source,
        externalId = link.externalId,
        sourceApp = sourceApp
    ),
    runDetails = runDetailsFor(sportType, 0),
    bikeDetails = bikeDetailsFor(sportType, 0),
    laps = laps,
    sourceLinks = listOf(link)
)

/**
 * Измерения с часов, приведённые к началу тренировки [start] (у тренировки-старта начало — по чипу, точки часов до
 * него получают отрицательное смещение, абсолютное время не меняется).
 */
private class ShiftedMeasurements(device: DeviceWorkout, start: Long, withDistance: Boolean) {
    private val shiftSeconds = Math.floorDiv(device.startedAt - start, 1000L).toInt()
    val track: String? = device.trackEncoded?.takeIf { withDistance }
        ?.let { TrackCodec.encode(start, TrackCodec.decode(device.startedAt, it)) }
    val heartRate: String? = device.heartRateEncoded?.let { HeartRateCodec.encode(
        start,
        HeartRateCodec.decode(device.startedAt, it)
    ) }
    val laps: List<WorkoutLap> = device.laps.map {
        it.copy(
            startOffsetSeconds = it.startOffsetSeconds + shiftSeconds,
            endOffsetSeconds = it.endOffsetSeconds + shiftSeconds
        )
    }
}

private fun WorkoutWithDetails.withLink(link: WorkoutSourceLink): List<WorkoutSourceLink> =
    if (link in sourceLinks) sourceLinks else sourceLinks + link

/**
 * Обновление по той же записи источника (`watch-sync.md`, раздел 3): меняются только данные источника — время,
 * длительность, дистанция, набор, трек, пульс, круги, каденс и мощность. RPE, тип, заметка, вид спорта и привязка к
 * плану не трогаются. У тренировки, куда часы были дописаны (телефон, ручная, файл, старт), данные часов только
 * дополняют недостающее — выбор спортсмена при «Объединить» не перетирается. Маршрут, который на этот раз не
 * прочитался (нужно согласие), не стирает прежний трек.
 */
fun DeviceWorkout.updateLinked(existing: WorkoutWithDetails): WorkoutWithDetails {
    if (existing.workout.source != link.source) return fillInto(existing)
    val old = existing.workout
    val withDistance = old.sportType.hasDistance
    val updated = old.copy(
        startedAt = startedAt,
        durationSeconds = durationSeconds,
        distanceMeters = if (withDistance) distanceMeters ?: old.distanceMeters else old.distanceMeters,
        // Набор — как его даёт источник: нет записи — пусто (так сбрасывается и набор, посчитанный раньше по высотам GPS).
        elevationGainMeters = if (withDistance) elevationGainMeters else old.elevationGainMeters,
        trackEncoded = if (withDistance) trackEncoded ?: old.trackEncoded?.let { TrackCodec.encode(startedAt, TrackCodec.decode(old.startedAt ?: startedAt, it)) } else old.trackEncoded,
        hrEncoded = heartRateEncoded ?: old.hrEncoded?.let { HeartRateCodec.encode(startedAt, HeartRateCodec.decode(old.startedAt ?: startedAt, it)) },
        avgHeartRate = if (heartRateEncoded != null) avgHeartRate else old.avgHeartRate,
        maxHeartRate = if (heartRateEncoded != null) maxHeartRate else old.maxHeartRate,
        sourceApp = sourceApp ?: old.sourceApp
    )
    return existing.copy(
        workout = updated,
        runDetails = runDetailsFor(old.sportType, old.id) ?: existing.runDetails,
        bikeDetails = bikeDetailsFor(old.sportType, old.id) ?: existing.bikeDetails,
        laps = laps.ifEmpty { existing.laps },
        sourceLinks = existing.withLink(link)
    )
}

/**
 * Дописать часы в дубль (`watch-sync.md`, раздел 6): недостающие трек, пульс, круги, дистанция, набор, каденс и
 * мощность. RPE, заметка, тип, привязка к плану, время и результат старта остаются. Введённая вручную (или записанная
 * до источников) тренировка становится тренировкой с часов (`HEALTH_CONNECT`), тренировка-старт остаётся
 * `COMPETITION`, остальные — своим источником. Связь с записью добавляется.
 */
fun DeviceWorkout.fillInto(existing: WorkoutWithDetails): WorkoutWithDetails {
    val old = existing.workout
    val start = old.startedAt ?: startedAt
    val withDistance = old.sportType.hasDistance
    val shifted = ShiftedMeasurements(this, start, withDistance)
    val takeHeartRate = old.hrEncoded == null && shifted.heartRate != null
    val source = when (old.source) {
        null, WorkoutSource.MANUAL -> link.source
        else -> old.source
    }
    val updated = old.copy(
        startedAt = start,
        durationSeconds = old.durationSeconds ?: durationSeconds,
        distanceMeters = if (withDistance) old.distanceMeters ?: distanceMeters else old.distanceMeters,
        elevationGainMeters = if (withDistance) old.elevationGainMeters ?: elevationGainMeters else old.elevationGainMeters,
        trackEncoded = old.trackEncoded ?: shifted.track,
        hrEncoded = if (takeHeartRate) shifted.heartRate else old.hrEncoded,
        avgHeartRate = if (takeHeartRate) avgHeartRate else old.avgHeartRate,
        maxHeartRate = if (takeHeartRate) maxHeartRate else old.maxHeartRate,
        source = source,
        externalId = if (source == link.source && old.externalId == null) link.externalId else old.externalId,
        sourceApp = old.sourceApp ?: sourceApp
    )
    return existing.copy(
        workout = updated,
        runDetails = existing.runDetails ?: runDetailsFor(old.sportType, old.id),
        bikeDetails = existing.bikeDetails ?: bikeDetailsFor(old.sportType, old.id),
        laps = existing.laps.ifEmpty { shifted.laps },
        sourceLinks = existing.withLink(link)
    )
}

/**
 * Та же тренировка из другого канала (`watch-sync.md`, раздел 6): связь добавляется; при [replaceData] (с часов больше
 * точек) измерения заменяются данными часов — как «Заменить трек и пульс из файла», но источник остаётся прежним.
 */
fun DeviceWorkout.mergeFromOtherChannel(existing: WorkoutWithDetails, replaceData: Boolean): WorkoutWithDetails {
    if (!replaceData) return existing.copy(
        workout = existing.workout.copy(sourceApp = existing.workout.sourceApp ?: sourceApp),
        sourceLinks = existing.withLink(link)
    )
    return mergeConfirmed(existing, takeDeviceTrack = hasTrack, takeDeviceHeartRate = hasHeartRate)
}

/**
 * «Объединить» в карточке тренировки телефона (`watch-sync.md`, раздел 6): трек и пульс — откуда выбрал спортсмен
 * ([takeDeviceTrack], [takeDeviceHeartRate]; по умолчанию — где больше точек, [DeviceWorkoutMerge]). С треком часов
 * приходят и их дистанция, набор и время; круги, каденс и мощность — с часов, если своих нет. RPE, заметка, тип,
 * привязка к плану и источник остаются, связь с записью добавляется.
 */
fun DeviceWorkout.mergeConfirmed(
    existing: WorkoutWithDetails,
    takeDeviceTrack: Boolean,
    takeDeviceHeartRate: Boolean
): WorkoutWithDetails {
    val old = existing.workout
    val isRace = old.source == WorkoutSource.COMPETITION
    val withDistance = old.sportType.hasDistance
    val useTrack = takeDeviceTrack && withDistance && trackEncoded != null
    val useHeartRate = takeDeviceHeartRate && heartRateEncoded != null
    // Начало тренировки — от часов, если с часов берётся трек (кроме старта: его время — по чипу).
    val start = if (useTrack && !isRace) startedAt else old.startedAt ?: startedAt
    val shifted = ShiftedMeasurements(this, start, withDistance)
    val oldStart = old.startedAt ?: start
    val keptTrack = old.trackEncoded?.let { TrackCodec.encode(start, TrackCodec.decode(oldStart, it)) }
    val keptHeartRate = old.hrEncoded?.let { HeartRateCodec.encode(start, HeartRateCodec.decode(oldStart, it)) }
    val updated = old.copy(
        startedAt = start,
        durationSeconds = if (useTrack && !isRace) durationSeconds else old.durationSeconds ?: durationSeconds,
        distanceMeters = if (useTrack && !isRace) distanceMeters ?: old.distanceMeters else old.distanceMeters ?: distanceMeters.takeIf { withDistance },
        elevationGainMeters = if (useTrack && !isRace) elevationGainMeters ?: old.elevationGainMeters else old.elevationGainMeters ?: elevationGainMeters.takeIf { withDistance },
        trackEncoded = if (useTrack) shifted.track else keptTrack,
        hrEncoded = if (useHeartRate) shifted.heartRate else keptHeartRate,
        avgHeartRate = if (useHeartRate) avgHeartRate else old.avgHeartRate,
        maxHeartRate = if (useHeartRate) maxHeartRate else old.maxHeartRate,
        sourceApp = old.sourceApp ?: sourceApp
    )
    val lapShift = Math.floorDiv(oldStart - start, 1000L).toInt()
    return existing.copy(
        workout = updated,
        runDetails = existing.runDetails ?: runDetailsFor(old.sportType, old.id),
        bikeDetails = existing.bikeDetails ?: bikeDetailsFor(old.sportType, old.id),
        laps = if (existing.laps.isEmpty()) shifted.laps else existing.laps.map {
            it.copy(
                startOffsetSeconds = it.startOffsetSeconds + lapShift,
                endOffsetSeconds = it.endOffsetSeconds + lapShift
            )
        },
        sourceLinks = existing.withLink(link)
    )
}

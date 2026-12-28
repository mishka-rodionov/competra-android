package com.competra.remote.response.mappers

import com.competra.domain.diary.zones.manualZonesOf
import com.competra.domain.models.diary.SkipReason
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutSourceLink
import com.competra.domain.models.diary.RacePriority
import com.competra.domain.models.diary.RaceResult
import com.competra.remote.response.diary.RaceResultResponse
import com.competra.domain.models.diary.BikeDetails
import com.competra.domain.models.diary.RunDetails
import com.competra.domain.models.diary.SkiDetails
import com.competra.domain.models.diary.SkiStyle
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.TargetIntensity
import com.competra.remote.response.diary.PlannedSessionResponse
import java.time.LocalDate
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import com.competra.domain.models.diary.azimuth.AzimuthMode
import com.competra.domain.models.diary.azimuth.CoursePoint
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.models.diary.azimuth.TrainingCourseSource
import com.competra.domain.models.orienteering.DistanceMap
import com.competra.remote.request.diary.AzimuthLegResultDto
import com.competra.remote.request.diary.WorkoutLapDto
import com.competra.domain.models.diary.WorkoutLap
import com.competra.remote.response.diary.TrainingCourseResponse
import com.competra.remote.response.diary.WorkoutResponse

/**
 * Преобразует ответ сервера в доменную модель. Локальный [Workout.id] здесь не заполняется —
 * его сохраняет вызывающая сторона (см. [WorkoutSyncOrchestrator] zip с исходной локальной записью).
 *
 * `null` — тренировка с видом спорта или статусом, которых эта версия приложения не знает (их добавили
 * на сервере или в вебе позже): такая тренировка пропускается, а не роняет синк.
 */
fun WorkoutResponse.toDomain(): WorkoutWithDetails? {
    val sport = SportType.fromName(sportType) ?: return null
    val workoutStatus = WorkoutStatus.entries.firstOrNull { it.name == status } ?: return null
    return toDomain(sport, workoutStatus)
}

private fun WorkoutResponse.toDomain(sport: SportType, workoutStatus: WorkoutStatus): WorkoutWithDetails = WorkoutWithDetails(
    workout = Workout(
        remoteId = id,
        sportType = sport,
        status = workoutStatus,
        scheduledDate = scheduledDate,
        startedAt = startedAt,
        durationSeconds = durationSeconds,
        distanceMeters = distanceMeters,
        elevationGainMeters = elevationGainMeters,
        notes = notes,
        trackEncoded = trackEncoded,
        hrEncoded = heartRateEncoded,
        avgHeartRate = avgHeartRate,
        maxHeartRate = maxHeartRate,
        trainingKind = trainingKind?.let { runCatching { TrainingKind.valueOf(it) }.getOrNull() } ?: TrainingKind.REGULAR,
        azimuthMode = azimuthMode?.let { runCatching { AzimuthMode.valueOf(it) }.getOrNull() },
        corridorHalfWidthMeters = corridorHalfWidthMeters,
        medianGpsAccuracyMeters = medianGpsAccuracyMeters,
        workoutType = WorkoutType.fromName(workoutType),
        rpe = rpe?.takeIf { it in 1..10 },
        source = WorkoutSource.fromName(source),
        externalId = externalId,
        sourceCompetitionId = sourceCompetitionId,
        sourceApp = sourceApp,
        manualZoneSeconds = manualZonesOf(manualZoneSeconds),
        isSynced = true,
        isDeleted = isDeleted,
        serverUpdatedAt = updatedAt.takeIf { it > 0L }
    ),
    runDetails = runDetails?.let { RunDetails(workoutId = 0, cadenceSpm = it.cadenceSpm) },
    bikeDetails = bikeDetails?.let { BikeDetails(
        workoutId = 0,
        cadenceRpm = it.cadenceRpm,
        powerWatts = it.powerWatts
    ) },
    skiDetails = skiDetails?.let { details ->
        SkiStyle.entries.firstOrNull { it.name == details.style }?.let { SkiDetails(workoutId = 0, style = it) }
    },
    azimuthLegs = azimuthLegs.orEmpty().sortedBy { it.legIndex }.map { it.toDomain() },
    laps = laps.orEmpty().sortedBy { it.lapIndex }.map { it.toDomain() },
    // Связи с незнакомым источником пропускаются.
    sourceLinks = sourceLinks.orEmpty().mapNotNull { link ->
        WorkoutSource.fromName(link.source)?.let { WorkoutSourceLink(source = it, externalId = link.externalId) }
    },
    // Локальные trainingCourseId и plannedSessionId по серверным проставляет синк.
    trainingCourseRemoteId = trainingCourseId,
    plannedSessionRemoteId = plannedSessionId
)

fun WorkoutLapDto.toDomain(): WorkoutLap = WorkoutLap(
    lapIndex = lapIndex,
    stepIndex = stepIndex,
    startOffsetSeconds = startOffsetSeconds,
    endOffsetSeconds = endOffsetSeconds,
    distanceMeters = distanceMeters,
    avgHeartRate = avgHeartRate,
    avgPaceSecPerKm = avgPaceSecPerKm,
    targetShare = targetShare?.coerceIn(0, 100),
    isManual = isManual
)

fun AzimuthLegResultDto.toDomain(): AzimuthLegResult = AzimuthLegResult(
    legIndex = legIndex,
    fromLabel = fromLabel,
    toLabel = toLabel,
    lengthMeters = lengthMeters,
    durationSeconds = durationSeconds,
    maxDeviationMeters = maxDeviationMeters,
    meanDeviationMeters = meanDeviationMeters,
    rmsDeviationMeters = rmsDeviationMeters,
    finishMissMeters = finishMissMeters,
    angularErrorDeg = angularErrorDeg,
    outOfCorridorSeconds = outOfCorridorSeconds,
    searchSeconds = searchSeconds,
    isSkipped = isSkipped,
    hasPoorGps = hasPoorGps,
    startOffsetSeconds = startOffsetSeconds,
    endOffsetSeconds = endOffsetSeconds
)

/** Дистанция с сервера; локальный id и путь к растру карты проставляет вызывающая сторона. */
fun TrainingCourseResponse.toDomain(): TrainingCourse = TrainingCourse(
    remoteId = id,
    name = name,
    points = points.orEmpty().map { CoursePoint(it.label, it.latitude, it.longitude) },
    map = DistanceMap.fromFields(
        mapUrl,
        mapTopLeftLat,
        mapTopLeftLng,
        mapTopRightLat,
        mapTopRightLng,
        mapBottomRightLat,
        mapBottomRightLng
    ),
    source = source?.let { runCatching { TrainingCourseSource.valueOf(it) }.getOrNull() } ?: TrainingCourseSource.MANUAL,
    sourceDistanceRemoteId = sourceDistanceId,
    isSynced = true,
    isDeleted = isDeleted,
    serverUpdatedAt = updatedAt.takeIf { it > 0L }
)

/**
 * Плановая с сервера; локальные id плановой и дистанции проставляет синк (серверный id дистанции — в
 * [PlannedSession.trainingCourseRemoteId]). `null` — вид спорта или дата, которых эта версия не знает:
 * такая плановая пропускается.
 */
fun PlannedSessionResponse.toDomain(): PlannedSession? {
    val sport = SportType.fromName(sportType) ?: return null
    val date = runCatching { LocalDate.parse(plannedDate) }.getOrNull() ?: return null
    return PlannedSession(
        remoteId = id,
        plannedDate = date,
        sportType = sport,
        workoutType = WorkoutType.fromName(workoutType) ?: WorkoutType.OTHER,
        trainingKind = trainingKind?.let { runCatching { TrainingKind.valueOf(it) }.getOrNull() } ?: TrainingKind.REGULAR,
        title = title,
        description = description,
        targetDurationSeconds = targetDurationSeconds,
        targetDistanceMeters = targetDistanceMeters,
        targetIntensity = TargetIntensity.of(targetIntensityType, targetIntensityValue),
        trainingCourseRemoteId = trainingCourseId,
        sortOrder = sortOrder,
        racePriority = RacePriority.fromName(racePriority),
        sourceCompetitionId = sourceCompetitionId,
        sourceDay = sourceDay,
        skipReason = SkipReason.fromName(skipReason),
        skipNote = skipNote,
        isSynced = true,
        isDeleted = isDeleted,
        serverUpdatedAt = updatedAt.takeIf { it > 0L }
    )
}

/** Результат на соревновании для дневника. */
fun RaceResultResponse.toDomain(): RaceResult = RaceResult(
    competitionId = competitionId,
    competitionTitle = competitionTitle,
    date = date,
    participantId = participantId,
    groupName = groupName,
    status = status,
    rank = rank,
    rankedCount = rankedCount,
    timeSeconds = timeSeconds,
    gapSeconds = gapSeconds,
    resultLine = resultLine,
    resultUrl = resultUrl
)

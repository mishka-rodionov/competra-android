package com.competra.remote.response.mappers

import com.competra.domain.models.diary.BikeDetails
import com.competra.domain.models.diary.RunDetails
import com.competra.domain.models.diary.SkiDetails
import com.competra.domain.models.diary.SkiStyle
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import com.competra.domain.models.diary.azimuth.AzimuthMode
import com.competra.domain.models.diary.azimuth.CoursePoint
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.models.diary.azimuth.TrainingCourseSource
import com.competra.domain.models.orienteering.DistanceMap
import com.competra.remote.request.diary.AzimuthLegResultDto
import com.competra.remote.response.diary.TrainingCourseResponse
import com.competra.remote.response.diary.WorkoutResponse

/**
 * Преобразует ответ сервера в доменную модель. Локальный [Workout.id] здесь не заполняется —
 * его сохраняет вызывающая сторона (см. [WorkoutSyncOrchestrator] zip с исходной локальной записью).
 */
fun WorkoutResponse.toDomain(): WorkoutWithDetails = WorkoutWithDetails(
    workout = Workout(
        remoteId = id,
        sportType = SportType.valueOf(sportType),
        status = WorkoutStatus.valueOf(status),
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
        isSynced = true,
        serverUpdatedAt = updatedAt.takeIf { it > 0L }
    ),
    runDetails = runDetails?.let { RunDetails(workoutId = 0, cadenceSpm = it.cadenceSpm) },
    bikeDetails = bikeDetails?.let { BikeDetails(workoutId = 0, cadenceRpm = it.cadenceRpm, powerWatts = it.powerWatts) },
    skiDetails = skiDetails?.let { SkiDetails(workoutId = 0, style = SkiStyle.valueOf(it.style)) },
    azimuthLegs = azimuthLegs.orEmpty().sortedBy { it.legIndex }.map { it.toDomain() },
    // Локальный trainingCourseId по серверному проставляет синк.
    trainingCourseRemoteId = trainingCourseId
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
    map = DistanceMap.fromFields(mapUrl, mapTopLeftLat, mapTopLeftLng, mapTopRightLat, mapTopRightLng, mapBottomRightLat, mapBottomRightLng),
    source = source?.let { runCatching { TrainingCourseSource.valueOf(it) }.getOrNull() } ?: TrainingCourseSource.MANUAL,
    sourceDistanceRemoteId = sourceDistanceId,
    isSynced = true,
    isDeleted = isDeleted,
    serverUpdatedAt = updatedAt.takeIf { it > 0L }
)

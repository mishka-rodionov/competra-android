package com.competra.remote.request.mappers

import com.competra.domain.diary.zones.manualZonesOf
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.models.diary.WorkoutLap
import com.competra.remote.request.diary.WorkoutLapDto
import com.competra.remote.request.diary.WorkoutSourceLinkDto
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.typeName
import com.competra.domain.models.diary.value
import com.competra.remote.request.diary.PlannedSessionRequest
import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.remote.request.diary.AzimuthLegResultDto
import com.competra.remote.request.diary.CoursePointDto
import com.competra.remote.request.diary.TrainingCourseRequest
import com.competra.remote.request.diary.BikeDetailsRequest
import com.competra.remote.request.diary.RunDetailsRequest
import com.competra.remote.request.diary.SkiDetailsRequest
import com.competra.remote.request.diary.WorkoutRequest

fun WorkoutWithDetails.toRequest(): WorkoutRequest = WorkoutRequest(
    workoutId = workout.remoteId,
    sportType = workout.sportType.name,
    status = workout.status.name,
    scheduledDate = workout.scheduledDate,
    startedAt = workout.startedAt,
    durationSeconds = workout.durationSeconds,
    distanceMeters = workout.distanceMeters,
    elevationGainMeters = workout.elevationGainMeters,
    notes = workout.notes,
    trackEncoded = workout.trackEncoded,
    heartRateEncoded = workout.hrEncoded,
    avgHeartRate = workout.avgHeartRate,
    maxHeartRate = workout.maxHeartRate,
    trainingKind = workout.trainingKind.name,
    trainingCourseId = trainingCourseRemoteId.takeIf { workout.trainingKind == TrainingKind.AZIMUTH },
    azimuthMode = workout.azimuthMode?.name,
    corridorHalfWidthMeters = workout.corridorHalfWidthMeters,
    medianGpsAccuracyMeters = workout.medianGpsAccuracyMeters,
    azimuthLegs = azimuthLegs.map { it.toDto() },
    plannedSessionId = plannedSessionRemoteId,
    workoutType = workout.workoutType?.name,
    rpe = workout.rpe,
    // COMPETITION и POLAR сервер не примет от клиента и сохранит сам.
    source = workout.source?.takeIf { it != WorkoutSource.COMPETITION && it != WorkoutSource.POLAR }?.name,
    sourceApp = workout.sourceApp,
    manualZoneSeconds = manualZonesOf(workout.manualZoneSeconds),
    // Только связи Health Connect; нет их — поле не шлём, чтобы не стереть связи, известные серверу.
    sourceLinks = sourceLinks.filter { it.source == WorkoutSource.HEALTH_CONNECT }
        .takeIf { it.isNotEmpty() }
        ?.map { WorkoutSourceLinkDto(source = it.source.name, externalId = it.externalId) },
    laps = laps.map { it.toDto() },
    runDetails = runDetails?.let { RunDetailsRequest(cadenceSpm = it.cadenceSpm) },
    bikeDetails = bikeDetails?.let { BikeDetailsRequest(cadenceRpm = it.cadenceRpm, powerWatts = it.powerWatts) },
    skiDetails = skiDetails?.let { SkiDetailsRequest(style = it.style.name) }
)

fun WorkoutLap.toDto(): WorkoutLapDto = WorkoutLapDto(
    lapIndex = lapIndex,
    stepIndex = stepIndex,
    startOffsetSeconds = startOffsetSeconds,
    endOffsetSeconds = endOffsetSeconds,
    distanceMeters = distanceMeters,
    avgHeartRate = avgHeartRate,
    avgPaceSecPerKm = avgPaceSecPerKm,
    targetShare = targetShare,
    isManual = isManual
)

fun AzimuthLegResult.toDto(): AzimuthLegResultDto = AzimuthLegResultDto(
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

fun TrainingCourse.toRequest(): TrainingCourseRequest = TrainingCourseRequest(
    trainingCourseId = remoteId,
    name = name,
    points = points.map { CoursePointDto(it.label, it.latitude, it.longitude) },
    mapUrl = map?.url,
    mapTopLeftLat = map?.topLeft?.latitude,
    mapTopLeftLng = map?.topLeft?.longitude,
    mapTopRightLat = map?.topRight?.latitude,
    mapTopRightLng = map?.topRight?.longitude,
    mapBottomRightLat = map?.bottomRight?.latitude,
    mapBottomRightLng = map?.bottomRight?.longitude,
    source = source.name,
    sourceDistanceId = sourceDistanceRemoteId
)

fun PlannedSession.toRequest(): PlannedSessionRequest = PlannedSessionRequest(
    plannedSessionId = remoteId,
    plannedDate = plannedDate.toString(),
    sportType = sportType.name,
    workoutType = workoutType.name,
    trainingKind = trainingKind.name,
    title = title,
    description = description,
    targetDurationSeconds = targetDurationSeconds,
    targetDistanceMeters = targetDistanceMeters,
    targetIntensityType = targetIntensity?.typeName,
    targetIntensityValue = targetIntensity?.value,
    trainingCourseId = trainingCourseRemoteId,
    sortOrder = sortOrder,
    racePriority = racePriority?.name?.takeIf { workoutType == WorkoutType.RACE },
    skipReason = skipReason?.name,
    skipNote = skipNote?.takeIf { skipReason != null }
)

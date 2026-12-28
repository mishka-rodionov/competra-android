package com.competra.local.mappers

import com.competra.domain.models.diary.SkipReason
import com.competra.domain.models.diary.PlanTemplate
import com.competra.domain.models.diary.TemplateSession
import com.competra.local.entities.diary.PlanTemplateEntity
import com.competra.domain.models.diary.Season
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.models.diary.TrainingPhase
import com.competra.local.entities.diary.SeasonEntity
import com.competra.local.entities.diary.TrainingBlockEntity
import com.competra.domain.models.diary.BikeDetails
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import com.competra.domain.models.diary.WorkoutLap
import com.competra.domain.models.diary.azimuth.AzimuthMode
import com.competra.domain.models.diary.azimuth.CoursePoint
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.models.diary.azimuth.TrainingCourseSource
import com.competra.domain.models.orienteering.DistanceMap
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.competra.domain.models.diary.RunDetails
import com.competra.domain.models.diary.SkiDetails
import com.competra.domain.models.diary.SkiStyle
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.RacePriority
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.TargetIntensity
import com.competra.domain.models.diary.typeName
import com.competra.domain.models.diary.value
import com.competra.local.entities.diary.PlannedSessionEntity
import java.time.LocalDate
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.local.entities.diary.AzimuthLegResultEntity
import com.competra.local.entities.diary.WorkoutLapEntity
import com.competra.local.entities.diary.BikeDetailsEntity
import com.competra.local.entities.diary.TrainingCourseEntity
import com.competra.local.entities.diary.RunDetailsEntity
import com.competra.local.entities.diary.SkiDetailsEntity
import com.competra.local.entities.diary.WorkoutEntity
import com.competra.local.entities.diary.WorkoutWithDetailsEntity
import com.competra.local.entities.diary.WorkoutSourceLinkEntity
import com.competra.domain.diary.zones.decodeManualZones
import com.competra.domain.diary.zones.encodeManualZones
import com.competra.domain.models.diary.WorkoutSourceLink

fun Workout.toEntity(): WorkoutEntity = WorkoutEntity(
    id = id,
    remoteId = remoteId,
    sportType = sportType.name,
    status = status.name,
    scheduledDate = scheduledDate,
    startedAt = startedAt,
    durationSeconds = durationSeconds,
    distanceMeters = distanceMeters,
    elevationGainMeters = elevationGainMeters,
    notes = notes,
    trackEncoded = trackEncoded,
    hrEncoded = hrEncoded,
    avgHeartRate = avgHeartRate,
    maxHeartRate = maxHeartRate,
    trainingKind = trainingKind.name,
    trainingCourseId = trainingCourseId,
    azimuthMode = azimuthMode?.name,
    corridorHalfWidthMeters = corridorHalfWidthMeters,
    medianGpsAccuracyMeters = medianGpsAccuracyMeters,
    plannedSessionId = plannedSessionId,
    workoutType = workoutType?.name,
    rpe = rpe,
    source = source?.name,
    externalId = externalId,
    sourceCompetitionId = sourceCompetitionId,
    sourceApp = sourceApp,
    manualZoneSeconds = encodeManualZones(manualZoneSeconds),
    isSynced = isSynced,
    lastModified = lastModified,
    isDeleted = isDeleted,
    serverUpdatedAt = serverUpdatedAt,
    syncError = syncError
)

/**
 * В Room попадают только знакомые значения (незнакомые с сервера синк пропускает), поэтому запасные
 * значения здесь — защита от падения, а не штатный путь.
 */
fun WorkoutEntity.toDomain(): Workout = Workout(
    id = id,
    remoteId = remoteId,
    sportType = SportType.fromName(sportType) ?: SportType.RUNNING,
    status = WorkoutStatus.entries.firstOrNull { it.name == status } ?: WorkoutStatus.COMPLETED,
    scheduledDate = scheduledDate,
    startedAt = startedAt,
    durationSeconds = durationSeconds,
    distanceMeters = distanceMeters,
    elevationGainMeters = elevationGainMeters,
    notes = notes,
    trackEncoded = trackEncoded,
    hrEncoded = hrEncoded,
    avgHeartRate = avgHeartRate,
    maxHeartRate = maxHeartRate,
    trainingKind = runCatching { TrainingKind.valueOf(trainingKind) }.getOrDefault(TrainingKind.REGULAR),
    trainingCourseId = trainingCourseId,
    azimuthMode = azimuthMode?.let { runCatching { AzimuthMode.valueOf(it) }.getOrNull() },
    corridorHalfWidthMeters = corridorHalfWidthMeters,
    medianGpsAccuracyMeters = medianGpsAccuracyMeters,
    plannedSessionId = plannedSessionId,
    workoutType = WorkoutType.fromName(workoutType),
    rpe = rpe?.takeIf { it in 1..10 },
    source = WorkoutSource.fromName(source),
    externalId = externalId,
    sourceCompetitionId = sourceCompetitionId,
    sourceApp = sourceApp,
    manualZoneSeconds = decodeManualZones(manualZoneSeconds),
    isSynced = isSynced,
    lastModified = lastModified,
    isDeleted = isDeleted,
    serverUpdatedAt = serverUpdatedAt,
    syncError = syncError
)

fun RunDetails.toEntity(): RunDetailsEntity = RunDetailsEntity(workoutId = workoutId, cadenceSpm = cadenceSpm)
fun RunDetailsEntity.toDomain(): RunDetails = RunDetails(workoutId = workoutId, cadenceSpm = cadenceSpm)

fun BikeDetails.toEntity(): BikeDetailsEntity =
    BikeDetailsEntity(workoutId = workoutId, cadenceRpm = cadenceRpm, powerWatts = powerWatts)
fun BikeDetailsEntity.toDomain(): BikeDetails =
    BikeDetails(workoutId = workoutId, cadenceRpm = cadenceRpm, powerWatts = powerWatts)

fun SkiDetails.toEntity(): SkiDetailsEntity = SkiDetailsEntity(workoutId = workoutId, style = style.name)
fun SkiDetailsEntity.toDomain(): SkiDetails =
    SkiDetails(workoutId = workoutId, style = SkiStyle.entries.firstOrNull { it.name == style } ?: SkiStyle.CLASSIC)

fun WorkoutWithDetailsEntity.toDomain(): WorkoutWithDetails = WorkoutWithDetails(
    workout = workout.toDomain(),
    runDetails = runDetails?.toDomain(),
    bikeDetails = bikeDetails?.toDomain(),
    skiDetails = skiDetails?.toDomain(),
    azimuthLegs = azimuthLegs.sortedBy { it.legIndex }.map { it.toDomain() },
    laps = laps.sortedBy { it.lapIndex }.map { it.toDomain() },
    sourceLinks = sourceLinks.mapNotNull { it.toDomain() }.sortedWith(compareBy({ it.source }, { it.externalId }))
)

/** Связь с незнакомым источником (новая версия сервера) пропускается. */
fun WorkoutSourceLinkEntity.toDomain(): WorkoutSourceLink? =
    WorkoutSource.fromName(source)?.let { WorkoutSourceLink(source = it, externalId = externalId) }

fun WorkoutSourceLink.toEntity(workoutId: Long): WorkoutSourceLinkEntity =
    WorkoutSourceLinkEntity(workoutId = workoutId, source = source.name, externalId = externalId)

fun WorkoutLap.toEntity(workoutId: Long): WorkoutLapEntity = WorkoutLapEntity(
    workoutId = workoutId,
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

fun WorkoutLapEntity.toDomain(): WorkoutLap = WorkoutLap(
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

fun AzimuthLegResult.toEntity(workoutId: Long): AzimuthLegResultEntity = AzimuthLegResultEntity(
    workoutId = workoutId,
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

fun AzimuthLegResultEntity.toDomain(): AzimuthLegResult = AzimuthLegResult(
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

private val courseGson = Gson()
private val coursePointsType = object : TypeToken<List<CoursePoint>>() {}.type

fun TrainingCourse.toEntity(): TrainingCourseEntity = TrainingCourseEntity(
    id = id,
    remoteId = remoteId,
    name = name,
    pointsJson = courseGson.toJson(points),
    mapUrl = map?.url,
    mapTopLeftLat = map?.topLeft?.latitude,
    mapTopLeftLng = map?.topLeft?.longitude,
    mapTopRightLat = map?.topRight?.latitude,
    mapTopRightLng = map?.topRight?.longitude,
    mapBottomRightLat = map?.bottomRight?.latitude,
    mapBottomRightLng = map?.bottomRight?.longitude,
    mapFilePath = mapFilePath,
    source = source.name,
    sourceDistanceRemoteId = sourceDistanceRemoteId,
    isSynced = isSynced,
    lastModified = lastModified,
    isDeleted = isDeleted,
    serverUpdatedAt = serverUpdatedAt,
    syncError = syncError
)

fun TrainingCourseEntity.toDomain(): TrainingCourse = TrainingCourse(
    id = id,
    remoteId = remoteId,
    name = name,
    points = runCatching { courseGson.fromJson<List<CoursePoint>>(pointsJson, coursePointsType) }.getOrNull().orEmpty(),
    map = DistanceMap.fromFields(
        mapUrl,
        mapTopLeftLat,
        mapTopLeftLng,
        mapTopRightLat,
        mapTopRightLng,
        mapBottomRightLat,
        mapBottomRightLng
    ),
    mapFilePath = mapFilePath,
    source = runCatching { TrainingCourseSource.valueOf(source) }.getOrDefault(TrainingCourseSource.MANUAL),
    sourceDistanceRemoteId = sourceDistanceRemoteId,
    isSynced = isSynced,
    lastModified = lastModified,
    isDeleted = isDeleted,
    serverUpdatedAt = serverUpdatedAt,
    syncError = syncError
)

fun PlannedSession.toEntity(): PlannedSessionEntity = PlannedSessionEntity(
    id = id,
    remoteId = remoteId,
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
    trainingCourseId = trainingCourseId,
    sortOrder = sortOrder,
    racePriority = racePriority?.name,
    sourceCompetitionId = sourceCompetitionId,
    sourceDay = sourceDay,
    skipReason = skipReason?.name,
    skipNote = skipNote,
    isSynced = isSynced,
    lastModified = lastModified,
    isDeleted = isDeleted,
    serverUpdatedAt = serverUpdatedAt,
    syncError = syncError
)

/**
 * Плановая из Room. `null` — значения, которых эта версия не знает (в Room их не пишет синк, это защита):
 * такая запись не показывается.
 */
fun PlannedSessionEntity.toDomain(): PlannedSession? {
    val sport = SportType.fromName(sportType) ?: return null
    val date = runCatching { LocalDate.parse(plannedDate) }.getOrNull() ?: return null
    return PlannedSession(
        id = id,
        remoteId = remoteId,
        plannedDate = date,
        sportType = sport,
        workoutType = WorkoutType.fromName(workoutType) ?: WorkoutType.OTHER,
        trainingKind = runCatching { TrainingKind.valueOf(trainingKind) }.getOrDefault(TrainingKind.REGULAR),
        title = title,
        description = description,
        targetDurationSeconds = targetDurationSeconds,
        targetDistanceMeters = targetDistanceMeters,
        targetIntensity = TargetIntensity.of(targetIntensityType, targetIntensityValue),
        trainingCourseId = trainingCourseId,
        sortOrder = sortOrder,
        racePriority = RacePriority.fromName(racePriority),
        sourceCompetitionId = sourceCompetitionId,
        sourceDay = sourceDay,
        skipReason = SkipReason.fromName(skipReason),
        skipNote = skipNote,
        isSynced = isSynced,
        lastModified = lastModified,
        isDeleted = isDeleted,
        serverUpdatedAt = serverUpdatedAt,
        syncError = syncError
    )
}

fun Season.toEntity(): SeasonEntity = SeasonEntity(
    id = id,
    remoteId = remoteId,
    title = title,
    startDate = startDate.toString(),
    endDate = endDate.toString(),
    goal = goal,
    isSynced = isSynced,
    lastModified = lastModified,
    isDeleted = isDeleted,
    serverUpdatedAt = serverUpdatedAt,
    syncError = syncError
)

/** Сезон из Room; битые даты — `null` (запись не показывается). */
fun SeasonEntity.toDomain(): Season? {
    val start = runCatching { LocalDate.parse(startDate) }.getOrNull() ?: return null
    val end = runCatching { LocalDate.parse(endDate) }.getOrNull() ?: return null
    return Season(
        id = id,
        remoteId = remoteId,
        title = title,
        startDate = start,
        endDate = end,
        goal = goal,
        isSynced = isSynced,
        lastModified = lastModified,
        isDeleted = isDeleted,
        serverUpdatedAt = serverUpdatedAt,
        syncError = syncError
    )
}

fun TrainingBlock.toEntity(): TrainingBlockEntity = TrainingBlockEntity(
    id = id,
    remoteId = remoteId,
    seasonId = seasonId,
    startDate = startDate.toString(),
    endDate = endDate.toString(),
    phase = phase.name,
    title = title,
    targetWeeklyDurationSeconds = targetWeeklyDurationSeconds,
    targetZoneShare = targetZoneShare?.joinToString(","),
    notes = notes,
    isSynced = isSynced,
    lastModified = lastModified,
    isDeleted = isDeleted,
    serverUpdatedAt = serverUpdatedAt,
    syncError = syncError
)

/** Блок из Room; незнакомая фаза или битые даты — `null`. */
fun TrainingBlockEntity.toDomain(): TrainingBlock? {
    val phaseValue = TrainingPhase.fromName(phase) ?: return null
    val start = runCatching { LocalDate.parse(startDate) }.getOrNull() ?: return null
    val end = runCatching { LocalDate.parse(endDate) }.getOrNull() ?: return null
    return TrainingBlock(
        id = id,
        remoteId = remoteId,
        seasonId = seasonId,
        startDate = start,
        endDate = end,
        phase = phaseValue,
        title = title,
        targetWeeklyDurationSeconds = targetWeeklyDurationSeconds,
        targetZoneShare = targetZoneShare?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.size == 5 },
        notes = notes,
        isSynced = isSynced,
        lastModified = lastModified,
        isDeleted = isDeleted,
        serverUpdatedAt = serverUpdatedAt,
        syncError = syncError
    )
}

private val templateSessionsType = object : TypeToken<List<TemplateSessionJson>>() {}.type

/** Плановая шаблона в JSON колонки `plan_templates.sessionsJson` — тот же формат, что в API. */
private data class TemplateSessionJson(
    val dayOfWeek: Int,
    val sortOrder: Int? = null,
    val sportType: String?,
    val workoutType: String?,
    val title: String? = null,
    val description: String? = null,
    val targetDurationSeconds: Int? = null,
    val targetDistanceMeters: Int? = null,
    val targetIntensityType: String? = null,
    val targetIntensityValue: Int? = null
)

fun PlanTemplate.toEntity(): PlanTemplateEntity = PlanTemplateEntity(
    id = id,
    remoteId = remoteId,
    title = title,
    sessionsJson = courseGson.toJson(sessions.map {
        TemplateSessionJson(
            it.dayOfWeek, it.sortOrder, it.sportType.name, it.workoutType.name, it.title, it.description,
            it.targetDurationSeconds, it.targetDistanceMeters, it.targetIntensity?.typeName, it.targetIntensity?.value
        )
    }),
    isSynced = isSynced,
    lastModified = lastModified,
    isDeleted = isDeleted,
    serverUpdatedAt = serverUpdatedAt,
    syncError = syncError
)

/** Шаблон из Room; плановые с незнакомым видом спорта пропускаются. */
fun PlanTemplateEntity.toDomain(): PlanTemplate = PlanTemplate(
    id = id,
    remoteId = remoteId,
    title = title,
    sessions = runCatching { courseGson.fromJson<List<TemplateSessionJson>>(
        sessionsJson,
        templateSessionsType
    ) }.getOrNull().orEmpty()
        .mapNotNull { j ->
            val sport = SportType.fromName(j.sportType) ?: return@mapNotNull null
            TemplateSession(
                dayOfWeek = j.dayOfWeek.coerceIn(1, 7),
                sortOrder = j.sortOrder ?: 0,
                sportType = sport,
                workoutType = WorkoutType.fromName(j.workoutType) ?: WorkoutType.OTHER,
                title = j.title,
                description = j.description,
                targetDurationSeconds = j.targetDurationSeconds,
                targetDistanceMeters = j.targetDistanceMeters,
                targetIntensity = TargetIntensity.of(j.targetIntensityType, j.targetIntensityValue)
            )
        },
    isSynced = isSynced,
    lastModified = lastModified,
    isDeleted = isDeleted,
    serverUpdatedAt = serverUpdatedAt,
    syncError = syncError
)

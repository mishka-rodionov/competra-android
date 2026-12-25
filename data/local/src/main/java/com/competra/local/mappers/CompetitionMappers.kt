package com.competra.local.mappers

import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.DrawMode
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.DrawSettings
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.domain.models.orienteering.Distance
import com.competra.domain.models.orienteering.DistanceMap
import com.competra.domain.models.orienteering.coordinatesOrNull
import com.competra.local.entities.orienteering.OrienteeringCompetitionEntity
import com.competra.local.entities.orienteering.OrienteeringParticipantEntity
import com.competra.local.entities.orienteering.ParticipantGroupEntity
import com.competra.local.entities.orienteering.OrienteeringResultEntity
import com.competra.local.entities.orienteering.DistanceEntity

/**
 * Преобразование доменной модели соревнования в сущность базы данных.
 */
fun OrienteeringCompetition.toEntity(): OrienteeringCompetitionEntity {
    return OrienteeringCompetitionEntity(
        competitionId = this.competitionId, // Единый клиентский UUID
        competition = this.competition, // Встраиваемый объект копируется напрямую
        direction = this.direction,     // Enum копируется напрямую (Room обработает через TypeConverter)
        punchingSystem = this.punchingSystem,
        startTimeMode = this.startTimeMode,
        countdownTimer = this.countdownTimer,
        startTime = this.startTime,
        startIntervalSeconds = this.startIntervalSeconds,
        controlTimeMinutes = this.controlTimeMinutes,
        timeOvertimePolicy = this.timeOvertimePolicy,
        scoreOvertimePolicy = this.scoreOvertimePolicy,
        byChoiceMode = this.byChoiceMode,
        teamScoring = this.teamScoring,
        isFinishRegistration = this.isFinishRegistration,
        discipline = this.discipline,
        runsAggregation = this.runsAggregation,
        mispunchPolicy = this.mispunchPolicy,
        mispunchPenaltySeconds = this.mispunchPenaltySeconds,
        chipReuse = this.chipReuse,
        isDrawConducted = this.isDrawConducted,
        drawMode = this.drawSettings?.mode?.name,
        drawCorridors = this.drawSettings?.corridors,
        drawGap = this.drawSettings?.gap,
        serverUpdatedAt = this.serverUpdatedAt
    )
}

/**
 * Преобразование списка доменных моделей соревнований в список сущностей базы данных.
 */
fun List<OrienteeringCompetition>.toEntityList(): List<OrienteeringCompetitionEntity> {
    return this.map { it.toEntity() }
}


// --- Маппер из сущности Room в доменную модель ---

/**
 * Преобразование сущности соревнования из базы данных в доменную модель.
 */
fun OrienteeringCompetitionEntity.toDomain(): OrienteeringCompetition {
    return OrienteeringCompetition(
        competitionId = this.competitionId, // Единый клиентский UUID
        competition = this.competition, // Встраиваемый объект копируется напрямую
        direction = this.direction,     // Enum копируется напрямую
        punchingSystem = this.punchingSystem,
        startTimeMode = this.startTimeMode,
        countdownTimer = this.countdownTimer,
        startTime = this.startTime,
        startIntervalSeconds = this.startIntervalSeconds,
        controlTimeMinutes = this.controlTimeMinutes,
        timeOvertimePolicy = this.timeOvertimePolicy,
        scoreOvertimePolicy = this.scoreOvertimePolicy,
        byChoiceMode = this.byChoiceMode,
        teamScoring = this.teamScoring,
        isFinishRegistration = this.isFinishRegistration,
        discipline = this.discipline,
        runsAggregation = this.runsAggregation,
        mispunchPolicy = this.mispunchPolicy,
        mispunchPenaltySeconds = this.mispunchPenaltySeconds,
        chipReuse = this.chipReuse,
        isDrawConducted = this.isDrawConducted,
        drawSettings = DrawMode.fromStringOrNull(drawMode)?.let { DrawSettings(it, drawCorridors, drawGap) },
        serverUpdatedAt = this.serverUpdatedAt
    )
}

/**
 * Преобразование списка сущностей соревнований в список доменных моделей.
 */
fun List<OrienteeringCompetitionEntity>.toCompetitionDomainList(): List<OrienteeringCompetition> {
    return this.map { it.toDomain() }
}

/**
 * Преобразование доменной модели группы участников в сущность базы данных.
 */
fun ParticipantGroup.toEntity(): ParticipantGroupEntity {
    return ParticipantGroupEntity(
        groupId = this.groupId,
        competitionId = this.competitionId,
        title = this.title,
        gender = this.gender,
        minAge = this.minAge,
        maxAge = this.maxAge,
        distanceId = this.distanceId,
        maxParticipants = this.maxParticipants,
        timeLimitMinutes = this.timeLimitMinutes,
        scorePenaltyPerMinute = this.scorePenaltyPerMinute,
        maxLatenessMinutes = this.maxLatenessMinutes,
        teamCountedResults = this.teamCountedResults,
        remoteId = this.remoteId,
        isSynced = this.isSynced,
        lastModified = this.lastModified,
        isDeleted = this.isDeleted,
        serverUpdatedAt = this.serverUpdatedAt,
        syncError = this.syncError
    )
}

/**
 * Преобразование сущности группы участников из базы данных в доменную модель.
 */
fun ParticipantGroupEntity.toDomain(): ParticipantGroup {
    return ParticipantGroup(
        groupId = this.groupId,
        competitionId = this.competitionId,
        title = this.title,
        gender = this.gender,
        minAge = this.minAge,
        maxAge = this.maxAge,
        distanceId = this.distanceId,
        maxParticipants = this.maxParticipants,
        timeLimitMinutes = this.timeLimitMinutes,
        scorePenaltyPerMinute = this.scorePenaltyPerMinute,
        maxLatenessMinutes = this.maxLatenessMinutes,
        teamCountedResults = this.teamCountedResults,
        remoteId = this.remoteId,
        isSynced = this.isSynced,
        lastModified = this.lastModified,
        isDeleted = this.isDeleted,
        serverUpdatedAt = this.serverUpdatedAt,
        syncError = this.syncError
    )
}

/**
 * Преобразование сущности участника из базы данных в доменную модель.
 */
fun OrienteeringParticipantEntity.toDomain(): OrienteeringParticipant {
    return OrienteeringParticipant(
        id = id,
        userId = userId,
        firstName = firstName,
        lastName = lastName,
        groupId = groupId,
        groupName = groupName,
        competitionId = competitionId,
        commandName = commandName,
        startNumber = startNumber,
        startTime = startTime,
        chipNumber = chipNumber,
        comment = comment,
        isChipGiven = isChipGiven,
        isOutOfCompetition = isOutOfCompetition,
        isSynced = isSynced,
        remoteId = remoteId,
        isDeleted = isDeleted,
        lastModified = lastModified,
        serverUpdatedAt = serverUpdatedAt,
        syncError = syncError
    )
}

/**
 * Преобразование доменной модели участника в сущность базы данных.
 */
fun OrienteeringParticipant.toEntity(): OrienteeringParticipantEntity {
    return OrienteeringParticipantEntity(
        id = id,
        userId = userId,
        firstName = firstName,
        lastName = lastName,
        groupId = groupId,
        groupName = groupName,
        competitionId = competitionId,
        commandName = commandName,
        startNumber = startNumber,
        startTime = startTime,
        chipNumber = chipNumber,
        comment = comment,
        isChipGiven = isChipGiven,
        isOutOfCompetition = isOutOfCompetition,
        isSynced = isSynced,
        remoteId = remoteId,
        isDeleted = isDeleted,
        lastModified = lastModified,
        serverUpdatedAt = serverUpdatedAt,
        syncError = syncError
    )
}

/**
 * Преобразование доменной модели результата в сущность базы данных.
 */
fun OrienteeringResult.toEntity(): OrienteeringResultEntity {
    return OrienteeringResultEntity(
        id = id,
        competitionId = competitionId,
        groupId = groupId,
        participantId = participantId,
        startTime = startTime,
        finishTime = finishTime,
        totalTime = totalTime,
        rank = rank,
        status = status,
        penaltyTime = penaltyTime,
        totalScore = totalScore,
        scorePenalty = scorePenalty,
        splits = splits,
        isEditable = isEditable,
        isEdited = isEdited,
        isStatusManual = isStatusManual,
        readAt = readAt,
        runId = runId,
        chipNumber = chipNumber,
        chipClearTime = chipClearTime,
        isSynced = isSynced,
        remoteId = remoteId,
        isDeleted = isDeleted,
        lastModified = lastModified,
        serverUpdatedAt = serverUpdatedAt,
        syncError = syncError
    )
}

/**
 * Преобразование сущности результата из базы данных в доменную модель.
 */
fun OrienteeringResultEntity.toDomain(): OrienteeringResult {
    return OrienteeringResult(
        id = id,
        competitionId = competitionId,
        groupId = groupId,
        participantId = participantId,
        startTime = startTime,
        finishTime = finishTime,
        totalTime = totalTime,
        rank = rank,
        status = status,
        penaltyTime = penaltyTime,
        totalScore = totalScore,
        scorePenalty = scorePenalty,
        splits = splits,
        isEditable = isEditable,
        isEdited = isEdited,
        isStatusManual = isStatusManual,
        readAt = readAt,
        runId = runId,
        chipNumber = chipNumber,
        chipClearTime = chipClearTime,
        isSynced = isSynced,
        remoteId = remoteId,
        isDeleted = isDeleted,
        lastModified = lastModified,
        serverUpdatedAt = serverUpdatedAt,
        syncError = syncError
    )
}

/**
 * Преобразование списка сущностей результатов в список доменных моделей.
 */
fun List<OrienteeringResultEntity>.toDomainList(): List<OrienteeringResult> {
    return this.map { it.toDomain() }
}

/**
 * Преобразование доменной модели дистанции в сущность базы данных.
 */
fun Distance.toEntity(): DistanceEntity {
    return DistanceEntity(
        id = this.id, // Используем ID из доменной модели для корректного обновления
        remoteId = this.remoteId,
        competitionId = this.competitionId,
        name = this.name,
        lengthMeters = this.lengthMeters,
        climbMeters = this.climbMeters,
        controlsCount = this.controlsCount,
        description = this.description,
        isSynced = this.isSynced,
        lastModified = this.lastModified,
        isDeleted = this.isDeleted,
        serverUpdatedAt = this.serverUpdatedAt,
        syncError = this.syncError,
        controlPoints = this.controlPoints,
        finishControlPoint = this.finishControlPoint,
        startControlPoint = this.startControlPoint,
        startLatitude = this.startPosition?.latitude,
        startLongitude = this.startPosition?.longitude,
        finishLatitude = this.finishPosition?.latitude,
        finishLongitude = this.finishPosition?.longitude,
        minControlsCount = this.minControlsCount,
        direction = this.direction?.name,
        byChoiceMode = this.byChoiceMode?.name,
        mapUrl = this.map?.url,
        mapTopLeftLat = this.map?.topLeft?.latitude,
        mapTopLeftLng = this.map?.topLeft?.longitude,
        mapTopRightLat = this.map?.topRight?.latitude,
        mapTopRightLng = this.map?.topRight?.longitude,
        mapBottomRightLat = this.map?.bottomRight?.latitude,
        mapBottomRightLng = this.map?.bottomRight?.longitude
    )
}

/**
 * Преобразование сущности дистанции из базы данных в доменную модель.
 */
fun DistanceEntity.toDomain(): Distance {
    return Distance(
        id = this.id, // Передаем ID обратно в доменную модель
        remoteId = this.remoteId,
        competitionId = this.competitionId,
        name = this.name,
        lengthMeters = this.lengthMeters,
        climbMeters = this.climbMeters,
        controlsCount = this.controlsCount,
        description = this.description,
        isSynced = this.isSynced,
        lastModified = this.lastModified,
        isDeleted = this.isDeleted,
        serverUpdatedAt = this.serverUpdatedAt,
        syncError = this.syncError,
        controlPoints = this.controlPoints.orEmpty(),
        finishControlPoint = this.finishControlPoint,
        startControlPoint = this.startControlPoint,
        startPosition = coordinatesOrNull(startLatitude, startLongitude),
        finishPosition = coordinatesOrNull(finishLatitude, finishLongitude),
        minControlsCount = this.minControlsCount,
        direction = OrienteeringDirection.entries.firstOrNull { it.name == direction },
        byChoiceMode = byChoiceMode?.let { ByChoiceMode.fromString(it) },
        map = DistanceMap.fromFields(
            url = mapUrl,
            topLeftLat = mapTopLeftLat,
            topLeftLng = mapTopLeftLng,
            topRightLat = mapTopRightLat,
            topRightLng = mapTopRightLng,
            bottomRightLat = mapBottomRightLat,
            bottomRightLng = mapBottomRightLng
        )
    )
}

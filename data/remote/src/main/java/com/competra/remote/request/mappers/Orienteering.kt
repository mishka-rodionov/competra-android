package com.competra.remote.request.mappers

import com.competra.domain.models.orienteering.Distance
import com.competra.domain.models.orienteering.NO_DISTANCE_ID
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.ControlPoint
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.remote.request.orienteering.ControlPointRequest
import com.competra.remote.request.orienteering.DistanceRequest
import com.competra.remote.request.orienteering.OrienteeringCompetitionRequest
import com.competra.remote.request.orienteering.OrienteeringParticipantRequest
import com.competra.remote.request.orienteering.OrienteeringResultRequest
import com.competra.remote.request.orienteering.ParticipantGroupRequest
import com.competra.remote.request.orienteering.SplitTimeRequest
import com.competra.remote.request.orienteering.TeamScoringRequest
import com.competra.remote.request.orienteering.INHERIT_FORMAT
import com.competra.domain.models.orienteering.legacyOvertimePolicy

fun OrienteeringCompetition.toRequest(): OrienteeringCompetitionRequest {
    return OrienteeringCompetitionRequest(
        competitionId = competitionId,
        competition = competition.toRequest(),
        direction = direction.name,
        punchingSystem = punchingSystem.name,
        startTimeMode = startTimeMode.name,
        countdownTimer = countdownTimer,
        startTime = startTime,
        startIntervalSeconds = startIntervalSeconds,
        controlTimeMinutes = controlTimeMinutes,
        overtimePolicy = legacyOvertimePolicy.name,
        timeOvertimePolicy = timeOvertimePolicy.name,
        scoreOvertimePolicy = scoreOvertimePolicy.name,
        byChoiceMode = byChoiceMode.name,
        teamScoring = teamScoring?.let {
            TeamScoringRequest(
                enabled = true,
                groupMethod = it.groupMethod.name,
                groupCountedResults = it.groupCountedResults,
                overallScopes = it.overallScopes.map { scope -> scope.name }
            )
        } ?: TeamScoringRequest(enabled = false),
        isFinishRegistration = isFinishRegistration,
        discipline = discipline.name,
        runsAggregation = runsAggregation.name,
        mispunchPolicy = mispunchPolicy.name,
        mispunchPenaltySeconds = mispunchPenaltySeconds,
        chipReuse = chipReuse,
        drawMode = drawSettings?.mode?.name,
        drawCorridors = drawSettings?.corridors,
        drawGap = drawSettings?.gap,
        serverUpdatedAt = serverUpdatedAt
    )
}

/**
 * Преобразует доменную модель группы участников в модель запроса для сервера.
 */
fun ParticipantGroup.toRequest(): ParticipantGroupRequest {
    return ParticipantGroupRequest(
        groupId = groupId,
        competitionId = competitionId,
        title = title,
        gender = gender?.name,
        minAge = minAge,
        maxAge = maxAge,
        distanceId = distanceId.takeIf { it != NO_DISTANCE_ID },
        maxParticipants = maxParticipants,
        timeLimitMinutes = timeLimitMinutes,
        scorePenaltyPerMinute = scorePenaltyPerMinute,
        maxLatenessMinutes = maxLatenessMinutes,
        // Клиент поле знает, поэтому шлёт его всегда: 0 — «как у соревнования» (null для сервера — «не менять»).
        teamCountedResults = teamCountedResults ?: 0,
        serverUpdatedAt = serverUpdatedAt
    )
}

fun Distance.toRequest(): DistanceRequest {
    return DistanceRequest(
        distanceId = remoteId,
        competitionId = competitionId,
        name = name,
        lengthMeters = lengthMeters,
        climbMeters = climbMeters,
        controlsCount = controlsCount,
        description = description,
        controlPoints = controlPoints.map { it.toRequest() },
        finishControlPoint = finishControlPoint,
        startControlPoint = startControlPoint,
        // Клиент поле знает, поэтому шлёт его всегда: 0 — «все КП» (null для сервера — «не менять»).
        minControlsCount = minControlsCount ?: 0,
        // Всегда шлём явное значение: null на сервере значит «не менять».
        direction = direction?.name ?: INHERIT_FORMAT,
        byChoiceMode = byChoiceMode?.name ?: INHERIT_FORMAT,
        serverUpdatedAt = serverUpdatedAt
    )
}

fun ControlPoint.toRequest(): ControlPointRequest {
    return ControlPointRequest(
        number = number,
        role = role,
        score = score,
        latitude = latitude,
        longitude = longitude
    )
}

fun OrienteeringParticipant.toRequest(): OrienteeringParticipantRequest {
    return OrienteeringParticipantRequest(
        id = id,
        userId = userId.ifEmpty { null },
        firstName = firstName,
        lastName = lastName,
        groupId = groupId,
        groupName = groupName,
        competitionId = competitionId,
        commandName = commandName.ifEmpty { null },
        startNumber = startNumber.toIntOrNull() ?: 0,
        startTime = startTime,
        chipNumber = chipNumber.toLongOrNull() ?: 0L,
        comment = comment.ifEmpty { null },
        isChipGiven = isChipGiven,
        isOutOfCompetition = isOutOfCompetition,
        serverUpdatedAt = serverUpdatedAt
    )
}

fun OrienteeringResult.toRequest(): OrienteeringResultRequest {
    return OrienteeringResultRequest(
        id = requireNotNull(remoteId) { "OrienteeringResult.remoteId must be assigned before syncing to server" },
        competitionId = competitionId,
        groupId = groupId,
        participantId = participantId,
        startTime = startTime,
        finishTime = finishTime,
        totalTime = totalTime,
        rank = rank,
        status = status.name,
        penaltyTime = penaltyTime,
        totalScore = totalScore,
        scorePenalty = scorePenalty,
        splits = splits?.map { SplitTimeRequest(it.controlPoint, it.timestamp) },
        isEditable = isEditable,
        isEdited = isEdited,
        isStatusManual = isStatusManual,
        readAt = readAt,
        runId = runId,
        chipNumber = chipNumber,
        chipClearTime = chipClearTime,
        serverUpdatedAt = serverUpdatedAt
    )
}
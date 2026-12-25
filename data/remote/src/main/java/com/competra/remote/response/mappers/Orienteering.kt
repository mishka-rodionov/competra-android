package com.competra.remote.response.mappers

import com.competra.domain.models.Gender
import com.competra.domain.models.cyclic_event.groupGenderRestriction
import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.Distance
import com.competra.domain.models.orienteering.DistanceMap
import com.competra.domain.models.orienteering.NO_DISTANCE_ID
import com.competra.domain.models.orienteering.coordinatesOrNull
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.ControlPoint
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.domain.models.orienteering.OvertimePolicy
import com.competra.domain.models.orienteering.SplitTime
import com.competra.remote.response.orienteering.toDomain
import com.competra.remote.response.orienteering.ControlPointResponse
import com.competra.remote.response.orienteering.DistanceResponse
import com.competra.remote.response.orienteering.OrienteeringCompetitionResponse
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.ranksByScore
import com.competra.domain.models.orienteering.resolveOvertimePolicies
import com.competra.domain.models.orienteering.DrawMode
import com.competra.domain.models.orienteering.DrawSettings
import com.competra.remote.response.orienteering.OrienteeringParticipantResponse
import com.competra.remote.response.orienteering.OrienteeringResultResponse
import com.competra.domain.models.orienteering.CompetitionDiscipline
import com.competra.domain.models.orienteering.MispunchPolicy
import com.competra.domain.models.orienteering.RunsAggregation
import com.competra.remote.response.orienteering.ParticipantGroupResponse

/**
 * Преобразует ответ сервера по соревнованию по ориентированию в доменную модель.
 */
fun OrienteeringCompetitionResponse.toDomain(): OrienteeringCompetition {
    val drawSettings = DrawMode.fromStringOrNull(drawMode)?.let { DrawSettings(it, drawCorridors, drawGap) }
    val competitionDirection = OrienteeringDirection.valueOf(direction)
    val competitionByChoiceMode = ByChoiceMode.fromString(byChoiceMode)
    // Политики КВ по виду дистанции; у соревнований до формата на дистанции их нет — разбираем legacy.
    val (timePolicy, scorePolicy) = resolveOvertimePolicies(
        legacy = overtimePolicy?.let { OvertimePolicy.fromString(it) },
        time = timeOvertimePolicy?.let { OvertimePolicy.fromString(it) },
        score = scoreOvertimePolicy?.let { OvertimePolicy.fromString(it) },
        competitionRanksByScore = ranksByScore(competitionDirection, competitionByChoiceMode)
    )
    return OrienteeringCompetition(
        competitionId = competitionId,
        competition = competition.toDomain(),
        direction = competitionDirection,
        punchingSystem = punchingSystem,
        startTimeMode = startTimeMode,
        countdownTimer = countdownTimer,
        startTime = startTime,
        startIntervalSeconds = startIntervalSeconds,
        controlTimeMinutes = controlTimeMinutes,
        timeOvertimePolicy = timePolicy,
        scoreOvertimePolicy = scorePolicy,
        byChoiceMode = competitionByChoiceMode,
        teamScoring = teamScoring?.toDomain(),
        isFinishRegistration = isFinishRegistration ?: false,
        discipline = CompetitionDiscipline.fromString(discipline),
        runsAggregation = RunsAggregation.fromString(runsAggregation),
        mispunchPolicy = MispunchPolicy.fromString(mispunchPolicy),
        mispunchPenaltySeconds = mispunchPenaltySeconds,
        chipReuse = chipReuse ?: false,
        // Флаг жеребьёвки на сервере не хранится — восстанавливаем его по сохранённому режиму,
        // иначе синхронизация сбрасывала бы его.
        isDrawConducted = drawSettings != null,
        drawSettings = drawSettings,
        serverUpdatedAt = updatedAt.takeIf { it > 0L }
    )
}

/**
 * Преобразует ответ сервера по группе участников в доменную модель.
 * groupId из ответа — UUID строка, сохраняется в remoteId.
 * Локальный groupId неизвестен на этом уровне, устанавливается при zip-сопоставлении.
 */
fun ParticipantGroupResponse.toDomain() : ParticipantGroup {
    return ParticipantGroup(
        groupId = 0L,
        competitionId = "",
        title = title,
        // Веб пишет пол группы как "M"/"F" — без этого такие группы теряли бы пол, а при
        // редактировании на Android он затирался бы при синхронизации.
        gender = gender?.let { raw -> groupGenderRestriction(raw) ?: Gender.entries.firstOrNull { it.name == raw } },
        minAge = minAge,
        maxAge = maxAge,
        distanceId = distanceId ?: NO_DISTANCE_ID,
        maxParticipants = maxParticipants,
        timeLimitMinutes = timeLimitMinutes,
        scorePenaltyPerMinute = scorePenaltyPerMinute,
        maxLatenessMinutes = maxLatenessMinutes,
        teamCountedResults = teamCountedResults,
        remoteId = groupId,
        isSynced = true,
        lastModified = System.currentTimeMillis(),
        serverUpdatedAt = updatedAt.takeIf { it > 0L }
    )
}

/**
 * Преобразует ответ сервера по дистанции в доменную модель.
 * competitionId — UUID соревнования (единый id на клиенте и сервере).
 */
fun DistanceResponse.toDomain(competitionId: String): Distance {
    return Distance(
        remoteId = id,
        competitionId = competitionId,
        name = name,
        lengthMeters = lengthMeters,
        climbMeters = climbMeters,
        controlsCount = controlsCount,
        description = description,
        isSynced = true,
        serverUpdatedAt = updatedAt.takeIf { it > 0L },
        controlPoints = controlPoints.map { it.toDomain() },
        finishControlPoint = finishControlPoint,
        startControlPoint = startControlPoint,
        startPosition = coordinatesOrNull(startLatitude, startLongitude),
        finishPosition = coordinatesOrNull(finishLatitude, finishLongitude),
        minControlsCount = minControlsCount,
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

/**
 * Преобразует ответ сервера по контрольному пункту в доменную модель.
 */
fun ControlPointResponse.toDomain() : ControlPoint {
    return ControlPoint(
        number = number,
        role = role,
        score = score,
        latitude = latitude,
        longitude = longitude
    )
}

/**
 * Преобразует ответ сервера по участнику в доменную модель.
 */
fun OrienteeringParticipantResponse.toDomain(): OrienteeringParticipant {
    return OrienteeringParticipant(
        id = id.orEmpty(),
        userId = userId.orEmpty(),
        firstName = firstName.orEmpty(),
        lastName = lastName.orEmpty(),
        groupId = groupId ?: 0L,
        groupName = groupName.orEmpty(),
        competitionId = competitionId.orEmpty(),
        commandName = commandName.orEmpty(),
        // 0 — номер ещё не назначен (самостоятельная регистрация до жеребьёвки)
        startNumber = startNumber?.takeUnless { it == "0" }.orEmpty(),
        startTime = startTime ?: 0L,
        chipNumber = chipNumber.orEmpty(),
        comment = comment.orEmpty(),
        isChipGiven = isChipGiven ?: false,
        isOutOfCompetition = isOutOfCompetition ?: false,
        isSynced = true,
        remoteId = id,    // server id сохраняем для последующего upsert
        serverUpdatedAt = updatedAt.takeIf { it > 0L }
    )
}

/**
 * Преобразует ответ сервера по результату в доменную модель.
 */
fun OrienteeringResultResponse.toDomain(): OrienteeringResult {
    return OrienteeringResult(
        remoteId = id,
        competitionId = competitionId,
        groupId = groupId,
        participantId = participantId,
        startTime = startTime,
        finishTime = finishTime,
        totalTime = totalTime,
        status = try { ResultStatus.valueOf(status) } catch (e: Exception) { ResultStatus.DNS },
        penaltyTime = penaltyTime,
        totalScore = totalScore,
        scorePenalty = scorePenalty,
        rank = rank,
        splits = splits?.map { SplitTime(it.controlPoint, it.timestamp) },
        isEditable = isEditable,
        isEdited = isEdited,
        isStatusManual = isStatusManual ?: false,
        readAt = readAt,
        runId = runId,
        chipNumber = chipNumber,
        chipClearTime = chipClearTime,
        isSynced = true,
        serverUpdatedAt = updatedAt.takeIf { it > 0L }
    )
}

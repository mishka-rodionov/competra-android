package com.competra.remote.response.mappers

import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.ChipAssignment
import com.competra.domain.models.orienteering.ChipIssuedWhere
import com.competra.domain.models.orienteering.ChipReleaseReason
import com.competra.domain.models.orienteering.CompetitionRun
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.GroupRunStanding
import com.competra.domain.models.orienteering.RunGroupDistance
import com.competra.domain.models.orienteering.RunStandingCell
import com.competra.domain.models.orienteering.RunStandingRow
import com.competra.domain.models.orienteering.RunStandings
import com.competra.remote.request.orienteering.ChipAssignmentRequest
import com.competra.remote.request.orienteering.CompetitionRunRequest
import com.competra.remote.request.orienteering.RunGroupDistanceRequest
import com.competra.remote.request.orienteering.SaveCompetitionRunsRequest
import com.competra.remote.response.orienteering.ChipAssignmentResponse
import com.competra.remote.response.orienteering.CompetitionRunResponse
import com.competra.remote.response.orienteering.CompetitionRunsResponse
import com.competra.remote.response.orienteering.RunStandingsResponse

/** Заходы с сервера; id групп и дистанций в сетке — серверные. */
fun CompetitionRunsResponse.toDomain(): CompetitionRuns = CompetitionRuns(
    runs = runs.map { it.toDomain() },
    grid = groupDistances.map { RunGroupDistance(it.runId, it.groupId, it.distanceId) }
)

fun CompetitionRunResponse.toDomain() = CompetitionRun(id, competitionId, orderIndex, title, counted)

/** Запрос сохранения заходов; в [runs] id групп и дистанций уже серверные. */
fun CompetitionRuns.toRequest(competitionId: String) = SaveCompetitionRunsRequest(
    competitionId = competitionId,
    runs = runs.map { CompetitionRunRequest(it.id, it.orderIndex, it.title, it.counted) },
    groupDistances = grid.map { RunGroupDistanceRequest(it.runId, it.groupId, it.distanceId) }
)

fun ChipAssignmentResponse.toDomain() = ChipAssignment(
    id = id,
    competitionId = competitionId,
    chipNumber = chipNumber,
    participantId = participantId,
    runId = runId,
    issuedAt = issuedAt,
    issuedWhere = ChipIssuedWhere.fromString(issuedWhere),
    releasedAt = releasedAt,
    releaseReason = ChipReleaseReason.fromStringOrNull(releaseReason),
    resultId = resultId,
    isSynced = true,
    serverUpdatedAt = updatedAt.takeIf { it > 0L }
)

fun ChipAssignment.toRequest() = ChipAssignmentRequest(
    id = id,
    competitionId = competitionId,
    chipNumber = chipNumber,
    participantId = participantId,
    runId = runId,
    issuedAt = issuedAt,
    issuedWhere = issuedWhere.name,
    releasedAt = releasedAt,
    releaseReason = releaseReason?.name,
    resultId = resultId
)

private fun statusOf(raw: String?): ResultStatus? = ResultStatus.entries.firstOrNull { it.name == raw }

fun RunStandingsResponse.toDomain() = RunStandings(
    runs = runs.map { it.toDomain() }.sortedBy { it.orderIndex },
    groups = groups.map { group ->
        GroupRunStanding(
            groupId = group.groupId,
            title = group.title,
            runIds = group.runIds,
            rows = group.rows.map { row ->
                RunStandingRow(
                    participantId = row.participantId,
                    firstName = row.firstName,
                    lastName = row.lastName,
                    commandName = row.commandName,
                    isOutOfCompetition = row.isOutOfCompetition,
                    status = statusOf(row.status) ?: ResultStatus.DNS,
                    totalSeconds = row.totalSeconds,
                    rank = row.rank,
                    runs = row.runs.map { RunStandingCell(
                        it.runId,
                        statusOf(it.status),
                        it.totalTime,
                        it.penaltyTime,
                        it.rank
                    ) }
                )
            }
        )
    }
)

package com.competra.remote.response.orienteering

/** Заходы и сетка соревнования (`GET event/orienteering/runs`). Id групп и дистанций — серверные. */
data class CompetitionRunsResponse(
    val competitionId: String,
    val runs: List<CompetitionRunResponse> = emptyList(),
    val groupDistances: List<RunGroupDistanceResponse> = emptyList()
)

data class CompetitionRunResponse(
    val id: String,
    val competitionId: String,
    val orderIndex: Int,
    val title: String,
    val counted: Boolean = true,
    val updatedAt: Long = 0L
)

data class RunGroupDistanceResponse(
    val runId: String,
    val groupId: Long,
    val distanceId: Long
)

/** Привязка чипа с сервера. */
data class ChipAssignmentResponse(
    val id: String,
    val competitionId: String,
    val chipNumber: Long,
    val participantId: String,
    val runId: String? = null,
    val issuedAt: Long,
    val issuedWhere: String,
    val releasedAt: Long? = null,
    val releaseReason: String? = null,
    val resultId: String? = null,
    val isDeleted: Boolean = false,
    val updatedAt: Long = 0L
)

/** Результаты по заходам и итог (`GET event/orienteering/competitions/{id}/standings`, публичный). */
data class RunStandingsResponse(
    val competitionId: String,
    val runs: List<CompetitionRunResponse> = emptyList(),
    val groups: List<GroupRunStandingResponse> = emptyList()
)

data class GroupRunStandingResponse(
    val groupId: Long,
    val title: String,
    val runIds: List<String> = emptyList(),
    val rows: List<RunStandingRowResponse> = emptyList()
)

data class RunStandingRowResponse(
    val participantId: String,
    val firstName: String = "",
    val lastName: String = "",
    val commandName: String? = null,
    val isOutOfCompetition: Boolean = false,
    val status: String,
    val totalSeconds: Long? = null,
    val rank: Int? = null,
    val runs: List<RunStandingCellResponse> = emptyList()
)

data class RunStandingCellResponse(
    val runId: String,
    val status: String? = null,
    val totalTime: Long? = null,
    val penaltyTime: Long = 0,
    val rank: Int? = null
)

package com.competra.remote.request.orienteering

/**
 * Заходы соревнования и сетка «группа × заход → дистанция» целиком (`POST event/orienteering/save/runs`).
 * Id групп и дистанций — серверные. Заходы, которых нет в [runs], сервер помечает удалёнными.
 */
data class SaveCompetitionRunsRequest(
    val competitionId: String,
    val runs: List<CompetitionRunRequest>,
    val groupDistances: List<RunGroupDistanceRequest>
)

data class CompetitionRunRequest(
    val id: String,
    val orderIndex: Int,
    val title: String,
    val counted: Boolean
)

data class RunGroupDistanceRequest(
    val runId: String,
    val groupId: Long,
    val distanceId: Long
)

/** Привязка чипа (`POST event/orienteering/save/chip-assignments`, пакетом). */
data class ChipAssignmentRequest(
    val id: String,
    val competitionId: String,
    val chipNumber: Long,
    val participantId: String,
    val runId: String?,
    val issuedAt: Long,
    val issuedWhere: String,
    val releasedAt: Long?,
    val releaseReason: String?,
    val resultId: String?,
    val isDeleted: Boolean = false
)

package com.competra.domain.models.orienteering

import com.competra.domain.models.ResultStatus

/**
 * Публичные результаты соревнования с заходами (сервер, `GET competitions/{id}/standings`): по каждой
 * группе — итог и результат в каждом заходе. Для экранов, где нет локальной БД (детали события).
 */
data class RunStandings(
    val runs: List<CompetitionRun>,
    val groups: List<GroupRunStanding>
)

/** Группа: заходы, в которых она бежит, и строки участников (с местом — первыми). */
data class GroupRunStanding(
    val groupId: Long,
    val title: String,
    val runIds: List<String>,
    val rows: List<RunStandingRow>
)

/** Итог участника ([status], [totalSeconds], [rank]) и его результаты по заходам. */
data class RunStandingRow(
    val participantId: String,
    val firstName: String,
    val lastName: String,
    val commandName: String?,
    val isOutOfCompetition: Boolean,
    val status: ResultStatus,
    val totalSeconds: Long?,
    val rank: Int?,
    val runs: List<RunStandingCell>
) {
    fun cell(runId: String): RunStandingCell? = runs.firstOrNull { it.runId == runId }
}

/** Результат в заходе; [status] = null — результата нет. Время и штраф — секунды. */
data class RunStandingCell(
    val runId: String,
    val status: ResultStatus?,
    val totalTime: Long?,
    val penaltyTime: Long,
    val rank: Int?
)

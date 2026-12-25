package com.competra.domain.repository.orienteering

import com.competra.domain.models.orienteering.ChipAssignment
import com.competra.domain.models.orienteering.CompetitionRuns
import kotlinx.coroutines.flow.Flow

/**
 * Локальное хранилище заходов соревнования, сетки «группа × заход → дистанция» и привязок чипов
 * (docs/specs/labyrinth.md, docs/specs/chip-reuse.md). Id групп и дистанций в сетке — локальные.
 */
interface CompetitionRunLocalRepository {

    /** Заходы (без удалённых) и сетка соревнования; пусто — соревнование без заходов. */
    suspend fun getRuns(competitionId: String): CompetitionRuns

    fun observeRuns(competitionId: String): Flow<CompetitionRuns>

    /**
     * Сохраняет заходы и сетку соревнования целиком.
     *
     * @param markUnsynced true — правка организатора (уйдёт на сервер, убранные заходы помечаются
     * удалёнными); false — данные с сервера (сохраняются как синхронизированные).
     */
    suspend fun saveRuns(competitionId: String, runs: CompetitionRuns, markUnsynced: Boolean = true)

    /** Соревнования, чьи заходы или сетка ждут выгрузки. */
    suspend fun getCompetitionIdsWithUnsyncedRuns(): List<String>

    /** Есть ли у соревнования невыгруженные изменения заходов (тогда pull их не перетирает). */
    suspend fun hasUnsyncedRuns(competitionId: String): Boolean

    /** После выгрузки: удалённые заходы стираются, остальные помечаются синхронизированными. */
    suspend fun markRunsSynced(competitionId: String, serverUpdatedAt: Long?)

    /** Привязки чипов соревнования (активные и закрытые). */
    suspend fun getAssignments(competitionId: String): List<ChipAssignment>

    fun observeAssignments(competitionId: String): Flow<List<ChipAssignment>>

    /** Сохраняет привязки как изменённые на телефоне (уйдут на сервер). */
    suspend fun saveAssignments(assignments: List<ChipAssignment>)

    suspend fun getUnsyncedAssignments(): List<ChipAssignment>

    /**
     * Принимает привязки с сервера («побеждает сервер», chip-reuse.md): запись заменяет локальную,
     * если у той нет невыгруженных изменений или сервер её исправил (её id есть в [acceptedIds]).
     *
     * @param acceptedIds привязки, которые сервер только что принял от этого телефона.
     */
    suspend fun mergeAssignmentsFromServer(assignments: List<ChipAssignment>, acceptedIds: Set<String> = emptySet())
}

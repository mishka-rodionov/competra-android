package com.competra.local.repository

import com.competra.domain.models.orienteering.ChipAssignment
import com.competra.domain.models.orienteering.ChipIssuedWhere
import com.competra.domain.models.orienteering.ChipReleaseReason
import com.competra.domain.models.orienteering.CompetitionRun
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.RunGroupDistance
import com.competra.domain.repository.orienteering.CompetitionRunLocalRepository
import com.competra.local.dao.orienteering.CompetitionRunDao
import com.competra.local.entities.orienteering.ChipAssignmentEntity
import com.competra.local.entities.orienteering.CompetitionRunEntity
import com.competra.local.entities.orienteering.RunGroupDistanceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** [CompetitionRunLocalRepository] поверх Room. */
class CompetitionRunLocalRepositoryImpl(
    private val dao: CompetitionRunDao,
) : CompetitionRunLocalRepository {

    override suspend fun getRuns(competitionId: String): CompetitionRuns =
        toRuns(dao.getRuns(competitionId), dao.getGrid(competitionId))

    override fun observeRuns(competitionId: String): Flow<CompetitionRuns> =
        combine(dao.observeRuns(competitionId), dao.observeGrid(competitionId), ::toRuns)

    override suspend fun saveRuns(competitionId: String, runs: CompetitionRuns, markUnsynced: Boolean) {
        val previous = dao.getAllRuns(competitionId).associateBy { it.id }
        dao.replaceAll(
            competitionId = competitionId,
            runs = runs.runs.map { run ->
                CompetitionRunEntity(
                    id = run.id,
                    competitionId = competitionId,
                    orderIndex = run.orderIndex,
                    title = run.title,
                    counted = run.counted,
                    isSynced = !markUnsynced,
                    serverUpdatedAt = previous[run.id]?.serverUpdatedAt
                )
            },
            grid = runs.grid.map { RunGroupDistanceEntity(it.runId, it.groupId, it.distanceId, competitionId) },
            keepDeleted = markUnsynced
        )
    }

    override suspend fun getCompetitionIdsWithUnsyncedRuns(): List<String> = dao.getUnsyncedCompetitionIds()

    override suspend fun hasUnsyncedRuns(competitionId: String): Boolean =
        dao.getAllRuns(competitionId).any { !it.isSynced }

    override suspend fun markRunsSynced(competitionId: String, serverUpdatedAt: Long?) {
        dao.purgeDeleted(competitionId)
        dao.markSynced(competitionId, serverUpdatedAt)
    }

    override suspend fun getAssignments(competitionId: String): List<ChipAssignment> =
        dao.getAssignments(competitionId).map { it.toDomain() }

    override fun observeAssignments(competitionId: String): Flow<List<ChipAssignment>> =
        dao.observeAssignments(competitionId).map { list -> list.map { it.toDomain() } }

    override suspend fun saveAssignments(assignments: List<ChipAssignment>) =
        dao.upsertAssignments(assignments.map { it.copy(isSynced = false).toEntity() })

    override suspend fun getUnsyncedAssignments(): List<ChipAssignment> =
        dao.getUnsyncedAssignments().map { it.toDomain() }

    override suspend fun mergeAssignmentsFromServer(assignments: List<ChipAssignment>, acceptedIds: Set<String>) {
        val toSave = assignments.filter { server ->
            val local = dao.getAssignment(server.id)
            local == null || local.isSynced || server.id in acceptedIds
        }
        dao.upsertAssignments(toSave.map { it.copy(isSynced = true).toEntity() })
    }

    private fun toRuns(runs: List<CompetitionRunEntity>, grid: List<RunGroupDistanceEntity>): CompetitionRuns {
        val runIds = runs.map { it.id }.toSet()
        return CompetitionRuns(
            runs = runs.map { CompetitionRun(it.id, it.competitionId, it.orderIndex, it.title, it.counted) },
            grid = grid.filter { it.runId in runIds }.map { RunGroupDistance(it.runId, it.groupId, it.distanceId) }
        )
    }
}

private fun ChipAssignmentEntity.toDomain() = ChipAssignment(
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
    isSynced = isSynced,
    serverUpdatedAt = serverUpdatedAt
)

private fun ChipAssignment.toEntity() = ChipAssignmentEntity(
    id = id,
    competitionId = competitionId,
    chipNumber = chipNumber,
    participantId = participantId,
    runId = runId,
    issuedAt = issuedAt,
    issuedWhere = issuedWhere.name,
    releasedAt = releasedAt,
    releaseReason = releaseReason?.name,
    resultId = resultId,
    isSynced = isSynced,
    serverUpdatedAt = serverUpdatedAt
)

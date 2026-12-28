package com.competra.remote.repository.diary

import com.competra.domain.models.diary.Season
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.models.diary.TrainingPhase
import com.competra.domain.repository.diary.SeasonRemoteRepository
import com.competra.remote.datasource.diary.SeasonRemoteDataSource
import com.competra.remote.request.diary.SeasonRequest
import com.competra.remote.request.diary.TrainingBlockRequest
import com.competra.remote.response.diary.SeasonResponse
import com.competra.remote.response.diary.TrainingBlockResponse
import java.time.LocalDate

/** Реализация [SeasonRemoteRepository] на Retrofit. */
class SeasonRemoteRepositoryImpl(private val dataSource: SeasonRemoteDataSource) : SeasonRemoteRepository {

    override suspend fun saveSeasons(seasons: List<Season>): Result<List<Season>> =
        dataSource.saveSeasons(seasons.map { it.toRequest() }).mapCatching { response ->
            seasons.zip(response.result!!) { local, server -> server.toDomain()?.copy(id = local.id) ?: local }
        }

    override suspend fun getSeasons(): Result<List<Season>> =
        dataSource.getSeasons().mapCatching { it.result!!.mapNotNull { season -> season.toDomain() } }

    override suspend fun deleteSeason(remoteId: Long): Result<Unit> = dataSource.deleteSeason(remoteId).mapCatching { }

    override suspend fun saveBlocks(blocks: List<TrainingBlock>): Result<List<TrainingBlock>> =
        dataSource.saveBlocks(blocks.map { it.toRequest() }).mapCatching { response ->
            blocks.zip(response.result!!) { local, server ->
                server.toDomain()?.copy(id = local.id, seasonId = local.seasonId.takeIf { server.seasonId != null }) ?: local
            }
        }

    override suspend fun getBlocks(): Result<List<TrainingBlock>> =
        dataSource.getBlocks().mapCatching { it.result!!.mapNotNull { block -> block.toDomain() } }

    override suspend fun deleteBlock(remoteId: Long): Result<Unit> = dataSource.deleteBlock(remoteId).mapCatching { }

    private fun Season.toRequest() = SeasonRequest(remoteId, title, startDate.toString(), endDate.toString(), goal)

    private fun SeasonResponse.toDomain(): Season? {
        val start = runCatching { LocalDate.parse(startDate) }.getOrNull() ?: return null
        val end = runCatching { LocalDate.parse(endDate) }.getOrNull() ?: return null
        return Season(
            remoteId = id,
            title = title,
            startDate = start,
            endDate = end,
            goal = goal,
            isSynced = true,
            isDeleted = isDeleted,
            serverUpdatedAt = updatedAt.takeIf { it > 0L }
        )
    }

    private fun TrainingBlock.toRequest() = TrainingBlockRequest(
        trainingBlockId = remoteId,
        seasonId = seasonRemoteId,
        startDate = startDate.toString(),
        endDate = endDate.toString(),
        phase = phase.name,
        title = title,
        targetWeeklyDurationSeconds = targetWeeklyDurationSeconds,
        targetZoneShare = targetZoneShare,
        notes = notes
    )

    /** Незнакомая фаза — блок пропускается (раздел 9.5 спеки). */
    private fun TrainingBlockResponse.toDomain(): TrainingBlock? {
        val phaseValue = TrainingPhase.fromName(phase) ?: return null
        val start = runCatching { LocalDate.parse(startDate) }.getOrNull() ?: return null
        val end = runCatching { LocalDate.parse(endDate) }.getOrNull() ?: return null
        return TrainingBlock(
            remoteId = id, seasonRemoteId = seasonId, startDate = start, endDate = end, phase = phaseValue, title = title,
            targetWeeklyDurationSeconds = targetWeeklyDurationSeconds, targetZoneShare = targetZoneShare, notes = notes,
            isSynced = true, isDeleted = isDeleted, serverUpdatedAt = updatedAt.takeIf { it > 0L }
        )
    }
}

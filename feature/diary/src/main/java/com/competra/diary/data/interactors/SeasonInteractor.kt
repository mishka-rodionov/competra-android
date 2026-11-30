package com.competra.diary.data.interactors

import android.content.Context
import com.competra.core.sync.WorkoutSyncBootstrap
import com.competra.domain.models.diary.Season
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.repository.diary.SeasonLocalRepository
import kotlinx.coroutines.flow.Flow

/** Сезоны и блоки плана (этап 3а): правки — в Room, следом синк дневника тем же воркером. */
class SeasonInteractor(
    private val localRepository: SeasonLocalRepository,
    private val context: Context
) {
    fun observeSeasons(): Flow<List<Season>> = localRepository.observeSeasons()
    fun observeBlocks(): Flow<List<TrainingBlock>> = localRepository.observeBlocks()
    suspend fun getActiveBlocks(): List<TrainingBlock> = localRepository.getActiveBlocks()
    suspend fun getSeason(id: Long): Season? = localRepository.getSeason(id)
    suspend fun getBlock(id: Long): TrainingBlock? = localRepository.getBlock(id)

    suspend fun saveSeason(season: Season): Result<Season> =
        localRepository.saveSeason(season).onSuccess { WorkoutSyncBootstrap.enqueue(context) }

    suspend fun deleteSeason(id: Long): Result<Unit> =
        localRepository.markSeasonDeleted(id).onSuccess { WorkoutSyncBootstrap.enqueue(context) }

    suspend fun saveBlock(block: TrainingBlock): Result<TrainingBlock> =
        localRepository.saveBlock(block).onSuccess { WorkoutSyncBootstrap.enqueue(context) }

    suspend fun deleteBlock(id: Long): Result<Unit> =
        localRepository.markBlockDeleted(id).onSuccess { WorkoutSyncBootstrap.enqueue(context) }
}

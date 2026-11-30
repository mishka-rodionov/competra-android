package com.competra.domain.repository.diary

import com.competra.domain.models.diary.Season
import com.competra.domain.models.diary.TrainingBlock
import kotlinx.coroutines.flow.Flow

/**
 * Локальный репозиторий сезонов и блоков плана (этап 3а). `markUnsynced` — как у [PlannedSessionLocalRepository]:
 * true — путь UI, false — путь синка.
 */
interface SeasonLocalRepository {

    suspend fun saveSeason(season: Season, markUnsynced: Boolean = true): Result<Season>
    suspend fun getSeason(id: Long): Season?
    suspend fun getSeasonByRemoteId(remoteId: Long): Season?

    /** Неудалённые сезоны. */
    fun observeSeasons(): Flow<List<Season>>

    /** Мягко удаляет сезон; его блоки остаются вне сезона. */
    suspend fun markSeasonDeleted(id: Long): Result<Unit>
    suspend fun getUnsyncedSeasons(): List<Season>
    suspend fun getAllSeasons(): List<Season>

    /** Физически удаляет сезон (после удаления на сервере), блоки отвязываются. */
    suspend fun purgeSeason(id: Long)

    suspend fun saveBlock(block: TrainingBlock, markUnsynced: Boolean = true): Result<TrainingBlock>
    suspend fun getBlock(id: Long): TrainingBlock?

    /** Неудалённые блоки. */
    fun observeBlocks(): Flow<List<TrainingBlock>>
    suspend fun getActiveBlocks(): List<TrainingBlock>
    suspend fun markBlockDeleted(id: Long): Result<Unit>
    suspend fun getUnsyncedBlocks(): List<TrainingBlock>
    suspend fun getAllBlocks(): List<TrainingBlock>
    suspend fun purgeBlock(id: Long)
}

/** Удалённый репозиторий сезонов и блоков (eSport `/diary/seasons`, `/diary/training-blocks`). */
interface SeasonRemoteRepository {

    /** Batch upsert; ответ — в том же порядке, локальные id сохранены. */
    suspend fun saveSeasons(seasons: List<Season>): Result<List<Season>>

    /** Все сезоны, включая удалённые. */
    suspend fun getSeasons(): Result<List<Season>>
    suspend fun deleteSeason(remoteId: Long): Result<Unit>

    /** Batch upsert; серверный id сезона — [TrainingBlock.seasonRemoteId]. */
    suspend fun saveBlocks(blocks: List<TrainingBlock>): Result<List<TrainingBlock>>

    /** Все блоки, включая удалённые; сезон — в [TrainingBlock.seasonRemoteId]. */
    suspend fun getBlocks(): Result<List<TrainingBlock>>
    suspend fun deleteBlock(remoteId: Long): Result<Unit>
}

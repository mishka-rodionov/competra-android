package com.competra.local.repository.diary

import com.competra.domain.models.diary.Season
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.repository.diary.SeasonLocalRepository
import com.competra.local.dao.diary.SeasonDao
import com.competra.local.mappers.toDomain
import com.competra.local.mappers.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Реализация [SeasonLocalRepository] на Room. */
class SeasonLocalRepositoryImpl(private val dao: SeasonDao) : SeasonLocalRepository {

    private fun now() = System.currentTimeMillis()

    override suspend fun saveSeason(season: Season, markUnsynced: Boolean): Result<Season> = runCatching {
        val toSave = if (markUnsynced) season.copy(isSynced = false, lastModified = now(), syncError = null) else season
        val id = dao.insertSeason(toSave.toEntity())
        dao.getSeason(id)?.toDomain() ?: error("Failed to fetch saved season $id")
    }

    override suspend fun getSeason(id: Long): Season? = dao.getSeason(id)?.toDomain()

    override suspend fun getSeasonByRemoteId(remoteId: Long): Season? = dao.getSeasonByRemoteId(remoteId)?.toDomain()

    override fun observeSeasons(): Flow<List<Season>> = dao.observeSeasons().map { list -> list.mapNotNull { it.toDomain() } }

    override suspend fun markSeasonDeleted(id: Long): Result<Unit> = runCatching<Unit> {
        val existing = dao.getSeason(id) ?: return@runCatching
        dao.insertSeason(existing.copy(isDeleted = true, isSynced = false, lastModified = now()))
        dao.clearBlockSeason(id)
    }

    override suspend fun getUnsyncedSeasons(): List<Season> = dao.getUnsyncedSeasons().mapNotNull { it.toDomain() }

    override suspend fun getAllSeasons(): List<Season> = dao.getAllSeasons().mapNotNull { it.toDomain() }

    override suspend fun purgeSeason(id: Long) = dao.purgeSeason(id)

    override suspend fun saveBlock(block: TrainingBlock, markUnsynced: Boolean): Result<TrainingBlock> = runCatching {
        val toSave = if (markUnsynced) block.copy(isSynced = false, lastModified = now(), syncError = null) else block
        val id = dao.insertBlock(toSave.toEntity())
        dao.getBlock(id)?.toDomain() ?: error("Failed to fetch saved block $id")
    }

    override suspend fun getBlock(id: Long): TrainingBlock? = dao.getBlock(id)?.toDomain()

    override fun observeBlocks(): Flow<List<TrainingBlock>> = dao.observeBlocks().map { list -> list.mapNotNull { it.toDomain() } }

    override suspend fun getActiveBlocks(): List<TrainingBlock> = dao.getActiveBlocks().mapNotNull { it.toDomain() }

    override suspend fun markBlockDeleted(id: Long): Result<Unit> = runCatching<Unit> {
        val existing = dao.getBlock(id) ?: return@runCatching
        dao.insertBlock(existing.copy(isDeleted = true, isSynced = false, lastModified = now()))
    }

    override suspend fun getUnsyncedBlocks(): List<TrainingBlock> = dao.getUnsyncedBlocks().mapNotNull { it.toDomain() }

    override suspend fun getAllBlocks(): List<TrainingBlock> = dao.getAllBlocks().mapNotNull { it.toDomain() }

    override suspend fun purgeBlock(id: Long) = dao.deleteBlock(id)
}

package com.competra.local.dao.diary

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.competra.local.entities.diary.SeasonEntity
import com.competra.local.entities.diary.TrainingBlockEntity
import kotlinx.coroutines.flow.Flow

/** Сезоны и блоки плана (этап 3а). */
@Dao
interface SeasonDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeason(season: SeasonEntity): Long

    @Query("SELECT * FROM seasons WHERE id = :id")
    suspend fun getSeason(id: Long): SeasonEntity?

    @Query("SELECT * FROM seasons WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getSeasonByRemoteId(remoteId: Long): SeasonEntity?

    @Query("SELECT * FROM seasons WHERE isDeleted = 0 ORDER BY startDate DESC")
    fun observeSeasons(): Flow<List<SeasonEntity>>

    @Query("SELECT * FROM seasons WHERE isSynced = 0")
    suspend fun getUnsyncedSeasons(): List<SeasonEntity>

    @Query("SELECT * FROM seasons")
    suspend fun getAllSeasons(): List<SeasonEntity>

    @Query("DELETE FROM seasons WHERE id = :id")
    suspend fun deleteSeason(id: Long)

    /** Блоки удалённого сезона остаются вне сезона — без пометки к выгрузке (сервер обнуляет ссылку сам). */
    @Query("UPDATE training_blocks SET seasonId = NULL WHERE seasonId = :seasonId")
    suspend fun clearBlockSeason(seasonId: Long)

    @Transaction
    suspend fun purgeSeason(id: Long) {
        clearBlockSeason(id)
        deleteSeason(id)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlock(block: TrainingBlockEntity): Long

    @Query("SELECT * FROM training_blocks WHERE id = :id")
    suspend fun getBlock(id: Long): TrainingBlockEntity?

    @Query("SELECT * FROM training_blocks WHERE isDeleted = 0 ORDER BY startDate")
    fun observeBlocks(): Flow<List<TrainingBlockEntity>>

    @Query("SELECT * FROM training_blocks WHERE isDeleted = 0 ORDER BY startDate")
    suspend fun getActiveBlocks(): List<TrainingBlockEntity>

    @Query("SELECT * FROM training_blocks WHERE isSynced = 0")
    suspend fun getUnsyncedBlocks(): List<TrainingBlockEntity>

    @Query("SELECT * FROM training_blocks")
    suspend fun getAllBlocks(): List<TrainingBlockEntity>

    @Query("DELETE FROM training_blocks WHERE id = :id")
    suspend fun deleteBlock(id: Long)
}

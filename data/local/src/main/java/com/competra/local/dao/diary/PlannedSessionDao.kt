package com.competra.local.dao.diary

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.competra.local.entities.diary.PlannedSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlannedSessionDao {

    /** На `planned_sessions` нет внешних ключей, поэтому REPLACE не задевает тренировки. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: PlannedSessionEntity): Long

    @Query("SELECT * FROM planned_sessions WHERE id = :id")
    suspend fun getById(id: Long): PlannedSessionEntity?

    @Query("SELECT * FROM planned_sessions WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: Long): PlannedSessionEntity?

    @Query("SELECT * FROM planned_sessions WHERE isDeleted = 0 ORDER BY plannedDate, sortOrder, id")
    fun observeActive(): Flow<List<PlannedSessionEntity>>

    @Query("SELECT * FROM planned_sessions WHERE isDeleted = 0 ORDER BY plannedDate, sortOrder, id")
    suspend fun getActive(): List<PlannedSessionEntity>

    @Query("SELECT * FROM planned_sessions")
    suspend fun getAll(): List<PlannedSessionEntity>

    @Query("SELECT * FROM planned_sessions WHERE isSynced = 0")
    suspend fun getUnsynced(): List<PlannedSessionEntity>

    @Query("DELETE FROM planned_sessions WHERE id = :id")
    suspend fun delete(id: Long)

    /** Обнуляет ссылки тренировок на плановую — без пометки к выгрузке (путь синка). */
    @Query("UPDATE workouts SET plannedSessionId = NULL WHERE plannedSessionId = :id")
    suspend fun clearWorkoutLinks(id: Long)

    /** Физически удаляет плановую и ссылки на неё (после удаления на сервере). */
    @Transaction
    suspend fun purge(id: Long) {
        clearWorkoutLinks(id)
        delete(id)
    }
}

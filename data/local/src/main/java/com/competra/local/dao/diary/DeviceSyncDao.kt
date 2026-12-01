package com.competra.local.dao.diary

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.competra.local.entities.diary.DeviceWorkoutDraftEntity
import com.competra.local.entities.diary.DismissedDeviceRecordEntity
import com.competra.local.entities.diary.WorkoutSourceLinkEntity
import kotlinx.coroutines.flow.Flow

/** Связи тренировок с внешними id, надгробия записей с часов и черновики (`watch-sync.md`, раздел 10.3). */
@Dao
interface DeviceSyncDao {

    @Query("SELECT * FROM workout_source_links WHERE workoutId = :workoutId ORDER BY source, externalId")
    suspend fun getLinks(workoutId: Long): List<WorkoutSourceLinkEntity>

    @Query("SELECT * FROM workout_source_links")
    suspend fun getAllLinks(): List<WorkoutSourceLinkEntity>

    @Query("DELETE FROM workout_source_links WHERE workoutId = :workoutId")
    suspend fun deleteLinks(workoutId: Long)

    /** REPLACE: id, уже связанный с другой тренировкой, переходит к этой. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<WorkoutSourceLinkEntity>)

    /** Связи тренировки становятся ровно [links]. */
    @Transaction
    suspend fun replaceLinks(workoutId: Long, links: List<WorkoutSourceLinkEntity>) {
        deleteLinks(workoutId)
        if (links.isNotEmpty()) insertLinks(links)
    }

    @Query("SELECT * FROM dismissed_device_records")
    suspend fun getDismissed(): List<DismissedDeviceRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDismissed(records: List<DismissedDeviceRecordEntity>)

    @Query("SELECT * FROM device_workout_drafts ORDER BY createdAt")
    fun observeDrafts(): Flow<List<DeviceWorkoutDraftEntity>>

    @Query("SELECT * FROM device_workout_drafts ORDER BY createdAt")
    suspend fun getDrafts(): List<DeviceWorkoutDraftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDraft(draft: DeviceWorkoutDraftEntity)

    @Query("DELETE FROM device_workout_drafts WHERE source = :source AND externalId = :externalId")
    suspend fun deleteDraft(source: String, externalId: String)

    @Query("DELETE FROM device_workout_drafts WHERE duplicateOfWorkoutId = :workoutId")
    suspend fun deleteDraftsFor(workoutId: Long)
}

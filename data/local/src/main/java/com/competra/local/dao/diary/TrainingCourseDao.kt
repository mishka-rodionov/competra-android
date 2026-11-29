package com.competra.local.dao.diary

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.competra.local.entities.diary.TrainingCourseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TrainingCourseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(course: TrainingCourseEntity): Long

    @Query("SELECT * FROM training_courses WHERE id = :id")
    suspend fun getById(id: Long): TrainingCourseEntity?

    @Query("SELECT * FROM training_courses WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: Long): TrainingCourseEntity?

    @Query("SELECT * FROM training_courses WHERE isDeleted = 0 ORDER BY lastModified DESC")
    fun observeActive(): Flow<List<TrainingCourseEntity>>

    @Query("SELECT * FROM training_courses")
    suspend fun getAll(): List<TrainingCourseEntity>

    @Query("SELECT * FROM training_courses WHERE isSynced = 0")
    suspend fun getUnsynced(): List<TrainingCourseEntity>

    @Query("UPDATE training_courses SET mapFilePath = :path WHERE id = :id")
    suspend fun setMapFilePath(id: Long, path: String?)
}

package com.competra.local.dao.diary

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.competra.local.entities.diary.PlanTemplateEntity
import kotlinx.coroutines.flow.Flow

/** Шаблоны недели (этап 3д). */
@Dao
interface PlanTemplateDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: PlanTemplateEntity): Long

    @Query("SELECT * FROM plan_templates WHERE id = :id")
    suspend fun getById(id: Long): PlanTemplateEntity?

    @Query("SELECT * FROM plan_templates WHERE isDeleted = 0 ORDER BY title")
    fun observeActive(): Flow<List<PlanTemplateEntity>>

    @Query("SELECT * FROM plan_templates WHERE isSynced = 0")
    suspend fun getUnsynced(): List<PlanTemplateEntity>

    @Query("SELECT * FROM plan_templates")
    suspend fun getAll(): List<PlanTemplateEntity>

    @Query("DELETE FROM plan_templates WHERE id = :id")
    suspend fun delete(id: Long)
}

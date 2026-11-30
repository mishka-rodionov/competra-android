package com.competra.local.entities.diary

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Сезон дневника (этап 3а). Даты — строки `YYYY-MM-DD`. */
@Entity(
    tableName = "seasons",
    indices = [
        Index(name = "idx_seasons_unsynced", value = ["isSynced"]),
        Index(name = "idx_seasons_remote", value = ["remoteId"])
    ]
)
data class SeasonEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long? = null,
    val title: String,
    val startDate: String,
    val endDate: String,
    val goal: String? = null,
    // Поля синхронизации
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

/**
 * Блок плана (этап 3а). [seasonId] — локальный id сезона (без FK, как у плановых). [targetZoneShare] — доли Z1..Z5
 * строкой `80,10,5,3,2`.
 */
@Entity(
    tableName = "training_blocks",
    indices = [
        Index(name = "idx_training_blocks_unsynced", value = ["isSynced"]),
        Index(name = "idx_training_blocks_remote", value = ["remoteId"]),
        Index(name = "idx_training_blocks_start", value = ["startDate"])
    ]
)
data class TrainingBlockEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long? = null,
    val seasonId: Long? = null,
    val startDate: String,
    val endDate: String,
    val phase: String,
    val title: String? = null,
    val targetWeeklyDurationSeconds: Int? = null,
    val targetZoneShare: String? = null,
    val notes: String? = null,
    // Поля синхронизации
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

package com.competra.local.entities.diary

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Плановая тренировка дневника. День — строка `YYYY-MM-DD` ([plannedDate]), не Unix ms; целевая
 * интенсивность — пара «тип, значение» ([targetIntensityType]: `HEART_RATE_ZONE` / `RPE`).
 * [trainingCourseId] — локальный id тренировочной дистанции азимута (без FK, как у `workouts`).
 */
@Entity(
    tableName = "planned_sessions",
    indices = [
        Index(name = "idx_planned_sessions_unsynced", value = ["isSynced"]),
        Index(name = "idx_planned_sessions_remote", value = ["remoteId"]),
        Index(name = "idx_planned_sessions_date", value = ["plannedDate"])
    ]
)
data class PlannedSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long? = null,
    val plannedDate: String,
    val sportType: String,
    val workoutType: String,
    val trainingKind: String,
    val title: String? = null,
    val description: String? = null,
    val targetDurationSeconds: Int? = null,
    val targetDistanceMeters: Int? = null,
    val targetIntensityType: String? = null,
    val targetIntensityValue: Int? = null,
    val trainingCourseId: Long? = null,
    val sortOrder: Int = 0,
    // Старты в плане (этап 3в): приоритет A/B/C, соревнование Competra и день многодневки
    val racePriority: String? = null,
    val sourceCompetitionId: String? = null,
    val sourceDay: Int? = null,
    // Пропуск с причиной (этап 3г)
    val skipReason: String? = null,
    val skipNote: String? = null,
    // Поля синхронизации
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

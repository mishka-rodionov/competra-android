package com.competra.local.entities.diary

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "workouts",
    indices = [
        Index(name = "idx_workouts_unsynced", value = ["isSynced"]),
        Index(name = "idx_workouts_planned_session", value = ["plannedSessionId"])
    ]
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long? = null,
    val sportType: String,
    val status: String,
    val scheduledDate: Long? = null,
    val startedAt: Long? = null,
    val durationSeconds: Int? = null,
    val distanceMeters: Int? = null,
    val elevationGainMeters: Int? = null,
    val notes: String? = null,
    val trackEncoded: String? = null,
    val hrEncoded: String? = null,
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    // Тренировка азимута
    val trainingKind: String = "REGULAR",
    val trainingCourseId: Long? = null,
    val azimuthMode: String? = null,
    val corridorHalfWidthMeters: Int? = null,
    val medianGpsAccuracyMeters: Double? = null,
    // План и нагрузка: локальный id плановой (без FK, как trainingCourseId), тип тренировки, RPE 1–10
    val plannedSessionId: Long? = null,
    val workoutType: String? = null,
    val rpe: Int? = null,
    // Источник (этап 3в, watch-sync И1): APP / MANUAL / FILE / COMPETITION / HEALTH_CONNECT / POLAR, внешний id и соревнование тренировки-старта
    val source: String? = null,
    val externalId: String? = null,
    val sourceCompetitionId: String? = null,
    // Кто записал тренировку у источника (watch-sync.md): «Garmin Connect», «Polar Flow»
    val sourceApp: String? = null,
    // Время по зонам вручную (этап 4е): JSON из пяти секунд Z1..Z5 `[0,1800,600,0,0]`; null — не введены
    val manualZoneSeconds: String? = null,
    // Поля синхронизации
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

/**
 * Пульс одной тренировки — проекция `workouts` для времени в зонах за период
 * ([com.competra.local.dao.diary.WorkoutDao.getHeartRates]).
 */
data class WorkoutHeartRateRow(
    val id: Long,
    val startedAt: Long,
    val hrEncoded: String
)

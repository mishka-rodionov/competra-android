package com.competra.local.entities.diary

import androidx.room.Entity
import androidx.room.Index

/**
 * Внешний id тренировки у источника ([com.competra.domain.models.diary.WorkoutSourceLink], спека `watch-sync.md`,
 * раздел 10.3): запись Health Connect, тренировка-старт. Одна тренировка на внешний id. Без внешнего ключа на
 * `workouts`: `insertWorkout` пишет тренировку через REPLACE (удаление + вставка), и каскад стёр бы связи при каждой
 * правке. Связи убираются вместе с тренировкой в `WorkoutLocalRepositoryImpl.purgeWorkoutLocally`.
 */
@Entity(
    tableName = "workout_source_links",
    primaryKeys = ["source", "externalId"],
    indices = [Index("workoutId")]
)
data class WorkoutSourceLinkEntity(
    val workoutId: Long,
    val source: String,
    val externalId: String
)

/**
 * Надгробие записи с часов, тренировку из которой спортсмен удалил (`watch-sync.md`, раздел 3): тренировки в Room уже
 * нет, а запись при следующем чтении Health Connect не должна вернуться.
 */
@Entity(tableName = "dismissed_device_records", primaryKeys = ["source", "externalId"])
data class DismissedDeviceRecordEntity(
    val source: String,
    val externalId: String,
    val dismissedAt: Long
)

/**
 * Тренировка с часов, ждущая решения спортсмена: дубль тренировки телефона (`watch-sync.md`, решение 3). [payload] —
 * [com.competra.domain.models.diary.DeviceWorkout] в JSON (черновик живёт недолго и на сервер не уходит).
 */
@Entity(
    tableName = "device_workout_drafts",
    primaryKeys = ["source", "externalId"],
    indices = [Index("duplicateOfWorkoutId")]
)
data class DeviceWorkoutDraftEntity(
    val source: String,
    val externalId: String,
    val duplicateOfWorkoutId: Long,
    val createdAt: Long,
    val payload: String
)

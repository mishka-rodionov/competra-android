package com.competra.local.entities.diary

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Круг тренировки ([com.competra.domain.models.diary.WorkoutLap]): из импортированного файла (этап 4а), позже — шаги
 * структуры и кнопка «Круг» (4б). Удаляется вместе с тренировкой.
 */
@Entity(
    tableName = "workout_laps",
    primaryKeys = ["workoutId", "lapIndex"],
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workoutId")]
)
data class WorkoutLapEntity(
    val workoutId: Long,
    val lapIndex: Int,
    val stepIndex: Int? = null,
    val startOffsetSeconds: Int,
    val endOffsetSeconds: Int,
    val distanceMeters: Int? = null,
    val avgHeartRate: Int? = null,
    val avgPaceSecPerKm: Int? = null,
    val targetShare: Int? = null,
    val isManual: Boolean = false
)

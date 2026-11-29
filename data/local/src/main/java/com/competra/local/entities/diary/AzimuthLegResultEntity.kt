package com.competra.local.entities.diary

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** Итог перегона азимутной тренировки; удаляется вместе с тренировкой. */
@Entity(
    tableName = "azimuth_leg_results",
    primaryKeys = ["workoutId", "legIndex"],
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
data class AzimuthLegResultEntity(
    val workoutId: Long,
    val legIndex: Int,
    val fromLabel: String,
    val toLabel: String,
    val lengthMeters: Int,
    val durationSeconds: Int? = null,
    val maxDeviationMeters: Int? = null,
    val meanDeviationMeters: Int? = null,
    val rmsDeviationMeters: Int? = null,
    val finishMissMeters: Int? = null,
    val angularErrorDeg: Double? = null,
    val outOfCorridorSeconds: Int? = null,
    val searchSeconds: Int? = null,
    val isSkipped: Boolean = false,
    val hasPoorGps: Boolean = false,
    val startOffsetSeconds: Int? = null,
    val endOffsetSeconds: Int? = null
)

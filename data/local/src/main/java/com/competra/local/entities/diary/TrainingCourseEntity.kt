package com.competra.local.entities.diary

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Тренировочная дистанция азимутной тренировки. Точки — JSON-список `{label, latitude, longitude}`
 * в [pointsJson]; карта — те же поля, что у дистанции соревнования; [mapFilePath] — растр, скачанный
 * в файлы приложения для работы без интернета (только локально).
 */
@Entity(
    tableName = "training_courses",
    indices = [
        Index(name = "idx_training_courses_unsynced", value = ["isSynced"]),
        Index(name = "idx_training_courses_remote", value = ["remoteId"])
    ]
)
data class TrainingCourseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: Long? = null,
    val name: String,
    val pointsJson: String,
    val mapUrl: String? = null,
    val mapTopLeftLat: Double? = null,
    val mapTopLeftLng: Double? = null,
    val mapTopRightLat: Double? = null,
    val mapTopRightLng: Double? = null,
    val mapBottomRightLat: Double? = null,
    val mapBottomRightLng: Double? = null,
    val mapFilePath: String? = null,
    val source: String,
    val sourceDistanceRemoteId: Long? = null,
    // Поля синхронизации
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

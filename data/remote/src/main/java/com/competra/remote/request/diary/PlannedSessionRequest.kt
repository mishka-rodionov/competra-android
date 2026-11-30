package com.competra.remote.request.diary

import com.google.gson.annotations.SerializedName

/**
 * Запрос на создание/обновление плановой тренировки (без конфликт-резолвинга, как у тренировок).
 *
 * @property plannedSessionId Серверный id; null при создании.
 * @property plannedDate День `YYYY-MM-DD`.
 * @property trainingCourseId Серверный id тренировочной дистанции азимута.
 */
data class PlannedSessionRequest(
    @SerializedName("plannedSessionId") val plannedSessionId: Long?,
    @SerializedName("plannedDate") val plannedDate: String,
    @SerializedName("sportType") val sportType: String,
    @SerializedName("workoutType") val workoutType: String,
    @SerializedName("trainingKind") val trainingKind: String,
    @SerializedName("title") val title: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("targetDurationSeconds") val targetDurationSeconds: Int?,
    @SerializedName("targetDistanceMeters") val targetDistanceMeters: Int?,
    /** HEART_RATE_ZONE / RPE. */
    @SerializedName("targetIntensityType") val targetIntensityType: String?,
    @SerializedName("targetIntensityValue") val targetIntensityValue: Int?,
    @SerializedName("trainingCourseId") val trainingCourseId: Long?,
    @SerializedName("sortOrder") val sortOrder: Int,
    /** Приоритет старта A / B / C (только у RACE). */
    @SerializedName("racePriority") val racePriority: String? = null,
    /** Причина пропуска (`SkipReason`); null — пропуска нет. */
    @SerializedName("skipReason") val skipReason: String? = null,
    @SerializedName("skipNote") val skipNote: String? = null
)

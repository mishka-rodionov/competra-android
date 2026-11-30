package com.competra.remote.response.diary

import com.google.gson.annotations.SerializedName

/** Плановая тренировка с сервера; удалённые ([isDeleted]) тоже приходят — для синка. */
data class PlannedSessionResponse(
    @SerializedName("id") val id: Long,
    @SerializedName("plannedDate") val plannedDate: String,
    @SerializedName("sportType") val sportType: String,
    @SerializedName("workoutType") val workoutType: String?,
    @SerializedName("trainingKind") val trainingKind: String?,
    @SerializedName("title") val title: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("targetDurationSeconds") val targetDurationSeconds: Int?,
    @SerializedName("targetDistanceMeters") val targetDistanceMeters: Int?,
    @SerializedName("targetIntensityType") val targetIntensityType: String?,
    @SerializedName("targetIntensityValue") val targetIntensityValue: Int?,
    @SerializedName("trainingCourseId") val trainingCourseId: Long?,
    @SerializedName("sortOrder") val sortOrder: Int,
    @SerializedName("racePriority") val racePriority: String? = null,
    /** Соревнование Competra, из регистрации на которое сервер создал плановую. */
    @SerializedName("sourceCompetitionId") val sourceCompetitionId: String? = null,
    @SerializedName("sourceDay") val sourceDay: Int? = null,
    @SerializedName("skipReason") val skipReason: String? = null,
    @SerializedName("skipNote") val skipNote: String? = null,
    @SerializedName("isDeleted") val isDeleted: Boolean,
    @SerializedName("updatedAt") val updatedAt: Long
)

package com.competra.remote.request.diary

import com.google.gson.annotations.SerializedName

/** Сезон (этап 3а): upsert без 409. */
data class SeasonRequest(
    @SerializedName("seasonId") val seasonId: Long?,
    @SerializedName("title") val title: String,
    @SerializedName("startDate") val startDate: String,
    @SerializedName("endDate") val endDate: String,
    @SerializedName("goal") val goal: String?
)

/** Блок плана (этап 3а): даты приводятся сервером к целым неделям. */
data class TrainingBlockRequest(
    @SerializedName("trainingBlockId") val trainingBlockId: Long?,
    @SerializedName("seasonId") val seasonId: Long?,
    @SerializedName("startDate") val startDate: String,
    @SerializedName("endDate") val endDate: String,
    @SerializedName("phase") val phase: String,
    @SerializedName("title") val title: String?,
    @SerializedName("targetWeeklyDurationSeconds") val targetWeeklyDurationSeconds: Int?,
    @SerializedName("targetZoneShare") val targetZoneShare: List<Int>?,
    @SerializedName("notes") val notes: String?
)

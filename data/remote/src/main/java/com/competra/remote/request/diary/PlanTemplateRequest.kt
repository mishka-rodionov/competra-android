package com.competra.remote.request.diary

import com.google.gson.annotations.SerializedName

/** Шаблон недели (этап 3д): upsert без 409. */
data class PlanTemplateRequest(
    @SerializedName("planTemplateId") val planTemplateId: Long?,
    @SerializedName("title") val title: String,
    @SerializedName("sessions") val sessions: List<TemplateSessionDto>
)

/** Плановая шаблона: день недели 1 — пн … 7 — вс. Тот же формат в ответе. */
data class TemplateSessionDto(
    @SerializedName("dayOfWeek") val dayOfWeek: Int,
    @SerializedName("sortOrder") val sortOrder: Int?,
    @SerializedName("sportType") val sportType: String?,
    @SerializedName("workoutType") val workoutType: String?,
    @SerializedName("title") val title: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("targetDurationSeconds") val targetDurationSeconds: Int?,
    @SerializedName("targetDistanceMeters") val targetDistanceMeters: Int?,
    @SerializedName("targetIntensityType") val targetIntensityType: String?,
    @SerializedName("targetIntensityValue") val targetIntensityValue: Int?
)

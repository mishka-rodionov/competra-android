package com.competra.remote.request.diary

import com.google.gson.annotations.SerializedName

/**
 * Круг тренировки в `WorkoutRequest` / `WorkoutResponse` (`laps`): список заменяет сохранённые на сервере целиком,
 * поля нет — сервер круги не трогает.
 */
data class WorkoutLapDto(
    @SerializedName("lapIndex") val lapIndex: Int,
    @SerializedName("stepIndex") val stepIndex: Int? = null,
    @SerializedName("startOffsetSeconds") val startOffsetSeconds: Int,
    @SerializedName("endOffsetSeconds") val endOffsetSeconds: Int,
    @SerializedName("distanceMeters") val distanceMeters: Int? = null,
    @SerializedName("avgHeartRate") val avgHeartRate: Int? = null,
    @SerializedName("avgPaceSecPerKm") val avgPaceSecPerKm: Int? = null,
    @SerializedName("targetShare") val targetShare: Int? = null,
    @SerializedName("isManual") val isManual: Boolean = false
)

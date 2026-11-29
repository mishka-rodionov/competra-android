package com.competra.remote.response.diary

import com.competra.remote.request.diary.CoursePointDto
import com.google.gson.annotations.SerializedName

/** Тренировочная дистанция с сервера; удалённые приходят с [isDeleted] = true. */
data class TrainingCourseResponse(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    @SerializedName("points") val points: List<CoursePointDto>? = null,
    @SerializedName("mapUrl") val mapUrl: String? = null,
    @SerializedName("mapTopLeftLat") val mapTopLeftLat: Double? = null,
    @SerializedName("mapTopLeftLng") val mapTopLeftLng: Double? = null,
    @SerializedName("mapTopRightLat") val mapTopRightLat: Double? = null,
    @SerializedName("mapTopRightLng") val mapTopRightLng: Double? = null,
    @SerializedName("mapBottomRightLat") val mapBottomRightLat: Double? = null,
    @SerializedName("mapBottomRightLng") val mapBottomRightLng: Double? = null,
    @SerializedName("source") val source: String? = null,
    @SerializedName("sourceDistanceId") val sourceDistanceId: Long? = null,
    @SerializedName("isDeleted") val isDeleted: Boolean = false,
    @SerializedName("updatedAt") val updatedAt: Long = 0L
)

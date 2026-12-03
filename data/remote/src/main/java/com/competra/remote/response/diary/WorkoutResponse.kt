package com.competra.remote.response.diary

import com.competra.remote.request.diary.AzimuthLegResultDto
import com.competra.remote.request.diary.WorkoutLapDto
import com.competra.remote.request.diary.WorkoutSourceLinkDto
import com.google.gson.annotations.SerializedName

data class WorkoutResponse(
    @SerializedName("id")
    val id: Long,
    @SerializedName("sportType")
    val sportType: String,
    @SerializedName("status")
    val status: String,
    @SerializedName("scheduledDate")
    val scheduledDate: Long?,
    @SerializedName("startedAt")
    val startedAt: Long?,
    @SerializedName("durationSeconds")
    val durationSeconds: Int?,
    @SerializedName("distanceMeters")
    val distanceMeters: Int?,
    @SerializedName("elevationGainMeters")
    val elevationGainMeters: Int?,
    @SerializedName("notes")
    val notes: String?,
    @SerializedName("trackEncoded")
    val trackEncoded: String? = null,
    @SerializedName("heartRateEncoded")
    val heartRateEncoded: String? = null,
    @SerializedName("avgHeartRate")
    val avgHeartRate: Int? = null,
    @SerializedName("maxHeartRate")
    val maxHeartRate: Int? = null,
    @SerializedName("trainingKind")
    val trainingKind: String? = null,
    /** Серверный id тренировочной дистанции. */
    @SerializedName("trainingCourseId")
    val trainingCourseId: Long? = null,
    @SerializedName("azimuthMode")
    val azimuthMode: String? = null,
    @SerializedName("corridorHalfWidthMeters")
    val corridorHalfWidthMeters: Int? = null,
    @SerializedName("medianGpsAccuracyMeters")
    val medianGpsAccuracyMeters: Double? = null,
    @SerializedName("azimuthLegs")
    val azimuthLegs: List<AzimuthLegResultDto>? = null,
    @SerializedName("plannedSessionId")
    val plannedSessionId: Long? = null,
    @SerializedName("workoutType")
    val workoutType: String? = null,
    @SerializedName("rpe")
    val rpe: Int? = null,
    @SerializedName("source")
    val source: String? = null,
    /** У тренировки-старта — id участника соревнования. */
    @SerializedName("externalId")
    val externalId: String? = null,
    @SerializedName("sourceCompetitionId")
    val sourceCompetitionId: String? = null,
    /** Кто записал тренировку у источника. */
    @SerializedName("sourceApp")
    val sourceApp: String? = null,
    /** Все внешние id тренировки (`workout_source_links`). */
    @SerializedName("sourceLinks")
    val sourceLinks: List<WorkoutSourceLinkDto>? = null,
    /** Круги тренировки по порядку. */
    /** Время по зонам вручную (этап 4е): пять секунд Z1..Z5; null — не введены. */
    @SerializedName("manualZoneSeconds")
    val manualZoneSeconds: List<Int>? = null,
    @SerializedName("laps")
    val laps: List<WorkoutLapDto>? = null,
    /** Надгробие удалённой на сервере тренировки (`GET ?includeDeleted=true`, ответ upsert). */
    @SerializedName("isDeleted")
    val isDeleted: Boolean = false,
    @SerializedName("runDetails")
    val runDetails: RunDetailsResponse? = null,
    @SerializedName("bikeDetails")
    val bikeDetails: BikeDetailsResponse? = null,
    @SerializedName("skiDetails")
    val skiDetails: SkiDetailsResponse? = null,
    @SerializedName("updatedAt")
    val updatedAt: Long = 0L
)

data class RunDetailsResponse(
    @SerializedName("cadenceSpm")
    val cadenceSpm: Int?
)

data class BikeDetailsResponse(
    @SerializedName("cadenceRpm")
    val cadenceRpm: Int?,
    @SerializedName("powerWatts")
    val powerWatts: Int?
)

data class SkiDetailsResponse(
    @SerializedName("style")
    val style: String
)

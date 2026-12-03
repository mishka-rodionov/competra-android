package com.competra.remote.request.diary

import com.google.gson.annotations.SerializedName

/**
 * Запрос на создание/обновление тренировки. Синк упрощённый (без конфликт-резолвинга) —
 * сервер всегда перезаписывает запись, ориентируясь на [workoutId].
 *
 * @property workoutId Серверный идентификатор тренировки. Null при создании.
 */
data class WorkoutRequest(
    @SerializedName("workoutId")
    val workoutId: Long?,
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
    /** Пульс тренировки ([com.competra.domain.diary.HeartRateCodec]). */
    @SerializedName("heartRateEncoded")
    val heartRateEncoded: String? = null,
    @SerializedName("avgHeartRate")
    val avgHeartRate: Int? = null,
    @SerializedName("maxHeartRate")
    val maxHeartRate: Int? = null,
    /** REGULAR / AZIMUTH. */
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
    /** Итоги перегонов азимутной тренировки — заменяют сохранённые на сервере целиком. */
    @SerializedName("azimuthLegs")
    val azimuthLegs: List<AzimuthLegResultDto>? = null,
    /** Серверный id плановой тренировки, по которой выполнена эта. */
    @SerializedName("plannedSessionId")
    val plannedSessionId: Long? = null,
    @SerializedName("workoutType")
    val workoutType: String? = null,
    /** Субъективная тяжесть 1–10. */
    @SerializedName("rpe")
    val rpe: Int? = null,
    /** APP / MANUAL / FILE / HEALTH_CONNECT; COMPETITION и POLAR ставит только сервер, null — не менять. */
    @SerializedName("source")
    val source: String? = null,
    /** Кто записал тренировку у источника («Polar Flow»); null — не менять. */
    @SerializedName("sourceApp")
    val sourceApp: String? = null,
    /** Связи Health Connect — заменяют их на сервере целиком; null (поля нет) — не трогать. */
    @SerializedName("sourceLinks")
    val sourceLinks: List<WorkoutSourceLinkDto>? = null,
    /** Круги — заменяют сохранённые на сервере целиком (телефон шлёт всегда, пустой список — кругов нет). */
    /** Время по зонам вручную (этап 4е): пять секунд Z1..Z5; null — не введены (сервер сохранит null). */
    @SerializedName("manualZoneSeconds")
    val manualZoneSeconds: List<Int>? = null,
    @SerializedName("laps")
    val laps: List<WorkoutLapDto>? = null,
    @SerializedName("runDetails")
    val runDetails: RunDetailsRequest? = null,
    @SerializedName("bikeDetails")
    val bikeDetails: BikeDetailsRequest? = null,
    @SerializedName("skiDetails")
    val skiDetails: SkiDetailsRequest? = null
)

data class RunDetailsRequest(
    @SerializedName("cadenceSpm")
    val cadenceSpm: Int?
)

data class BikeDetailsRequest(
    @SerializedName("cadenceRpm")
    val cadenceRpm: Int?,
    @SerializedName("powerWatts")
    val powerWatts: Int?
)

data class SkiDetailsRequest(
    @SerializedName("style")
    val style: String
)

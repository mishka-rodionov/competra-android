package com.competra.domain.models.diary

/**
 * Тренировка с часов, собранная из записей канала (Health Connect — `HealthConnectWorkoutBuilder`; спека
 * `watch-sync.md`, раздел 5.3) — до сопоставления с дневником (раздел 6).
 *
 * @property link Внешний id у источника.
 * @property sourceApp Кто записал: «Garmin Connect», «Polar Flow», «Samsung Health» или название приложения.
 * @property sourceAppKey Ключ для аналитики: `garmin` / `polar` / `samsung` / `other`.
 * @property sportType Вид спорта дневника (раздел 5.4).
 * @property sportName Вид у источника, как его показать человеку («Плавание»), — для заметки у [SportType.OTHER].
 * @property startedAt Начало, Unix ms.
 * @property durationSeconds Длительность без пауз, с.
 * @property elapsedSeconds Полное время от начала до конца, с.
 * @property distanceMeters Дистанция, м; `null` — нет.
 * @property elevationGainMeters Набор высоты, м; `null` — нет.
 * @property trackEncoded Трек `TrackCodec` от [startedAt]; `null` — без маршрута.
 * @property trackPointsCount Точек трека.
 * @property routeConsentRequired Маршрут есть, но Health Connect требует согласия на эту тренировку (раздел 5.2).
 * @property heartRateEncoded Пульс `HeartRateCodec` от [startedAt]; `null` — без пульса.
 * @property avgHeartRate Средний пульс, уд/мин.
 * @property maxHeartRate Максимальный пульс, уд/мин.
 * @property cadenceSpm Каденс бега, шаг/мин (обе ноги).
 * @property cadenceRpm Каденс велосипеда, об/мин.
 * @property powerWatts Средняя мощность велосипеда, Вт.
 * @property laps Круги; меньше двух — пусто.
 * @property notes Заметка: название сессии у источника (если это не просто вид спорта) и исходный вид у «Другого».
 */
data class DeviceWorkout(
    val link: WorkoutSourceLink,
    val sourceApp: String?,
    val sourceAppKey: String,
    val sportType: SportType,
    val sportName: String?,
    val startedAt: Long,
    val durationSeconds: Int,
    val elapsedSeconds: Int,
    val distanceMeters: Int?,
    val elevationGainMeters: Int?,
    val trackEncoded: String?,
    val trackPointsCount: Int,
    val routeConsentRequired: Boolean,
    val heartRateEncoded: String?,
    val avgHeartRate: Int?,
    val maxHeartRate: Int?,
    val cadenceSpm: Int?,
    val cadenceRpm: Int?,
    val powerWatts: Int?,
    val laps: List<WorkoutLap>,
    val notes: String?
) {
    /** Есть пульс. */
    val hasHeartRate: Boolean get() = heartRateEncoded != null

    /** Есть трек. */
    val hasTrack: Boolean get() = trackEncoded != null
}

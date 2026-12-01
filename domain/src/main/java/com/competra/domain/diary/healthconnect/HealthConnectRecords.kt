package com.competra.domain.diary.healthconnect

/**
 * Записи Health Connect, нужные дневнику (спека `watch-sync.md`, раздел 5.3), — без типов Android: их заполняет
 * `:data:healthconnect` из `ExerciseSessionRecord`, `HeartRateRecord`, `DistanceRecord` и других, а собирает в
 * тренировку [HealthConnectWorkoutBuilder] (покрыт тестами).
 */

/** Отрезок времени, Unix ms: `[startMs, endMs)`. */
data class HcInterval(val startMs: Long, val endMs: Long)

/** Круг сессии (`ExerciseLap`): время и длина, если источник её дал. */
data class HcLap(val startMs: Long, val endMs: Long, val lengthMeters: Double?)

/** Точка маршрута (`ExerciseRoute.Location`). */
data class HcRoutePoint(val timeMs: Long, val latitude: Double, val longitude: Double, val altitudeMeters: Double?)

/** Маршрут сессии (`ExerciseRouteResult`). */
sealed interface HcRoute {
    /** Маршрут прочитан. */
    data class Points(val points: List<HcRoutePoint>) : HcRoute

    /** Маршрут есть, но чужое приложение требует согласия на эту сессию (`ConsentRequired`). */
    data object ConsentRequired : HcRoute

    /** Маршрута нет. */
    data object None : HcRoute
}

/**
 * Сессия тренировки (`ExerciseSessionRecord`).
 *
 * @property id `metadata.id` — id записи на этом телефоне.
 * @property packageName `metadata.dataOrigin.packageName` — кто записал.
 * @property exerciseType Ключ вида: `running`, `biking`, `other_workout`… (`HealthConnectExerciseTypes`).
 * @property title Название сессии у источника (у Polar — имя спортивного профиля).
 * @property pauses Сегменты `PAUSE` (и `REST`) — время без движения.
 */
data class HcExerciseSession(
    val id: String,
    val packageName: String,
    val exerciseType: String,
    val title: String?,
    val notes: String?,
    val startMs: Long,
    val endMs: Long,
    val pauses: List<HcInterval> = emptyList(),
    val laps: List<HcLap> = emptyList(),
    val route: HcRoute = HcRoute.None
)

/** Отсчёт пульса (`HeartRateRecord.Sample`) с источником записи. */
data class HcHeartRateSample(val timeMs: Long, val bpm: Int, val packageName: String)

/**
 * Сессия со всем, что о ней прочитано из Health Connect.
 *
 * @property heartRate Отсчёты пульса в интервале сессии — любых источников (builder оставит только источник сессии).
 * @property distanceMeters Сумма `DistanceRecord` того же источника в интервале.
 * @property elevationGainMeters Сумма `ElevationGainedRecord` того же источника в интервале.
 * @property stepsCadence Средний `StepsCadenceRecord`, шаг/мин (обе ноги).
 * @property cyclingCadence Средний `CyclingPedalingCadenceRecord`, об/мин.
 * @property powerWatts Средняя `PowerRecord`, Вт.
 * @property appLabel Название приложения-источника из системы (для пакетов вне [HealthConnectMapping.KNOWN_APPS]).
 */
data class HcSessionData(
    val session: HcExerciseSession,
    val heartRate: List<HcHeartRateSample> = emptyList(),
    val distanceMeters: Double? = null,
    val elevationGainMeters: Double? = null,
    val stepsCadence: Double? = null,
    val cyclingCadence: Double? = null,
    val powerWatts: Double? = null,
    val appLabel: String? = null
)

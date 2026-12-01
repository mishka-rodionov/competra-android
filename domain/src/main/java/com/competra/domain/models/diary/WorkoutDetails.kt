package com.competra.domain.models.diary

import com.competra.domain.models.diary.azimuth.AzimuthLegResult

/** Специфичные для бега поля тренировки. */
data class RunDetails(
    val workoutId: Long,
    val cadenceSpm: Int? = null
)

/** Специфичные для велотренировки поля. */
data class BikeDetails(
    val workoutId: Long,
    val cadenceRpm: Int? = null,
    val powerWatts: Int? = null
)

/** Специфичные для лыжной тренировки поля. */
data class SkiDetails(
    val workoutId: Long,
    val style: SkiStyle
)

/**
 * Агрегат тренировки со специфичными для её вида спорта полями.
 *
 * @property azimuthLegs Итоги перегонов азимутной тренировки (пусто у обычной).
 * @property trainingCourseRemoteId Серверный id тренировочной дистанции — заполняет синк: на сервер
 *   уходит серверный id, в Room хранится локальный ([Workout.trainingCourseId]).
 * @property plannedSessionRemoteId Серверный id плановой тренировки — так же, как [trainingCourseRemoteId]
 *   (в Room — локальный [Workout.plannedSessionId]).
 * @property laps Круги тренировки ([WorkoutLap]) по порядку; пусто — кругов нет.
 * @property sourceLinks Внешние id тренировки у источников (Health Connect, тренировка-старт). Пусто при сохранении —
 *   связи в Room не трогаются (редактор их не знает); меняются только явно (`WorkoutLocalRepository.replaceSourceLinks`).
 */
data class WorkoutWithDetails(
    val workout: Workout,
    val runDetails: RunDetails? = null,
    val bikeDetails: BikeDetails? = null,
    val skiDetails: SkiDetails? = null,
    val azimuthLegs: List<AzimuthLegResult> = emptyList(),
    val trainingCourseRemoteId: Long? = null,
    val plannedSessionRemoteId: Long? = null,
    val laps: List<WorkoutLap> = emptyList(),
    val sourceLinks: List<WorkoutSourceLink> = emptyList()
)

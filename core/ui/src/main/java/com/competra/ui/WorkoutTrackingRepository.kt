package com.competra.ui

import com.competra.domain.diary.TrackPoint
import com.competra.domain.diary.azimuth.AzimuthEngineState
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.sensors.SensorState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class WorkoutTrackingStatus { RUNNING, PAUSED }

/**
 * Живой снимок активной live-тренировки.
 *
 * @property heartRateBpm Текущий пульс (последний отсчёт не старше нескольких секунд); null — нет данных.
 * @property sensorState Состояние сохранённого пульсометра; null — пульсометр не сохранён (плашки нет).
 * @property azimuth Состояние азимутной тренировки; null — обычная тренировка.
 */
data class WorkoutTrackingSnapshot(
    val status: WorkoutTrackingStatus,
    val sportType: SportType,
    val elapsedSeconds: Int,
    val distanceMeters: Int,
    val elevationGainMeters: Int,
    val points: List<TrackPoint>,
    val speedMetersPerSecond: Double = 0.0,
    val heartRateBpm: Int? = null,
    val sensorState: SensorState? = null,
    val azimuth: AzimuthTrackingSnapshot? = null
)

/**
 * Живое состояние азимутной тренировки для экрана бега.
 *
 * @property courseName Название тренировочной дистанции.
 * @property controlLabels Подписи точек дистанции по порядку.
 * @property engine Состояние движка (перегон, отклонение, коридор, GPS).
 * @property workoutId Локальный id записываемой тренировки (0 — ещё не сохранена).
 */
data class AzimuthTrackingSnapshot(
    val courseName: String,
    val controlLabels: List<String>,
    val corridorHalfWidthMeters: Int,
    val engine: AzimuthEngineState,
    val workoutId: Long
)

/**
 * Передаёт живое состояние трекинга от сервиса к UI (по образцу [CompetitionStartTimeRepository]).
 * `null` — активной сессии нет.
 */
class WorkoutTrackingRepository {
    private val _snapshot = MutableStateFlow<WorkoutTrackingSnapshot?>(null)
    val snapshot: StateFlow<WorkoutTrackingSnapshot?> = _snapshot.asStateFlow()

    private val _completedAzimuthWorkoutId = MutableStateFlow<Long?>(null)

    /**
     * Сохранённая азимутная тренировка, разбор которой ещё не открыт: сервис завершил запись
     * (вручную или после финиша), экран бега открывает разбор и вызывает [consumeCompletedAzimuth].
     */
    val completedAzimuthWorkoutId: StateFlow<Long?> = _completedAzimuthWorkoutId.asStateFlow()

    /** Сервис сохранил азимутную тренировку [workoutId]. */
    fun onAzimuthCompleted(workoutId: Long) {
        _completedAzimuthWorkoutId.value = workoutId
    }

    /** Разбор открыт. */
    fun consumeCompletedAzimuth() {
        _completedAzimuthWorkoutId.value = null
    }

    private val _completedWorkoutId = MutableStateFlow<Long?>(null)

    /**
     * Только что сохранённая live-тренировка (обычная или азимута): «Дневник» показывает шторку RPE
     * «Как тяжело было?», а затем вопрос о привязке к плану, и вызывает [consumeCompletedWorkout].
     */
    val completedWorkoutId: StateFlow<Long?> = _completedWorkoutId.asStateFlow()

    /** Сервис сохранил live-тренировку [workoutId]. */
    fun onWorkoutCompleted(workoutId: Long) {
        _completedWorkoutId.value = workoutId
    }

    /** Шторка после тренировки показана. */
    fun consumeCompletedWorkout() {
        _completedWorkoutId.value = null
    }

    fun update(snapshot: WorkoutTrackingSnapshot) {
        _snapshot.value = snapshot
    }

    fun clear() {
        _snapshot.value = null
    }
}

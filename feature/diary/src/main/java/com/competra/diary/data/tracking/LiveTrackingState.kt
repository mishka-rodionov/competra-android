package com.competra.diary.data.tracking

import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.TrackPoint
import com.competra.domain.models.sensors.SensorState
import com.competra.domain.models.diary.SportType
import com.competra.ui.WorkoutTrackingStatus
import com.competra.ui.BaseState

/** Состояние экрана live-трекинга тренировки. */
data class LiveTrackingState(
    val sportType: SportType = SportType.RUNNING,
    /** null — ещё не подключились к сервису (сразу после открытия экрана). */
    val status: WorkoutTrackingStatus? = null,
    val elapsedSeconds: Int = 0,
    val distanceMeters: Int = 0,
    val elevationGainMeters: Int = 0,
    val speedMetersPerSecond: Double = 0.0,
    val points: List<TrackPoint> = emptyList(),
    val isStopDialogVisible: Boolean = false,
    /** Текущий пульс; null — нет свежего отсчёта. */
    val heartRateBpm: Int? = null,
    /** Состояние пульсометра; null — пульсометр не сохранён, плашки нет. */
    val sensorState: SensorState? = null,
    /** Зоны по профилю — для цвета пульса; null — зоны не посчитать. */
    val heartRateZones: HeartRateZones? = null
) : BaseState

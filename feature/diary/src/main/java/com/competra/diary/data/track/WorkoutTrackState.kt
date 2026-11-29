package com.competra.diary.data.track

import com.competra.diary.presentation.common.TrackColorMode
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.TrackPoint
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.models.sensors.HeartRateSample
import com.competra.ui.BaseState

/**
 * Состояние экрана полноэкранного просмотра трека тренировки.
 *
 * @property points Точки трека.
 * @property heartRateSamples Пульс тренировки (пусто — переключателя раскраски нет).
 * @property heartRateZones Зоны по текущему профилю; null — пульс раскрашивается шкалой от мин. до макс.
 * @property colorMode Раскраска трека: «Скорость» / «Пульс».
 */
data class WorkoutTrackState(
    val workout: WorkoutWithDetails? = null,
    val points: List<TrackPoint> = emptyList(),
    val heartRateSamples: List<HeartRateSample> = emptyList(),
    val heartRateZones: HeartRateZones? = null,
    val colorMode: TrackColorMode = TrackColorMode.SPEED
) : BaseState

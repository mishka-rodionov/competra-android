package com.competra.diary.data.detail

import com.competra.domain.diary.HeartRateZones
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.models.sensors.HeartRateSample
import com.competra.ui.BaseState

/**
 * Состояние карточки тренировки.
 *
 * @property heartRateSamples Пульс тренировки (пусто — без пульсометра).
 * @property heartRateZones Зоны по текущему профилю; null — нет ни ЧСС макс, ни даты рождения.
 * @property timeInZonesSec Время в зонах, секунды (индекс 0 — ниже зон), если есть пульс и зоны.
 */
data class WorkoutDetailState(
    val workout: WorkoutWithDetails? = null,
    val isDeleteDialogVisible: Boolean = false,
    val heartRateSamples: List<HeartRateSample> = emptyList(),
    val heartRateZones: HeartRateZones? = null,
    val timeInZonesSec: List<Long> = emptyList()
) : BaseState

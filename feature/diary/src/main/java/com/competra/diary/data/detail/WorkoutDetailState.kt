package com.competra.diary.data.detail

import com.competra.domain.diary.HeartRateZones
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.models.sensors.HeartRateSample
import com.competra.ui.BaseState

/**
 * Состояние карточки тренировки.
 *
 * @property heartRateSamples Пульс тренировки (пусто — без пульсометра).
 * @property heartRateZones Зоны по текущему профилю; null — нет ни ЧСС макс, ни даты рождения.
 * @property timeInZonesSec Время в зонах, секунды (индекс 0 — ниже зон), если есть пульс и зоны.
 * @property plan Плановая, по которой выполнена тренировка; null — без плана.
 * @property linkCandidates Плановые для «Привязать к плану»; null — диалог закрыт.
 * @property isRpeSheetVisible Показана шторка «Как тяжело было?».
 * @property sessionRpe Нагрузка sRPE; null — нет RPE или длительности.
 * @property trimp TRIMP по пульсу и текущим зонам; null — нет пульса или зон.
 */
data class WorkoutDetailState(
    val workout: WorkoutWithDetails? = null,
    val isDeleteDialogVisible: Boolean = false,
    val heartRateSamples: List<HeartRateSample> = emptyList(),
    val heartRateZones: HeartRateZones? = null,
    val timeInZonesSec: List<Long> = emptyList(),
    val plan: PlannedSession? = null,
    val linkCandidates: List<PlannedSession>? = null,
    val isRpeSheetVisible: Boolean = false,
    val sessionRpe: Int? = null,
    val trimp: Int? = null
) : BaseState

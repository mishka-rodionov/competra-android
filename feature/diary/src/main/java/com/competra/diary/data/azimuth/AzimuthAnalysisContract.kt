package com.competra.diary.data.azimuth

import com.competra.diary.presentation.common.ColoredLine
import com.competra.domain.diary.azimuth.AzimuthSummary
import com.competra.domain.diary.azimuth.LegProfile
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.ui.BaseAction
import com.competra.ui.BaseState

/**
 * Разбор азимутной тренировки. Таблица — сохранённые итоги перегонов (то, что слышал спортсмен);
 * профиль и раскраска пересчитаны из трека.
 *
 * @property declinationDeg Магнитное склонение района (восточное — `+`).
 * @property selectedLeg Перегон, выделенный на карте и в профиле.
 */
data class AzimuthAnalysisState(
    val workout: WorkoutWithDetails? = null,
    val course: TrainingCourse? = null,
    val summary: AzimuthSummary? = null,
    val profiles: List<LegProfile> = emptyList(),
    val trackLines: List<ColoredLine> = emptyList(),
    val declinationDeg: Double? = null,
    val selectedLeg: Int? = null,
    val isLoading: Boolean = true
) : BaseState {
    /** Полуширина коридора тренировки. */
    val corridor: Int get() = workout?.workout?.corridorHalfWidthMeters ?: com.competra.domain.diary.azimuth.AzimuthDefaults.CORRIDOR_HALF_WIDTH_M
}

/** Действия разбора. */
sealed interface AzimuthAnalysisAction : BaseAction {
    data object Back : AzimuthAnalysisAction

    /** Касание строки таблицы — перегон крупно на карте и в профиле. */
    data class SelectLeg(val legIndex: Int) : AzimuthAnalysisAction

    /** Пробежать дистанцию ещё раз. */
    data object RunAgain : AzimuthAnalysisAction
}

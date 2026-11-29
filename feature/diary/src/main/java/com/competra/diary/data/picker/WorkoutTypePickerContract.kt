package com.competra.diary.data.picker

import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TrainingKind
import com.competra.ui.BaseAction
import com.competra.ui.BaseState

/**
 * Состояние экрана «Какая тренировка?».
 *
 * @property isOrienteeringSheetVisible Показана шторка выбора между обычной тренировкой по
 *   ориентированию и тренировкой азимута.
 */
data class WorkoutTypePickerState(
    val isOrienteeringSheetVisible: Boolean = false
) : BaseState

/** Действия экрана «Какая тренировка?». */
sealed class WorkoutTypePickerAction : BaseAction {

    /** Назад в список дневника. */
    data object Back : WorkoutTypePickerAction()

    /**
     * Нажата плитка вида спорта. Бег, велоспорт, лыжи — сразу запись трека; ориентирование —
     * шторка с выбором типа тренировки.
     */
    data class SelectSport(val sportType: SportType) : WorkoutTypePickerAction()

    /** Шторка ориентирования закрыта без выбора. */
    data object DismissOrienteering : WorkoutTypePickerAction()

    /** В шторке ориентирования выбран тип тренировки. */
    data class StartOrienteering(val trainingKind: TrainingKind) : WorkoutTypePickerAction()
}

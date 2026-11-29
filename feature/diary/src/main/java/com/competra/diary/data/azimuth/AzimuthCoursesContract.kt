package com.competra.diary.data.azimuth

import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.ui.BaseAction
import com.competra.ui.BaseState

/**
 * Выбор тренировочной дистанции.
 *
 * @property deletingCourse Дистанция, для которой показан диалог удаления.
 */
data class AzimuthCoursesState(
    val courses: List<TrainingCourse> = emptyList(),
    val isLoading: Boolean = true,
    val deletingCourse: TrainingCourse? = null
) : BaseState

/** Действия экрана выбора дистанции. */
sealed interface AzimuthCoursesAction : BaseAction {
    data object Back : AzimuthCoursesAction

    /** Открыть подготовку к тренировке по дистанции. */
    data class OpenCourse(val course: TrainingCourse) : AzimuthCoursesAction

    /** «Создать на карте». */
    data object CreateOnMap : AzimuthCoursesAction

    /** «С прошедшего соревнования» — перейти в «Соревнования». */
    data object FromCompetition : AzimuthCoursesAction

    data class AskDelete(val course: TrainingCourse) : AzimuthCoursesAction
    data object CancelDelete : AzimuthCoursesAction
    data object ConfirmDelete : AzimuthCoursesAction
}

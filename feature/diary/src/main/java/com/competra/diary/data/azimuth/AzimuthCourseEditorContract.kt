package com.competra.diary.data.azimuth

import com.competra.domain.models.diary.azimuth.CoursePoint
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.ui.BaseAction
import com.competra.ui.BaseState

/**
 * Редактор тренировочной дистанции: точки касанием на карте.
 *
 * @property editingCourse Редактируемая дистанция; null — новая.
 * @property basemapCourse Дистанция, чей растр карты взят подложкой; null — только OSM.
 * @property basemapOptions Сохранённые дистанции с картой — их растр можно взять подложкой.
 */
data class AzimuthCourseEditorState(
    val name: String = "",
    val points: List<CoursePoint> = emptyList(),
    val editingCourse: TrainingCourse? = null,
    val basemapCourse: TrainingCourse? = null,
    val basemapOptions: List<TrainingCourse> = emptyList(),
    val isBasemapPickerVisible: Boolean = false,
    val isSaving: Boolean = false
) : BaseState {
    /** Сохранять можно дистанцию хотя бы из старта и одной точки. */
    val canSave: Boolean get() = points.size >= 2 && !isSaving
}

/** Действия редактора дистанции. */
sealed interface AzimuthCourseEditorAction : BaseAction {
    data object Back : AzimuthCourseEditorAction
    data class NameChanged(val name: String) : AzimuthCourseEditorAction

    /** Касание карты — новая точка в конец. */
    data class MapTapped(val latitude: Double, val longitude: Double) : AzimuthCourseEditorAction

    /** Точка перетащена. */
    data class PointMoved(val index: Int, val latitude: Double, val longitude: Double) : AzimuthCourseEditorAction

    /** Убрать последнюю точку. */
    data object UndoLast : AzimuthCourseEditorAction
    data object ShowBasemapPicker : AzimuthCourseEditorAction
    data object HideBasemapPicker : AzimuthCourseEditorAction

    /** Подложка — растр карты дистанции [course]; null — только OSM. */
    data class SelectBasemap(val course: TrainingCourse?) : AzimuthCourseEditorAction
    data object Save : AzimuthCourseEditorAction
}

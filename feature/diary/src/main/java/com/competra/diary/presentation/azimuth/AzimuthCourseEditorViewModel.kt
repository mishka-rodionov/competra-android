package com.competra.diary.presentation.azimuth

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.azimuth.AzimuthCourseEditorAction
import com.competra.diary.data.azimuth.AzimuthCourseEditorState
import com.competra.diary.data.interactors.TrainingCourseInteractor
import com.competra.domain.diary.azimuth.TrainingCourseFactory
import com.competra.domain.models.diary.azimuth.CoursePoint
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.models.diary.azimuth.TrainingCourseSource
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ViewModel редактора дистанции: касание — точка (порядок — по добавлению), перетаскивание — правка.
 * Подписи — «С», 1, 2 … «Ф»: последняя точка всегда финиш.
 */
class AzimuthCourseEditorViewModel(
    private val interactor: TrainingCourseInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<AzimuthCourseEditorState>(AzimuthCourseEditorState()) {

    private var loaded = false

    /** Загружает дистанцию для правки ([courseId] = null — новая) и варианты подложки. */
    fun load(courseId: Long?) {
        if (loaded) return
        loaded = true
        viewModelScope.launch {
            val courses = interactor.observeCourses().first()
            val editing = courseId?.let { interactor.getById(it) }
            val withMap = courses.filter { it.map != null && it.id != editing?.id }
            updateState {
                copy(
                    name = editing?.name ?: "Тренировка ${SimpleDateFormat("d MMMM", Locale.forLanguageTag("ru")).format(Date())}",
                    points = editing?.points.orEmpty(),
                    editingCourse = editing,
                    basemapCourse = editing?.takeIf { it.map != null },
                    basemapOptions = withMap
                )
            }
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            AzimuthCourseEditorAction.Back -> viewModelScope.launch { navigation.back() }
            is AzimuthCourseEditorAction.NameChanged -> updateState { copy(name = action.name) }
            is AzimuthCourseEditorAction.MapTapped -> updateState {
                copy(points = relabel(points + CoursePoint("", action.latitude, action.longitude)))
            }
            is AzimuthCourseEditorAction.PointMoved -> updateState {
                copy(
                    points = points.mapIndexed { i, p -> if (i == action.index) p.copy(
                            latitude = action.latitude,
                            longitude = action.longitude
                        ) else p }
                )
            }
            AzimuthCourseEditorAction.UndoLast -> updateState { copy(points = relabel(points.dropLast(1))) }
            AzimuthCourseEditorAction.ShowBasemapPicker -> updateState { copy(isBasemapPickerVisible = true) }
            AzimuthCourseEditorAction.HideBasemapPicker -> updateState { copy(isBasemapPickerVisible = false) }
            is AzimuthCourseEditorAction.SelectBasemap -> updateState { copy(
                basemapCourse = action.course,
                isBasemapPickerVisible = false
            ) }
            AzimuthCourseEditorAction.Save -> save()
        }
    }

    private fun relabel(points: List<CoursePoint>): List<CoursePoint> {
        val labels = TrainingCourseFactory.manualLabels(points.size)
        return points.mapIndexed { i, p -> p.copy(label = labels[i]) }
    }

    private fun save() {
        val state = stateValue
        if (!state.canSave) return
        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            val basemap = state.basemapCourse
            val editing = state.editingCourse
            val course = (editing ?: TrainingCourse(name = "", points = emptyList(), source = TrainingCourseSource.MANUAL)).copy(
                name = state.name.trim().ifBlank { "Тренировочная дистанция" },
                points = state.points,
                map = basemap?.map,
                mapFilePath = basemap?.mapFilePath
            )
            interactor.save(course)
                .onSuccess { saved ->
                    if (editing == null) {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryAzimuthCourseCreated(
                                saved.source.toAnalytics(),
                                saved.points.size,
                                saved.map != null
                            )
                        )
                    }
                    navigation.back()
                    if (editing == null) navigation.navigate(DiaryNavigation.AzimuthSetupRoute(saved.id))
                }
                .onFailure { updateState { copy(isSaving = false) } }
        }
    }
}

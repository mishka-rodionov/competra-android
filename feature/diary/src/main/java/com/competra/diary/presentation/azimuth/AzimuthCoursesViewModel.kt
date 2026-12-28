package com.competra.diary.presentation.azimuth

import androidx.lifecycle.viewModelScope
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.data.navigation.TabRoutes
import com.competra.diary.data.azimuth.AzimuthCoursesAction
import com.competra.diary.data.azimuth.AzimuthCoursesState
import com.competra.diary.data.interactors.TrainingCourseInteractor
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.launch

/** ViewModel выбора тренировочной дистанции: «Мои тренировочные дистанции», создание, удаление. */
class AzimuthCoursesViewModel(
    private val interactor: TrainingCourseInteractor,
    private val navigation: Navigation
) : BaseViewModel<AzimuthCoursesState>(AzimuthCoursesState()) {

    /** Плановая, с карточки которой начата тренировка азимута; передаётся дальше в подготовку. */
    private var plannedSessionId: Long? = null

    /** Тренировка начата с плановой [id] (null — без плана). */
    fun setPlannedSession(id: Long?) {
        plannedSessionId = id
    }

    init {
        viewModelScope.launch {
            interactor.observeCourses().collect { courses -> updateState { copy(
                courses = courses,
                isLoading = false
            ) } }
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            AzimuthCoursesAction.Back -> viewModelScope.launch { navigation.back() }
            is AzimuthCoursesAction.OpenCourse ->
                viewModelScope.launch { navigation.navigate(
                    DiaryNavigation.AzimuthSetupRoute(action.course.id, plannedSessionId)
                ) }
            AzimuthCoursesAction.CreateOnMap ->
                viewModelScope.launch { navigation.navigate(DiaryNavigation.AzimuthCourseEditorRoute()) }
            AzimuthCoursesAction.FromCompetition -> viewModelScope.launch { navigation.switchTab(TabRoutes.EVENTS) }
            is AzimuthCoursesAction.AskDelete -> updateState { copy(deletingCourse = action.course) }
            AzimuthCoursesAction.CancelDelete -> updateState { copy(deletingCourse = null) }
            AzimuthCoursesAction.ConfirmDelete -> {
                val course = stateValue.deletingCourse ?: return
                updateState { copy(deletingCourse = null) }
                viewModelScope.launch { interactor.delete(course.id) }
            }
        }
    }
}

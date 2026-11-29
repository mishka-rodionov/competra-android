package com.competra.diary.presentation.list

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.data.list.DiaryListAction
import com.competra.diary.data.list.DiaryListState
import com.competra.diary.presentation.editor.toAnalytics
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.ui.BaseAction
import com.competra.ui.WorkoutTrackingRepository
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** ViewModel экрана списка тренировок дневника. */
class DiaryListViewModel(
    private val interactor: WorkoutInteractor,
    private val trackingRepository: WorkoutTrackingRepository,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<DiaryListState>(DiaryListState()) {

    init {
        loadWorkouts()
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            DiaryListAction.OpenCreateWorkout -> viewModelScope.launch {
                navigation.navigate(DiaryNavigation.WorkoutEditorRoute())
            }
            is DiaryListAction.OpenWorkoutDetails -> viewModelScope.launch {
                navigation.navigate(DiaryNavigation.WorkoutDetailRoute(action.workout.workout.id))
            }
            is DiaryListAction.ShowDeleteDialog -> updateState { copy(deletingWorkout = action.workout) }
            DiaryListAction.HideDeleteDialog -> updateState { copy(deletingWorkout = null) }
            is DiaryListAction.DeleteWorkout -> {
                updateState { copy(deletingWorkout = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.deleteWorkout(action.workout.workout.id).onSuccess {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryWorkoutDeleted(action.workout.workout.sportType.toAnalytics())
                        )
                    }
                    loadWorkouts()
                }
            }
            DiaryListAction.OpenSportPicker -> updateState { copy(isSportPickerVisible = true) }
            DiaryListAction.OpenSensors -> viewModelScope.launch { navigation.navigate(DiaryNavigation.SensorsRoute) }
            DiaryListAction.HideSportPicker -> updateState { copy(isSportPickerVisible = false) }
            is DiaryListAction.StartTracking -> {
                updateState { copy(isSportPickerVisible = false) }
                viewModelScope.launch {
                    navigation.navigate(DiaryNavigation.LiveTrackingRoute(action.sportType.name))
                }
            }
            DiaryListAction.OpenAzimuth -> {
                updateState { copy(isSportPickerVisible = false) }
                viewModelScope.launch { navigation.navigate(DiaryNavigation.AzimuthCoursesRoute) }
            }
            DiaryListAction.OpenInProgressWorkout -> {
                val workout = stateValue.inProgressWorkout?.workout ?: return
                viewModelScope.launch {
                    if (workout.trainingKind == TrainingKind.AZIMUTH) {
                        navigation.navigate(DiaryNavigation.AzimuthSessionRoute)
                    } else {
                        navigation.navigate(DiaryNavigation.LiveTrackingRoute(workout.sportType.name))
                    }
                }
            }
            DiaryListAction.FinalizeInProgressWorkout -> {
                val workout = stateValue.inProgressWorkout ?: return
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.updateWorkout(workout.copy(workout = workout.workout.copy(status = WorkoutStatus.COMPLETED)))
                    loadWorkouts()
                }
            }
        }
    }

    /**
     * Загружает тренировки. Вызывается и при первом появлении экрана, и при каждом
     * возврате на него (ON_RESUME из [DiaryListScreen]) — поэтому `isLoading` не
     * взводится здесь заново: спиннер должен появляться только один раз, на самой первой
     * загрузке (см. дефолт в [DiaryListState]), а последующие фоновые обновления не должны
     * дёргать список пропаданием контента.
     */
    fun loadWorkouts() {
        viewModelScope.launch(Dispatchers.IO) {
            interactor.getWorkouts()
                .onSuccess { list ->
                    val inProgress = list.find { it.workout.status == WorkoutStatus.IN_PROGRESS }
                    val rest = list.filterNot { it.workout.status == WorkoutStatus.IN_PROGRESS }
                    updateState {
                        copy(
                            workouts = rest,
                            inProgressWorkout = inProgress,
                            isTrackingAlive = trackingRepository.snapshot.value != null,
                            isLoading = false
                        )
                    }
                }
                .onFailure { updateState { copy(isLoading = false) } }
        }
    }
}

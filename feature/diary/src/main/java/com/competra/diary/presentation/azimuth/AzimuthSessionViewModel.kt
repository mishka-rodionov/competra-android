package com.competra.diary.presentation.azimuth

import androidx.lifecycle.viewModelScope
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.azimuth.AzimuthSessionAction
import com.competra.diary.data.azimuth.AzimuthSessionState
import com.competra.diary.data.interactors.TrainingCourseInteractor
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.domain.models.diary.azimuth.AzimuthMode
import com.competra.ui.BaseAction
import com.competra.ui.WorkoutTrackingController
import com.competra.ui.WorkoutTrackingRepository
import com.competra.ui.WorkoutTrackingStatus
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.launch

/**
 * ViewModel экрана бега: подключается к живому снимку сервиса записи, отдаёт команды «Пропустить КП»,
 * пауза, завершение. Когда сервис сохранил тренировку (вручную или после финиша), открывает разбор.
 */
class AzimuthSessionViewModel(
    private val controller: WorkoutTrackingController,
    private val trackingRepository: WorkoutTrackingRepository,
    private val workoutInteractor: WorkoutInteractor,
    private val courseInteractor: TrainingCourseInteractor,
    private val navigation: Navigation
) : BaseViewModel<AzimuthSessionState>(AzimuthSessionState()) {

    private var sessionSeen = false
    private var leaving = false

    init {
        viewModelScope.launch {
            trackingRepository.snapshot.collect { snapshot ->
                if (snapshot == null) {
                    if (sessionSeen) onSessionEnded()
                    return@collect
                }
                sessionSeen = true
                updateState {
                    copy(
                        status = snapshot.status,
                        elapsedSeconds = snapshot.elapsedSeconds,
                        azimuth = snapshot.azimuth,
                        points = snapshot.points,
                        isMapVisible = isMapVisible && snapshot.status == WorkoutTrackingStatus.PAUSED
                    )
                }
                if (stateValue.course == null) loadCourse(snapshot.azimuth?.workoutId)
            }
        }
        viewModelScope.launch {
            trackingRepository.completedAzimuthWorkoutId.collect { id -> if (id != null) openAnalysis(id) }
        }
    }

    private fun loadCourse(workoutId: Long?) {
        if (workoutId == null || workoutId == 0L) return
        viewModelScope.launch {
            val workout = workoutInteractor.getWorkoutById(workoutId).getOrNull()?.workout ?: return@launch
            val course = workout.trainingCourseId?.let { courseInteractor.getById(it) }
            updateState { copy(course = course, isBlind = workout.azimuthMode == AzimuthMode.BLIND) }
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            AzimuthSessionAction.SkipControl -> viewModelScope.launch { controller.skipControl() }
            AzimuthSessionAction.Pause -> viewModelScope.launch { controller.pause() }
            AzimuthSessionAction.Resume -> {
                updateState { copy(isMapVisible = false) }
                viewModelScope.launch { controller.resume() }
            }
            AzimuthSessionAction.ShowMap -> if (stateValue.status == WorkoutTrackingStatus.PAUSED) updateState { copy(
                    isMapVisible = true
                ) }
            AzimuthSessionAction.HideMap -> updateState { copy(isMapVisible = false) }
            AzimuthSessionAction.Finish -> updateState { copy(isStopDialogVisible = true) }
            AzimuthSessionAction.CancelFinish -> updateState { copy(isStopDialogVisible = false) }
            AzimuthSessionAction.ConfirmSave -> {
                updateState { copy(isStopDialogVisible = false) }
                viewModelScope.launch { controller.stop(discard = false) }
            }
            AzimuthSessionAction.ConfirmDiscard -> {
                updateState { copy(isStopDialogVisible = false) }
                viewModelScope.launch { controller.stop(discard = true) }
            }
        }
    }

    /** Сессия закончилась без сохранения (отменили) — уходим с экрана. */
    private fun onSessionEnded() {
        if (trackingRepository.completedAzimuthWorkoutId.value != null || leaving) return
        leaving = true
        viewModelScope.launch { navigation.back() }
    }

    private fun openAnalysis(workoutId: Long) {
        if (leaving) return
        leaving = true
        trackingRepository.consumeCompletedAzimuth()
        viewModelScope.launch {
            navigation.back()
            navigation.navigate(DiaryNavigation.AzimuthAnalysisRoute(workoutId))
        }
    }
}

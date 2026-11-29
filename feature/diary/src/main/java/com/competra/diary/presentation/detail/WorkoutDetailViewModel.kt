package com.competra.diary.presentation.detail

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.data.navigation.ProfileNavigation
import com.competra.diary.presentation.common.currentHeartRateZones
import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.timeInZonesSec
import com.competra.domain.repository.user.UserRepository
import com.competra.diary.data.detail.WorkoutDetailAction
import com.competra.diary.data.detail.WorkoutDetailState
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.presentation.editor.toAnalytics
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** ViewModel карточки одной тренировки. */
class WorkoutDetailViewModel(
    private val interactor: WorkoutInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker,
    private val userRepository: UserRepository
) : BaseViewModel<WorkoutDetailState>(WorkoutDetailState()) {

    /** Загружает тренировку и считает разбор пульса по текущим зонам профиля. */
    fun load(workoutId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val workout = interactor.getWorkoutById(workoutId).getOrNull()
            val samples = workout?.workout?.let { HeartRateCodec.decode(it.startedAt ?: 0L, it.hrEncoded) }.orEmpty()
            val zones = if (samples.isEmpty()) null else userRepository.currentHeartRateZones()
            updateState {
                copy(
                    workout = workout,
                    heartRateSamples = samples,
                    heartRateZones = zones,
                    timeInZonesSec = zones?.let { timeInZonesSec(samples, it) }.orEmpty()
                )
            }
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            WorkoutDetailAction.EditClick -> {
                val workoutId = stateValue.workout?.workout?.id ?: return
                viewModelScope.launch { navigation.navigate(DiaryNavigation.WorkoutEditorRoute(workoutId)) }
            }
            WorkoutDetailAction.DeleteClick -> updateState { copy(isDeleteDialogVisible = true) }
            WorkoutDetailAction.CancelDeleteClick -> updateState { copy(isDeleteDialogVisible = false) }
            WorkoutDetailAction.ConfirmDeleteClick -> {
                val workout = stateValue.workout?.workout ?: return
                updateState { copy(isDeleteDialogVisible = false) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.deleteWorkout(workout.id).onSuccess {
                        analytics.trackEvent(AnalyticsEvent.DiaryWorkoutDeleted(workout.sportType.toAnalytics()))
                    }
                    navigation.back()
                }
            }
            WorkoutDetailAction.BackClick -> viewModelScope.launch { navigation.back() }
            WorkoutDetailAction.ConfigureZonesClick ->
                viewModelScope.launch { navigation.navigate(ProfileNavigation.ProfileEditorRoute) }
            WorkoutDetailAction.AzimuthAnalysisClick -> {
                val workoutId = stateValue.workout?.workout?.id ?: return
                viewModelScope.launch { navigation.navigate(DiaryNavigation.AzimuthAnalysisRoute(workoutId)) }
            }
            WorkoutDetailAction.ViewTrackClick -> {
                val workoutId = stateValue.workout?.workout?.id ?: return
                viewModelScope.launch { navigation.navigate(DiaryNavigation.WorkoutTrackRoute(workoutId)) }
            }
        }
    }
}

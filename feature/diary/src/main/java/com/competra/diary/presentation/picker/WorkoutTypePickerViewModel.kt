package com.competra.diary.presentation.picker

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.BaseNavigation
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.picker.WorkoutTypePickerAction
import com.competra.diary.data.picker.WorkoutTypePickerState
import com.competra.diary.presentation.editor.toAnalytics
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TrainingKind
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.launch

/**
 * ViewModel экрана «Какая тренировка?». Выбор уводит со страницы с заменой: после записи трека
 * или из тренировки азимута «Назад» возвращает в список дневника, а не к плиткам.
 */
class WorkoutTypePickerViewModel(
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<WorkoutTypePickerState>(WorkoutTypePickerState()) {

    override fun onAction(action: BaseAction) {
        when (action) {
            WorkoutTypePickerAction.Back -> viewModelScope.launch { navigation.back() }
            is WorkoutTypePickerAction.SelectSport ->
                if (action.sportType == SportType.ORIENTEERING) {
                    updateState { copy(isOrienteeringSheetVisible = true) }
                } else {
                    start(action.sportType, TrainingKind.REGULAR)
                }
            WorkoutTypePickerAction.DismissOrienteering -> updateState { copy(isOrienteeringSheetVisible = false) }
            is WorkoutTypePickerAction.StartOrienteering -> {
                updateState { copy(isOrienteeringSheetVisible = false) }
                start(SportType.ORIENTEERING, action.trainingKind)
            }
        }
    }

    private fun start(sportType: SportType, trainingKind: TrainingKind) {
        analytics.trackEvent(
            AnalyticsEvent.DiaryWorkoutTypeSelected(sportType.toAnalytics(), trainingKind.toAnalytics())
        )
        val destination: BaseNavigation = when (trainingKind) {
            TrainingKind.REGULAR -> DiaryNavigation.LiveTrackingRoute(sportType.name)
            // Азимутная тренировка всегда ориентирование: вид спорта задаёт сервис при старте.
            TrainingKind.AZIMUTH -> DiaryNavigation.AzimuthCoursesRoute()
        }
        viewModelScope.launch {
            navigation.back()
            navigation.navigate(destination)
        }
    }
}

/** Тип тренировки для аналитики. */
fun TrainingKind.toAnalytics(): AnalyticsEvent.DiaryTrainingKind = when (this) {
    TrainingKind.REGULAR -> AnalyticsEvent.DiaryTrainingKind.REGULAR
    TrainingKind.AZIMUTH -> AnalyticsEvent.DiaryTrainingKind.AZIMUTH
}

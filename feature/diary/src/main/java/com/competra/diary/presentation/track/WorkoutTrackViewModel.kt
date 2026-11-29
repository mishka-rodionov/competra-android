package com.competra.diary.presentation.track

import androidx.lifecycle.viewModelScope
import com.competra.data.navigation.Navigation
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.data.track.WorkoutTrackAction
import com.competra.diary.data.track.WorkoutTrackState
import com.competra.diary.presentation.common.GpxExporter
import com.competra.diary.presentation.common.currentHeartRateZones
import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.TrackCodec
import com.competra.domain.repository.user.UserRepository
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

/** ViewModel полноэкранного просмотра трека тренировки: раскраска по скорости или пульсу, экспорт GPX. */
class WorkoutTrackViewModel(
    private val interactor: WorkoutInteractor,
    private val navigation: Navigation,
    private val userRepository: UserRepository
) : BaseViewModel<WorkoutTrackState>(WorkoutTrackState()) {

    private val _exportGpxEvent = MutableSharedFlow<Pair<String, String>>()

    /** (имя файла, содержимое GPX) — экран пишет файл в кэш и открывает системный шаринг. */
    val exportGpxEvent: SharedFlow<Pair<String, String>> = _exportGpxEvent

    /** Загружает тренировку, декодирует трек и пульс. */
    fun load(workoutId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val workout = interactor.getWorkoutById(workoutId).getOrNull() ?: return@launch
            val startedAt = workout.workout.startedAt ?: 0L
            val samples = HeartRateCodec.decode(startedAt, workout.workout.hrEncoded)
            val zones = if (samples.isEmpty()) null else userRepository.currentHeartRateZones()
            updateState {
                copy(
                    workout = workout,
                    points = TrackCodec.decode(startedAt, workout.workout.trackEncoded),
                    heartRateSamples = samples,
                    heartRateZones = zones
                )
            }
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            WorkoutTrackAction.BackClick -> viewModelScope.launch { navigation.back() }
            WorkoutTrackAction.ExportGpxClick -> exportGpx()
            is WorkoutTrackAction.SetColorMode -> updateState { copy(colorMode = action.mode) }
        }
    }

    private fun exportGpx() {
        val s = stateValue
        val workout = s.workout?.workout ?: return
        if (s.points.isEmpty()) return
        viewModelScope.launch(Dispatchers.Default) {
            val content = GpxExporter.buildGpx(workout.sportType, s.points, s.heartRateSamples)
            val fileName = GpxExporter.fileName(workout.sportType, workout.startedAt)
            _exportGpxEvent.emit(fileName to content)
        }
    }
}

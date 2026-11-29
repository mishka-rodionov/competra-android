package com.competra.diary.presentation.editor

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.Navigation
import com.competra.diary.data.editor.WorkoutEditorAction
import com.competra.diary.data.editor.WorkoutEditorState
import com.competra.diary.data.editor.totalDurationSeconds
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.presentation.common.hasRunDetails
import com.competra.domain.models.diary.BikeDetails
import com.competra.domain.models.diary.RunDetails
import com.competra.domain.models.diary.SkiDetails
import com.competra.domain.models.diary.SkiStyle
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** ViewModel формы создания/редактирования тренировки (ручной ввод и планирование). */
class WorkoutEditorViewModel(
    private val interactor: WorkoutInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<WorkoutEditorState>(WorkoutEditorState()) {

    /**
     * Загружает существующую тренировку для редактирования. При null — форма создания: [date]
     * (`YYYY-MM-DD`) и [status] (имя [WorkoutStatus]) приходят из «Запланировать на этот день» в календаре.
     */
    fun load(workoutId: Long?, date: String? = null, status: String? = null) {
        if (workoutId == null) {
            val initialStatus = status?.let { runCatching { WorkoutStatus.valueOf(it) }.getOrNull() }
                ?.takeIf { it != WorkoutStatus.IN_PROGRESS }
                ?: WorkoutStatus.COMPLETED
            // День из календаря — полдень этого дня: так дата не «уплывает» на соседние сутки при показе в
            // другом часовом поясе (веб показывает scheduledDate как момент).
            val initialDate = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?.atTime(LocalTime.NOON)?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
                ?: System.currentTimeMillis()
            updateState { WorkoutEditorState(status = initialStatus, dateMillis = initialDate) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            interactor.getWorkoutById(workoutId).onSuccess { existing ->
                val details = existing ?: return@onSuccess
                updateState {
                    WorkoutEditorState(
                        workoutId = details.workout.id,
                        sportType = details.workout.sportType,
                        status = details.workout.status,
                        dateMillis = details.workout.startedAt
                            ?: details.workout.scheduledDate
                            ?: System.currentTimeMillis(),
                        durationHoursInput = details.workout.durationSeconds?.let { (it / 3600).toString() }.orEmpty(),
                        durationMinutesInput = details.workout.durationSeconds?.let { (it % 3600 / 60).toString() }.orEmpty(),
                        durationSecondsInput = details.workout.durationSeconds?.let { (it % 60).toString() }.orEmpty(),
                        distanceKmInput = details.workout.distanceMeters?.let { (it / 1000.0).toString() }.orEmpty(),
                        elevationGainInput = details.workout.elevationGainMeters?.toString().orEmpty(),
                        notes = details.workout.notes.orEmpty(),
                        cadenceSpmInput = details.runDetails?.cadenceSpm?.toString().orEmpty(),
                        cadenceRpmInput = details.bikeDetails?.cadenceRpm?.toString().orEmpty(),
                        powerWattsInput = details.bikeDetails?.powerWatts?.toString().orEmpty(),
                        skiStyle = details.skiDetails?.style ?: SkiStyle.CLASSIC
                    )
                }
            }
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            is WorkoutEditorAction.SelectSportType -> updateState { copy(sportType = action.sportType) }
            is WorkoutEditorAction.SelectStatus -> updateState { copy(status = action.status) }
            is WorkoutEditorAction.ChangeDate -> updateState { copy(dateMillis = action.dateMillis) }
            is WorkoutEditorAction.ChangeDurationHours -> updateState { copy(durationHoursInput = action.value) }
            is WorkoutEditorAction.ChangeDurationMinutes -> updateState { copy(durationMinutesInput = action.value) }
            is WorkoutEditorAction.ChangeDurationSeconds -> updateState { copy(durationSecondsInput = action.value) }
            is WorkoutEditorAction.ChangeDistance -> updateState { copy(distanceKmInput = action.value) }
            is WorkoutEditorAction.ChangeElevationGain -> updateState { copy(elevationGainInput = action.value) }
            is WorkoutEditorAction.ChangeNotes -> updateState { copy(notes = action.value) }
            is WorkoutEditorAction.ChangeCadenceSpm -> updateState { copy(cadenceSpmInput = action.value) }
            is WorkoutEditorAction.ChangeCadenceRpm -> updateState { copy(cadenceRpmInput = action.value) }
            is WorkoutEditorAction.ChangePowerWatts -> updateState { copy(powerWattsInput = action.value) }
            is WorkoutEditorAction.SelectSkiStyle -> updateState { copy(skiStyle = action.style) }
            WorkoutEditorAction.Save -> save()
        }
    }

    private fun save() {
        val s = stateValue
        val isNew = s.workoutId == null
        updateState { copy(isSaving = true) }
        viewModelScope.launch(Dispatchers.IO) {
            // Редактор правит только поля формы: серверный id, трек и пульс берутся из сохранённой
            // записи — иначе правка теряла бы их, а синк создавал бы на сервере дубль.
            val existingWithDetails = s.workoutId?.let { interactor.getWorkoutById(it).getOrNull() }
            val existing = existingWithDetails?.workout
            val workout = Workout(
                id = s.workoutId ?: 0,
                remoteId = existing?.remoteId,
                trackEncoded = existing?.trackEncoded,
                hrEncoded = existing?.hrEncoded,
                avgHeartRate = existing?.avgHeartRate,
                maxHeartRate = existing?.maxHeartRate,
                // Азимутная тренировка остаётся азимутной: дистанция, режим и итоги перегонов не в форме.
                trainingKind = existing?.trainingKind ?: TrainingKind.REGULAR,
                trainingCourseId = existing?.trainingCourseId,
                azimuthMode = existing?.azimuthMode,
                corridorHalfWidthMeters = existing?.corridorHalfWidthMeters,
                medianGpsAccuracyMeters = existing?.medianGpsAccuracyMeters,
                serverUpdatedAt = existing?.serverUpdatedAt,
                sportType = s.sportType,
                status = s.status,
                scheduledDate = if (s.status == WorkoutStatus.PLANNED) s.dateMillis else null,
                startedAt = if (s.status == WorkoutStatus.COMPLETED) s.dateMillis else null,
                durationSeconds = s.totalDurationSeconds(),
                distanceMeters = s.distanceKmInput.toDoubleOrNull()?.times(1000)?.toInt(),
                elevationGainMeters = s.elevationGainInput.toIntOrNull(),
                notes = s.notes.ifBlank { null }
            )
            val workoutWithDetails = WorkoutWithDetails(
                workout = workout,
                runDetails = if (s.sportType.hasRunDetails()) {
                    RunDetails(workoutId = workout.id, cadenceSpm = s.cadenceSpmInput.toIntOrNull())
                } else null,
                bikeDetails = if (s.sportType == SportType.CYCLING) {
                    BikeDetails(
                        workoutId = workout.id,
                        cadenceRpm = s.cadenceRpmInput.toIntOrNull(),
                        powerWatts = s.powerWattsInput.toIntOrNull()
                    )
                } else null,
                skiDetails = if (s.sportType == SportType.SKIING) {
                    SkiDetails(workoutId = workout.id, style = s.skiStyle)
                } else null,
                azimuthLegs = existingWithDetails?.azimuthLegs.orEmpty()
            )

            val result = if (s.workoutId == null) {
                interactor.saveWorkout(workoutWithDetails)
            } else {
                interactor.updateWorkout(workoutWithDetails)
            }

            result.onSuccess {
                analytics.trackEvent(
                    AnalyticsEvent.DiaryWorkoutSaved(
                        sportType = s.sportType.toAnalytics(),
                        status = s.status.toAnalytics(),
                        isNew = isNew,
                        hasHeartRate = workout.hrEncoded != null
                    )
                )
                updateState { copy(isSaving = false, isSaved = true) }
                navigation.back()
            }.onFailure {
                updateState { copy(isSaving = false) }
            }
        }
    }
}

/** Вид спорта для параметров аналитики дневника (используется и сервисом трекинга в `:app`). */
fun SportType.toAnalytics(): AnalyticsEvent.DiarySportType = when (this) {
    SportType.RUNNING -> AnalyticsEvent.DiarySportType.RUNNING
    SportType.CYCLING -> AnalyticsEvent.DiarySportType.CYCLING
    SportType.SKIING -> AnalyticsEvent.DiarySportType.SKIING
    SportType.ORIENTEERING -> AnalyticsEvent.DiarySportType.ORIENTEERING
}

internal fun WorkoutStatus.toAnalytics(): AnalyticsEvent.DiaryWorkoutStatus = when (this) {
    WorkoutStatus.PLANNED -> AnalyticsEvent.DiaryWorkoutStatus.PLANNED
    // Редактор никогда не сохраняет IN_PROGRESS (выставляется только сервисом трекинга) —
    // ветка нужна лишь для исчерпывающего when по WorkoutStatus.
    WorkoutStatus.IN_PROGRESS, WorkoutStatus.COMPLETED -> AnalyticsEvent.DiaryWorkoutStatus.COMPLETED
}

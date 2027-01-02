package com.competra.diary.presentation.plan

import com.competra.domain.models.diary.RacePriority
import com.competra.domain.models.diary.isFromCompetition
import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.Navigation
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.diary.data.interactors.TrainingCourseInteractor
import com.competra.diary.data.plan.IntensityKind
import com.competra.diary.data.plan.PlannedSessionEditorAction
import com.competra.diary.data.plan.PlannedSessionEditorState
import com.competra.diary.presentation.common.toAnalytics
import com.competra.diary.presentation.editor.toAnalytics
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TargetIntensity
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.WorkoutType
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/** ViewModel редактора плановой тренировки (этап 2 `training-plan.md`). */
class PlannedSessionEditorViewModel(
    private val interactor: PlannedSessionInteractor,
    private val courseInteractor: TrainingCourseInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<PlannedSessionEditorState>(PlannedSessionEditorState()) {

    private var existing: PlannedSession? = null

    /** Форма уже загружена: поворот экрана не должен стереть правки повторной загрузкой. */
    private var isLoadStarted = false

    init {
        viewModelScope.launch {
            courseInteractor.observeCourses().collect { courses -> updateState { copy(courses = courses) } }
        }
    }

    /** Загружает плановую [plannedSessionId] для правки или открывает новую на [date] (`YYYY-MM-DD`). */
    fun load(plannedSessionId: Long?, date: String?, fromCalendar: Boolean) {
        if (isLoadStarted) return
        isLoadStarted = true
        if (plannedSessionId == null) {
            val day = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
            updateState { copy(date = day, fromCalendar = fromCalendar).let { it.copy(savedForm = it.formFields) } }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val session = interactor.getById(plannedSessionId) ?: return@launch
            existing = session
            updateState { filledFrom(session, fromCalendar).let { it.copy(savedForm = it.formFields) } }
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            is PlannedSessionEditorAction.ChangeDate -> updateState { copy(date = action.date) }
            is PlannedSessionEditorAction.SelectSportType -> updateState {
                copy(
                    sportType = action.sportType,
                    isAzimuth = isAzimuth && action.sportType == SportType.ORIENTEERING,
                    // «Сила / ОФП» — без дистанции, тип по умолчанию тот же.
                    workoutType = if (action.sportType == SportType.STRENGTH) WorkoutType.STRENGTH else workoutType,
                    distanceKmInput = if (action.sportType.hasDistance) distanceKmInput else ""
                )
            }
            is PlannedSessionEditorAction.SelectWorkoutType -> updateState { copy(workoutType = action.workoutType) }
            is PlannedSessionEditorAction.SetAzimuth -> updateState {
                copy(
                    isAzimuth = action.enabled,
                    workoutType = if (action.enabled) WorkoutType.TECHNIQUE else workoutType
                )
            }
            is PlannedSessionEditorAction.SelectCourse -> updateState { copy(trainingCourseId = action.courseId) }
            is PlannedSessionEditorAction.ChangeTitle -> updateState { copy(title = action.value) }
            is PlannedSessionEditorAction.ChangeDescription -> updateState { copy(description = action.value) }
            is PlannedSessionEditorAction.ChangeDuration -> updateState { copy(
                durationMinutesInput = action.value,
                error = null
            ) }
            is PlannedSessionEditorAction.ChangeDistance -> updateState { copy(
                distanceKmInput = action.value,
                error = null
            ) }
            is PlannedSessionEditorAction.SelectIntensityKind -> updateState {
                copy(
                    intensityKind = action.kind,
                    intensityValue = when (action.kind) {
                        IntensityKind.NONE -> null
                        IntensityKind.HEART_RATE_ZONE -> intensityValue?.takeIf { it in TargetIntensity.ZONE_RANGE } ?: 2
                        IntensityKind.RPE -> intensityValue?.takeIf { it in TargetIntensity.RPE_RANGE } ?: 5
                    }
                )
            }
            is PlannedSessionEditorAction.SelectIntensityValue -> updateState { copy(intensityValue = action.value) }
            is PlannedSessionEditorAction.SelectRacePriority -> updateState { copy(racePriority = action.priority) }
            PlannedSessionEditorAction.Save -> save()
            PlannedSessionEditorAction.AskDelete -> updateState { copy(isDeleteDialogVisible = true) }
            PlannedSessionEditorAction.CancelDelete -> updateState { copy(isDeleteDialogVisible = false) }
            PlannedSessionEditorAction.ConfirmDelete -> {
                val id = stateValue.plannedSessionId ?: return
                updateState { copy(isDeleteDialogVisible = false) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.delete(id)
                    navigation.back()
                }
            }
        }
    }

    /** Форма с полями сохранённой плановой [session]. */
    private fun PlannedSessionEditorState.filledFrom(
        session: PlannedSession,
        fromCalendar: Boolean
    ): PlannedSessionEditorState {
        val intensity = session.targetIntensity
        return copy(
            plannedSessionId = session.id,
            date = session.plannedDate,
            sportType = session.sportType,
            workoutType = session.workoutType,
            isAzimuth = session.trainingKind == TrainingKind.AZIMUTH,
            trainingCourseId = session.trainingCourseId,
            title = session.title.orEmpty(),
            description = session.description.orEmpty(),
            durationMinutesInput = session.targetDurationSeconds?.let { (it / 60).toString() }.orEmpty(),
            distanceKmInput = session.targetDistanceMeters?.let { (it / 1000.0).toString() }.orEmpty(),
            intensityKind = when (intensity) {
                is TargetIntensity.HeartRateZone -> IntensityKind.HEART_RATE_ZONE
                is TargetIntensity.Rpe -> IntensityKind.RPE
                null -> IntensityKind.NONE
            },
            intensityValue = when (intensity) {
                is TargetIntensity.HeartRateZone -> intensity.zone
                is TargetIntensity.Rpe -> intensity.value
                null -> null
            },
            racePriority = session.racePriority ?: RacePriority.B,
            isFromCompetition = session.isFromCompetition,
            fromCalendar = fromCalendar
        )
    }

    private fun save() {
        val s = stateValue
        val minutes = s.durationMinutesInput.trim().takeIf { it.isNotEmpty() }?.let { it.toIntOrNull() ?: -1 }
        val km = s.distanceKmInput.trim().replace(
            ',',
            '.'
        ).takeIf { it.isNotEmpty() }?.let { it.toDoubleOrNull() ?: -1.0 }
        if ((minutes != null && minutes !in 1..24 * 60) || (km != null && (km <= 0.0 || km > 1000.0))) {
            updateState { copy(error = "Проверьте длительность (1–1440 мин) и дистанцию (до 1000 км)") }
            return
        }
        val intensity = when (s.intensityKind) {
            IntensityKind.NONE -> null
            IntensityKind.HEART_RATE_ZONE -> TargetIntensity.of(TargetIntensity.TYPE_HEART_RATE_ZONE, s.intensityValue)
            IntensityKind.RPE -> TargetIntensity.of(TargetIntensity.TYPE_RPE, s.intensityValue)
        }
        val isAzimuth = s.isAzimuth && s.sportType == SportType.ORIENTEERING
        val base = existing
        val session = (base ?: PlannedSession(plannedDate = s.date, sportType = s.sportType, workoutType = s.workoutType)).copy(
            plannedDate = s.date,
            sportType = s.sportType,
            workoutType = s.workoutType,
            trainingKind = if (isAzimuth) TrainingKind.AZIMUTH else TrainingKind.REGULAR,
            title = s.title.trim().ifEmpty { null },
            description = s.description.trim().ifEmpty { null },
            targetDurationSeconds = minutes?.times(60),
            targetDistanceMeters = km?.let { (it * 1000).roundToInt() }?.takeIf { s.sportType.hasDistance },
            targetIntensity = intensity,
            trainingCourseId = s.trainingCourseId.takeIf { isAzimuth },
            racePriority = s.racePriority.takeIf { s.workoutType == WorkoutType.RACE }
        )
        updateState { copy(isSaving = true, error = null) }
        viewModelScope.launch(Dispatchers.IO) {
            interactor.save(session)
                .onSuccess {
                    analytics.trackEvent(
                        AnalyticsEvent.DiaryPlannedSessionSaved(
                            sportType = session.sportType.toAnalytics(),
                            workoutType = session.workoutType.toAnalytics(),
                            isNew = base == null,
                            hasTargetIntensity = intensity != null,
                            source = if (s.fromCalendar) AnalyticsEvent.DiaryPlannedSessionSource.CALENDAR_DAY
                            else AnalyticsEvent.DiaryPlannedSessionSource.EDITOR
                        )
                    )
                    navigation.back()
                }
                .onFailure { updateState { copy(isSaving = false, error = "Не удалось сохранить") } }
        }
    }
}

package com.competra.diary.presentation.editor

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.Navigation
import com.competra.diary.data.editor.WorkoutEditorAction
import com.competra.diary.data.editor.WorkoutEditorState
import com.competra.diary.data.editor.totalDurationSeconds
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.diary.presentation.common.titleText
import com.competra.diary.presentation.common.manualZoneInputsOf
import com.competra.diary.presentation.common.manualZoneSecondsOf
import com.competra.domain.diary.zones.validateManualZones
import com.competra.domain.diary.plan.planPromptCandidates
import com.competra.domain.models.diary.PlannedSession
import com.competra.diary.presentation.common.hasRunDetails
import com.competra.domain.models.diary.BikeDetails
import com.competra.domain.models.diary.RunDetails
import com.competra.domain.models.diary.SkiDetails
import com.competra.domain.models.diary.SkiStyle
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutSource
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
    private val planInteractor: PlannedSessionInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<WorkoutEditorState>(WorkoutEditorState()) {

    /** RPE сохранённой записи — событие `diary_workout_rpe_set` шлётся, только если оценка изменилась. */
    private var initialRpe: Int? = null

    /** Форма уже загружена: поворот экрана не должен стереть правки повторной загрузкой. */
    private var isLoadStarted = false

    /** Тренировка, сохранённая перед вопросом о плане. */
    private var savedWorkoutId: Long? = null

    /**
     * Загружает существующую тренировку для редактирования. При null — форма создания: [date] (`YYYY-MM-DD`)
     * — день из календаря («Добавить тренировку за этот день»); [plannedSessionId] — «Записать» на карточке
     * плановой: вид спорта, тип и день берутся из плана. Статус новой тренировки — всегда «Выполнена»
     * ([status] `PLANNED` устарел: план — отдельная сущность).
     */
    fun load(workoutId: Long?, date: String? = null, status: String? = null, plannedSessionId: Long? = null) {
        if (isLoadStarted) return
        isLoadStarted = true
        if (workoutId == null) {
            viewModelScope.launch(Dispatchers.IO) {
                val plan = plannedSessionId?.let { planInteractor.getById(it) }?.takeIf { !it.isDeleted }
                // День — полдень: так дата не «уплывает» на соседние сутки при показе в другом часовом поясе.
                val day = plan?.plannedDate ?: date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val initialDate = day?.atTime(LocalTime.NOON)?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
                    ?: System.currentTimeMillis()
                updateState {
                    WorkoutEditorState(
                        status = WorkoutStatus.COMPLETED,
                        dateMillis = initialDate,
                        sportType = plan?.sportType ?: SportType.RUNNING,
                        workoutType = plan?.workoutType,
                        plannedSessionId = plan?.id,
                        plannedSessionTitle = plan?.titleText()
                    ).let { it.copy(savedForm = it.formFields) }
                }
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            interactor.getWorkoutById(workoutId).onSuccess { existing ->
                val details = existing ?: return@onSuccess
                initialRpe = details.workout.rpe
                val plan = details.workout.plannedSessionId?.let { planInteractor.getById(it) }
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
                        skiStyle = details.skiDetails?.style ?: SkiStyle.CLASSIC,
                        workoutType = details.workout.workoutType,
                        rpe = details.workout.rpe,
                        plannedSessionId = details.workout.plannedSessionId,
                        plannedSessionTitle = plan?.titleText(),
                        manualZoneInputs = manualZoneInputsOf(details.workout.manualZoneSeconds),
                        hasHeartRate = details.workout.hrEncoded != null
                    ).let { it.copy(savedForm = it.formFields) }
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
            is WorkoutEditorAction.SelectWorkoutType -> updateState { copy(workoutType = action.workoutType) }
            is WorkoutEditorAction.SelectRpe -> updateState { copy(rpe = action.rpe) }
            is WorkoutEditorAction.ChangeManualZones -> updateState { copy(
                manualZoneInputs = action.inputs,
                manualZonesError = null
            ) }
            WorkoutEditorAction.Save -> save()
            is WorkoutEditorAction.LinkToPlan -> {
                val workoutId = savedWorkoutId ?: return
                val plan = stateValue.planPrompt.firstOrNull { it.id == action.plannedSessionId }
                updateState { copy(planPrompt = emptyList()) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.linkToPlan(workoutId, action.plannedSessionId, plan?.workoutType).onSuccess {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryWorkoutLinkedToPlan(AnalyticsEvent.DiaryPlanLinkSource.SAVE_PROMPT)
                        )
                    }
                    navigation.back()
                }
            }
            WorkoutEditorAction.DismissPlanPrompt -> {
                updateState { copy(planPrompt = emptyList()) }
                viewModelScope.launch { navigation.back() }
            }
        }
    }

    private fun save() {
        val s = stateValue
        val isNew = s.workoutId == null
        // Ручные зоны — только у тренировки без пульса; проверка суммы против длительности (этап 4е).
        val manualZones = if (s.hasHeartRate) null else manualZoneSecondsOf(s.manualZoneInputs)
        manualZones?.let { seconds ->
            validateManualZones(seconds, s.totalDurationSeconds())?.let { error ->
                updateState { copy(manualZonesError = error) }
                return
            }
        }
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
                // Редактор сохраняет только выполненные: план — отдельная сущность (PlannedSession).
                status = WorkoutStatus.COMPLETED,
                scheduledDate = null,
                startedAt = s.dateMillis,
                durationSeconds = s.totalDurationSeconds(),
                // «Сила / ОФП» — без дистанции и набора.
                distanceMeters = s.distanceKmInput.toDoubleOrNull()?.times(
                    1000
                )?.toInt()?.takeIf { s.sportType.hasDistance },
                elevationGainMeters = s.elevationGainInput.toIntOrNull()?.takeIf { s.sportType.hasDistance },
                notes = s.notes.ifBlank { null },
                plannedSessionId = s.plannedSessionId,
                workoutType = s.workoutType,
                rpe = s.rpe,
                // Источник и связь с соревнованием от формы не зависят: новая — «вручную», правка их сохраняет.
                source = existing?.source ?: WorkoutSource.MANUAL,
                externalId = existing?.externalId,
                sourceCompetitionId = existing?.sourceCompetitionId,
                // С пульсом блока нет: сохранённые ручные зоны остаются (не учитываются, пока есть пульс).
                manualZoneSeconds = if (s.hasHeartRate) existing?.manualZoneSeconds else manualZones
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
                azimuthLegs = existingWithDetails?.azimuthLegs.orEmpty(),
                // Круги из импортированного файла в форме не редактируются — правка их сохраняет.
                laps = existingWithDetails?.laps.orEmpty()
            )

            val result: Result<Long> = if (s.workoutId == null) {
                interactor.saveWorkout(workoutWithDetails).map { it.workout.id }
            } else {
                interactor.updateWorkout(workoutWithDetails).map { s.workoutId }
            }

            result.onSuccess { savedId ->
                analytics.trackEvent(
                    AnalyticsEvent.DiaryWorkoutSaved(
                        sportType = s.sportType.toAnalytics(),
                        status = AnalyticsEvent.DiaryWorkoutStatus.COMPLETED,
                        isNew = isNew,
                        hasHeartRate = workout.hrEncoded != null
                    )
                )
                if (s.rpe != null && s.rpe != initialRpe) {
                    analytics.trackEvent(AnalyticsEvent.DiaryWorkoutRpeSet(s.rpe, AnalyticsEvent.DiaryRpeSource.EDITOR))
                }
                savedWorkoutId = savedId
                val planId = s.plannedSessionId
                if (planId != null) {
                    // Одна плановая — не больше одной тренировки: ссылка переносится с другой, если была.
                    interactor.linkToPlan(savedId, planId)
                    if (isNew) {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryWorkoutLinkedToPlan(
                                AnalyticsEvent.DiaryPlanLinkSource.STARTED_FROM_PLAN
                            )
                        )
                    }
                }
                val candidates = if (isNew && planId == null) planPromptFor(workout.copy(id = savedId)) else emptyList()
                updateState { copy(isSaving = false, isSaved = true, planPrompt = candidates) }
                if (candidates.isEmpty()) navigation.back()
            }.onFailure {
                updateState { copy(isSaving = false) }
            }
        }
    }

    /** Плановые для вопроса «Это тренировка по плану «…»?» после сохранения новой тренировки без плана. */
    private suspend fun planPromptFor(workout: Workout): List<PlannedSession> {
        val sessions = planInteractor.getActive()
        if (sessions.isEmpty()) return emptyList()
        val workouts = interactor.getWorkoutsLight().getOrNull().orEmpty()
        return planPromptCandidates(workout, sessions, workouts, ZoneId.systemDefault())
    }
}

/** Вид спорта для параметров аналитики дневника (используется и сервисом трекинга в `:app`). */
fun SportType.toAnalytics(): AnalyticsEvent.DiarySportType = when (this) {
    SportType.RUNNING -> AnalyticsEvent.DiarySportType.RUNNING
    SportType.CYCLING -> AnalyticsEvent.DiarySportType.CYCLING
    SportType.SKIING -> AnalyticsEvent.DiarySportType.SKIING
    SportType.ORIENTEERING -> AnalyticsEvent.DiarySportType.ORIENTEERING
    SportType.STRENGTH -> AnalyticsEvent.DiarySportType.STRENGTH
    SportType.WALKING_HIKING -> AnalyticsEvent.DiarySportType.WALKING_HIKING
    SportType.OTHER -> AnalyticsEvent.DiarySportType.OTHER
}

internal fun WorkoutStatus.toAnalytics(): AnalyticsEvent.DiaryWorkoutStatus = when (this) {
    WorkoutStatus.PLANNED -> AnalyticsEvent.DiaryWorkoutStatus.PLANNED
    // Редактор никогда не сохраняет IN_PROGRESS (выставляется только сервисом трекинга) —
    // ветка нужна лишь для исчерпывающего when по WorkoutStatus.
    WorkoutStatus.IN_PROGRESS, WorkoutStatus.COMPLETED -> AnalyticsEvent.DiaryWorkoutStatus.COMPLETED
}

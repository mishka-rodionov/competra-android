package com.competra.diary.presentation.list

import com.competra.diary.data.interactors.SeasonInteractor
import com.competra.diary.presentation.common.currentHeartRateZones
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.season.contains
import com.competra.domain.diary.zones.weekZoneComparison
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.repository.user.UserRepository
import kotlinx.coroutines.Job
import com.competra.diary.presentation.plan.ManualZonesPromptInfo
import com.competra.diary.data.interactors.PlanTemplateInteractor
import com.competra.diary.data.list.WeekDialog
import com.competra.domain.diary.plan.WeekCopyMode
import com.competra.domain.diary.plan.WeekPlanChange
import com.competra.domain.diary.plan.copyWeek
import com.competra.domain.diary.plan.copyableSessions
import com.competra.domain.diary.plan.sessionsFromTemplate
import com.competra.domain.diary.plan.templateFromWeek
import com.competra.domain.diary.form.formSnapshot
import com.competra.domain.repository.diary.RaceResultRemoteRepository
import com.competra.domain.models.diary.isRaceFromCompetition
import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsScreen
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.EventsNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.diary.data.list.AfterWorkoutPrompt
import com.competra.diary.data.list.WeekPlanSummary
import com.competra.diary.presentation.common.toAnalytics
import com.competra.diary.presentation.plan.PlanCardAction
import com.competra.domain.diary.load.loadIn
import com.competra.domain.diary.plan.linkedWorkouts
import com.competra.domain.diary.plan.planProgress
import com.competra.domain.diary.plan.planPromptCandidates
import com.competra.domain.diary.plan.plannedSessionsByDay
import com.competra.domain.diary.plan.upcomingPlannedSessions
import com.competra.domain.diary.stats.DiaryListGroups
import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.percentChange
import com.competra.domain.models.diary.PlannedSession
import kotlinx.coroutines.flow.filterNotNull
import com.competra.diary.data.list.DiaryListAction
import com.competra.diary.data.list.DiaryListState
import com.competra.diary.data.list.DiaryViewMode
import com.competra.diary.data.list.DiaryViewPreferences
import com.competra.diary.presentation.editor.toAnalytics
import com.competra.domain.diary.stats.groupByWeeks
import com.competra.domain.diary.stats.totalsOf
import com.competra.domain.diary.stats.weekOf
import com.competra.domain.diary.stats.workoutsByDay
import com.competra.domain.diary.stats.workoutsIn
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.livetrack.MyStart
import com.competra.domain.repository.livetrack.MyStartsRepository
import com.competra.ui.BaseAction
import com.competra.ui.WorkoutTrackingRepository
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.competra.core.sync.HealthConnectSyncRunner
import com.competra.diary.data.list.DevicePromptInfo
import com.competra.diary.presentation.common.deviceSourceShortLabel
import com.competra.diary.presentation.common.formatWorkoutDuration
import com.competra.diary.presentation.common.label
import com.competra.domain.models.diary.HealthConnectAvailability
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.repository.diary.HealthConnectSource
import com.competra.domain.repository.diary.HealthConnectStateRepository
import com.competra.utils.DateTimeFormat
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** ViewModel «Дневника»: список по неделям и месячный календарь. */
class DiaryListViewModel(
    private val interactor: WorkoutInteractor,
    private val planInteractor: PlannedSessionInteractor,
    private val trackingRepository: WorkoutTrackingRepository,
    private val myStartsRepository: MyStartsRepository,
    private val raceResultRepository: RaceResultRemoteRepository,
    private val templateInteractor: PlanTemplateInteractor,
    private val viewPreferences: DiaryViewPreferences,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker,
    private val healthConnectRunner: HealthConnectSyncRunner,
    private val healthConnectState: HealthConnectStateRepository,
    private val healthConnectSource: HealthConnectSource,
    private val seasonInteractor: SeasonInteractor,
    private val userRepository: UserRepository
) : BaseViewModel<DiaryListState>(DiaryListState(viewMode = viewPreferences.viewMode)) {

    /** Блоки плана — цель распределения по зонам для итога недели (этап 4е). */
    private var blocks: List<TrainingBlock> = emptyList()

    /** Зоны пульса профиля; читаются один раз при первом расчёте недели. */
    private var heartRateZones: HeartRateZones? = null
    private var heartRateZonesLoaded = false

    /** Незаконченный расчёт распределения недели — отменяется при выборе другой. */
    private var weekZonesJob: Job? = null

    /** Когда «Дневник» последний раз сам синхронизировал Health Connect (не чаще [HEALTH_CONNECT_SYNC_INTERVAL_MS]). */
    private var lastHealthConnectSyncAt = 0L

    /** Сколько тренировок в текущей порции шторки «новые тренировки с часов». */
    private var deviceTotal = 0

    init {
        loadWorkouts()
        planInteractor.observeActive()
            .onEach { sessions ->
                updateState { copy(plannedSessions = sessions) }
                recomputePlan()
            }
            .launchIn(viewModelScope)
        // Только что сохранённая live-тренировка: шторка RPE, затем вопрос о плане.
        trackingRepository.completedWorkoutId
            .filterNotNull()
            .onEach { id ->
                trackingRepository.consumeCompletedWorkout()
                onWorkoutCompleted(id)
            }
            .launchIn(viewModelScope)
        myStartsRepository.observe()
            .onEach { starts -> updateState { copy(startsByDay = starts.byDay()) } }
            .launchIn(viewModelScope)
        refreshRaceResults()
        templateInteractor.observeActive()
            .onEach { templates -> updateState { copy(templates = templates) } }
            .launchIn(viewModelScope)
        seasonInteractor.observeBlocks()
            .onEach { list ->
                blocks = list
                recomputeWeekZones()
            }
            .launchIn(viewModelScope)
        if (stateValue.viewMode == DiaryViewMode.CALENDAR) {
            // Открыли «Дневник» сразу в календаре (выбор запомнен) — экран календаря тоже засчитывается.
            analytics.trackScreen(AnalyticsScreen.DiaryCalendar)
            refreshStarts()
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            DiaryListAction.OpenCreateWorkout -> viewModelScope.launch {
                navigation.navigate(DiaryNavigation.WorkoutEditorRoute())
            }
            DiaryListAction.OpenImport -> viewModelScope.launch {
                navigation.navigate(DiaryNavigation.WorkoutImportRoute())
            }
            is DiaryListAction.OpenWorkoutDetails -> viewModelScope.launch {
                navigation.navigate(DiaryNavigation.WorkoutDetailRoute(action.workoutId))
            }
            is DiaryListAction.ShowDeleteDialog -> updateState { copy(deletingWorkout = action.workout) }
            DiaryListAction.HideDeleteDialog -> updateState { copy(deletingWorkout = null) }
            is DiaryListAction.DeleteWorkout -> {
                updateState { copy(deletingWorkout = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.deleteWorkout(action.workout.id).onSuccess {
                        analytics.trackEvent(AnalyticsEvent.DiaryWorkoutDeleted(action.workout.sportType.toAnalytics()))
                    }
                    loadWorkouts()
                }
            }
            DiaryListAction.OpenWorkoutTypePicker -> viewModelScope.launch {
                navigation.navigate(DiaryNavigation.WorkoutTypePickerRoute)
            }
            DiaryListAction.OpenSensors -> viewModelScope.launch { navigation.navigate(DiaryNavigation.SensorsRoute) }
            DiaryListAction.OpenDeviceConnections -> viewModelScope.launch { navigation.navigate(
                DiaryNavigation.DeviceConnectionsRoute
            ) }
            DiaryListAction.PostponeDeviceWorkouts -> updateState { copy(
                afterWorkout = null,
                deviceQueue = emptyList()
            ) }
            DiaryListAction.DismissDeviceHint -> {
                updateState { copy(showDeviceHint = false) }
                viewModelScope.launch { healthConnectState.dismissHint() }
            }
            DiaryListAction.OpenStats -> viewModelScope.launch { navigation.navigate(DiaryNavigation.StatsRoute) }
            DiaryListAction.OpenForm -> viewModelScope.launch { navigation.navigate(DiaryNavigation.FormRoute) }
            DiaryListAction.OpenSeason -> viewModelScope.launch { navigation.navigate(DiaryNavigation.SeasonRoute) }
            DiaryListAction.OpenInProgressWorkout -> {
                val workout = stateValue.inProgressWorkout ?: return
                viewModelScope.launch {
                    if (workout.trainingKind == TrainingKind.AZIMUTH) {
                        navigation.navigate(DiaryNavigation.AzimuthSessionRoute)
                    } else {
                        navigation.navigate(DiaryNavigation.LiveTrackingRoute(workout.sportType.name))
                    }
                }
            }
            DiaryListAction.FinalizeInProgressWorkout -> {
                val id = stateValue.inProgressWorkout?.id ?: return
                viewModelScope.launch(Dispatchers.IO) {
                    // В состоянии — запись из лёгкого запроса без трека и пульса: сохранять берём полную.
                    val full = interactor.getWorkoutById(id).getOrNull() ?: return@launch
                    interactor.updateWorkout(full.copy(workout = full.workout.copy(status = WorkoutStatus.COMPLETED)))
                    loadWorkouts()
                }
            }
            is DiaryListAction.SetViewMode -> setViewMode(action.mode)
            is DiaryListAction.SelectDate -> selectDate(action.date)
            is DiaryListAction.ShowMonth -> {
                val s = stateValue
                if (YearMonth.from(s.selectedDate) != action.month) {
                    selectDate(if (YearMonth.from(s.today) == action.month) s.today else action.month.atDay(1))
                }
            }
            DiaryListAction.AddOnSelectedDay -> {
                val s = stateValue
                viewModelScope.launch {
                    if (s.selectedDate.isBefore(s.today)) {
                        navigation.navigate(
                            DiaryNavigation.WorkoutEditorRoute(
                                date = s.selectedDate.toString(),
                                status = WorkoutStatus.COMPLETED.name
                            )
                        )
                    } else {
                        navigation.navigate(
                            DiaryNavigation.PlannedSessionEditorRoute(
                                date = s.selectedDate.toString(),
                                fromCalendar = true
                            )
                        )
                    }
                }
            }
            DiaryListAction.AddPlanned -> viewModelScope.launch {
                navigation.navigate(DiaryNavigation.PlannedSessionEditorRoute(date = stateValue.today.toString()))
            }
            is DiaryListAction.OpenPlannedSession -> viewModelScope.launch {
                navigation.navigate(DiaryNavigation.PlannedSessionEditorRoute(plannedSessionId = action.session.id))
            }
            is DiaryListAction.PlannedSessionButton -> onPlannedSessionButton(action.session, action.action)
            is DiaryListAction.SetAfterWorkoutRpe -> {
                val prompt = stateValue.afterWorkout as? AfterWorkoutPrompt.Rpe ?: return
                updateState { copy(afterWorkout = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    // Время по зонам вручную из шторки (этап 4е) — только у тренировки без пульса.
                    action.manualZoneSeconds?.takeIf { prompt.zones != null }?.let { interactor.setManualZones(
                        prompt.workoutId,
                        it
                    ) }
                    interactor.setRpe(prompt.workoutId, action.rpe).onSuccess {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryWorkoutRpeSet(action.rpe, AnalyticsEvent.DiaryRpeSource.AFTER_SAVE)
                        )
                    }
                    loadWorkouts()
                    // Тренировку-старт сервер уже привязал к плановой «Старт».
                    if (prompt.raceTitle == null && !askPlanAfterWorkout(prompt.workoutId)) nextDevicePrompt()
                }
            }
            is DiaryListAction.SkipAfterWorkoutRpe -> {
                val prompt = stateValue.afterWorkout as? AfterWorkoutPrompt.Rpe ?: return
                updateState { copy(afterWorkout = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    action.manualZoneSeconds?.takeIf { prompt.zones != null }?.let {
                        interactor.setManualZones(prompt.workoutId, it)
                        loadWorkouts()
                    }
                    if (prompt.raceTitle == null && !askPlanAfterWorkout(prompt.workoutId)) nextDevicePrompt()
                }
            }
            is DiaryListAction.LinkAfterWorkout -> {
                val prompt = stateValue.afterWorkout as? AfterWorkoutPrompt.Plan ?: return
                updateState { copy(afterWorkout = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.linkToPlan(prompt.workoutId, action.session.id, action.session.workoutType).onSuccess {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryWorkoutLinkedToPlan(AnalyticsEvent.DiaryPlanLinkSource.SAVE_PROMPT)
                        )
                    }
                    loadWorkouts()
                    nextDevicePrompt()
                }
            }
            DiaryListAction.DismissAfterWorkoutPlan -> {
                updateState { copy(afterWorkout = null) }
                viewModelScope.launch(Dispatchers.IO) { nextDevicePrompt() }
            }
            is DiaryListAction.ConfirmSkip -> {
                val session = stateValue.skipping ?: return
                updateState { copy(skipping = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    planInteractor.save(session.copy(skipReason = action.reason, skipNote = action.note)).onSuccess {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryPlannedSessionSkipped(
                                AnalyticsEvent.DiarySkipReason.valueOf(action.reason.name)
                            )
                        )
                    }
                }
            }
            DiaryListAction.CancelSkip -> updateState { copy(skipping = null) }
            is DiaryListAction.ShowWeekDialog -> updateState { copy(weekDialog = action.dialog) }
            DiaryListAction.ConfirmCopyWeek -> copyWeek()
            DiaryListAction.ConfirmSaveTemplate -> saveWeekAsTemplate()
            is DiaryListAction.ConfirmFillTemplate -> fillWeekFromTemplate(action.templateId)
            is DiaryListAction.OpenStart -> viewModelScope.launch {
                navigation.navigate(EventsNavigation.EventDetailsRoute(eventId = action.competitionId))
            }
        }
    }

    private fun setViewMode(mode: DiaryViewMode) {
        if (mode == stateValue.viewMode) return
        viewPreferences.viewMode = mode
        updateState { copy(viewMode = mode) }
        analytics.trackEvent(
            AnalyticsEvent.DiaryViewModeChanged(
                when (mode) {
                    DiaryViewMode.LIST -> AnalyticsEvent.DiaryViewMode.LIST
                    DiaryViewMode.CALENDAR -> AnalyticsEvent.DiaryViewMode.CALENDAR
                }
            )
        )
        analytics.trackScreen(
            if (mode == DiaryViewMode.CALENDAR) AnalyticsScreen.DiaryCalendar else AnalyticsScreen.DiaryList
        )
        if (mode == DiaryViewMode.CALENDAR) refreshStarts()
    }

    private fun selectDate(date: LocalDate) {
        updateState {
            copy(
                selectedDate = date,
                selectedWeekTotals = weekTotals(workouts, date),
                selectedWeekPlan = weekPlan(plannedSessions, workouts, weekOf(date))
            )
        }
        recomputeWeekZones()
    }

    /**
     * Полосы «цель | факт» недели выбранного дня (этап 4е) — если неделя внутри блока с целью по зонам. Лёгкий список без
     * пульса, поэтому пульс недели читается отдельно: у тренировки с пульсом ручные зоны не учитываются.
     */
    private fun recomputeWeekZones() {
        weekZonesJob?.cancel()
        weekZonesJob = viewModelScope.launch(Dispatchers.IO) {
            val s = stateValue
            val zone = ZoneId.systemDefault()
            val week = s.selectedWeek
            val block = blocks.firstOrNull { !it.isDeleted && week.start in it }
            if (block?.targetZoneShare == null) {
                updateState { copy(selectedWeekZones = null) }
                return@launch
            }
            if (!heartRateZonesLoaded) {
                heartRateZones = userRepository.currentHeartRateZones()
                heartRateZonesLoaded = true
            }
            val rates = interactor.getHeartRates(week.startMillis(zone), week.endMillisExclusive(zone)).getOrNull().orEmpty()
            val weekWorkouts = workoutsIn(s.workouts, week, zone).map { w -> rates[w.id]?.let { w.copy(hrEncoded = it) } ?: w }
            val comparison = weekZoneComparison(week, blocks, weekWorkouts, heartRateZones, zone)
            updateState { copy(selectedWeekZones = comparison.takeIf { selectedWeek == week }) }
        }
    }

    /** «Начать» — запись трека или азимут с привязкой к плану; «Записать» — ручной ввод по плану. */
    private fun onPlannedSessionButton(session: PlannedSession, action: PlanCardAction) {
        viewModelScope.launch {
            when (action) {
                PlanCardAction.START -> {
                    analytics.trackEvent(
                        AnalyticsEvent.DiaryPlannedSessionStarted(
                            session.sportType.toAnalytics(),
                            session.workoutType.toAnalytics()
                        )
                    )
                    val courseId = session.trainingCourseId
                    navigation.navigate(
                        when {
                            session.trainingKind == TrainingKind.AZIMUTH && courseId != null ->
                                DiaryNavigation.AzimuthSetupRoute(courseId, session.id)
                            session.trainingKind == TrainingKind.AZIMUTH -> DiaryNavigation.AzimuthCoursesRoute(
                                session.id
                            )
                            else -> DiaryNavigation.LiveTrackingRoute(session.sportType.name, session.id)
                        }
                    )
                }
                PlanCardAction.RECORD -> navigation.navigate(
                    DiaryNavigation.WorkoutEditorRoute(plannedSessionId = session.id)
                )
                PlanCardAction.SKIP -> updateState { copy(skipping = session) }
                PlanCardAction.UNSKIP -> launch(
                    Dispatchers.IO
                ) { planInteractor.save(session.copy(skipReason = null, skipNote = null)) }
            }
        }
    }

    /**
     * Блок «Время по зонам» в шторке RPE (этап 4е) — только у тренировки без пульса: лёгкий список пульса не знает, поэтому
     * тренировка читается целиком, и шторка дополняется, если она ещё открыта для этой тренировки.
     */
    private fun attachManualZones(workoutId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val workout = interactor.getWorkoutById(workoutId).getOrNull()?.workout ?: return@launch
            if (workout.hrEncoded != null) return@launch
            val info = ManualZonesPromptInfo(workout.durationSeconds, workout.workoutType)
            updateState {
                val prompt = afterWorkout as? AfterWorkoutPrompt.Rpe
                if (prompt?.workoutId == workoutId) copy(afterWorkout = prompt.copy(zones = info)) else this
            }
        }
    }

    /** Live-тренировка сохранена: без RPE — шторка «Как тяжело было?», иначе сразу вопрос о плане. */
    private fun onWorkoutCompleted(workoutId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            loadWorkouts()
            val workout = interactor.getWorkoutById(workoutId).getOrNull()?.workout ?: return@launch
            if (workout.rpe == null) {
                updateState { copy(afterWorkout = AfterWorkoutPrompt.Rpe(workoutId)) }
                attachManualZones(workoutId)
            } else {
                askPlanAfterWorkout(workoutId)
            }
        }
    }

    /**
     * Вопрос «Это тренировка по плану «…»?», если у тренировки нет плана и на её день есть плановые того же вида.
     * `true` — вопрос показан.
     */
    private suspend fun askPlanAfterWorkout(workoutId: Long): Boolean {
        val workout = interactor.getWorkoutById(workoutId).getOrNull()?.workout ?: return false
        val sessions = planInteractor.getActive()
        val workouts = interactor.getWorkoutsLight().getOrNull().orEmpty()
        val candidates = planPromptCandidates(workout, sessions, workouts, ZoneId.systemDefault())
        if (candidates.isNotEmpty()) updateState { copy(afterWorkout = AfterWorkoutPrompt.Plan(workoutId, candidates)) }
        return candidates.isNotEmpty()
    }

    /**
     * Шторка «2 новые тренировки с часов» (`watch-sync.md`, раздел 4, решение 5): один раз на порцию новых тренировок
     * без RPE — по каждой RPE и «Это тренировка по плану?». «Позже» — до следующих новых.
     */
    private suspend fun promptDeviceWorkouts(workouts: List<Workout>) {
        if (stateValue.afterWorkout != null || stateValue.deviceQueue.isNotEmpty()) return
        val ids = healthConnectState.newWorkoutIds()
        if (ids.isEmpty()) return
        healthConnectState.clearNewWorkoutIds()
        val queue = workouts.filter { it.id in ids && it.rpe == null }.sortedBy { it.startedAt ?: 0L }.map { it.id }
        if (queue.isEmpty()) return
        deviceTotal = queue.size
        updateState { copy(deviceQueue = queue) }
        nextDevicePrompt()
    }

    /** Следующая тренировка шторки; тренировки, которым RPE уже поставили (например, в вебе), пропускаются. */
    private suspend fun nextDevicePrompt() {
        while (true) {
            val queue = stateValue.deviceQueue
            val next = queue.firstOrNull() ?: return
            updateState { copy(deviceQueue = queue.drop(1)) }
            val workout = interactor.getWorkoutById(next).getOrNull()?.workout ?: continue
            if (workout.rpe != null || workout.isDeleted) continue
            val info = DevicePromptInfo(
                index = deviceTotal - queue.size + 1,
                total = deviceTotal,
                summary = listOfNotNull(
                    workout.sportType.label(),
                    workout.deviceSourceShortLabel(),
                    workout.startedAt?.let { DateTimeFormat.transformLongToDisplayDate(it) },
                    workout.durationSeconds?.let { formatWorkoutDuration(it) }
                ).joinToString(" · ")
            )
            updateState { copy(afterWorkout = AfterWorkoutPrompt.Rpe(next, device = info)) }
            attachManualZones(next)
            return
        }
    }

    /**
     * Синхронизация Health Connect при открытии «Дневника» (раздел 5.3) — не чаще раза в несколько минут; новые
     * тренировки сразу появляются в списке и в шторке.
     */
    private suspend fun syncHealthConnectIfDue() {
        val now = System.currentTimeMillis()
        if (now - lastHealthConnectSyncAt < HEALTH_CONNECT_SYNC_INTERVAL_MS) return
        lastHealthConnectSyncAt = now
        val hc = healthConnectState.get()
        if (!hc.isConnected) return
        val report = runCatching { healthConnectRunner.sync() }.getOrNull() ?: return
        if (report.createdIds.isNotEmpty() || report.updatedCount > 0) loadWorkouts()
    }

    /** Подсказка подключить часы: Health Connect есть, но не подключён, а файлами импортировано ≥ 3 тренировок. */
    private suspend fun deviceHintVisible(workouts: List<Workout>): Boolean {
        if (healthConnectState.observeHintDismissed().first()) return false
        if (healthConnectState.get().isConnected) return false
        if (workouts.count { it.source == WorkoutSource.FILE } < DEVICE_HINT_MIN_FILE_IMPORTS) return false
        return healthConnectSource.availability() == HealthConnectAvailability.AVAILABLE
    }

    /** Пересчёт всего, что зависит от плана: дни, «Запланировано», недели. */
    private fun recomputePlan() {
        viewModelScope.launch(Dispatchers.Default) {
            val s = stateValue
            val derived = planDerived(s.plannedSessions, s.workouts, s.today, s.groups)
            updateState {
                copy(
                    plannedByDay = derived.byDay,
                    linkedWorkouts = derived.linked,
                    upcomingPlanned = derived.upcoming,
                    weekPlans = derived.weekPlans,
                    selectedWeekPlan = weekPlan(plannedSessions, workouts, weekOf(selectedDate))
                )
            }
        }
    }

    private data class PlanDerived(
        val byDay: Map<LocalDate, List<PlannedSession>>,
        val linked: Map<Long, Workout>,
        val upcoming: List<PlannedSession>,
        val weekPlans: Map<LocalDate, WeekPlanSummary>
    )

    private fun planDerived(
        sessions: List<PlannedSession>,
        workouts: List<Workout>,
        today: LocalDate,
        groups: DiaryListGroups
    ): PlanDerived = PlanDerived(
        byDay = plannedSessionsByDay(sessions),
        linked = linkedWorkouts(workouts),
        upcoming = upcomingPlannedSessions(sessions, workouts, today),
        weekPlans = groups.weeks.associate { it.range.start to weekPlan(sessions, workouts, it.range) }
    )

    /** План и факт и нагрузка недели [week] с разницей нагрузки к прошлой неделе. */
    private fun weekPlan(
        sessions: List<PlannedSession>,
        workouts: List<Workout>,
        week: LocalDateRange
    ): WeekPlanSummary {
        val zone = ZoneId.systemDefault()
        val load = loadIn(workouts, week, zone)
        val previous = loadIn(workouts, LocalDateRange(week.start.minusWeeks(1), week.endInclusive.minusWeeks(1)), zone)
        return WeekPlanSummary(
            progress = planProgress(sessions, workouts, week, zone),
            load = load,
            loadChange = if (load.hasSessionRpe) percentChange(load.sessionRpe, previous.sessionRpe) else null
        )
    }

    /** «Копировать неделю…»: плановые со сдвигом на целое число недель, без стартов и пропусков. */
    private fun copyWeek() {
        val dialog = stateValue.weekDialog as? WeekDialog.Copy ?: return
        updateState { copy(weekDialog = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val change =
                copyWeek(
                    planInteractor.getActive(),
                    dialog.monday,
                    dialog.target,
                    dialog.mode,
                    stateValue.linkedWorkouts.keys
                )
            val created = planInteractor.apply(change)
            analytics.trackEvent(
                AnalyticsEvent.DiaryWeekCopied(AnalyticsEvent.DiaryWeekCopyMode.valueOf(dialog.mode.name), created)
            )
        }
    }

    /** «Сохранить неделю как шаблон». */
    private fun saveWeekAsTemplate() {
        val dialog = stateValue.weekDialog as? WeekDialog.SaveTemplate ?: return
        val title = dialog.title.trim().ifEmpty { return }
        updateState { copy(weekDialog = null) }
        viewModelScope.launch(Dispatchers.IO) {
            templateInteractor.save(templateFromWeek(title, planInteractor.getActive(), dialog.monday))
        }
    }

    /** «Заполнить неделю из шаблона» — без масштаба (масштаб под цель — у блока). */
    private fun fillWeekFromTemplate(templateId: Long) {
        val dialog = stateValue.weekDialog as? WeekDialog.FillTemplate ?: return
        updateState { copy(weekDialog = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val template = templateInteractor.getById(templateId) ?: return@launch
            val sessions = planInteractor.getActive()
            val toDelete = if (dialog.mode == WeekCopyMode.REPLACE) {
                copyableSessions(sessions, dialog.monday).filterNot { it.id in stateValue.linkedWorkouts.keys }
            } else emptyList()
            val created = planInteractor.apply(WeekPlanChange(sessionsFromTemplate(template, dialog.monday), toDelete))
            analytics.trackEvent(AnalyticsEvent.DiaryTemplateApplied(AnalyticsEvent.DiaryTemplateTarget.WEEK, created))
        }
    }

    /** Результаты стартов Competra для карточек плановых «Старт»; без сети — без строки результата. */
    private fun refreshRaceResults() {
        viewModelScope.launch(Dispatchers.IO) {
            raceResultRepository.getRaceResults().onSuccess { results ->
                updateState { copy(raceResults = results.associateBy { it.competitionId }) }
            }
        }
    }

    /**
     * Тренировка-старт, пришедшая с сервера без RPE: шторка «Как тяжело было на старте «…»?» один раз на тренировку
     * и только у свежих (за последние [RACE_PROMPT_DAYS] дней) — не за все старые старты после переустановки.
     */
    private fun promptRaceRpe(workouts: List<Workout>, today: LocalDate, zone: ZoneId) {
        if (stateValue.afterWorkout != null) return
        val prompted = viewPreferences.promptedRaceWorkouts
        val since = today.minusDays(RACE_PROMPT_DAYS).atStartOfDay(zone).toInstant().toEpochMilli()
        val race = workouts.firstOrNull { w ->
            w.isRaceFromCompetition && w.rpe == null && w.remoteId != null && w.remoteId !in prompted &&
                (w.startedAt ?: 0L) >= since
        } ?: return
        viewPreferences.promptedRaceWorkouts = prompted + race.remoteId!!
        val title = stateValue.plannedSessions.firstOrNull { it.id == race.plannedSessionId }?.title
            ?: stateValue.raceResults.values.firstOrNull { it.competitionId == race.sourceCompetitionId }?.competitionTitle
            ?: "соревнования"
        updateState { copy(afterWorkout = AfterWorkoutPrompt.Rpe(race.id, raceTitle = title)) }
        attachManualZones(race.id)
        analytics.trackEvent(AnalyticsEvent.DiaryRaceWorkoutRpePrompted)
    }

    /** Кэш «Моих стартов» обновляется при открытии календаря; без сети показывается то, что в кэше. */
    private fun refreshStarts() {
        viewModelScope.launch { myStartsRepository.refresh() }
    }

    /**
     * Загружает тренировки (лёгкий запрос без трека и пульса). Вызывается и при первом появлении
     * экрана, и при каждом возврате на него (ON_RESUME из [DiaryListScreen]) — поэтому `isLoading`
     * не взводится здесь заново: спиннер должен появляться только один раз, на самой первой
     * загрузке (см. дефолт в [DiaryListState]), а последующие фоновые обновления не должны
     * дёргать список пропаданием контента.
     */
    fun loadWorkouts() {
        viewModelScope.launch(Dispatchers.IO) {
            interactor.getWorkoutsLight()
                .onSuccess { list ->
                    val zone = ZoneId.systemDefault()
                    val today = LocalDate.now(zone)
                    val inProgress = list.find { it.status == WorkoutStatus.IN_PROGRESS }
                    val rest = list.filterNot { it.status == WorkoutStatus.IN_PROGRESS }
                    val (groups, byDay) = withContext(Dispatchers.Default) {
                        groupByWeeks(rest, today, zone) to workoutsByDay(rest, zone)
                    }
                    val sessions = stateValue.plannedSessions
                    val derived = withContext(Dispatchers.Default) { planDerived(sessions, rest, today, groups) }
                    val form = withContext(Dispatchers.Default) { formSnapshot(rest, zone, today, 1).today }
                    updateState {
                        copy(
                            workouts = rest,
                            groups = groups,
                            workoutsByDay = byDay,
                            today = today,
                            selectedWeekTotals = weekTotals(rest, selectedDate),
                            inProgressWorkout = inProgress,
                            isTrackingAlive = trackingRepository.snapshot.value != null,
                            plannedByDay = derived.byDay,
                            linkedWorkouts = derived.linked,
                            upcomingPlanned = derived.upcoming,
                            weekPlans = derived.weekPlans,
                            selectedWeekPlan = weekPlan(plannedSessions, rest, weekOf(selectedDate)),
                            formToday = form,
                            isLoading = false
                        )
                    }
                    recomputeWeekZones()
                    promptRaceRpe(rest, today, zone)
                    promptDeviceWorkouts(rest)
                    updateState { copy(showDeviceHint = deviceHintVisible(rest)) }
                    syncHealthConnectIfDue()
                }
                .onFailure { updateState { copy(isLoading = false) } }
        }
    }

    private fun weekTotals(workouts: List<Workout>, date: LocalDate) =
        totalsOf(workoutsIn(workouts, weekOf(date), ZoneId.systemDefault()))

    private fun List<MyStart>.byDay(): Map<LocalDate, List<MyStart>> =
        flatMap { start -> start.localDays().map { it to start } }.groupBy({ it.first }, { it.second })

    private companion object {
        /** Шторка RPE — только у тренировок-стартов не старше двух недель. */
        const val RACE_PROMPT_DAYS = 14L

        /** «Дневник» сам синхронизирует Health Connect не чаще раза в 5 минут (возвраты на экран — частые). */
        const val HEALTH_CONNECT_SYNC_INTERVAL_MS = 5 * 60_000L

        /** Подсказка подключить часы — после стольких импортов файлами. */
        const val DEVICE_HINT_MIN_FILE_IMPORTS = 3
    }
}

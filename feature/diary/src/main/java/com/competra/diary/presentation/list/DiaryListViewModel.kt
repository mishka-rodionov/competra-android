package com.competra.diary.presentation.list

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsScreen
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.EventsNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.interactors.WorkoutInteractor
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
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** ViewModel «Дневника»: список по неделям и месячный календарь. */
class DiaryListViewModel(
    private val interactor: WorkoutInteractor,
    private val trackingRepository: WorkoutTrackingRepository,
    private val myStartsRepository: MyStartsRepository,
    private val viewPreferences: DiaryViewPreferences,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<DiaryListState>(DiaryListState(viewMode = viewPreferences.viewMode)) {

    init {
        loadWorkouts()
        myStartsRepository.observe()
            .onEach { starts -> updateState { copy(startsByDay = starts.byDay()) } }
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
            DiaryListAction.OpenStats -> viewModelScope.launch { navigation.navigate(DiaryNavigation.StatsRoute) }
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
                val status = if (s.selectedDate.isBefore(s.today)) WorkoutStatus.COMPLETED else WorkoutStatus.PLANNED
                viewModelScope.launch {
                    navigation.navigate(
                        DiaryNavigation.WorkoutEditorRoute(date = s.selectedDate.toString(), status = status.name)
                    )
                }
            }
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
        analytics.trackScreen(if (mode == DiaryViewMode.CALENDAR) AnalyticsScreen.DiaryCalendar else AnalyticsScreen.DiaryList)
        if (mode == DiaryViewMode.CALENDAR) refreshStarts()
    }

    private fun selectDate(date: LocalDate) {
        updateState { copy(selectedDate = date, selectedWeekTotals = weekTotals(workouts, date)) }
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
                    updateState {
                        copy(
                            workouts = rest,
                            groups = groups,
                            workoutsByDay = byDay,
                            today = today,
                            selectedWeekTotals = weekTotals(rest, selectedDate),
                            inProgressWorkout = inProgress,
                            isTrackingAlive = trackingRepository.snapshot.value != null,
                            isLoading = false
                        )
                    }
                }
                .onFailure { updateState { copy(isLoading = false) } }
        }
    }

    private fun weekTotals(workouts: List<Workout>, date: LocalDate) =
        totalsOf(workoutsIn(workouts, weekOf(date), ZoneId.systemDefault()))

    private fun List<MyStart>.byDay(): Map<LocalDate, List<MyStart>> =
        flatMap { start -> start.localDays().map { it to start } }.groupBy({ it.first }, { it.second })
}

package com.competra.diary.presentation.form

import com.competra.diary.data.interactors.SeasonInteractor
import com.competra.domain.diary.season.defaultSeason
import com.competra.domain.models.diary.Season
import kotlinx.coroutines.flow.first
import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.Navigation
import com.competra.diary.data.form.FormAction
import com.competra.diary.data.form.FormRange
import com.competra.diary.data.form.FormState
import com.competra.diary.data.form.RaceForecast
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.domain.diary.form.FORM_SETTLING_DAYS
import com.competra.domain.diary.form.FreshnessZone
import com.competra.domain.diary.form.forecast
import com.competra.domain.diary.form.formSnapshot
import com.competra.domain.diary.form.freshnessZone
import com.competra.domain.diary.form.isSettling
import com.competra.domain.diary.form.nextRace
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutType
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * ViewModel «Формы» (этап 3б): CTL / ATL / TSB по дневной sRPE за 90 дней или год, прогноз свежести к ближайшему
 * старту по плану. Ничего не хранится — всё пересчитывается из лёгкого списка тренировок и плана.
 */
class FormViewModel(
    private val interactor: WorkoutInteractor,
    private val planInteractor: PlannedSessionInteractor,
    private val seasonInteractor: SeasonInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<FormState>(FormState()) {

    private var workouts: List<Workout> = emptyList()
    private var plan: List<PlannedSession> = emptyList()
    private var season: Season? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            workouts = interactor.getWorkoutsLight().getOrNull().orEmpty()
            plan = planInteractor.getActive()
            val today = LocalDate.now()
            season = seasonInteractor.observeSeasons().first()
                .firstOrNull { !today.isBefore(it.startDate) && !today.isAfter(it.endDate) } ?: defaultSeason(today)
            recompute(stateValue.range)
            val historyDays = state.value.let { s ->
                workouts.mapNotNull { it.startedAt }.minOrNull()?.let {
                    ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate(), s.todayDate)
                } ?: 0L
            }
            analytics.trackEvent(
                AnalyticsEvent.DiaryFormOpened(
                    when {
                        historyDays < FORM_SETTLING_DAYS -> AnalyticsEvent.DiaryFormHistory.SHORT
                        historyDays <= 180 -> AnalyticsEvent.DiaryFormHistory.MEDIUM
                        else -> AnalyticsEvent.DiaryFormHistory.LONG
                    }
                )
            )
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            FormAction.Back -> viewModelScope.launch { navigation.back() }
            is FormAction.SelectRange -> {
                updateState { copy(range = action.range) }
                viewModelScope.launch(Dispatchers.Default) { recompute(action.range) }
            }
            is FormAction.SelectDay -> updateState { copy(selected = action.day) }
        }
    }

    private fun recompute(range: FormRange) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val days = when (range) {
            FormRange.DAYS_90 -> 90L
            FormRange.SEASON -> season?.let { ChronoUnit.DAYS.between(it.startDate, today) + 1 }?.coerceAtLeast(7L) ?: 90L
        }
        val snapshot = formSnapshot(workouts, zone, today, days)
        val race = nextRace(plan, today)
        val ahead = race?.let { r ->
            forecast(
                snapshot.series,
                plan.filter { it.plannedDate.isAfter(today) },
                r.plannedDate,
                snapshot.calibration
            )
        }.orEmpty()
        val raceDay = ahead.lastOrNull()
        val raceZone = raceDay?.let(::freshnessZone)
        updateState {
            copy(
                isLoading = false,
                series = snapshot.series,
                forecast = ahead,
                today = snapshot.today,
                raceForecast = if (race != null && raceDay != null) {
                    RaceForecast(
                        race,
                        raceDay,
                        needsTaper = raceZone != null && raceZone.ordinal < FreshnessZone.FRESH.ordinal
                    )
                } else null,
                races = plan.filter { it.workoutType == WorkoutType.RACE },
                workoutsCount = snapshot.loads.workoutsCount,
                workoutsWithRpe = snapshot.loads.workoutsWithRpe,
                isSettling = isSettling(snapshot.loads, today),
                selected = null,
                todayDate = today
            )
        }
    }
}

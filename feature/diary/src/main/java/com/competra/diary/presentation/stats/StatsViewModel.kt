package com.competra.diary.presentation.stats

import com.competra.data.navigation.DiaryNavigation
import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.Navigation
import com.competra.data.navigation.ProfileNavigation
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.domain.diary.load.LoadBucket
import com.competra.domain.diary.load.LoadSummary
import com.competra.domain.diary.load.loadBuckets
import com.competra.domain.diary.load.loadOf
import com.competra.domain.diary.plan.PlanProgress
import com.competra.domain.diary.plan.planProgress
import com.competra.domain.models.diary.PlannedSession
import com.competra.diary.data.stats.StatsAction
import com.competra.diary.data.stats.StatsState
import com.competra.diary.presentation.common.currentHeartRateZones
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.stats.CumulativeVolume
import com.competra.domain.diary.stats.DiaryPeriod
import com.competra.domain.diary.stats.DiaryPeriodSummary
import com.competra.domain.diary.stats.SportTotals
import com.competra.domain.diary.stats.VolumeBucket
import com.competra.domain.diary.stats.DiaryPeriodType
import com.competra.domain.diary.stats.cumulativeVolume
import com.competra.domain.diary.stats.isCountedInStats
import com.competra.domain.diary.stats.summarize
import com.competra.domain.diary.stats.totalsOf
import com.competra.domain.diary.stats.volumeBuckets
import com.competra.domain.diary.stats.workoutsIn
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.repository.user.UserRepository
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * ViewModel «Статистики». Тренировки берутся один раз лёгким запросом (без трека и пульса), пульс —
 * отдельной выборкой только по видимому периоду. Расчёт — на `Dispatchers.Default`.
 */
class StatsViewModel(
    private val interactor: WorkoutInteractor,
    private val planInteractor: PlannedSessionInteractor,
    private val userRepository: UserRepository,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<StatsState>(StatsState()) {

    private var workouts: List<Workout> = emptyList()
    private var sessions: List<PlannedSession> = emptyList()
    private var zones: HeartRateZones? = null
    private var recomputeJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            workouts = interactor.getWorkoutsLight().getOrNull().orEmpty().filter { it.isCountedInStats() }
            sessions = planInteractor.getActive()
            zones = userRepository.currentHeartRateZones()
            updateState { copy(zones = this@StatsViewModel.zones, isLoading = false) }
            recompute(stateValue.period, stateValue.sportFilter)
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            StatsAction.BackClick -> viewModelScope.launch { navigation.back() }
            StatsAction.OpenForm -> viewModelScope.launch { navigation.navigate(DiaryNavigation.FormRoute) }
            is StatsAction.SelectPeriodType -> {
                if (action.type == stateValue.period.type) return
                analytics.trackEvent(
                    AnalyticsEvent.DiaryStatsPeriodChanged(
                        when (action.type) {
                            DiaryPeriodType.WEEK -> AnalyticsEvent.DiaryStatsPeriod.WEEK
                            DiaryPeriodType.MONTH -> AnalyticsEvent.DiaryStatsPeriod.MONTH
                            DiaryPeriodType.YEAR -> AnalyticsEvent.DiaryStatsPeriod.YEAR
                        }
                    )
                )
                setPeriod(DiaryPeriod.of(action.type, stateValue.today))
            }
            StatsAction.PreviousPeriod -> setPeriod(stateValue.period.previous())
            StatsAction.NextPeriod -> if (!stateValue.isCurrentPeriod) setPeriod(stateValue.period.next())
            is StatsAction.SelectSport -> {
                updateState { copy(sportFilter = action.sportType) }
                recompute(stateValue.period, action.sportType)
            }
            is StatsAction.SelectMetric -> updateState { copy(volumeMetric = action.metric) }
            StatsAction.ConfigureZonesClick -> viewModelScope.launch { navigation.navigate(
                ProfileNavigation.ProfileEditorRoute
            ) }
        }
    }

    private fun setPeriod(period: DiaryPeriod) {
        updateState { copy(period = period) }
        recompute(period, stateValue.sportFilter)
    }

    /** Пересчитывает все блоки для [period] и фильтра [sport]; предыдущий незаконченный расчёт отменяется. */
    private fun recompute(period: DiaryPeriod, sport: SportType?) {
        recomputeJob?.cancel()
        recomputeJob = viewModelScope.launch(Dispatchers.IO) {
            val zone = ZoneId.systemDefault()
            val all = workouts
            val allSessions = sessions
            val currentZones = zones
            // Пульс нужен и без зон в профиле: у тренировки с пульсом ручные зоны не учитываются (этап 4е).
            val heartRates = interactor.getHeartRates(period.range.startMillis(zone), period.range.endMillisExclusive(zone)).getOrNull().orEmpty()
            val result = withContext(Dispatchers.Default) {
                val inPeriod = workoutsIn(all, period.range, zone)
                val available = (inPeriod.map { it.sportType } + listOfNotNull(sport)).distinct().sortedBy { it.ordinal }
                val bySport = if (sport == null) all else all.filter { it.sportType == sport }
                val filtered = workoutsIn(bySport, period.range, zone).map { w -> w.copy(hrEncoded = heartRates[w.id]) }
                val sessionsBySport = if (sport == null) allSessions else allSessions.filter { it.sportType == sport }
                val isYear = period.type == DiaryPeriodType.YEAR
                Computed(
                    available = available,
                    summary = summarize(filtered, currentZones),
                    previousTotals = totalsOf(workoutsIn(bySport, period.previous().range, zone)),
                    buckets = volumeBuckets(bySport, period, zone),
                    cumulative = if (isYear) cumulativeVolume(bySport, period.range.start.year, zone) else null,
                    previousCumulative = if (isYear) cumulativeVolume(bySport, period.range.start.year - 1, zone) else null,
                    loadBuckets = loadBuckets(bySport, sessionsBySport, period, zone),
                    load = loadOf(filtered, currentZones),
                    planProgress = planProgress(sessionsBySport, bySport, period.range, zone)
                )
            }
            updateState {
                copy(
                    availableSports = result.available,
                    summary = result.summary,
                    previousTotals = result.previousTotals,
                    buckets = result.buckets,
                    cumulative = result.cumulative,
                    previousCumulative = result.previousCumulative,
                    loadBuckets = result.loadBuckets,
                    load = result.load,
                    planProgress = result.planProgress
                )
            }
        }
    }

    private data class Computed(
        val available: List<SportType>,
        val summary: DiaryPeriodSummary,
        val previousTotals: SportTotals,
        val buckets: List<VolumeBucket>,
        val cumulative: CumulativeVolume?,
        val previousCumulative: CumulativeVolume?,
        val loadBuckets: List<LoadBucket>,
        val load: LoadSummary,
        val planProgress: PlanProgress
    )
}

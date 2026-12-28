package com.competra.diary.presentation.season

import com.competra.diary.data.interactors.PlanTemplateInteractor
import com.competra.domain.diary.plan.linkedWorkouts
import com.competra.domain.models.diary.SkipReason
import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.diary.data.interactors.SeasonInteractor
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.data.season.SeasonAction
import com.competra.diary.data.season.SeasonDraft
import com.competra.diary.data.season.SeasonState
import com.competra.domain.diary.form.dailyLoads
import com.competra.domain.diary.form.formSeries
import com.competra.domain.diary.form.rpeCalibration
import com.competra.domain.diary.season.defaultSeason
import com.competra.domain.diary.season.mondayOf
import com.competra.domain.diary.season.overlappingBlockIds
import com.competra.domain.diary.season.seasonWeeks
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.weekOf
import com.competra.domain.diary.zones.blockZoneComparison
import com.competra.domain.diary.zones.weekZoneComparison
import com.competra.domain.repository.user.UserRepository
import com.competra.diary.presentation.common.currentHeartRateZones
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.Season
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.models.diary.Workout
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * ViewModel «Сезона» (этап 3а): сезоны, годовой график (факт, план, цель блока, фазы, старты, CTL) и блоки.
 * Тренировки — лёгким запросом при открытии; сезоны, блоки и план — наблюдением.
 */
class SeasonViewModel(
    private val seasonInteractor: SeasonInteractor,
    private val planInteractor: PlannedSessionInteractor,
    private val workoutInteractor: WorkoutInteractor,
    private val templateInteractor: PlanTemplateInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker,
    private val userRepository: UserRepository
) : BaseViewModel<SeasonState>(SeasonState()) {

    private var workouts: List<Workout> = emptyList()

    /** Зоны пульса профиля — для сравнения распределения с целью блока (этап 4е). */
    private var heartRateZones: HeartRateZones? = null

    /** Пульс тренировок выбранного сезона (id → `hrEncoded`), по id сезона: лёгкий список пульса не содержит. */
    private var heartRates: Pair<Long, Map<Long, String>>? = null
    private var plan: List<PlannedSession> = emptyList()
    private var allBlocks: List<TrainingBlock> = emptyList()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            workouts = workoutInteractor.getWorkoutsLight().getOrNull().orEmpty()
            heartRateZones = userRepository.currentHeartRateZones()
            combine(
                seasonInteractor.observeSeasons(),
                seasonInteractor.observeBlocks(),
                planInteractor.observeActive()
            ) { s, b, p ->
                Triple(s, b, p)
            }.onEach { (seasons, blocks, sessions) ->
                allBlocks = blocks
                plan = sessions
                val today = LocalDate.now()
                val selected = stateValue.selectedSeasonId?.takeIf { id -> seasons.any { it.id == id } }
                    ?: seasons.firstOrNull { !today.isBefore(it.startDate) && !today.isAfter(it.endDate) }?.id
                    ?: seasons.firstOrNull()?.id
                updateState { copy(seasons = seasons, selectedSeasonId = selected, today = today) }
                recompute()
            }.launchIn(viewModelScope)
        }
        templateInteractor.observeActive()
            .onEach { templates -> updateState { copy(templates = templates) } }
            .launchIn(viewModelScope)
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            SeasonAction.Back -> viewModelScope.launch { navigation.back() }
            is SeasonAction.SelectSeason -> {
                updateState { copy(selectedSeasonId = action.seasonId, selectedWeek = null) }
                viewModelScope.launch(Dispatchers.Default) { recompute() }
            }
            SeasonAction.NewSeason -> {
                // Следующий сезон после последнего, иначе текущий — 1 ноября … 31 октября.
                val last = stateValue.seasons.maxByOrNull { it.endDate }
                val base = defaultSeason(last?.endDate?.plusDays(1) ?: stateValue.today)
                updateState { copy(
                    draft = SeasonDraft(title = base.title, startDate = base.startDate, endDate = base.endDate)
                ) }
            }
            SeasonAction.EditSeason -> stateValue.selectedSeason?.let { season ->
                updateState { copy(
                    draft = SeasonDraft(
                        season.id,
                        season.title,
                        season.startDate,
                        season.endDate,
                        season.goal.orEmpty()
                    )
                ) }
            }
            is SeasonAction.ChangeDraft -> updateState { copy(draft = action.draft.copy(error = null)) }
            SeasonAction.CancelDraft -> updateState { copy(draft = null) }
            SeasonAction.SaveDraft -> saveDraft()
            SeasonAction.AskDeleteSeason -> updateState { copy(isDeleteDialogVisible = true) }
            SeasonAction.CancelDeleteSeason -> updateState { copy(isDeleteDialogVisible = false) }
            SeasonAction.ConfirmDeleteSeason -> {
                val id = stateValue.selectedSeasonId ?: return
                updateState { copy(isDeleteDialogVisible = false, selectedSeasonId = null) }
                viewModelScope.launch(Dispatchers.IO) { seasonInteractor.deleteSeason(id) }
            }
            is SeasonAction.SelectWeek -> updateState { copy(selectedWeek = action.week) }
            is SeasonAction.DeleteTemplate -> viewModelScope.launch(
                Dispatchers.IO
            ) { templateInteractor.delete(action.templateId) }
            is SeasonAction.OpenBlock -> viewModelScope.launch { navigation.navigate(
                DiaryNavigation.BlockEditorRoute(blockId = action.blockId)
            ) }
            is SeasonAction.AddBlock -> {
                val s = stateValue
                val start = action.startDate
                    ?: s.blocks.maxByOrNull { it.endDate }?.endDate?.plusDays(1)?.takeIf { !it.isBefore(s.today) }
                    ?: mondayOf(s.today)
                viewModelScope.launch {
                    navigation.navigate(
                        DiaryNavigation.BlockEditorRoute(seasonId = s.selectedSeasonId, startDate = start.toString())
                    )
                }
            }
        }
    }

    private fun saveDraft() {
        val draft = stateValue.draft ?: return
        val title = draft.title.trim()
        when {
            title.isEmpty() -> return updateState { copy(draft = draft.copy(error = "Введите название сезона")) }
            draft.endDate.isBefore(
                draft.startDate
            ) -> return updateState { copy(draft = draft.copy(error = "Конец сезона раньше начала")) }
            draft.endDate.isAfter(
                draft.startDate.plusYears(2)
            ) -> return updateState { copy(draft = draft.copy(error = "Сезон не длиннее двух лет")) }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val existing = draft.seasonId?.let { seasonInteractor.getSeason(it) }
            val season = (existing ?: Season(title = title, startDate = draft.startDate, endDate = draft.endDate)).copy(
                title = title,
                startDate = draft.startDate,
                endDate = draft.endDate,
                goal = draft.goal.trim().ifEmpty { null }
            )
            seasonInteractor.saveSeason(season).onSuccess { saved ->
                analytics.trackEvent(AnalyticsEvent.DiarySeasonSaved(isNew = existing == null))
                updateState { copy(draft = null, selectedSeasonId = saved.id) }
                recompute()
            }.onFailure { updateState { copy(draft = draft.copy(error = "Не удалось сохранить")) } }
        }
    }

    private suspend fun recompute() {
        val season = stateValue.selectedSeason
        if (season == null) {
            updateState { copy(isLoading = false, weeks = emptyList(), blocks = emptyList()) }
            return
        }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val loads = dailyLoads(workouts, zone, rpeCalibration(workouts))
        val form = formSeries(loads, season.startDate.minusDays(7), minOf(today, season.endDate))
        val blocks = allBlocks.filter { b ->
            b.seasonId == season.id || (b.seasonId == null && !b.endDate.isBefore(season.startDate) && !b.startDate.isAfter(season.endDate))
        }
        val weeks = seasonWeeks(season, workouts, plan, blocks, form, zone, illnessSkips())
        // Распределение по зонам против цели блока (этап 4е): пульс сезона подставляется в лёгкий список.
        val rates = heartRates?.takeIf { it.first == season.id }?.second ?: workoutInteractor.getHeartRates(
            LocalDateRange(season.startDate, season.endDate).startMillis(zone),
            LocalDateRange(season.startDate, season.endDate).endMillisExclusive(zone)
        ).getOrNull().orEmpty().also { heartRates = season.id to it }
        val withHeartRate = workouts.map { w -> rates[w.id]?.let { w.copy(hrEncoded = it) } ?: w }
        val blockZones = blocks.mapNotNull { b -> blockZoneComparison(
            b,
            withHeartRate,
            heartRateZones,
            today,
            zone
        )?.let { b.id to it } }.toMap()
        val weekZones = weeks.filter { !it.monday.isAfter(today) }.mapNotNull { w ->
            weekZoneComparison(weekOf(w.monday), blocks, withHeartRate, heartRateZones, zone)?.let { w.monday to it }
        }.toMap()
        updateState {
            copy(
                isLoading = false,
                weeks = weeks,
                blockZones = blockZones,
                weekZones = weekZones,
                blocks = blocks.sortedBy { it.startDate },
                overlapping = overlappingBlockIds(allBlocks),
                today = today
            )
        }
    }

    /** Пропуски по болезни по неделям — значок недели при ≥ 3 (этап 3г). */
    private fun illnessSkips(): Map<LocalDate, Int> {
        val linked = linkedWorkouts(workouts).keys
        return plan.filter { it.skipReason == SkipReason.ILLNESS && it.id !in linked }
            .groupingBy { mondayOf(it.plannedDate) }
            .eachCount()
    }
}

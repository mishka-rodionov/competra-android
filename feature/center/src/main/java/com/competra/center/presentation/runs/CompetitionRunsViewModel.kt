package com.competra.center.presentation.runs

import androidx.lifecycle.viewModelScope
import com.competra.center.data.interactors.OrienteeringCompetitionInteractor
import com.competra.data.navigation.Navigation
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionRun
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.Distance
import com.competra.domain.models.orienteering.defaultRunTitle
import com.competra.domain.models.orienteering.withCell
import com.competra.domain.models.orienteering.withRunDistanceForAll
import com.competra.ui.BaseAction
import com.competra.ui.BaseState
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Состояние редактора заходов.
 *
 * @property runs заходы и сетка «группа × заход → дистанция» (локальные id групп и дистанций).
 * @property runIdsWithResults заходы с результатами — их нельзя удалить.
 * @property fromWizard экран открыт шагом мастера создания: кнопка «Готово» вместо «Сохранить».
 * @property savedRuns заходы, какими они загружены или сохранены, — с ними сравниваются правки.
 */
data class CompetitionRunsState(
    val competitionId: String = "",
    val competitionTitle: String = "",
    val runs: CompetitionRuns = CompetitionRuns(),
    val groups: List<ParticipantGroup> = emptyList(),
    val distances: List<Distance> = emptyList(),
    val runIdsWithResults: Set<String> = emptySet(),
    val fromWizard: Boolean = false,
    val isLoading: Boolean = true,
    val savedRuns: CompetitionRuns = CompetitionRuns(),
    val message: String? = null,
) : BaseState {

    /** Есть ли правки, которые пропадут при выходе. Порядок клеток сетки значения не имеет. */
    val hasUnsavedChanges: Boolean
        get() = runs.runs != savedRuns.runs || runs.grid.toSet() != savedRuns.grid.toSet()
}

/** Действия редактора заходов. */
sealed class CompetitionRunsAction : BaseAction {
    data object AddRun : CompetitionRunsAction()
    data class RemoveRun(val runId: String) : CompetitionRunsAction()
    data class RenameRun(val runId: String, val title: String) : CompetitionRunsAction()
    data class SetCounted(val runId: String, val counted: Boolean) : CompetitionRunsAction()
    /** Сдвинуть заход выше ([up] = true) или ниже по порядку. */
    data class MoveRun(val runId: String, val up: Boolean) : CompetitionRunsAction()
    /** Клетка сетки: группа в заходе бежит дистанцию; null — не бежит. */
    data class SetCell(val runId: String, val groupId: Long, val distanceId: Long?) : CompetitionRunsAction()
    /** Быстрое заполнение: одна дистанция захода на все группы; null — очистить заход. */
    data class FillRun(val runId: String, val distanceId: Long?) : CompetitionRunsAction()
    data object Save : CompetitionRunsAction()
    data object MessageShown : CompetitionRunsAction()
}

/**
 * Редактор заходов лабиринта (docs/specs/labyrinth.md, шаг «Заходы»): число заходов, названия,
 * «зачётный», порядок и сетка «группа × заход → дистанция» с быстрым заполнением.
 * Открывается из мастера создания (после групп) и с экрана управления соревнованием.
 */
class CompetitionRunsViewModel(
    private val interactor: OrienteeringCompetitionInteractor,
    private val navigation: Navigation,
) : BaseViewModel<CompetitionRunsState>(CompetitionRunsState()) {

    private var loaded = false

    /** Загружает заходы, группы и дистанции соревнования (один раз). */
    fun load(competitionId: String, fromWizard: Boolean) {
        if (loaded) return
        loaded = true
        viewModelScope.launch(Dispatchers.IO) {
            val runs = interactor.getRuns(competitionId).let { it.copy(runs = it.ordered) }
            val details = interactor.getCompetitionWithDetails(competitionId).getOrNull()
            val groups = details?.groupsWithParticipants.orEmpty()
                .map { it.group }
                .filterNot { it.isDeleted }
            val distances = interactor.getDistances(competitionId).getOrNull().orEmpty().filterNot { it.isDeleted }
            val withResults = interactor.getRunIdsWithResults(competitionId)
            updateState {
                copy(
                    competitionId = competitionId,
                    competitionTitle = details?.competition?.competition?.title.orEmpty(),
                    runs = runs,
                    savedRuns = runs,
                    groups = groups,
                    distances = distances,
                    runIdsWithResults = withResults,
                    fromWizard = fromWizard,
                    isLoading = false
                )
            }
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            CompetitionRunsAction.AddRun -> edit { runs ->
                val index = runs.runs.size + 1
                val run = CompetitionRun(
                    id = UUID.randomUUID().toString(),
                    competitionId = stateValue.competitionId,
                    orderIndex = index,
                    title = defaultRunTitle(index)
                )
                // Новый заход наследует дистанции последнего: чаще всего меняется только дистанция,
                // а состав групп тот же — организатор поправит быстрым заполнением.
                val last = runs.runs.lastOrNull()
                val inherited = last?.let { prev -> runs.grid.filter { it.runId == prev.id }.map { it.copy(
                    runId = run.id
                ) } }
                runs.copy(runs = runs.runs + run, grid = runs.grid + inherited.orEmpty())
            }

            is CompetitionRunsAction.RemoveRun -> {
                if (action.runId in stateValue.runIdsWithResults) {
                    updateState { copy(message = "У захода есть результаты — удалить его нельзя") }
                    return
                }
                edit { runs ->
                    val left = runs.runs.filterNot { it.id == action.runId }
                        .mapIndexed { i, run -> run.copy(orderIndex = i + 1) }
                    runs.copy(runs = left, grid = runs.grid.filterNot { it.runId == action.runId })
                }
            }

            is CompetitionRunsAction.RenameRun -> edit { runs ->
                runs.copy(
                    runs = runs.runs.map { if (it.id == action.runId) it.copy(title = action.title.take(60)) else it }
                )
            }

            is CompetitionRunsAction.SetCounted -> edit { runs ->
                runs.copy(runs = runs.runs.map { if (it.id == action.runId) it.copy(counted = action.counted) else it })
            }

            is CompetitionRunsAction.MoveRun -> edit { runs ->
                val list = runs.runs.toMutableList()
                val i = list.indexOfFirst { it.id == action.runId }
                val j = if (action.up) i - 1 else i + 1
                if (i < 0 || j !in list.indices) return@edit runs
                val tmp = list[i]; list[i] = list[j]; list[j] = tmp
                runs.copy(runs = list.mapIndexed { index, run -> run.copy(orderIndex = index + 1) })
            }

            is CompetitionRunsAction.SetCell -> edit { it.withCell(action.runId, action.groupId, action.distanceId) }

            is CompetitionRunsAction.FillRun -> edit { runs ->
                runs.withRunDistanceForAll(action.runId, stateValue.groups.map { it.groupId }, action.distanceId)
            }

            CompetitionRunsAction.Save -> save()

            CompetitionRunsAction.MessageShown -> updateState { copy(message = null) }
        }
    }

    private fun edit(block: (CompetitionRuns) -> CompetitionRuns) {
        val updated = block(stateValue.runs)
        updateState { copy(runs = updated) }
    }

    /**
     * Сохраняет заходы (пустые названия — «Заход N») и выходит. Группа без дистанции во всех заходах
     * допустима (организатор назначит позже), но предупреждаем — без неё не посчитать результат по чипу.
     */
    private fun save() {
        val state = stateValue
        if (state.runs.runs.isEmpty()) {
            updateState { copy(message = "Добавьте хотя бы один заход") }
            return
        }
        val runs = state.runs.copy(
            runs = state.runs.runs.mapIndexed { i, run ->
                run.copy(orderIndex = i + 1, title = run.title.trim().ifEmpty { defaultRunTitle(i + 1) })
            }
        )
        viewModelScope.launch(Dispatchers.IO) {
            interactor.saveRuns(state.competitionId, runs)
            updateState { copy(runs = runs, savedRuns = runs) }
            launch(Dispatchers.Main) { navigation.back() }
        }
    }
}

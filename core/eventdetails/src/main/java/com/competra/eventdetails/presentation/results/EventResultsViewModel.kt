package com.competra.eventdetails.presentation.results

import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionRun
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.Distance
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.domain.models.orienteering.RunStandings
import androidx.lifecycle.viewModelScope
import com.competra.domain.models.orienteering.GroupFormats
import com.competra.domain.models.orienteering.remoteGroupFormats
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.EventsNavigation
import com.competra.data.navigation.Navigation
import com.competra.domain.models.orienteering.computeTeamStandings
import com.competra.domain.models.orienteering.TeamStandings
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.GroupWithParticipantsAndResults
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.ParticipantWithResult
import com.competra.domain.models.orienteering.sortedForResults
import com.competra.domain.models.participant_link.LinkRequest
import com.competra.domain.models.participant_link.LinkRequestSource
import com.competra.domain.models.participant_link.LinkRequestStatus
import com.competra.domain.models.participant_link.LinkSuggestion
import com.competra.domain.models.toNetworkErrorEvent
import com.competra.domain.repository.NetworkErrorRepository
import com.competra.domain.repository.orienteering.OrienteeringCompetitionRemoteRepository
import com.competra.domain.repository.participant_link.ParticipantLinkRepository
import com.competra.domain.repository.user.UserRepository
import com.competra.ui.BaseAction
import com.competra.ui.BaseState
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

data class EventResultsState(
    val competitionTitle: String = "",
    val isLoading: Boolean = true,
    val groupsWithResults: List<GroupWithParticipantsAndResults> = emptyList(),
    val selectedParticipant: ParticipantWithResult? = null,
    /** Форматы групп по серверному id группы (у каждой — по её дистанции). */
    val formats: GroupFormats = GroupFormats(),
    /** Командный зачёт из загруженных результатов; null — зачёт в соревновании не включён. */
    val teamStandings: TeamStandings? = null,
    /** Показывается командный зачёт вместо личных результатов. */
    val showTeamStandings: Boolean = false,
    /** Привязка ручных результатов к аккаунту — только для авторизованного пользователя. */
    val link: ResultLinkState = ResultLinkState(),
    /** Заходы (лабиринт) по порядку; пусто — соревнование без заходов. */
    val runs: List<CompetitionRun> = emptyList(),
    /** Выбранный заход; null при [runs] — вкладка «Итог». */
    val selectedRunId: String? = null,
    /** Итог и результаты по заходам с сервера; null — соревнование без заходов. */
    val runStandings: RunStandings? = null,
) : BaseState

/**
 * Привязка вручную внесённых результатов к аккаунту на экране результатов.
 *
 * @property suggestion Подсказка по имени среди участников этого соревнования.
 * @property pendingRequest Заявка пользователя на рассмотрении в этом соревновании.
 * @property confirmTarget Участник, для которого открыто подтверждение заявки.
 */
data class ResultLinkState(
    val currentUserId: String? = null,
    val suggestion: LinkSuggestion? = null,
    val pendingRequest: LinkRequest? = null,
    val confirmTarget: LinkTarget? = null,
    val isSending: Boolean = false,
    val unlinkParticipantId: String? = null,
)

/** Кандидат на привязку: участник, его описание для подтверждения и откуда он взят. */
data class LinkTarget(val participantId: String, val label: String, val source: LinkRequestSource)

sealed interface EventResultsAction : BaseAction {
    data class ShowSplits(val participant: ParticipantWithResult) : EventResultsAction
    data object HideSplits : EventResultsAction
    data class OpenGroupSplitsTable(val eventId: String, val groupId: Long) : EventResultsAction
    data class OpenRaceGraph(val eventId: String, val groupId: Long) : EventResultsAction
    data class OpenScoreGraph(val eventId: String, val groupId: Long) : EventResultsAction
    data class RequestLink(val target: LinkTarget) : EventResultsAction
    data object ConfirmLink : EventResultsAction
    data object DismissLink : EventResultsAction
    data class AskUnlink(val participantId: String) : EventResultsAction
    data object ConfirmUnlink : EventResultsAction
    data object CancelUnlink : EventResultsAction
    /** Переключатель «Личный / Командный». */
    data class ShowTeamStandings(val show: Boolean) : EventResultsAction
    /** Вкладка соревнования с заходами: заход или «Итог» (null). */
    data class SelectRun(val runId: String?) : EventResultsAction
}

class EventResultsViewModel(
    private val remoteRepository: OrienteeringCompetitionRemoteRepository,
    private val analytics: AnalyticsTracker,
    private val navigation: Navigation,
    private val participantLinkRepository: ParticipantLinkRepository,
    private val userRepository: UserRepository,
    private val networkErrorRepository: NetworkErrorRepository,
) : BaseViewModel<EventResultsState>(EventResultsState()) {

    private var eventId: String? = null

    /** Данные соревнования с заходами для переключения вкладок без повторной загрузки. */
    private var runData: RunData? = null

    private data class RunData(
        val competition: OrienteeringCompetition?,
        val runs: CompetitionRuns,
        val groups: List<ParticipantGroup>,
        val participants: List<OrienteeringParticipant>,
        val results: List<OrienteeringResult>,
        val distances: List<Distance>,
    )

    override fun onAction(action: BaseAction) {
        when (action) {
            is EventResultsAction.ShowSplits -> updateState { copy(selectedParticipant = action.participant) }
            is EventResultsAction.HideSplits -> updateState { copy(selectedParticipant = null) }
            is EventResultsAction.OpenGroupSplitsTable -> openGroupSplitsTable(action.eventId, action.groupId)
            is EventResultsAction.OpenRaceGraph -> openRaceGraph(action.eventId, action.groupId)
            is EventResultsAction.OpenScoreGraph -> openScoreGraph(action.eventId, action.groupId)
            is EventResultsAction.RequestLink -> updateLink { copy(confirmTarget = action.target) }
            EventResultsAction.ConfirmLink -> sendLinkRequest()
            EventResultsAction.DismissLink -> updateLink { copy(confirmTarget = null) }
            is EventResultsAction.AskUnlink -> updateLink { copy(unlinkParticipantId = action.participantId) }
            EventResultsAction.ConfirmUnlink -> unlink()
            EventResultsAction.CancelUnlink -> updateLink { copy(unlinkParticipantId = null) }
            is EventResultsAction.SelectRun -> selectRun(action.runId)
            is EventResultsAction.ShowTeamStandings -> {
                if (action.show && !stateValue.showTeamStandings) {
                    eventId?.let { analytics.trackEvent(AnalyticsEvent.TeamStandingsOpened(it)) }
                }
                updateState { copy(showTeamStandings = action.show) }
            }
        }
    }

    private fun updateLink(block: ResultLinkState.() -> ResultLinkState) = updateState { copy(link = link.block()) }

    /**
     * Подсказка по имени и заявка на рассмотрении в этом соревновании. Незалогиненному пользователю
     * не нужны — [UserRepository.retrieveUser] вернёт ошибку, и блок просто не покажется.
     */
    private fun loadLinkState(eventId: String) {
        viewModelScope.launch {
            val user = userRepository.retrieveUser().getOrNull() ?: return@launch
            val suggestion = participantLinkRepository.getSuggestions().getOrNull()
                ?.firstOrNull { it.competitionId == eventId }
            val pending = participantLinkRepository.getMyRequests().getOrNull()
                ?.firstOrNull { it.competitionId == eventId && it.status == LinkRequestStatus.PENDING }
            updateLink { copy(currentUserId = user.id, suggestion = suggestion, pendingRequest = pending) }
        }
    }

    private fun sendLinkRequest() {
        val target = stateValue.link.confirmTarget ?: return
        val id = eventId ?: return
        viewModelScope.launch {
            updateLink { copy(isSending = true) }
            participantLinkRepository.createRequests(listOf(target.participantId), target.source)
                .onSuccess {
                    val source = if (target.source == LinkRequestSource.SUGGESTION) {
                        AnalyticsEvent.ResultLinkSource.SUGGESTION
                    } else {
                        AnalyticsEvent.ResultLinkSource.MANUAL
                    }
                    analytics.trackEvent(AnalyticsEvent.ResultLinkRequested(id, source, 1))
                    updateLink { copy(isSending = false, confirmTarget = null) }
                    // Организатор, заявивший свой же результат, получает автоодобрение — участник меняется сразу.
                    loadResults(id, showLoading = false)
                }
                .onFailure {
                    updateLink { copy(isSending = false, confirmTarget = null) }
                    emitError(it)
                }
        }
    }

    private fun unlink() {
        val participantId = stateValue.link.unlinkParticipantId ?: return
        val id = eventId ?: return
        viewModelScope.launch {
            participantLinkRepository.unlinkParticipant(participantId)
                .onSuccess {
                    analytics.trackEvent(AnalyticsEvent.ResultUnlinked(id, AnalyticsEvent.ResultUnlinkedBy.SELF))
                    updateState { copy(selectedParticipant = null) }
                    loadResults(id, showLoading = false)
                }
                .onFailure(::emitError)
            updateLink { copy(unlinkParticipantId = null) }
        }
    }

    private fun emitError(throwable: Throwable) {
        viewModelScope.launch {
            networkErrorRepository.emit(throwable.toNetworkErrorEvent())
        }
    }

    private fun openGroupSplitsTable(eventId: String, groupId: Long) {
        viewModelScope.launch {
            navigation.navigate(EventsNavigation.EventSplitsTableRoute(eventId, groupId, stateValue.selectedRunId))
        }
    }

    private fun openRaceGraph(eventId: String, groupId: Long) {
        viewModelScope.launch {
            navigation.navigate(EventsNavigation.EventRaceGraphRoute(eventId, groupId, stateValue.selectedRunId))
        }
    }

    private fun openScoreGraph(eventId: String, groupId: Long) {
        viewModelScope.launch {
            navigation.navigate(EventsNavigation.EventScoreGraphRoute(eventId, groupId, stateValue.selectedRunId))
        }
    }

    /**
     * @param showLoading false — тихое обновление после заявки/отвязки: без полноэкранного индикатора,
     *   иначе пересоздаётся пейджер групп и пользователь теряет открытую вкладку.
     */
    fun loadResults(eventId: String, showLoading: Boolean = true) {
        if (this.eventId != eventId) analytics.trackEvent(AnalyticsEvent.ResultsViewed(eventId))
        this.eventId = eventId
        loadLinkState(eventId)
        viewModelScope.launch(Dispatchers.IO) {
            if (showLoading) updateState { copy(isLoading = true) }

            val competitionDeferred = async { remoteRepository.getCompetitionById(eventId).getOrNull() }
            val groupsDeferred =
                async { remoteRepository.getCompetitionParticipantsGroups(eventId).getOrNull() ?: emptyList() }
            val participantsDeferred =
                async { remoteRepository.getParticipantsForCompetition(eventId).getOrNull() ?: emptyList() }
            val resultsDeferred = async { remoteRepository.getResultsByCompetition(eventId).getOrNull() ?: emptyList() }
            val distancesDeferred =
                async { remoteRepository.getDistancesForCompetition(eventId).getOrNull() ?: emptyList() }
            val runsDeferred = async { remoteRepository.getRuns(eventId).getOrNull() ?: CompetitionRuns() }

            val competition = competitionDeferred.await()
            updateState { copy(competitionTitle = competition?.competition?.title ?: competitionTitle) }
            val runs = runsDeferred.await()
            if (runs.hasRuns) {
                loadRunResults(
                    RunData(
                        competition = competition,
                        runs = runs,
                        groups = groupsDeferred.await(),
                        participants = participantsDeferred.await(),
                        results = resultsDeferred.await(),
                        distances = distancesDeferred.await(),
                    ),
                    standings = remoteRepository.getStandings(eventId).getOrNull()
                )
                return@launch
            }

            val groups = groupsDeferred.await()
            // Формат — у каждой группы свой (по её дистанции).
            val formats = remoteGroupFormats(competition, groups, distancesDeferred.await())
            val participants = participantsDeferred.await()
            val results = resultsDeferred.await()

            val resultsByParticipant = results.associateBy { it.participantId }
            val participantsByGroup = participants.groupBy { it.groupId }

            val groupsWithResults = groups.map { group ->
                val groupParticipants = participantsByGroup[group.remoteId] ?: emptyList()
                val participantsWithResults = groupParticipants.map { participant ->
                    ParticipantWithResult(
                        participant = participant,
                        result = resultsByParticipant[participant.id]
                    )
                }.sortedForResults(formats.of(group.remoteId ?: 0L))
                GroupWithParticipantsAndResults(group = group, participants = participantsWithResults)
            }

            updateState {
                // Открытый шит участника — на свежие данные (после привязки у участника меняется userId).
                val refreshedSelection = selectedParticipant?.let { selected ->
                    groupsWithResults.asSequence().flatMap { it.participants }
                        .firstOrNull { it.participant.id == selected.participant.id }
                }
                copy(
                    isLoading = false,
                    groupsWithResults = groupsWithResults,
                    formats = formats,
                    teamStandings = competition?.teamScoring?.let { computeTeamStandings(it, groupsWithResults) },
                    selectedParticipant = refreshedSelection
                )
            }
        }
    }

    /**
     * Соревнование с заходами: «Итог» — с сервера (`standings`), вкладка захода — результаты этого
     * захода с дистанцией группы из сетки (сплиты и форматы как у обычного протокола).
     */
    private fun loadRunResults(data: RunData, standings: RunStandings?) {
        runData = data
        val ordered = data.runs.ordered
        val selected = stateValue.selectedRunId?.takeIf { id -> ordered.any { it.id == id } }
        val (groups, formats) = runGroups(data, selected ?: ordered.first().id)
        updateState {
            val refreshedSelection = selectedParticipant?.let { sel ->
                groups.asSequence().flatMap { it.participants }.firstOrNull { it.participant.id == sel.participant.id }
            }
            copy(
                isLoading = false,
                runs = ordered,
                selectedRunId = selected,
                runStandings = standings ?: RunStandings(ordered, emptyList()),
                groupsWithResults = groups,
                formats = formats,
                teamStandings = null,
                selectedParticipant = refreshedSelection
            )
        }
    }

    /** Протокол захода [runId]: группы, которые его бегут, с дистанцией из сетки и результатами захода. */
    private fun runGroups(data: RunData, runId: String): Pair<List<GroupWithParticipantsAndResults>, GroupFormats> {
        val runGroups = data.groups.mapNotNull { group ->
            val remoteId = group.remoteId ?: return@mapNotNull null
            val distanceId = data.runs.distanceIdFor(runId, remoteId) ?: return@mapNotNull null
            group.copy(distanceId = distanceId)
        }
        val formats = remoteGroupFormats(data.competition, runGroups, data.distances)
        val resultsByParticipant = data.results.filter { it.runId == runId && !it.isDeleted }.associateBy { it.participantId }
        val participantsByGroup = data.participants.groupBy { it.groupId }
        val groups = runGroups.map { group ->
            val participants = (participantsByGroup[group.remoteId] ?: emptyList()).map { participant ->
                ParticipantWithResult(participant = participant, result = resultsByParticipant[participant.id])
            }.sortedForResults(formats.of(group.remoteId ?: 0L))
            GroupWithParticipantsAndResults(group = group, participants = participants)
        }
        return groups to formats
    }

    private fun selectRun(runId: String?) {
        updateState { copy(selectedRunId = runId) }
        val data = runData ?: return
        if (runId == null) return
        val (groups, formats) = runGroups(data, runId)
        updateState { copy(groupsWithResults = groups, formats = formats) }
    }
}

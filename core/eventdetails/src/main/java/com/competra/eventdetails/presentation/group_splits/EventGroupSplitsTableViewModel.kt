package com.competra.eventdetails.presentation.group_splits

import androidx.lifecycle.viewModelScope
import com.competra.domain.models.orienteering.effectiveFormat
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.RemoteProtocolData
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.buildSplitsTable
import com.competra.domain.models.orienteering.sortedForResults
import com.competra.domain.repository.orienteering.OrienteeringCompetitionRemoteRepository
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class EventGroupSplitsTableViewModel(
    private val remoteRepository: OrienteeringCompetitionRemoteRepository,
    private val analytics: AnalyticsTracker,
) : BaseViewModel<EventGroupSplitsTableState>(EventGroupSplitsTableState()) {

    override fun onAction(action: BaseAction) {}

    /**
     * [groupId] здесь — это [ParticipantGroup.remoteId], а не [ParticipantGroup.groupId]:
     * в этом remote-only потоке (публичный просмотр события) локальный groupId не заполняется
     * маппером ответа сервера (`ParticipantGroupResponse.toDomain()` всегда ставит 0) — реальный
     * уникальный идентификатор группы приходит только в remoteId. См. тот же паттерн
     * в [com.competra.eventdetails.presentation.results.EventResultsViewModel.loadResults].
     *
     * @param runId Заход, из которого открыт экран; null — соревнование без заходов.
     */
    fun load(eventId: String, groupId: Long, runId: String?) {
        analytics.trackEvent(AnalyticsEvent.GroupSplitsTableOpened(groupId, eventId))
        viewModelScope.launch(Dispatchers.IO) {
            val groupsDeferred =
                async { remoteRepository.getCompetitionParticipantsGroups(eventId).getOrNull() ?: emptyList() }
            val participantsDeferred =
                async { remoteRepository.getParticipantsForCompetition(eventId).getOrNull() ?: emptyList() }
            val resultsDeferred = async { remoteRepository.getResultsByCompetition(eventId).getOrNull() ?: emptyList() }
            val distancesDeferred =
                async { remoteRepository.getDistancesForCompetition(eventId).getOrNull() ?: emptyList() }
            val runsDeferred =
                async { runId?.let { remoteRepository.getRuns(eventId).getOrNull() } ?: CompetitionRuns() }
            val competitionDeferred = async { remoteRepository.getCompetitionById(eventId).getOrNull() }

            val competition = competitionDeferred.await()
            updateState { copy(competitionTitle = competition?.competition?.title.orEmpty()) }
            val protocol = RemoteProtocolData(
                groups = groupsDeferred.await(),
                participants = participantsDeferred.await(),
                results = resultsDeferred.await(),
                runs = runsDeferred.await(),
                distances = distancesDeferred.await()
            ).groupProtocol(groupId, runId)
            if (protocol == null) {
                updateState { copy(isLoading = false) }
                return@launch
            }

            // Формат группы — по её дистанции, иначе соревнования.
            val format = protocol.distance.effectiveFormat(competition)
            val direction = format.direction
            val byChoiceMode = format.byChoiceMode

            val table = buildSplitsTable(
                protocol.results.copy(participants = protocol.results.participants.sortedForResults(format)),
                protocol.distance,
                direction,
            )
            updateState {
                copy(
                    groupTitle = protocol.title,
                    table = table,
                    direction = direction,
                    byChoiceMode = byChoiceMode,
                    isLoading = false
                )
            }
        }
    }
}

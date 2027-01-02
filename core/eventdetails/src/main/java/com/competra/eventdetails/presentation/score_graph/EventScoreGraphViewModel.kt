package com.competra.eventdetails.presentation.score_graph

import androidx.lifecycle.viewModelScope
import com.competra.domain.models.orienteering.effectiveFormat
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.RemoteProtocolData
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.buildScoreGraphData
import com.competra.domain.models.orienteering.sortedForResults
import com.competra.domain.repository.orienteering.OrienteeringCompetitionRemoteRepository
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class EventScoreGraphViewModel(
    private val remoteRepository: OrienteeringCompetitionRemoteRepository,
    private val analytics: AnalyticsTracker,
) : BaseViewModel<EventScoreGraphState>(EventScoreGraphState()) {

    override fun onAction(action: BaseAction) {}

    /**
     * [groupId] здесь — это [ParticipantGroup.remoteId], а не [ParticipantGroup.groupId] —
     * см. тот же паттерн в [com.competra.eventdetails.presentation.group_splits.EventGroupSplitsTableViewModel].
     *
     * @param runId Заход, из которого открыт экран; null — соревнование без заходов.
     */
    fun load(eventId: String, groupId: Long, runId: String?) {
        analytics.trackEvent(AnalyticsEvent.ScoreGraphOpened(groupId, eventId))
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
            val direction = protocol.distance.effectiveFormat(competition).direction
            val scoreGraphData = buildScoreGraphData(
                protocol.results.copy(participants = protocol.results.participants.sortedForResults(direction)),
                protocol.distance,
            )

            val defaultVisible = scoreGraphData.series
                .sortedBy { it.result?.rank ?: Int.MAX_VALUE }
                .take(EVENT_SCORE_GRAPH_DEFAULT_VISIBLE_COUNT)
                .map { it.participant.id }
                .toSet()

            updateState {
                copy(
                    groupTitle = protocol.title,
                    data = scoreGraphData,
                    visibleParticipantIds = defaultVisible,
                    isLoading = false,
                )
            }
        }
    }

    fun toggleParticipantVisibility(participantId: String) {
        updateState {
            val visible = if (participantId in visibleParticipantIds) {
                visibleParticipantIds - participantId
            } else {
                visibleParticipantIds + participantId
            }
            copy(visibleParticipantIds = visible)
        }
    }

    fun toggleHighlight(participantId: String) {
        updateState {
            copy(highlightedParticipantId = if (highlightedParticipantId == participantId) null else participantId)
        }
    }
}

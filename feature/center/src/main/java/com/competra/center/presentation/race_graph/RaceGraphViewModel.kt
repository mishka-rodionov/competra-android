package com.competra.center.presentation.race_graph

import androidx.lifecycle.viewModelScope
import com.competra.domain.models.orienteering.effectiveFormat
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.center.data.interactors.OrienteeringCompetitionInteractor
import com.competra.center.data.race_graph.RACE_GRAPH_DEFAULT_VISIBLE_COUNT
import com.competra.center.data.race_graph.RaceGraphState
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.buildRaceGraphData
import com.competra.domain.models.orienteering.buildSplitsTable
import com.competra.domain.models.orienteering.sortedForResults
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class RaceGraphViewModel(
    private val interactor: OrienteeringCompetitionInteractor,
    private val analytics: AnalyticsTracker,
) : BaseViewModel<RaceGraphState>(RaceGraphState()) {

    override fun onAction(action: BaseAction) {}

    /** Загружает группу [groupId]; [runId] — заход, из которого открыт экран (null — соревнование без заходов). */
    fun load(groupId: Long, competitionId: String, runId: String?) {
        analytics.trackEvent(AnalyticsEvent.RaceGraphOpened(groupId, competitionId))
        viewModelScope.launch(Dispatchers.IO) {
            val competition = interactor.getCompetition(competitionId)
            updateState { copy(competitionTitle = competition?.competition?.title.orEmpty()) }
            val protocol = interactor.getGroupProtocol(competitionId, groupId, runId)

            if (protocol == null) {
                updateState { copy(isLoading = false) }
                return@launch
            }

            // Формат группы — по её дистанции, иначе соревнования.
            val format = protocol.distance.effectiveFormat(competition)
            val direction = format.direction
            val group = protocol.results
            val sortedGroup = group.copy(participants = group.participants.sortedForResults(direction))
            val table = buildSplitsTable(sortedGroup)
            val raceGraphData = buildRaceGraphData(table)

            val defaultVisible = raceGraphData.series
                .sortedBy { it.result?.rank ?: Int.MAX_VALUE }
                .take(RACE_GRAPH_DEFAULT_VISIBLE_COUNT)
                .map { it.participant.id }
                .toSet()

            updateState {
                copy(
                    groupTitle = protocol.title,
                    data = raceGraphData,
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

package com.competra.center.presentation.splits

import androidx.lifecycle.viewModelScope
import com.competra.center.data.interactors.OrienteeringCompetitionInteractor
import com.competra.center.data.splits.ParticipantCourse
import com.competra.center.data.splits.ParticipantSplitsState
import com.competra.center.data.splits.participantCourse
import com.competra.data.navigation.CenterNavigation
import com.competra.data.navigation.Navigation
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.NO_DISTANCE_ID
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.orienteering.effectiveFormat
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Сплиты одного участника для организатора: результат и дистанция, с которой он сверяется. */
class ParticipantSplitsViewModel(
    private val interactor: OrienteeringCompetitionInteractor,
    private val navigation: Navigation
) : BaseViewModel<ParticipantSplitsState>(ParticipantSplitsState()) {

    override fun onAction(action: BaseAction) {}

    /** Загружает участника [participantId], его результат и дистанцию. */
    fun load(participantId: String, competitionId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val competition = interactor.getCompetition(competitionId)
            updateState { copy(competitionTitle = competition?.competition?.title.orEmpty()) }
            val groupResults = interactor.getResultsByGroupsAuto(competitionId)
                .firstOrNull { group -> group.participants.any { it.participant.id == participantId } }
            val match = groupResults?.participants?.firstOrNull { it.participant.id == participantId }

            if (match != null) {
                // Дистанция загружается до показа, чтобы таблица не перестраивалась на глазах.
                val course = courseOf(groupResults.group, match.result?.runId, competition)
                updateState { copy(participant = match.participant, result = match.result, course = course) }
                return@launch
            }

            // Fallback на прямые локальные геттеры — на случай если getResultsByGroupsAuto
            // не смог сматчить участника (например, группы ещё не подтянуты).
            val participant = interactor.getParticipants(competitionId)
                .getOrNull()
                ?.firstOrNull { it.id == participantId }
            val result = interactor.getResultByParticipantId(participantId)
            val group = participant?.let { interactor.getParticipantGroup(it.groupId).getOrNull() }
            val course = group?.let { courseOf(it, result?.runId, competition) }
            updateState { copy(participant = participant, result = result, course = course) }
        }
    }

    /** Дистанция группы [group]; в лабиринте — дистанция захода [runId]. null — не назначена. */
    private suspend fun courseOf(
        group: ParticipantGroup,
        runId: String?,
        competition: OrienteeringCompetition?
    ): ParticipantCourse? {
        val distanceId = if (runId == null) group.distanceId else runDistanceId(group, runId)
        val distance = distanceId?.takeIf { it != NO_DISTANCE_ID }
            ?.let { interactor.getDistanceById(it).getOrNull() }
            ?: return null
        return participantCourse(distance, competition?.punchingSystem, distance.effectiveFormat(competition))
    }

    /** У завершённого соревнования группа пришла с сервера, а сетка заходов хранит локальные id групп. */
    private suspend fun runDistanceId(group: ParticipantGroup, runId: String): Long? {
        val localGroup = interactor.getCompetitionWithDetails(group.competitionId).getOrNull()
            ?.groupsWithParticipants.orEmpty()
            .map { it.group }
            .firstOrNull { it.remoteId != null && it.remoteId == group.remoteId }
            ?: group
        return interactor.getRuns(group.competitionId).distanceIdFor(runId, localGroup.groupId)
    }
}

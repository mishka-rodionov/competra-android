package com.competra.center.presentation.chip_issue

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.center.data.chip_issue.IssuedChipsAction
import com.competra.center.data.interactors.OrienteeringCompetitionInteractor
import com.competra.domain.models.orienteering.ChipAssignment
import com.competra.domain.models.orienteering.ChipIssuedWhere
import com.competra.domain.models.orienteering.ChipReleaseReason
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.issueChip
import com.competra.ui.BaseAction
import com.competra.ui.BaseState
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Без КВ группы чип считается задержанным через столько минут (chip-reuse.md, «Выданные чипы»). */
private const val DEFAULT_OVERDUE_MINUTES = 30

/**
 * Активная привязка на экране «Выданные чипы».
 *
 * @property overdue Чип у участника дольше КВ группы (без КВ — дольше 30 мин).
 */
data class IssuedChipRow(
    val assignment: ChipAssignment,
    val participantName: String,
    val groupTitle: String,
    val runTitle: String?,
    val minutes: Long,
    val overdue: Boolean,
)

data class IssuedChipsState(
    val competitionTitle: String = "",
    val rows: List<IssuedChipRow> = emptyList(),
    val participants: List<OrienteeringParticipant> = emptyList(),
    val reassigning: ChipAssignment? = null,
    val isLoading: Boolean = true,
) : BaseState

/**
 * «Выданные чипы»: активные привязки, самые давние сверху. «Освободить» — участник не стартовал или
 * сошёл; «Перепривязать» — чип оказался у другого участника.
 */
class IssuedChipsViewModel(
    private val interactor: OrienteeringCompetitionInteractor,
    private val analytics: AnalyticsTracker,
) : BaseViewModel<IssuedChipsState>(IssuedChipsState()) {

    private var competitionId: String? = null
    private var assignments: List<ChipAssignment> = emptyList()
    private var runs = CompetitionRuns()

    fun load(competitionId: String) {
        if (this.competitionId != null) return
        this.competitionId = competitionId
        viewModelScope.launch(Dispatchers.IO) {
            runs = interactor.getRuns(competitionId)
            val details = interactor.getCompetitionWithDetails(competitionId).getOrNull()
            val competition = details?.competition
            val groups = details?.groupsWithParticipants.orEmpty().map { it.group }.associateBy { it.groupId }
            val participants = details?.groupsWithParticipants.orEmpty().flatMap { it.participants }.filterNot { it.isDeleted }
            updateState {
                copy(
                    competitionTitle = competition?.competition?.title.orEmpty(),
                    participants = participants.sortedWith(compareBy({ it.lastName }, { it.firstName }))
                )
            }
            fun rebuild() {
                val now = System.currentTimeMillis()
                val byId = participants.associateBy { it.id }
                val rows = assignments.filter { it.isActive }.sortedBy { it.issuedAt }.map { a ->
                    val p = byId[a.participantId]
                    val group = p?.let { groups[it.groupId] }
                    val minutes = (now - a.issuedAt) / 60_000
                    val limit = group?.timeLimitMinutes ?: competition?.controlTimeMinutes ?: DEFAULT_OVERDUE_MINUTES
                    IssuedChipRow(
                        assignment = a,
                        participantName = p?.let { "${it.lastName} ${it.firstName}" } ?: "Участник удалён",
                        groupTitle = group?.title ?: p?.groupName.orEmpty(),
                        runTitle = runs.run(a.runId)?.title,
                        minutes = minutes,
                        overdue = minutes > limit
                    )
                }
                updateState { copy(rows = rows, isLoading = false) }
            }
            launch { interactor.observeChipAssignments(competitionId).collect { assignments = it; rebuild() } }
            interactor.refreshChipAssignments(competitionId)
            while (true) {
                delay(30_000)
                rebuild()
            }
        }
    }

    override fun onAction(action: BaseAction) {
        if (action !is IssuedChipsAction) return
        when (action) {
            is IssuedChipsAction.Release -> viewModelScope.launch(Dispatchers.IO) {
                val a = assignments.firstOrNull { it.id == action.assignmentId && it.isActive } ?: return@launch
                interactor.saveChipAssignments(listOf(a.released(System.currentTimeMillis(), ChipReleaseReason.MANUAL)))
                analytics.trackEvent(AnalyticsEvent.ChipReleased(AnalyticsEvent.ChipReleaseReason.MANUAL))
            }
            is IssuedChipsAction.StartReassign ->
                updateState { copy(reassigning = assignments.firstOrNull { it.id == action.assignmentId }) }
            IssuedChipsAction.CancelReassign -> updateState { copy(reassigning = null) }
            is IssuedChipsAction.ReassignTo -> {
                val from = stateValue.reassigning ?: return
                updateState { copy(reassigning = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    val issue = assignments.issueChip(
                        id = UUID.randomUUID().toString(),
                        competitionId = from.competitionId,
                        chipNumber = from.chipNumber,
                        participantId = action.participantId,
                        runId = from.runId,
                        now = System.currentTimeMillis(),
                        where = ChipIssuedWhere.MANUAL
                    )
                    interactor.saveChipAssignments(issue.changes)
                    analytics.trackEvent(
                        AnalyticsEvent.ChipIssued(AnalyticsEvent.ChipIssueWhere.MANUAL, issue.reassigned)
                    )
                }
            }
        }
    }
}

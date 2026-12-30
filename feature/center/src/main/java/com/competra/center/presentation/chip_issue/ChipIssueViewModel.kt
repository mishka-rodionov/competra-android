package com.competra.center.presentation.chip_issue

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.center.data.chip_issue.ChipIssueAction
import com.competra.center.data.chip_issue.ChipIssueRow
import com.competra.center.data.chip_issue.ChipIssueState
import com.competra.center.data.chip_issue.ChipReassignRequest
import com.competra.center.data.interactors.OrienteeringCompetitionInteractor
import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.ChipAssignment
import com.competra.domain.models.orienteering.ChipIssuedWhere
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.ReadChipData
import com.competra.domain.models.orienteering.activeForChip
import com.competra.domain.models.orienteering.issueChip
import com.competra.domain.repository.orienteering.OrienteeringCompetitionLocalRepository
import com.competra.nfchelper.SportiduinoHelper
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * «Выдача чипов» на старте в режиме переиспользования чипов (docs/specs/chip-reuse.md, сценарий 1):
 * сначала участник, потом чип — или сначала чип, потом участник. Чип только читается: очистку экран
 * не делает, а лишь подсказывает, если на чипе остались отметки.
 */
class ChipIssueViewModel(
    private val interactor: OrienteeringCompetitionInteractor,
    private val localRepository: OrienteeringCompetitionLocalRepository,
    private val sportiduinoHelper: SportiduinoHelper,
    private val analytics: AnalyticsTracker,
) : BaseViewModel<ChipIssueState>(ChipIssueState()) {

    private var competitionId: String? = null
    private var runs = CompetitionRuns()
    private var participants: List<OrienteeringParticipant> = emptyList()
    private var assignments: List<ChipAssignment> = emptyList()

    /** Загружает участников, заходы и привязки; подписывается на NFC. Вызывается один раз при открытии экрана. */
    fun load(competitionId: String) {
        if (this.competitionId != null) return
        this.competitionId = competitionId
        viewModelScope.launch(Dispatchers.IO) {
            runs = interactor.getRuns(competitionId)
            val details = interactor.getCompetitionWithDetails(competitionId).getOrNull()
            participants = details?.groupsWithParticipants.orEmpty().flatMap { it.participants }.filterNot { it.isDeleted }
            val groups = details?.groupsWithParticipants.orEmpty().map { it.group }.filterNot { it.isDeleted }
            val ordered = runs.ordered
            updateState {
                copy(
                    competitionTitle = details?.competition?.competition?.title.orEmpty(),
                    groups = groups,
                    runs = ordered,
                    selectedRunId = ordered.firstOrNull()?.id
                )
            }
            launch { interactor.observeChipAssignments(
                competitionId
            ).collect { list -> assignments = list; rebuildRows() } }
            // Выдача могла быть на другом телефоне.
            interactor.refreshChipAssignments(competitionId)
            launch {
                while (true) {
                    delay(30_000)
                    updateState { copy(now = System.currentTimeMillis()) }
                }
            }
            sportiduinoHelper.subscribeToReadCard { data -> onChipRead(data) }
        }
    }

    override fun onAction(action: BaseAction) {
        if (action !is ChipIssueAction) return
        when (action) {
            is ChipIssueAction.Search -> updateState { copy(query = action.query) }
            is ChipIssueAction.FilterGroup -> updateState { copy(groupFilter = action.groupId) }
            is ChipIssueAction.SelectRun -> {
                analytics.trackEvent(AnalyticsEvent.LabyrinthRunSwitched(AnalyticsEvent.RunSwitchSource.ISSUE))
                updateState { copy(selectedRunId = action.runId) }
                viewModelScope.launch(Dispatchers.IO) { rebuildRows() }
            }
            is ChipIssueAction.SelectParticipant -> updateState { copy(
                selectedParticipantId = action.participantId,
                pendingChip = null
            ) }
            ChipIssueAction.CancelSelection -> updateState { copy(selectedParticipantId = null, pendingChip = null) }
            is ChipIssueAction.IssuePendingChipTo -> {
                val chip = stateValue.pendingChip ?: return
                updateState { copy(pendingChip = null) }
                viewModelScope.launch(Dispatchers.IO) { requestIssue(chip, action.participantId) }
            }
            ChipIssueAction.ConfirmReassign -> {
                val request = stateValue.reassign ?: return
                updateState { copy(reassign = null) }
                viewModelScope.launch(Dispatchers.IO) { issue(request.chipNumber, request.participantId) }
            }
            ChipIssueAction.DismissReassign -> updateState { copy(reassign = null) }
            ChipIssueAction.DismissNotice -> updateState { copy(notice = null) }
        }
    }

    private fun onChipRead(data: ReadChipData) {
        val chip = (data as? ReadChipData.RawResult) ?: run {
            updateState { copy(notice = "Приложена мастер-карта станции, а не чип участника") }
            return
        }
        val chipNumber = chip.chipNumber.toLong()
        // Отметки на чипе при выдаче — его не очистили после прошлого участника (решение 04.12.2026:
        // только по отметкам). Выдачу не блокируем.
        val notCleared = chip.splits.isNotEmpty()
        if (notCleared) analytics.trackEvent(AnalyticsEvent.ChipNotClearedWarning(AnalyticsEvent.ChipCheckWhere.START))
        updateState { copy(notClearedChip = chipNumber.takeIf { notCleared }) }
        val participantId = stateValue.selectedParticipantId
        if (participantId == null) {
            updateState { copy(pendingChip = chipNumber) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) { requestIssue(chipNumber, participantId) }
    }

    /** Чип у другого участника — сначала спрашиваем «Перепривязать?». */
    private suspend fun requestIssue(chipNumber: Long, participantId: String) {
        val runId = stateValue.selectedRunId.takeIf { runs.hasRuns }
        val participant = participants.firstOrNull { it.id == participantId } ?: return
        if (runs.hasRuns && runs.runsOfGroup(participant.groupId).none { it.id == runId }) {
            val title = runs.run(runId)?.title
            updateState { copy(
                notice = "Группа ${participant.groupName} не бежит в заходе «$title»",
                selectedParticipantId = null
            ) }
            return
        }
        val holder = assignments.activeForChip(chipNumber)
        if (holder != null && holder.participantId == participantId && holder.runId == runId) {
            updateState { copy(
                notice = "Чип №$chipNumber уже у ${shortName(participant)}",
                selectedParticipantId = null
            ) }
            return
        }
        if (holder != null && holder.participantId != participantId) {
            val name = participants.firstOrNull { it.id == holder.participantId }?.let(::shortName) ?: "другого участника"
            updateState {
                copy(
                    reassign = ChipReassignRequest(chipNumber, name, holder.issuedAt, participantId),
                    selectedParticipantId = null
                )
            }
            return
        }
        issue(chipNumber, participantId)
    }

    private suspend fun issue(chipNumber: Long, participantId: String) {
        val cid = competitionId ?: return
        val participant = participants.firstOrNull { it.id == participantId } ?: return
        val runId = stateValue.selectedRunId.takeIf { runs.hasRuns }
        val issue = assignments.issueChip(
            id = UUID.randomUUID().toString(),
            competitionId = cid,
            chipNumber = chipNumber,
            participantId = participantId,
            runId = runId,
            now = System.currentTimeMillis(),
            where = ChipIssuedWhere.START
        )
        interactor.saveChipAssignments(issue.changes)
        analytics.trackEvent(AnalyticsEvent.ChipIssued(AnalyticsEvent.ChipIssueWhere.START, issue.reassigned))
        updateState {
            copy(
                selectedParticipantId = null,
                pendingChip = null,
                lastIssued = "Чип №$chipNumber → ${shortName(participant)}"
            )
        }
    }

    /** Строки: без чипа — сверху, затем с чипом, внизу — уже с результатом в заходе. */
    private suspend fun rebuildRows() {
        val cid = competitionId ?: return
        val runId = stateValue.selectedRunId.takeIf { runs.hasRuns }
        val groupsById = stateValue.groups.associateBy { it.groupId }
        val results = localRepository.getResultsByCompetition(cid).getOrNull().orEmpty()
            .filter { !it.isDeleted && it.runId == runId && it.status != ResultStatus.REGISTERED }
            .map { it.participantId }
            .toSet()
        val active = assignments.filter { it.isActive && it.runId == runId }.associateBy { it.participantId }
        val rows = participants
            .filter { !runs.hasRuns || runs.runsOfGroup(it.groupId).any { run -> run.id == runId } }
            .map { p ->
                val a = active[p.id]
                ChipIssueRow(
                    participant = p,
                    groupTitle = groupsById[p.groupId]?.title ?: p.groupName,
                    chipNumber = a?.chipNumber,
                    issuedAt = a?.issuedAt,
                    hasResult = p.id in results
                )
            }
            .sortedWith(
                compareBy<ChipIssueRow>(
                    { if (it.hasResult) 2 else if (it.chipNumber != null) 1 else 0 },
                    { it.participant.lastName },
                    { it.participant.firstName }
                )
            )
        updateState { copy(rows = rows, activeCount = assignments.count { it.isActive }, isLoading = false) }
    }

    private fun shortName(p: OrienteeringParticipant) = "${p.lastName} ${p.firstName.take(1)}.".trim()
}

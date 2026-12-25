package com.competra.center.data.chip_issue

import com.competra.ui.BaseAction

/** Действия экранов «Выдача чипов» и «Выданные чипы». */
sealed class ChipIssueAction : BaseAction {
    data class Search(val query: String) : ChipIssueAction()
    data class FilterGroup(val groupId: Long?) : ChipIssueAction()
    data class SelectRun(val runId: String) : ChipIssueAction()
    /** Участник выбран — следующий приложенный чип выдаётся ему. */
    data class SelectParticipant(val participantId: String) : ChipIssueAction()
    /** Закрыть «Приложите чип» / «Кому выдать чип». */
    data object CancelSelection : ChipIssueAction()
    /** Чип приложен без участника — выдать его выбранному в списке. */
    data class IssuePendingChipTo(val participantId: String) : ChipIssueAction()
    data object ConfirmReassign : ChipIssueAction()
    data object DismissReassign : ChipIssueAction()
    data object DismissNotice : ChipIssueAction()
}

/** Действия экрана «Выданные чипы». */
sealed class IssuedChipsAction : BaseAction {
    /** «Освободить»: участник не стартовал или сошёл. */
    data class Release(val assignmentId: String) : IssuedChipsAction()
    /** «Перепривязать»: открыть выбор участника. */
    data class StartReassign(val assignmentId: String) : IssuedChipsAction()
    data class ReassignTo(val participantId: String) : IssuedChipsAction()
    data object CancelReassign : IssuedChipsAction()
}

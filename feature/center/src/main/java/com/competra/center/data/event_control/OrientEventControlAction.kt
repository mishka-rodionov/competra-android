package com.competra.center.data.event_control

import com.competra.ui.BaseAction

/**
 * Действия на экране управления соревнованием по ориентированию.
 */
sealed class OrientEventControlAction: BaseAction {

    data object OpenOrientReadCard: OrientEventControlAction()
    data object OpenParticipantLists: OrientEventControlAction()
    data object OpenDrawParticipants: OrientEventControlAction()
    data object OpenStartGrid: OrientEventControlAction()
    data object OpenResults: OrientEventControlAction()
    data object OpenGetOrienteeringChip: OrientEventControlAction()
    /** «Выданные чипы» — активные привязки в режиме переиспользования чипов. */
    data object OpenIssuedChips: OrientEventControlAction()
    /** Редактор заходов лабиринта и сетки «группа × заход → дистанция». */
    data object OpenRuns: OrientEventControlAction()
    /** Заявки спортсменов на привязку вручную внесённых результатов к их профилям. */
    data object OpenLinkRequests: OrientEventControlAction()

    data object ShowStartConfirmDialog: OrientEventControlAction()
    data object HideStartConfirmDialog: OrientEventControlAction()
    data object StartCompetition: OrientEventControlAction()

    data object ShowStopConfirmDialog: OrientEventControlAction()
    data object HideStopConfirmDialog: OrientEventControlAction()
    data object StopCompetition: OrientEventControlAction()

    data object ShowCloseRegistrationDialog: OrientEventControlAction()
    data object HideCloseRegistrationDialog: OrientEventControlAction()
    data object CloseRegistration: OrientEventControlAction()

    data object CancelCountdown: OrientEventControlAction()

    data class UpdateCountdownTimerInput(val value: String): OrientEventControlAction()

    data object Reload: OrientEventControlAction()

    /** Обновить данные соревнования с сервера жестом pull-to-refresh. */
    data object Refresh: OrientEventControlAction()

    data object StopService: OrientEventControlAction()

}
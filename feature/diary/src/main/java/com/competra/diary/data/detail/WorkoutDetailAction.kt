package com.competra.diary.data.detail

import com.competra.domain.models.diary.PlannedSession
import com.competra.ui.BaseAction

sealed class WorkoutDetailAction : BaseAction {
    data object EditClick : WorkoutDetailAction()
    data object DeleteClick : WorkoutDetailAction()
    data object ConfirmDeleteClick : WorkoutDetailAction()
    data object CancelDeleteClick : WorkoutDetailAction()
    data object BackClick : WorkoutDetailAction()

    /** Открыть полноэкранный просмотр записанного трека. */
    data object ViewTrackClick : WorkoutDetailAction()

    /** Разбор азимутной тренировки. */
    data object AzimuthAnalysisClick : WorkoutDetailAction()

    /** «Настроить зоны» — редактор профиля с ЧСС макс / покоя. */
    data object ConfigureZonesClick : WorkoutDetailAction()

    /** Открыть плановую, по которой выполнена тренировка. */
    data object OpenPlanClick : WorkoutDetailAction()

    /** «Отвязать» от плана. */
    data object UnlinkPlanClick : WorkoutDetailAction()

    /** «Привязать к плану» — список плановых дня ±1 день. */
    data object LinkPlanClick : WorkoutDetailAction()
    data object DismissLinkDialog : WorkoutDetailAction()
    data class LinkToPlan(val session: PlannedSession) : WorkoutDetailAction()

    /** «Поставить» / изменить RPE — шторка «Как тяжело было?». */
    data object RpeClick : WorkoutDetailAction()
    data class SetRpe(val rpe: Int) : WorkoutDetailAction()
    data object DismissRpe : WorkoutDetailAction()
}

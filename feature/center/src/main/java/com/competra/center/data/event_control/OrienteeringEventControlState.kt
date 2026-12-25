package com.competra.center.data.event_control

import com.competra.center.data.refresh.RemoteRefreshState
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionStatus
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.ui.BaseState

/**
 * Состояние экрана управления соревнованием по ориентированию.
 *
 * @property participantGroups Список групп участников соревнования.
 * @property competitionTitle Название соревнования.
 * @property competition Данные соревнования.
 * @property countdownMillis Оставшееся время до старта в миллисекундах.
 * @property stopwatchMillis Прошедшее время с момента старта соревнования в миллисекундах, обновляется каждые 16 мс.
 * @property isTimerRunning Флаг, запущен ли таймер отсчета.
 * @property isCompetitionRunning Флаг, запущено ли соревнование (foreground service активен).
 * @property allChipsDistributed Флаг, выданы ли чипы всем участникам.
 * @property isDrawConducted Флаг, проведена ли жеребьёвка (копия [OrienteeringCompetition.isDrawConducted]).
 * @property isShowStartConfirmDialog Флаг отображения диалога подтверждения старта.
 * @property isShowStopConfirmDialog Флаг отображения диалога подтверждения завершения.
 * @property isShowCloseRegistrationDialog Флаг отображения диалога подтверждения завершения регистрации.
 * @property groupsWithoutDistance Названия групп, которым не назначена дистанция, — напоминание назначить их до старта.
 * @property refresh Состояние фоновой загрузки данных соревнования с сервера.
 * @property pendingLinkRequests Заявки спортсменов на привязку результатов, ожидающие решения; null — не загружено
 *   (офлайн, соревнование ещё не на сервере или нет прав) — тогда, как и при 0, раздел не показывается.
 */
data class OrienteeringEventControlState(
    val participantGroups: List<ParticipantGroup> = emptyList(),
    val competitionTitle: String = "",
    val competition: OrienteeringCompetition? = null,
    val countdownMillis: Long = 0L,
    val stopwatchMillis: Long = 0L,
    val isTimerRunning: Boolean = false,
    val isCompetitionRunning: Boolean = false,
    val countdownTimerInput: String = "",
    val allChipsDistributed: Boolean = true,
    val allParticipantsFinished: Boolean = false,
    val isDrawConducted: Boolean = false,
    val isFinished: Boolean = false,
    val isShowStartConfirmDialog: Boolean = false,
    val isShowStopConfirmDialog: Boolean = false,
    val isShowCloseRegistrationDialog: Boolean = false,
    val pendingLinkRequests: Int? = null,
    val groupsWithoutDistance: List<String> = emptyList(),
    /** Группы, которым нужно своё КВ (дистанция с баллами со штрафом, у соревнования КВ нет). */
    val groupsWithoutControlTime: List<String> = emptyList(),
    /** Неразобранные считывания незнакомых чипов (режим «Регистрация на финише»). */
    val unassignedReadsCount: Int = 0,
    /** Активные привязки чипов (режим «Переиспользовать чипы»): сколько чипов сейчас у участников. */
    val issuedChipsCount: Int = 0,
    /** Количество заходов соревнования (лабиринт). */
    val runsCount: Int = 0,
    val refresh: RemoteRefreshState = RemoteRefreshState()
) : BaseState {

    /**
     * Регистрация на соревнование закрыта: наступил `registrationEnd` (в т.ч. досрочное завершение
     * организатором) либо статус уже дальше открытой регистрации. После этого участники не могут
     * ни зарегистрироваться, ни отменить регистрацию — стартовый протокол меняет только организатор.
     */
    val isRegistrationClosed: Boolean
        get() {
            val base = competition?.competition ?: return false
            val regEnd = base.registrationEnd
            return (regEnd != null && regEnd <= System.currentTimeMillis()) ||
                base.status in setOf(
                    CompetitionStatus.REGISTRATION_CLOSED,
                    CompetitionStatus.IN_PROGRESS,
                    CompetitionStatus.FINISHED,
                    CompetitionStatus.ARCHIVED
                )
        }
}
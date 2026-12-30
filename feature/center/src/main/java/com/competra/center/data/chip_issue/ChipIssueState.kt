package com.competra.center.data.chip_issue

import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionRun
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.ui.BaseState

/**
 * Состояние экрана «Выдача чипов» в режиме переиспользования чипов (docs/specs/chip-reuse.md, сценарий 1).
 *
 * @property rows Участники с состоянием выдачи в выбранном заходе.
 * @property runs Заходы лабиринта; пусто — без заходов.
 * @property selectedRunId Заход, в который выдаются чипы.
 * @property selectedParticipantId Участник выбран, ждём чип («Приложите чип»).
 * @property pendingChip Чип приложен без выбранного участника — «Кому выдать чип №N?».
 * @property reassign Чип уже у другого участника — подтверждение перепривязки.
 * @property lastIssued Подпись последней выдачи «Чип №17 → Иванов И.».
 * @property notClearedChip На приложенном чипе есть отметки — подсказка очистить его.
 */
data class ChipIssueState(
    val competitionTitle: String = "",
    val isLoading: Boolean = true,
    val rows: List<ChipIssueRow> = emptyList(),
    val groups: List<ParticipantGroup> = emptyList(),
    val runs: List<CompetitionRun> = emptyList(),
    val selectedRunId: String? = null,
    val query: String = "",
    val groupFilter: Long? = null,
    val selectedParticipantId: String? = null,
    val pendingChip: Long? = null,
    val reassign: ChipReassignRequest? = null,
    val lastIssued: String? = null,
    val notClearedChip: Long? = null,
    val notice: String? = null,
    val activeCount: Int = 0,
    val now: Long = System.currentTimeMillis(),
) : BaseState {

    /** Строки с учётом поиска (ФИО, номер) и фильтра группы. */
    val visibleRows: List<ChipIssueRow>
        get() {
            val q = query.trim().lowercase()
            return rows.filter { row ->
                (groupFilter == null || row.participant.groupId == groupFilter) &&
                    (q.isEmpty() || row.searchText.contains(q))
            }
        }
}

/**
 * Участник на экране выдачи.
 *
 * @property chipNumber Чип, который сейчас у участника в выбранном заходе; null — без чипа.
 * @property issuedAt Когда выдан чип.
 * @property hasResult Результат в выбранном заходе уже сохранён.
 */
data class ChipIssueRow(
    val participant: OrienteeringParticipant,
    val groupTitle: String,
    val chipNumber: Long? = null,
    val issuedAt: Long? = null,
    val hasResult: Boolean = false,
) {
    val searchText: String =
        "${participant.lastName} ${participant.firstName} ${participant.startNumber}".lowercase()
}

/** Чип [chipNumber] сейчас у [currentHolder] (выдан в [issuedAt]); выдать его [participantId]? */
data class ChipReassignRequest(
    val chipNumber: Long,
    val currentHolder: String,
    val issuedAt: Long,
    val participantId: String,
)

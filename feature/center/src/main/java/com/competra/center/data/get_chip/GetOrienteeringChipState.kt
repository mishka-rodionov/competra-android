package com.competra.center.data.get_chip

import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.ui.BaseState

/**
 * Состояние экрана выдачи чипов.
 *
 * @property participants Плоский список участников всех групп, отсортированный по номеру чипа
 * (порядок фиксируется при загрузке, чтобы карточки не прыгали во время ввода номера).
 * @property isLoading Флаг загрузки данных.
 * @property isSaving Флаг процесса сохранения данных.
 * @property savedParticipants Те же участники, какими они загружены из БД, — с ними сравниваются правки.
 * @property isLeaveConfirmShown Показано ли предупреждение о выходе без сохранения.
 */
data class GetOrienteeringChipState(
    val competitionTitle: String = "",
    val participants: List<OrienteeringParticipant> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val savedParticipants: List<OrienteeringParticipant> = emptyList(),
    val isLeaveConfirmShown: Boolean = false
) : BaseState {

    /** Есть ли правки, которые пропадут при выходе. Вернули прежнее значение — правки нет. */
    val hasUnsavedChanges: Boolean
        get() {
            val saved = savedParticipants.associateBy { it.id }
            return participants.any { current ->
                val before = saved[current.id] ?: return@any false
                before.chipNumber != current.chipNumber || before.isChipGiven != current.isChipGiven
            }
        }
}

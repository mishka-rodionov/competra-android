package com.competra.center.data.get_chip

import com.competra.ui.BaseAction

/**
 * Действия на экране выдачи чипов.
 */
sealed class GetOrienteeringChipAction : BaseAction {
    /**
     * Изменение номера чипа участника.
     * @param participantId ID участника.
     * @param chipNumber Новый номер чипа.
     */
    data class UpdateChipNumber(val participantId: String, val chipNumber: String) : GetOrienteeringChipAction()

    /**
     * Изменение состояния выдачи чипа (чекбокс).
     * @param participantId ID участника.
     * @param isGiven Флаг - выдан чип или нет.
     */
    data class ToggleChipGiven(val participantId: String, val isGiven: Boolean) : GetOrienteeringChipAction()

    /**
     * Сохранение измененных данных в локальную БД.
     */
    data object SaveChanges : GetOrienteeringChipAction()

    /** «Назад», когда есть несохранённые изменения: показать предупреждение. */
    data object BackPressedWithChanges : GetOrienteeringChipAction()

    /** Выйти, не сохраняя изменения. */
    data object LeaveWithoutSaving : GetOrienteeringChipAction()

    /** Закрыть предупреждение и остаться на экране. */
    data object DismissLeaveConfirm : GetOrienteeringChipAction()
}

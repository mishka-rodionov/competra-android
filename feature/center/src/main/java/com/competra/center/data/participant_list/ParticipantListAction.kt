package com.competra.center.data.participant_list

import com.competra.center.data.draw.LateEntryPlacement
import com.competra.domain.models.orienteering.KnownParticipant
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.ui.BaseAction

/**
 * Действия на экране списка участников.
 */
sealed class ParticipantListAction : BaseAction {

    /**
     * Показать диалог создания нового участника.
     * @param group Индекс группы в списке.
     */
    data class ShowCreateParticipantDialog(val group: Int): ParticipantListAction()
    
    /**
     * Показать диалог редактирования участника.
     * @param group Индекс группы в списке.
     * @param participant Участник для редактирования.
     */
    data class ShowEditParticipantDialog(
        val group: Int,
        val participant: OrienteeringParticipant
    ): ParticipantListAction()
    
    /**
     * Скрыть диалог.
     */
    data object HideCreateParticipantDialog: ParticipantListAction()

    /**
     * Создать нового участника.
     */
    data class CreateNewParticipant(
        val group: Int,
        val firstName: String,
        val secondName: String,
        /** Подпись команды для протокола; пусто — без команды. */
        val commandName: String = "",
        /** Куда поставить участника, если жеребьёвка уже проведена (дозаявка). */
        val placement: LateEntryPlacement = LateEntryPlacement.FREE_SLOT,
        /** Стартовое время для [LateEntryPlacement.MANUAL]. */
        val manualStartTime: Long? = null,
        /** Участник выбран из подсказок по прошлым соревнованиям (для аналитики). */
        val fromHistory: Boolean = false,
        /** Участник вне конкурса (ВК): без места, вне командного зачёта и рейтинга. */
        val isOutOfCompetition: Boolean = false
    ) : ParticipantListAction()

    /**
     * Добавить в группу сразу несколько людей из прошлых соревнований организатора.
     * @param group Индекс группы в списке.
     * @param participants Выбранные люди; команда берётся из их последнего участия.
     * @param placement Куда ставить, если жеребьёвка уже проведена ([LateEntryPlacement.MANUAL] не поддерживается).
     */
    data class AddParticipantsFromHistory(
        val group: Int,
        val participants: List<KnownParticipant>,
        val placement: LateEntryPlacement = LateEntryPlacement.FREE_SLOT
    ) : ParticipantListAction()

    /**
     * Обновить данные существующего участника.
     */
    data class UpdateParticipant(val participant: OrienteeringParticipant) : ParticipantListAction()

    /**
     * Показать диалог подтверждения удаления участника.
     * @param participant Участник для удаления.
     */
    data class ShowDeleteParticipantDialog(val participant: OrienteeringParticipant) : ParticipantListAction()

    /**
     * Скрыть диалог подтверждения удаления.
     */
    data object HideDeleteParticipantDialog : ParticipantListAction()

    /**
     * Удалить участника и пересчитать список группы.
     * @param participant Участник для удаления.
     */
    data class DeleteParticipant(val participant: OrienteeringParticipant) : ParticipantListAction()

    /**
     * Поставить или снять участнику статус «Не стартовал» (DNS). Используется после старта
     * соревнования вместо удаления.
     * @param participant Участник.
     * @param isDns true — отметить «Не стартовал», false — снять отметку.
     */
    data class SetParticipantDns(val participant: OrienteeringParticipant, val isDns: Boolean) : ParticipantListAction()

    /**
     * Скрыть сообщение об ошибке.
     */
    data object DismissError : ParticipantListAction()

    /**
     * Сгенерировать тестовых участников для каждой пустой группы (только debug-сборка,
     * только тестовое соревнование).
     */
    data object GenerateTestParticipants : ParticipantListAction()

    /** Открыть диалог «Привязать к аккаунту» для вручную внесённого участника. */
    data class ShowLinkToAccount(val participant: OrienteeringParticipant) : ParticipantListAction()
    data object HideLinkToAccount : ParticipantListAction()
    data class LinkQueryChange(val query: String) : ParticipantListAction()
    data object SearchLinkCandidates : ParticipantListAction()
    data class SelectLinkCandidate(val userId: String) : ParticipantListAction()
    data object ConfirmLinkToAccount : ParticipantListAction()

}

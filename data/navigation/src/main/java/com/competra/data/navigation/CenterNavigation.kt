package com.competra.data.navigation

import androidx.navigation.NavOptionsBuilder
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Навигация для раздела "Центр соревнований".
 * Содержит маршруты для управления событиями, создания соревнований и работы с участниками.
 */
@Serializable
sealed class CenterNavigation: BaseNavigation {

    @Transient
    @Contextual
    override var navOptionsBuilder: (NavOptionsBuilder.() -> Unit)? = null

    @Serializable
    data object CenterBaseRoute: CenterNavigation()
    @Serializable
    data object CenterRoute: CenterNavigation()
    @Serializable
    data object KindOfSportRoute: CenterNavigation()
    
    // Новые маршруты для пошагового создания соревнования
    @Serializable
    data class CommonCompetitionFieldRoute(val competitionId: String? = null): CenterNavigation()
    @Serializable
    data class RegistrationCompetitionFieldRoute(val competitionId: String): CenterNavigation()
    @Serializable
    data class OrganizatorCompetitionFieldRoute(val competitionId: String): CenterNavigation()
    @Serializable
    data class CreateDistanceRoute(val competitionId: String): CenterNavigation()
    @Serializable
    data class CreateParticipantGroupRoute(val competitionId: String): CenterNavigation()

    @Serializable
    data object OrienteeringEventControlRoute: CenterNavigation()
    @Serializable
    data object OrientReadCardRoute: CenterNavigation()
    @Serializable
    data object ParticipantList: CenterNavigation()
    @Serializable
    data object DrawParticipants: CenterNavigation()
    @Serializable
    data object StartGridRoute: CenterNavigation()
    @Serializable
    data object ParticipantResults: CenterNavigation()
    @Serializable
    data class GetOrienteeringChipRoute(val competitionId: String): CenterNavigation()

    /** Выдача чипов на старте в режиме переиспользования чипов (docs/specs/chip-reuse.md). */
    @Serializable
    data class ChipIssueRoute(val competitionId: String): CenterNavigation()

    /** «Выданные чипы» — активные привязки чипов (переиспользование чипов). */
    @Serializable
    data class IssuedChipsRoute(val competitionId: String): CenterNavigation()

    /**
     * Заходы лабиринта и сетка «группа × заход → дистанция» (docs/specs/labyrinth.md).
     *
     * @param fromWizard шаг мастера создания (после групп): «Далее» завершает создание соревнования.
     */
    @Serializable
    data class CompetitionRunsRoute(val competitionId: String, val fromWizard: Boolean = false): CenterNavigation()

    /**
     * «Станции и чипы» — работа с оборудованием Sportiduino вне соревнования: чтение/проверка,
     * очистка и запись чипов, настройка станций мастер-картами, всё на одном экране с вкладками.
     */
    @Serializable
    data object StationToolsRoute : CenterNavigation()

    /** Сплиты участника; [runId] — заход, из которого они открыты (null — соревнование без заходов). */
    @Serializable
    data class ParticipantSplitsRoute(
        val participantId: String,
        val competitionId: String,
        val runId: String? = null
    ) : CenterNavigation()

    /** Таблица сплитов группы; [runId] — заход (null — соревнование без заходов). */
    @Serializable
    data class GroupSplitsTableRoute(
        val groupId: Long,
        val competitionId: String,
        val runId: String? = null
    ) : CenterNavigation()

    /** График отставания группы; [runId] — заход (null — соревнование без заходов). */
    @Serializable
    data class GroupRaceGraphRoute(
        val groupId: Long,
        val competitionId: String,
        val runId: String? = null
    ) : CenterNavigation()

    /** График баллов группы; [runId] — заход (null — соревнование без заходов). */
    @Serializable
    data class GroupScoreGraphRoute(
        val groupId: Long,
        val competitionId: String,
        val runId: String? = null
    ) : CenterNavigation()

    @Serializable
    data class MapPickerRoute(val initLatE6: Long = 0L, val initLonE6: Long = 0L): CenterNavigation()
}

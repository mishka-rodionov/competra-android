package com.competra.domain.models.orienteering

import com.competra.domain.models.ParticipantGroup

/**
 * Протокол одной группы для таблицы сплитов и графиков. В соревновании с заходами — протокол группы
 * в одном заходе: результаты и дистанция этого захода.
 *
 * @property results Группа, её участники и их результаты.
 * @property distance Дистанция группы (в заходе — из сетки заходов); null — не назначена.
 * @property run Заход; null — соревнование без заходов.
 */
data class GroupProtocol(
    val results: GroupWithParticipantsAndResults,
    val distance: Distance?,
    val run: CompetitionRun? = null
) {
    /** Название для шапки экрана: «М21», в заходе — «М21 · Заход 1». */
    val title: String get() = listOfNotNull(results.group.title, run?.title).joinToString(" · ")
}

/**
 * Данные соревнования с сервера (публичные экраны), из которых собирается протокол группы. У таких
 * моделей локальные id не заполнены: группа ищется по [ParticipantGroup.remoteId], дистанция — по
 * [Distance.remoteId].
 *
 * @property runs Заходы с сеткой; пусто — соревнование без заходов.
 * @property distances Дистанции; можно не передавать, если дистанция группы не нужна.
 */
data class RemoteProtocolData(
    val groups: List<ParticipantGroup>,
    val participants: List<OrienteeringParticipant>,
    val results: List<OrienteeringResult>,
    val runs: CompetitionRuns = CompetitionRuns(),
    val distances: List<Distance> = emptyList()
) {
    /**
     * Протокол группы [groupId] (серверный id); [runId] — заход, null — соревнование без заходов.
     * Возвращает null, если группы нет или она не бежит этот заход.
     */
    fun groupProtocol(groupId: Long, runId: String?): GroupProtocol? {
        val group = groups.firstOrNull { it.remoteId == groupId }
        val distanceId = if (runId == null) group?.distanceId else runs.distanceIdFor(runId, groupId)
        if (group == null || distanceId == null) return null

        val resultsByParticipant = results
            .filter { runId == null || (it.runId == runId && !it.isDeleted) }
            .associateBy { it.participantId }
        return GroupProtocol(
            results = GroupWithParticipantsAndResults(
                group = group.copy(distanceId = distanceId),
                participants = participants.filter { it.groupId == groupId }
                    .map { ParticipantWithResult(participant = it, result = resultsByParticipant[it.id]) }
            ),
            distance = distances.firstOrNull { it.remoteId != null && it.remoteId == distanceId },
            run = runs.run(runId)
        )
    }
}

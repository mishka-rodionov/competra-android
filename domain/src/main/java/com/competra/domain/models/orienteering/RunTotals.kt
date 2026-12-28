package com.competra.domain.models.orienteering

import com.competra.domain.models.ResultStatus

/**
 * Итог участника по зачётным заходам группы (docs/specs/labyrinth.md, «Итог»).
 *
 * @property status FINISHED — все зачётные заходы финишированы; иначе «худший» статус ([aggregateRunStatus]).
 * @property totalSeconds Сумма (время + штраф) финишированных зачётных заходов; null — ни одного.
 * @property rank Место; только у FINISHED и не вне конкурса.
 * @property finishedRuns Сколько зачётных заходов финишировано.
 */
data class RunTotal(
    val participantId: String,
    val status: ResultStatus,
    val totalSeconds: Long?,
    val rank: Int?,
    val finishedRuns: Int
)

/**
 * Итог соревнования с заходами для участников одной группы:
 *
 * ```
 * итог = Σ (totalTime + penaltyTime) по зачётным заходам
 * ```
 *
 * - Место — только у тех, кто во всех зачётных заходах FINISHED, и не вне конкурса.
 * - Равные суммы делят место ([competitionRanks]: 1, 1, 3).
 * - Порядок: с местом (по месту), затем остальные — по числу финишированных заходов и сумме.
 *
 * Порт серверной `computeRunTotals` (eSport, `domain/orienteering/RunStandings.kt`) и веба
 * (`src/lib/runTotals.ts`): меняешь здесь, поменяй и там.
 *
 * @param countedRunIds зачётные заходы, в которых бежит группа ([CompetitionRuns.countedRunIdsOfGroup]).
 * @param participantIds участники группы (без результатов тоже — им DNS).
 * @param results результаты группы; без [OrienteeringResult.runId] и незачётных заходов игнорируются.
 * @param outOfCompetitionIds участники вне конкурса.
 */
fun computeRunTotals(
    countedRunIds: List<String>,
    participantIds: List<String>,
    results: List<OrienteeringResult>,
    outOfCompetitionIds: Set<String> = emptySet()
): List<RunTotal> {
    val counted = countedRunIds.toSet()
    val byParticipant = results.filter { it.runId in counted && !it.isDeleted }.groupBy { it.participantId }
    val all = (participantIds + byParticipant.keys).distinct()

    val raw = all.map { participantId ->
        val own = byParticipant[participantId].orEmpty().associateBy { it.runId }
        val finished = own.values.filter { it.status == ResultStatus.FINISHED && it.totalTime != null }
        RunTotal(
            participantId = participantId,
            status = if (countedRunIds.isEmpty()) ResultStatus.DNS else aggregateRunStatus(
                countedRunIds.map { own[it]?.status }
            ),
            totalSeconds = finished.takeIf { it.isNotEmpty() }?.sumOf { it.totalTime!! + it.penaltyTime },
            rank = null,
            finishedRuns = finished.size
        )
    }
    val (rankable, others) = raw.partition {
        it.status == ResultStatus.FINISHED && it.totalSeconds != null && it.participantId !in outOfCompetitionIds
    }
    val sorted = rankable.sortedBy { it.totalSeconds }
    val ranks = competitionRanks(sorted.map { it.totalSeconds })
    val rest = others.sortedWith(
        compareByDescending<RunTotal> { it.status == ResultStatus.FINISHED }
            .thenByDescending { it.finishedRuns }
            .thenBy(nullsLast()) { it.totalSeconds }
    )
    return sorted.mapIndexed { index, total -> total.copy(rank = ranks[index]) } + rest
}

/**
 * «Худший» статус по зачётным заходам (null — результата нет): все FINISHED → FINISHED; есть DSQ →
 * DSQ; есть OVERTIME → OVERTIME; ни один заход не начат (нет результата, DNS, REGISTERED) → DNS;
 * иначе → DNF.
 */
fun aggregateRunStatus(statuses: List<ResultStatus?>): ResultStatus = when {
    statuses.isNotEmpty() && statuses.all { it == ResultStatus.FINISHED } -> ResultStatus.FINISHED
    statuses.any { it == ResultStatus.DSQ } -> ResultStatus.DSQ
    statuses.any { it == ResultStatus.OVERTIME } -> ResultStatus.OVERTIME
    statuses.all { it == null || it == ResultStatus.DNS || it == ResultStatus.REGISTERED } -> ResultStatus.DNS
    else -> ResultStatus.DNF
}

/**
 * Протокол группы для одного захода: у каждого участника — его результат в [runId] (или null).
 * Дистанция группы в заходе берётся из сетки ([CompetitionRuns.distanceIdFor]).
 *
 * @param results все результаты соревнования.
 */
fun GroupWithParticipantsAndResults.forRun(
    runId: String,
    runs: CompetitionRuns,
    results: List<OrienteeringResult>
): GroupWithParticipantsAndResults {
    val runResults = results.filter { it.runId == runId && !it.isDeleted }.associateBy { it.participantId }
    return copy(
        group = group.copy(distanceId = runs.distanceIdFor(runId, group.groupId) ?: NO_DISTANCE_ID),
        participants = participants.map { it.copy(result = runResults[it.participant.id]) }
    )
}

/**
 * Результаты по заходам и итог из локальных данных — тот же вид, что отдаёт сервер
 * (`GET competitions/{id}/standings`), чтобы экраны Центра и деталей события рисовали одно и то же.
 *
 * @param groups группы с участниками (результаты в них не используются).
 * @param results все результаты соревнования (с [OrienteeringResult.runId]).
 */
fun buildRunStandings(
    runs: CompetitionRuns,
    groups: List<GroupWithParticipantsAndResults>,
    results: List<OrienteeringResult>
): RunStandings {
    val live = results.filter { !it.isDeleted && it.runId != null }
    val byParticipant = live.groupBy { it.participantId }
    val standings = groups.map { group ->
        val groupId = group.group.groupId
        val groupRuns = runs.runsOfGroup(groupId)
        val participants = group.participants.map { it.participant }.filterNot { it.isDeleted }
        val totals = computeRunTotals(
            countedRunIds = runs.countedRunIdsOfGroup(groupId),
            participantIds = participants.map { it.id },
            results = participants.flatMap { byParticipant[it.id].orEmpty() },
            outOfCompetitionIds = participants.filter { it.isOutOfCompetition }.map { it.id }.toSet()
        )
        val byId = participants.associateBy { it.id }
        GroupRunStanding(
            groupId = groupId,
            title = group.group.title,
            runIds = groupRuns.map { it.id },
            rows = totals.mapNotNull { total ->
                val participant = byId[total.participantId] ?: return@mapNotNull null
                val own = byParticipant[participant.id].orEmpty().associateBy { it.runId }
                RunStandingRow(
                    participantId = participant.id,
                    firstName = participant.firstName,
                    lastName = participant.lastName,
                    commandName = participant.commandName,
                    isOutOfCompetition = participant.isOutOfCompetition,
                    status = total.status,
                    totalSeconds = total.totalSeconds,
                    rank = total.rank,
                    runs = groupRuns.map { run ->
                        val result = own[run.id]
                        RunStandingCell(
                            runId = run.id,
                            status = result?.status,
                            totalTime = result?.totalTime,
                            penaltyTime = result?.penaltyTime ?: 0L,
                            rank = result?.rank
                        )
                    }
                )
            }
        )
    }
    return RunStandings(runs = runs.ordered, groups = standings)
}

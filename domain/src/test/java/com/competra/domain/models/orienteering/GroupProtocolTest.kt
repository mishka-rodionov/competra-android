package com.competra.domain.models.orienteering

import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.ResultStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Протокол группы для таблицы сплитов и графиков: в лабиринте — результаты и дистанция захода. */
class GroupProtocolTest {

    private val groups = listOf(group(1, "М21", distanceId = 10), group(2, "Ж21", distanceId = 10))
    private val distances = listOf(distance(10), distance(11))
    private val participants = listOf(participant("a", 1), participant("b", 1), participant("c", 2))
    private val runs = CompetitionRuns(
        runs = listOf(CompetitionRun("r1", "c", 1, "Заход 1"), CompetitionRun("r2", "c", 2, "Заход 2")),
        grid = listOf(RunGroupDistance("r1", 1, 10), RunGroupDistance("r2", 1, 11), RunGroupDistance("r1", 2, 10))
    )
    private val runResults = listOf(
        result("a", "r1", 60),
        result("a", "r2", 50),
        result("b", "r1", 70),
        result("b", "r2", 40).copy(isDeleted = true)
    )

    private fun protocol(groupId: Long, runId: String?, results: List<OrienteeringResult> = runResults) =
        RemoteProtocolData(groups, participants, results, runs, distances).groupProtocol(groupId, runId)

    private fun GroupProtocol.times() = results.participants.associate { it.participant.id to it.result?.totalTime }

    @Test
    fun `заход берёт свои результаты, дистанцию и название`() {
        val first = protocol(1, "r1")!!
        assertEquals(mapOf("a" to 60L, "b" to 70L), first.times())
        assertEquals(10L, first.distance?.remoteId)
        assertEquals("М21 · Заход 1", first.title)

        val second = protocol(1, "r2")!!
        // Удалённый результат захода не показывается.
        assertEquals(mapOf("a" to 50L, "b" to null), second.times())
        assertEquals(11L, second.distance?.remoteId)
        assertEquals(11L, second.results.group.distanceId)
    }

    @Test
    fun `группа не бежит заход или группы нет`() {
        assertNull(protocol(2, "r2"))
        assertNull(protocol(1, "нет такого"))
        assertNull(protocol(99, null))
    }

    @Test
    fun `без заходов всё как раньше`() {
        val protocol = protocol(1, null, results = listOf(result("a", null, 60)))!!
        assertEquals(mapOf("a" to 60L, "b" to null), protocol.times())
        assertEquals(10L, protocol.distance?.remoteId)
        assertEquals("М21", protocol.title)
    }

    private fun group(id: Long, title: String, distanceId: Long) = ParticipantGroup(
        groupId = 0,
        competitionId = "c",
        title = title,
        gender = null,
        distanceId = distanceId,
        remoteId = id
    )

    private fun distance(id: Long) = Distance(
        remoteId = id,
        competitionId = "c",
        lengthMeters = 100,
        climbMeters = 0,
        controlsCount = 0,
        controlPoints = emptyList()
    )

    private fun participant(id: String, groupId: Long) = OrienteeringParticipant(
        id = id, userId = "", firstName = "Имя", lastName = "Фамилия", groupId = groupId, groupName = "",
        competitionId = "c", commandName = "", startNumber = "1", startTime = 0, chipNumber = "", comment = "",
        isChipGiven = false
    )

    private fun result(participant: String, run: String?, time: Long) = OrienteeringResult(
        competitionId = "c",
        groupId = 1,
        participantId = participant,
        runId = run,
        status = ResultStatus.FINISHED,
        totalTime = time
    )
}

package com.competra.domain.models.orienteering

import com.competra.domain.models.ResultStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Те же случаи, что у серверного `RunStandingsTest` (eSport). */
class RunTotalsTest {

    private fun result(participant: String, run: String, status: ResultStatus, time: Long?, penalty: Long = 0) =
        OrienteeringResult(
            competitionId = "c",
            groupId = 1,
            participantId = participant,
            runId = run,
            status = status,
            totalTime = time,
            penaltyTime = penalty
        )

    @Test
    fun `sum of time and penalty over counted runs, equal sums share a place`() {
        val totals = computeRunTotals(
            countedRunIds = listOf("r1", "r2"),
            participantIds = listOf("a", "b", "c"),
            results = listOf(
                result("a", "r1", ResultStatus.FINISHED, 60, 30),
                result("a", "r2", ResultStatus.FINISHED, 50),
                result("b", "r1", ResultStatus.FINISHED, 70),
                result("b", "r2", ResultStatus.FINISHED, 70),
                result("c", "r1", ResultStatus.FINISHED, 100),
                result("c", "r2", ResultStatus.FINISHED, 100),
            )
        )
        assertEquals(listOf("a", "b", "c"), totals.map { it.participantId })
        assertEquals(listOf(140L, 140L, 200L), totals.map { it.totalSeconds })
        assertEquals(listOf(1, 1, 3), totals.map { it.rank })
    }

    @Test
    fun `not counted run is ignored`() {
        val totals = computeRunTotals(
            countedRunIds = listOf("r2"),
            participantIds = listOf("a"),
            results = listOf(
                result("a", "r1", ResultStatus.DSQ, null),
                result("a", "r2", ResultStatus.FINISHED, 50),
            )
        )
        assertEquals(ResultStatus.FINISHED, totals.single().status)
        assertEquals(50L, totals.single().totalSeconds)
        assertEquals(1, totals.single().rank)
    }

    @Test
    fun `missing run means no place and worst status`() {
        val totals = computeRunTotals(
            countedRunIds = listOf("r1", "r2"),
            participantIds = listOf("a", "b", "c", "d"),
            results = listOf(
                result("a", "r1", ResultStatus.FINISHED, 60),
                result("b", "r1", ResultStatus.FINISHED, 60),
                result("b", "r2", ResultStatus.DSQ, null),
                result("c", "r1", ResultStatus.FINISHED, 60),
                result("c", "r2", ResultStatus.FINISHED, 60),
            )
        )
        val byId = totals.associateBy { it.participantId }
        assertEquals(ResultStatus.DNF, byId.getValue("a").status)
        assertEquals(ResultStatus.DSQ, byId.getValue("b").status)
        assertEquals(ResultStatus.DNS, byId.getValue("d").status)
        assertEquals(1, byId.getValue("c").rank)
        assertNull(byId.getValue("a").rank)
        assertEquals(60L, byId.getValue("a").totalSeconds)
        assertNull(byId.getValue("d").totalSeconds)
        assertEquals("c", totals.first().participantId)
    }

    @Test
    fun `out of competition has no place and does not take one`() {
        val totals = computeRunTotals(
            countedRunIds = listOf("r1"),
            participantIds = listOf("a", "b"),
            results = listOf(
                result("a", "r1", ResultStatus.FINISHED, 40),
                result("b", "r1", ResultStatus.FINISHED, 60),
            ),
            outOfCompetitionIds = setOf("a")
        )
        val byId = totals.associateBy { it.participantId }
        assertNull(byId.getValue("a").rank)
        assertEquals(1, byId.getValue("b").rank)
    }

    @Test
    fun `aggregate status order`() {
        assertEquals(ResultStatus.FINISHED, aggregateRunStatus(listOf(ResultStatus.FINISHED, ResultStatus.FINISHED)))
        assertEquals(ResultStatus.DSQ, aggregateRunStatus(listOf(ResultStatus.OVERTIME, ResultStatus.DSQ)))
        assertEquals(ResultStatus.OVERTIME, aggregateRunStatus(listOf(ResultStatus.OVERTIME, null)))
        assertEquals(ResultStatus.DNS, aggregateRunStatus(listOf(null, ResultStatus.DNS, ResultStatus.REGISTERED)))
        assertEquals(ResultStatus.DNF, aggregateRunStatus(listOf(ResultStatus.FINISHED, null)))
    }

    @Test
    fun `no counted runs gives DNS without place`() {
        val totals = computeRunTotals(emptyList(), listOf("a"), emptyList())
        assertEquals(ResultStatus.DNS, totals.single().status)
        assertNull(totals.single().rank)
    }

    @Test
    fun `next run is the first run of the group without result`() {
        val runs = CompetitionRuns(
            runs = listOf(
                CompetitionRun("r2", "c", 2, "Заход 2"),
                CompetitionRun("r1", "c", 1, "Заход 1"),
                CompetitionRun("r3", "c", 3, "Заход 3"),
            ),
            grid = listOf(
                RunGroupDistance("r1", 1, 10),
                RunGroupDistance("r2", 1, 11),
                RunGroupDistance("r3", 2, 12),
            )
        )
        assertEquals("r1", runs.nextRunFor(1, emptySet())?.id)
        assertEquals("r2", runs.nextRunFor(1, setOf("r1"))?.id)
        assertEquals("r2", runs.nextRunFor(1, setOf("r1", "r2"))?.id)
        assertEquals(listOf("r1", "r2"), runs.countedRunIdsOfGroup(1))
        assertEquals(11L, runs.distanceIdFor("r2", 1))
        assertNull(runs.distanceIdFor("r3", 1))
    }
}

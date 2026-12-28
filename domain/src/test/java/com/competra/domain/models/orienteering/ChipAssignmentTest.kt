package com.competra.domain.models.orienteering

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChipAssignmentTest {

    private val previous = listOf(
        SplitTime(240, 1_000),
        SplitTime(31, 1_050),
        SplitTime(240, 1_100),
        SplitTime(32, 1_200),
        SplitTime(245, 1_300)
    )

    @Test
    fun `cleared chip keeps all punches`() {
        val chip = listOf(SplitTime(240, 5_000), SplitTime(31, 5_100), SplitTime(245, 5_200))
        val punches = punchesForAssignment(chip, previous)
        assertEquals(chip, punches.splits)
        assertFalse(punches.notCleared)
        assertFalse(punches.isReread)
    }

    @Test
    fun `not cleared chip drops punches of previous participant`() {
        val chip = previous + listOf(SplitTime(240, 5_000), SplitTime(33, 5_100), SplitTime(245, 5_200))
        val punches = punchesForAssignment(chip, previous)
        assertEquals(listOf(SplitTime(240, 5_000), SplitTime(33, 5_100), SplitTime(245, 5_200)), punches.splits)
        assertTrue(punches.notCleared)
        assertFalse(punches.isReread)
    }

    @Test
    fun `double start punch of previous participant is dropped up to the last matching punch`() {
        // Предыдущий участник дважды отметил старт (240 @1000 и 240 @1100): отбрасываем по последнюю его отметку.
        val chip = listOf(
            SplitTime(240, 1_000),
            SplitTime(240, 1_100),
            SplitTime(32, 1_200),
            SplitTime(245, 1_300),
            SplitTime(240, 6_000)
        )
        val punches = punchesForAssignment(chip, previous)
        assertEquals(listOf(SplitTime(240, 6_000)), punches.splits)
        assertTrue(punches.notCleared)
    }

    @Test
    fun `empty remainder means reread`() {
        val punches = punchesForAssignment(previous, previous)
        assertTrue(punches.splits.isEmpty())
        assertTrue(punches.isReread)
    }

    @Test
    fun `no previous result keeps everything`() {
        val punches = punchesForAssignment(previous, emptyList())
        assertEquals(previous, punches.splits)
        assertFalse(punches.notCleared)
    }

    @Test
    fun `active assignment lookups`() {
        val list = listOf(
            ChipAssignment(
                "1",
                "c",
                17,
                "a",
                "r1",
                issuedAt = 100,
                releasedAt = 200,
                releaseReason = ChipReleaseReason.READ
            ),
            ChipAssignment("2", "c", 17, "b", "r1", issuedAt = 300),
            ChipAssignment("3", "c", 18, "a", "r2", issuedAt = 400),
        )
        assertEquals("2", list.activeForChip(17)?.id)
        assertEquals("3", list.activeForParticipant("a", "r2")?.id)
        assertNull(list.activeForParticipant("a", "r1"))
    }

    @Test
    fun `issuing a chip held by another participant reassigns it and frees the participant's previous chip`() {
        val list = listOf(
            ChipAssignment("1", "c", 17, "a", "r1", issuedAt = 100),
            ChipAssignment("2", "c", 18, "b", "r1", issuedAt = 200),
        )
        val issue = list.issueChip("3", "c", 17, "b", "r1", now = 300, where = ChipIssuedWhere.START)
        assertTrue(issue.reassigned)
        val byId = issue.changes.associateBy { it.id }
        assertEquals(ChipReleaseReason.REASSIGNED, byId.getValue("1").releaseReason)
        assertEquals(300L, byId.getValue("1").releasedAt)
        assertEquals(ChipReleaseReason.MANUAL, byId.getValue("2").releaseReason)
        assertEquals("b", byId.getValue("3").participantId)
        assertNull(byId.getValue("3").releasedAt)
    }

    @Test
    fun `issuing a free chip only creates an assignment`() {
        val issue = emptyList<ChipAssignment>().issueChip(
            "1",
            "c",
            5,
            "a",
            null,
            now = 10,
            where = ChipIssuedWhere.START
        )
        assertFalse(issue.reassigned)
        assertEquals(listOf("1"), issue.changes.map { it.id })
    }
}

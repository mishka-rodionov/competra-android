package com.competra.domain.models.orienteering

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MispunchTest {

    private fun punches(vararg cps: Int) = cps.mapIndexed { i, cp -> SplitTime(cp, 1_000L + i * 10) }

    @Test
    fun `all control points in order - no mispunches`() {
        val check = forwardMispunches(listOf(31, 32, 33, 240), punches(31, 32, 33, 240), finishNumber = 240)
        assertEquals(0, check.mispunches)
        assertTrue(check.hasFinish)
        assertEquals(4, check.validSplits.size)
    }

    @Test
    fun `missed and wrong order control points are mispunches, extra punches are not`() {
        // 32 пропущен, 34 — чужой лишний, 31 повторно — не ошибка.
        val check = forwardMispunches(listOf(31, 32, 33, 240), punches(31, 31, 34, 33, 240), finishNumber = 240)
        assertEquals(listOf(32), check.missedControlPoints)
        assertTrue(check.hasFinish)
    }

    @Test
    fun `wrong order counts the skipped control point`() {
        // 33 взят до 32: после 32 ищем 33 — его больше нет.
        val check = forwardMispunches(listOf(31, 32, 33, 240), punches(31, 33, 32, 240), finishNumber = 240)
        assertEquals(listOf(33), check.missedControlPoints)
    }

    @Test
    fun `missing finish is reported separately`() {
        val check = forwardMispunches(listOf(31, 240), punches(31), finishNumber = 240)
        assertFalse(check.hasFinish)
        assertEquals(0, check.mispunches)
    }

    @Test
    fun `penalty and summary`() {
        assertEquals(60L, mispunchPenaltySeconds(2, 30))
        assertEquals(0L, mispunchPenaltySeconds(2, null))
        assertEquals("Ошибок: 2, штраф +1:00", mispunchSummary(2, 60))
    }
}

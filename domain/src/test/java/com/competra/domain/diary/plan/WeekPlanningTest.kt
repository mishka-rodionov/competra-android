package com.competra.domain.diary.plan

import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.SkipReason
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Копирование недели и шаблоны (этап 3д): клиентские операции над плановыми. */
class WeekPlanningTest {

    private val monday = LocalDate.parse("2026-11-30")

    private fun plan(id: Long, day: Long, minutes: Int?, competition: String? = null, skip: SkipReason? = null) = PlannedSession(
        id = id,
        remoteId = id + 100,
        plannedDate = monday.plusDays(day),
        sportType = SportType.RUNNING,
        workoutType = if (competition != null) WorkoutType.RACE else WorkoutType.EASY,
        targetDurationSeconds = minutes?.times(60),
        sourceCompetitionId = competition,
        skipReason = skip,
        isSynced = true
    )

    @Test
    fun `copy shifts by whole weeks without races, skips and server ids`() {
        val sessions =
            listOf(
                plan(1, 1, 60, skip = SkipReason.ILLNESS),
                plan(2, 3, 45),
                plan(3, 6, null, competition = "c-1"),
                plan(4, 8, 30)
            )
        val change = copyWeek(sessions, monday, monday.plusWeeks(1), WeekCopyMode.REPLACE, linkedPlanIds = setOf(5))
        assertEquals(listOf("2026-12-08", "2026-12-10"), change.toCreate.map { it.plannedDate.toString() })
        assertTrue(
            change.toCreate.all { it.id == 0L && it.remoteId == null && it.skipReason == null && it.sourceCompetitionId == null && !it.isSynced }
        )
        assertEquals(listOf(4L), change.toDelete.map { it.id })
        assertTrue(copyWeek(sessions, monday, monday.plusWeeks(1), WeekCopyMode.APPEND).toDelete.isEmpty())
    }

    @Test
    fun `template keeps days of week and scales to the block target rounding to 5 minutes`() {
        val template =
            templateFromWeek(
                "Базовая",
                listOf(plan(1, 0, 60), plan(2, 2, 45), plan(3, 5, 90), plan(4, 6, null, competition = "c")),
                monday
            )
        assertEquals(listOf(1, 3, 6), template.sessions.map { it.dayOfWeek })
        assertEquals(195 * 60L, template.volumeSeconds())
        // Цель 6 ч при шаблоне 3 ч 15 мин: × 1,846 → 110, 85, 165 мин (до 5 минут).
        val scale = scaleFor(template, 6 * 3600)
        val sessions = sessionsFromTemplate(template, monday.plusWeeks(2), scale)
        assertEquals(listOf("2026-12-14", "2026-12-16", "2026-12-19"), sessions.map { it.plannedDate.toString() })
        assertEquals(listOf(110 * 60, 85 * 60, 165 * 60), sessions.map { it.targetDurationSeconds })
        assertEquals(1.0, scaleFor(template, null), 0.0)
        assertNull(scaledDuration(null, 2.0))
        assertEquals(300, scaledDuration(60, 0.5))
    }

    @Test
    fun `week progress shows skipped sessions by reason`() {
        val sessions = listOf(plan(1, 0, 60, skip = SkipReason.ILLNESS), plan(2, 1, 60))
        val progress =
            planProgress(
                sessions,
                emptyList(),
                com.competra.domain.diary.stats.LocalDateRange(monday, monday.plusDays(6)),
                java.time.ZoneId.of("UTC")
            )
        assertEquals(mapOf(SkipReason.ILLNESS to 1), progress.skippedByReason)
    }
}

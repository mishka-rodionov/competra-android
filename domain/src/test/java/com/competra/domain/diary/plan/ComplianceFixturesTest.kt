package com.competra.domain.diary.plan

import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.SkipReason
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * Общие с web примеры цвета выполнения плана (`src/test/resources/diary/compliance-fixtures.json`; копия —
 * `competra-web-ts/scripts/diary-compliance-fixtures.json`, проверка — `pnpm check:diary-compliance`). Ожидаемые
 * значения посчитаны вручную, обе платформы сверяются с ними одинаково.
 */
class ComplianceFixturesTest {

    private val fixtures: Fixtures = Gson().fromJson(
        javaClass.classLoader!!.getResource("diary/compliance-fixtures.json")!!.readText(),
        Fixtures::class.java
    )

    @Test
    fun `thresholds match the fixtures`() {
        val t = fixtures.thresholds
        assertEquals(t.greenMin, PlanComplianceDefaults.GREEN_MIN_PERCENT)
        assertEquals(t.greenMax, PlanComplianceDefaults.GREEN_MAX_PERCENT)
        assertEquals(t.yellowMin, PlanComplianceDefaults.YELLOW_MIN_PERCENT)
        assertEquals(t.yellowMax, PlanComplianceDefaults.YELLOW_MAX_PERCENT)
    }

    @Test
    fun `planned session compliance`() {
        assertTrue(fixtures.sessions.isNotEmpty())
        fixtures.sessions.forEach { c ->
            val s = c.session
            val session = PlannedSession(
                id = 1,
                plannedDate = LocalDate.parse(s.plannedDate),
                sportType = SportType.RUNNING,
                workoutType = WorkoutType.valueOf(s.workoutType),
                targetDurationSeconds = s.targetDurationSeconds,
                targetDistanceMeters = s.targetDistanceMeters,
                skipReason = SkipReason.fromName(s.skipReason)
            )
            val linked = c.linked?.let {
                Workout(
                    sportType = SportType.RUNNING,
                    status = WorkoutStatus.valueOf(it.status),
                    isDeleted = it.isDeleted,
                    durationSeconds = it.durationSeconds,
                    distanceMeters = it.distanceMeters,
                    plannedSessionId = 1
                )
            }
            val actual = complianceOf(session, linked, LocalDate.parse(c.today))
            val e = c.expected
            if (e == null) {
                assertNull(c.name, actual)
                return@forEach
            }
            assertEquals(c.name, PlanComplianceLevel.valueOf(e.level), actual?.level)
            assertEquals(c.name, e.percent, actual?.percent)
            if (e.ratio == null) assertNull(
                    c.name,
                    actual?.ratio
                ) else assertEquals(c.name, e.ratio, actual!!.ratio!!, 1e-9)
        }
    }

    @Test
    fun `week summary compliance`() {
        assertTrue(fixtures.weeks.isNotEmpty())
        fixtures.weeks.forEach { c ->
            val progress = planProgress(
                c.sessions.map { it.toDomain() },
                c.workouts.map { it.toDomain() },
                LocalDateRange(LocalDate.parse(c.range.start), LocalDate.parse(c.range.end)),
                ZoneId.of(c.timeZone)
            )
            assertEquals(c.name, c.expected.percent, progress.percent)
            assertEquals(c.name, c.expected.level?.let { PlanComplianceLevel.valueOf(it) }, progress.complianceLevel())
        }
    }

    // ====== Формат файла ======

    private data class Fixtures(val thresholds: Thresholds, val sessions: List<SessionCase>, val weeks: List<WeekCase>)

    private data class Thresholds(val greenMin: Int, val greenMax: Int, val yellowMin: Int, val yellowMax: Int)

    private data class CaseSession(
        val plannedDate: String,
        val workoutType: String,
        val targetDurationSeconds: Int?,
        val targetDistanceMeters: Int?,
        val skipReason: String?
    )

    private data class CaseLinked(val status: String, val isDeleted: Boolean, val durationSeconds: Int?, val distanceMeters: Int?)

    private data class CaseExpected(val level: String, val ratio: Double?, val percent: Int?)

    private data class SessionCase(
        val name: String,
        val today: String,
        val session: CaseSession,
        val linked: CaseLinked?,
        val expected: CaseExpected?
    )

    private data class FixtureSession(
        val id: Long,
        val plannedDate: String,
        val sportType: String,
        val workoutType: String,
        val targetDurationSeconds: Int?,
        val targetDistanceMeters: Int?,
        val sortOrder: Int,
        val isDeleted: Boolean
    ) {
        fun toDomain() = PlannedSession(
            id = id,
            plannedDate = LocalDate.parse(plannedDate),
            sportType = SportType.valueOf(sportType),
            workoutType = WorkoutType.valueOf(workoutType),
            targetDurationSeconds = targetDurationSeconds,
            targetDistanceMeters = targetDistanceMeters,
            sortOrder = sortOrder,
            isDeleted = isDeleted
        )
    }

    private data class FixtureWorkout(
        val id: Long,
        val sportType: String,
        val status: String,
        val startedAt: Long?,
        val durationSeconds: Int?,
        val distanceMeters: Int?,
        val rpe: Int?,
        val plannedSessionId: Long?,
        val isDeleted: Boolean
    ) {
        fun toDomain() = Workout(
            id = id,
            sportType = SportType.valueOf(sportType),
            status = WorkoutStatus.valueOf(status),
            startedAt = startedAt,
            durationSeconds = durationSeconds,
            distanceMeters = distanceMeters,
            rpe = rpe,
            plannedSessionId = plannedSessionId,
            isDeleted = isDeleted
        )
    }

    private data class RangeRef(val start: String, val end: String)
    private data class WeekExpected(val percent: Int?, val level: String?)
    private data class WeekCase(
        val name: String,
        val timeZone: String,
        val range: RangeRef,
        val sessions: List<FixtureSession>,
        val workouts: List<FixtureWorkout>,
        val expected: WeekExpected
    )
}

package com.competra.domain.diary.load

import com.competra.domain.models.diary.SkipReason
import com.competra.domain.diary.plan.PlannedSessionStatus
import com.competra.domain.diary.plan.linkCandidates
import com.competra.domain.diary.plan.planProgress
import com.competra.domain.diary.plan.planPromptCandidates
import com.competra.domain.diary.plan.plannedSessionStatus
import com.competra.domain.diary.stats.DiaryPeriod
import com.competra.domain.diary.stats.DiaryPeriodType
import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.percentChange
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * Общие с web тестовые примеры плана и нагрузки (`src/test/resources/diary/load-fixtures.json`; копия —
 * `competra-web-ts/scripts/diary-load-fixtures.json`, проверка — `pnpm check:diary-load`). Ожидаемые
 * значения посчитаны вручную, обе платформы сверяются с ними одинаково.
 */
class LoadFixturesTest {

    private val fixtures: Fixtures = Gson().fromJson(
        javaClass.classLoader!!.getResource("diary/load-fixtures.json")!!.readText(),
        Fixtures::class.java
    )

    @Test
    fun `session RPE is rpe times minutes`() {
        assertTrue(fixtures.sessionRpe.isNotEmpty())
        fixtures.sessionRpe.forEach { c ->
            val workout = Workout(
                sportType = SportType.RUNNING,
                status = WorkoutStatus.COMPLETED,
                rpe = c.rpe,
                durationSeconds = c.durationSeconds
            )
            assertEquals("${c.rpe} × ${c.durationSeconds}", c.expected, workout.sessionRpe())
        }
    }

    @Test
    fun `TRIMP is minutes in zone times zone number`() {
        fixtures.trimp.forEach { c -> assertEquals(c.timeInZonesSec.toString(), c.expected, trimp(c.timeInZonesSec)) }
    }

    @Test
    fun `planned session status`() {
        fixtures.status.forEach { c ->
            val session = session(1, c.plannedDate).copy(skipReason = SkipReason.fromName(c.skipReason))
            val linked = c.linked?.let {
                Workout(
                    sportType = SportType.RUNNING,
                    status = WorkoutStatus.valueOf(it.status),
                    isDeleted = it.isDeleted,
                    plannedSessionId = 1
                )
            }
            assertEquals(
                c.toString(),
                PlannedSessionStatus.valueOf(c.expected),
                plannedSessionStatus(session, linked, LocalDate.parse(c.today))
            )
        }
    }

    @Test
    fun `plan progress and weekly load`() {
        assertTrue(fixtures.weeks.isNotEmpty())
        fixtures.weeks.forEach { c ->
            val zone = ZoneId.of(c.timeZone)
            val range = LocalDateRange(LocalDate.parse(c.range.start), LocalDate.parse(c.range.end))
            val sessions = c.sessions.map { it.toDomain() }
            val workouts = c.workouts.map { it.toDomain() }
            val e = c.expected

            val progress = planProgress(sessions, workouts, range, zone)
            assertEquals(c.name, e.progress.plannedCount, progress.plannedCount)
            assertEquals(c.name, e.progress.doneCount, progress.doneCount)
            assertEquals(c.name, e.progress.plannedDurationSeconds, progress.plannedDurationSeconds)
            assertEquals(c.name, e.progress.doneDurationSeconds, progress.doneDurationSeconds)
            assertEquals(c.name, e.progress.percent, progress.percent)

            val load = loadIn(workouts, range, zone)
            assertEquals(c.name, e.load.toDomain(), load)
            val previousRange = LocalDateRange(range.start.minusWeeks(1), range.endInclusive.minusWeeks(1))
            val previous = loadIn(workouts, previousRange, zone)
            assertEquals(c.name, e.previousLoad.toDomain(), previous)
            assertEquals(c.name, e.loadChangePercent, percentChange(load.sessionRpe, previous.sessionRpe))
        }
    }

    @Test
    fun `plan prompt and link candidates`() {
        fixtures.candidates.forEach { c ->
            val zone = ZoneId.of(c.timeZone)
            val workout = c.workout.toDomain()
            val sessions = c.sessions.map { it.toDomain() }
            val all = listOf(workout) + c.otherWorkouts.map { it.toDomain() }
            assertEquals(c.name, c.expected.promptIds, planPromptCandidates(workout, sessions, all, zone).map { it.id })
            assertEquals(c.name, c.expected.linkIds, linkCandidates(workout, sessions, all, zone).map { it.id })
        }
    }

    @Test
    fun `load and plan buckets`() {
        fixtures.buckets.forEach { c ->
            val zone = ZoneId.of(c.timeZone)
            val period = DiaryPeriod.of(DiaryPeriodType.valueOf(c.period.type), LocalDate.parse(c.period.anchor))
            val buckets = loadBuckets(c.workouts.map { it.toDomain() }, c.sessions.map { it.toDomain() }, period, zone)
            assertEquals(c.name, c.expected.size, buckets.size)
            c.expected.zip(buckets).forEach { (e, a) ->
                assertEquals(c.name, LocalDateRange(LocalDate.parse(e.start), LocalDate.parse(e.end)), a.range)
                assertEquals("${c.name} ${e.start}", e.sessionRpe, a.load.sessionRpe)
                assertEquals("${c.name} ${e.start}", e.workoutsWithRpe, a.load.workoutsWithRpe)
                assertEquals("${c.name} ${e.start}", e.plannedDurationSeconds, a.plannedDurationSeconds)
                assertEquals("${c.name} ${e.start}", e.plannedDistanceMeters, a.plannedDistanceMeters)
            }
        }
    }

    private fun session(id: Long, date: String) = PlannedSession(
        id = id,
        plannedDate = LocalDate.parse(date),
        sportType = SportType.RUNNING,
        workoutType = WorkoutType.EASY
    )

    // ====== Формат файла ======

    private data class Fixtures(
        val sessionRpe: List<SessionRpeCase>,
        val trimp: List<TrimpCase>,
        val status: List<StatusCase>,
        val weeks: List<WeekCase>,
        val candidates: List<CandidatesCase>,
        val buckets: List<BucketsCase>
    )

    private data class SessionRpeCase(val rpe: Int?, val durationSeconds: Int?, val expected: Int?)
    private data class TrimpCase(val timeInZonesSec: List<Long>, val expected: Int)
    private data class LinkedRef(val status: String, val isDeleted: Boolean)
    private data class StatusCase(
        val plannedDate: String,
        val today: String,
        val linked: LinkedRef?,
        val expected: String,
        val skipReason: String? = null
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
    private data class Progress(
        val plannedCount: Int,
        val doneCount: Int,
        val plannedDurationSeconds: Long,
        val doneDurationSeconds: Long,
        val percent: Int?
    )
    private data class Load(val sessionRpe: Long, val workoutsWithRpe: Int, val workoutsCount: Int) {
        fun toDomain() = LoadSummary(
            sessionRpe = sessionRpe,
            workoutsWithRpe = workoutsWithRpe,
            workoutsCount = workoutsCount
        )
    }
    private data class WeekExpected(
        val progress: Progress,
        val load: Load,
        val previousLoad: Load,
        val loadChangePercent: Int?
    )
    private data class WeekCase(
        val name: String,
        val timeZone: String,
        val range: RangeRef,
        val sessions: List<FixtureSession>,
        val workouts: List<FixtureWorkout>,
        val expected: WeekExpected
    )
    private data class CandidatesExpected(val promptIds: List<Long>, val linkIds: List<Long>)
    private data class CandidatesCase(
        val name: String,
        val timeZone: String,
        val workout: FixtureWorkout,
        val sessions: List<FixtureSession>,
        val otherWorkouts: List<FixtureWorkout>,
        val expected: CandidatesExpected
    )
    private data class PeriodRef(val type: String, val anchor: String)
    private data class BucketExpected(
        val start: String,
        val end: String,
        val sessionRpe: Long,
        val workoutsWithRpe: Int,
        val plannedDurationSeconds: Long,
        val plannedDistanceMeters: Long
    )
    private data class BucketsCase(
        val name: String,
        val timeZone: String,
        val period: PeriodRef,
        val sessions: List<FixtureSession>,
        val workouts: List<FixtureWorkout>,
        val expected: List<BucketExpected>
    )
}

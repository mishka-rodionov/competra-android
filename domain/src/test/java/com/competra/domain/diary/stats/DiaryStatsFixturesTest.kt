package com.competra.domain.diary.stats

import com.competra.domain.diary.HeartRateZones
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Общие с web тестовые примеры календаря и статистики (`src/test/resources/diary/stats-fixtures.json`;
 * копия — `competra-web-ts/scripts/diary-stats-fixtures.json`, проверка — `pnpm check:diary-stats`).
 * Ожидаемые значения посчитаны вручную, обе платформы сверяются с ними одинаково.
 */
class DiaryStatsFixturesTest {

    private val fixtures: Fixtures = Gson().fromJson(
        javaClass.classLoader!!.getResource("diary/stats-fixtures.json")!!.readText(),
        Fixtures::class.java
    )

    @Test
    fun `weeks start on monday`() {
        assertTrue(fixtures.weekOf.isNotEmpty())
        fixtures.weekOf.forEach { c ->
            assertEquals(
                c.date,
                LocalDateRange(LocalDate.parse(c.start), LocalDate.parse(c.end)),
                weekOf(LocalDate.parse(c.date))
            )
        }
    }

    @Test
    fun `periods and previous periods`() {
        fixtures.periods.forEach { c ->
            val period = DiaryPeriod.of(DiaryPeriodType.valueOf(c.type), LocalDate.parse(c.anchor))
            assertEquals(c.anchor, range(c.start, c.end), period.range)
            assertEquals(c.anchor, range(c.previousStart, c.previousEnd), period.previous().range)
            assertEquals(c.anchor, period, period.previous().next())
        }
    }

    @Test
    fun `month grid covers whole weeks`() {
        fixtures.monthGrid.forEach { c ->
            assertEquals(
                c.month,
                c.weekStarts.map { LocalDate.parse(it) },
                monthGrid(YearMonth.parse(c.month)).map { it.start }
            )
        }
    }

    @Test
    fun `percent change`() {
        fixtures.percentChange.forEach { (current, previous, expected) ->
            assertEquals(
                "$current vs $previous",
                expected?.toInt(),
                percentChange(current!!.toLong(), previous!!.toLong())
            )
        }
    }

    @Test
    fun `period cases`() {
        assertTrue(fixtures.cases.isNotEmpty())
        fixtures.cases.forEach { c ->
            val zone = ZoneId.of(c.timeZone)
            val workouts = c.workouts.map { it.toDomain() }
            val zones = c.zones?.let { HeartRateZones.from(it.maxHeartRate, it.restingHeartRate, null, 0L) }
            val period = DiaryPeriod.of(DiaryPeriodType.valueOf(c.period.type), LocalDate.parse(c.period.anchor))
            val inPeriod = workoutsIn(workouts, period.range, zone)
            val e = c.expected

            assertEquals(c.name, e.inPeriodIds, inPeriod.map { it.id })

            val summary = summarize(inPeriod, zones)
            assertEquals(c.name, e.summary.workoutsCount, summary.workoutsCount)
            assertEquals(c.name, e.summary.durationSeconds, summary.durationSeconds)
            assertEquals(c.name, e.summary.distanceMeters, summary.distanceMeters)
            assertEquals(c.name, e.summary.elevationGainMeters, summary.elevationGainMeters)
            assertEquals(c.name, e.summary.bySport.toSportTotals(), summary.bySport)
            assertEquals(c.name, e.summary.bySport.keys.toList(), summary.bySport.keys.map { it.name })
            assertEquals(c.name, e.summary.timeInZonesSec, summary.timeInZonesSec)
            assertEquals(c.name, e.summary.workoutsWithHeartRate, summary.workoutsWithHeartRate)

            val previous = summarize(workoutsIn(workouts, period.previous().range, zone), zones)
            assertEquals(
                c.name,
                e.change.workoutsCount,
                percentChange(summary.workoutsCount.toLong(), previous.workoutsCount.toLong())
            )
            assertEquals(
                c.name,
                e.change.durationSeconds,
                percentChange(summary.durationSeconds, previous.durationSeconds)
            )
            assertEquals(
                c.name,
                e.change.distanceMeters,
                percentChange(summary.distanceMeters, previous.distanceMeters)
            )
            assertEquals(
                c.name,
                e.change.elevationGainMeters,
                percentChange(summary.elevationGainMeters, previous.elevationGainMeters)
            )

            val buckets = volumeBuckets(workouts, period, zone)
            assertEquals(c.name, e.buckets.count, buckets.size)
            assertEquals(c.name, range(e.buckets.first.start, e.buckets.first.end), buckets.first().range)
            assertEquals(c.name, range(e.buckets.last.start, e.buckets.last.end), buckets.last().range)
            val nonEmpty = buckets.withIndex().filter { it.value.bySport.isNotEmpty() }
            assertEquals(c.name, e.buckets.nonEmpty.map { it.index }, nonEmpty.map { it.index })
            e.buckets.nonEmpty.zip(nonEmpty).forEach { (eb, ab) ->
                assertEquals(c.name, range(eb.start, eb.end), ab.value.range)
                assertEquals(c.name, eb.bySport.toSportTotals(), ab.value.bySport)
            }

            if (e.cumulative.isNotEmpty()) {
                val cumulative = cumulativeVolume(workouts, period.range.start.year, zone)
                e.cumulative.forEach { point ->
                    assertEquals(c.name, point.durationSeconds, cumulative.durationSeconds[point.dayIndex])
                    assertEquals(c.name, point.distanceMeters, cumulative.distanceMeters[point.dayIndex])
                }
            }
        }
    }

    @Test
    fun `list groups`() {
        fixtures.listGroups.forEach { c ->
            val groups = groupByWeeks(c.workouts.map { it.toDomain() }, LocalDate.parse(c.today), ZoneId.of(c.timeZone))
            assertEquals(c.name, c.expected.upcomingIds, groups.upcoming.map { it.id })
            assertEquals(c.name, c.expected.undatedIds, groups.undated.map { it.id })
            assertEquals(c.name, c.expected.weeks.size, groups.weeks.size)
            c.expected.weeks.zip(groups.weeks).forEach { (ew, aw) ->
                assertEquals(c.name, range(ew.start, ew.end), aw.range)
                assertEquals(c.name, ew.ids, aw.workouts.map { it.id })
                assertEquals(c.name, ew.totals.toDomain(), aw.totals)
            }
        }
    }

    private fun range(start: String, end: String) = LocalDateRange(LocalDate.parse(start), LocalDate.parse(end))

    private fun Map<String, Totals>.toSportTotals(): Map<SportType, SportTotals> =
        entries.associate { (k, v) -> SportType.valueOf(k) to v.toDomain() }

    // ====== Формат файла ======

    private data class Fixtures(
        val weekOf: List<WeekOfCase>,
        val periods: List<PeriodCase>,
        val monthGrid: List<MonthGridCase>,
        val percentChange: List<List<Double?>>,
        val cases: List<Case>,
        val listGroups: List<ListGroupsCase>
    )

    private data class WeekOfCase(val date: String, val start: String, val end: String)
    private data class PeriodCase(
        val type: String,
        val anchor: String,
        val start: String,
        val end: String,
        val previousStart: String,
        val previousEnd: String
    )
    private data class MonthGridCase(val month: String, val weekStarts: List<String>)

    private data class FixtureWorkout(
        val id: Long,
        val sportType: String,
        val status: String,
        val scheduledDate: Long?,
        val startedAt: Long?,
        val durationSeconds: Int?,
        val distanceMeters: Int?,
        val elevationGainMeters: Int?,
        val hrEncoded: String?,
        val isDeleted: Boolean
    ) {
        fun toDomain() = Workout(
            id = id,
            sportType = SportType.valueOf(sportType),
            status = WorkoutStatus.valueOf(status),
            scheduledDate = scheduledDate,
            startedAt = startedAt,
            durationSeconds = durationSeconds,
            distanceMeters = distanceMeters,
            elevationGainMeters = elevationGainMeters,
            hrEncoded = hrEncoded,
            isDeleted = isDeleted
        )
    }

    private data class Zones(val maxHeartRate: Int, val restingHeartRate: Int?)
    private data class PeriodRef(val type: String, val anchor: String)
    private data class Totals(
        val workoutsCount: Int,
        val durationSeconds: Long,
        val distanceMeters: Long,
        val elevationGainMeters: Long
    ) {
        fun toDomain() = SportTotals(workoutsCount, durationSeconds, distanceMeters, elevationGainMeters)
    }
    private data class Summary(
        val workoutsCount: Int,
        val durationSeconds: Long,
        val distanceMeters: Long,
        val elevationGainMeters: Long,
        val bySport: Map<String, Totals>,
        val timeInZonesSec: List<Long>?,
        val workoutsWithHeartRate: Int
    )
    private data class Change(
        val workoutsCount: Int?,
        val durationSeconds: Int?,
        val distanceMeters: Int?,
        val elevationGainMeters: Int?
    )
    private data class RangeRef(val start: String, val end: String)
    private data class BucketRef(val index: Int, val start: String, val end: String, val bySport: Map<String, Totals>)
    private data class Buckets(val count: Int, val first: RangeRef, val last: RangeRef, val nonEmpty: List<BucketRef>)
    private data class CumulativePoint(val dayIndex: Int, val durationSeconds: Long, val distanceMeters: Long)
    private data class Expected(
        val inPeriodIds: List<Long>,
        val summary: Summary,
        val change: Change,
        val buckets: Buckets,
        val cumulative: List<CumulativePoint>
    )
    private data class Case(
        val name: String,
        val timeZone: String,
        val period: PeriodRef,
        val zones: Zones?,
        val workouts: List<FixtureWorkout>,
        val expected: Expected
    )
    private data class WeekRef(val start: String, val end: String, val ids: List<Long>, val totals: Totals)
    private data class ListExpected(val upcomingIds: List<Long>, val weeks: List<WeekRef>, val undatedIds: List<Long>)
    private data class ListGroupsCase(
        val name: String,
        val timeZone: String,
        val today: String,
        val workouts: List<FixtureWorkout>,
        val expected: ListExpected
    )
}

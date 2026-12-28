package com.competra.domain.diary.stats

import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.livetrack.MyStart
import com.competra.domain.models.orienteering.CompetitionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Граничные случаи календаря и статистики, которых нет в общих с web примерах (Android-специфика). */
class DiaryStatsTest {

    private val berlin = ZoneId.of("Europe/Berlin")
    private val moscow = ZoneId.of("Europe/Moscow")

    private fun at(text: String, zone: ZoneId): Long = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun completed(id: Long, startedAt: Long?, duration: Int? = null, distance: Int? = null, sport: SportType = SportType.RUNNING) =
        Workout(
            id = id,
            sportType = sport,
            status = WorkoutStatus.COMPLETED,
            startedAt = startedAt,
            durationSeconds = duration,
            distanceMeters = distance
        )

    @Test
    fun `period bounds in millis follow daylight saving`() {
        // Неделя 23–29 марта 2026: начинается в CET (+1), заканчивается уже в CEST (+2) — 167 часов, а не 168.
        val week = weekOf(LocalDate.of(2026, 3, 25))
        assertEquals(at("2026-03-23T00:00", berlin), week.startMillis(berlin))
        assertEquals(at("2026-03-30T00:00", berlin), week.endMillisExclusive(berlin))
        assertEquals(167L * 3_600_000L, week.endMillisExclusive(berlin) - week.startMillis(berlin))
    }

    @Test
    fun `workout at 23_30 and 00_10 fall on their local days`() {
        // Переход на зимнее время 25 октября 2026: 23:30 воскресенья и 00:10 понедельника — разные недели.
        val lateSunday = completed(1, at("2026-10-25T23:30", berlin))
        val earlyMonday = completed(2, at("2026-10-26T00:10", berlin))
        assertEquals(LocalDate.of(2026, 10, 25), lateSunday.localDate(berlin))
        assertEquals(LocalDate.of(2026, 10, 26), earlyMonday.localDate(berlin))
        val week = weekOf(LocalDate.of(2026, 10, 25))
        assertEquals(listOf(1L), workoutsIn(listOf(lateSunday, earlyMonday), week, berlin).map { it.id })
        // Тот же момент в другом поясе — другой день: считаем по поясу устройства.
        assertEquals(LocalDate.of(2026, 10, 26), lateSunday.localDate(moscow))
    }

    @Test
    fun `planned workout uses scheduled date`() {
        val planned =
            Workout(
                id = 1,
                sportType = SportType.SKIING,
                status = WorkoutStatus.PLANNED,
                scheduledDate = at("2026-12-03T12:00", moscow)
            )
        assertEquals(LocalDate.of(2026, 12, 3), planned.localDate(moscow))
        assertEquals(false, planned.isCountedInStats())
        assertNull(completed(2, null).localDate(moscow))
    }

    @Test
    fun `empty fields count as zero and empty list gives empty summary`() {
        val summary = summarize(listOf(completed(1, at("2026-11-02T07:00", moscow))), zones = null)
        assertEquals(1, summary.workoutsCount)
        assertEquals(SportTotals(1, 0, 0, 0), summary.totals)
        assertNull(summary.timeInZonesSec)

        val empty = summarize(emptyList(), zones = null)
        assertEquals(SportTotals.EMPTY, empty.totals)
        assertTrue(empty.bySport.isEmpty())
        assertEquals(0, empty.workoutsWithHeartRate)
    }

    @Test
    fun `manual zones join time in zones even without profile zones, heart rate wins`() {
        val start = at("2026-11-02T07:00", moscow)
        val manual = completed(1, start, 2400).copy(manualZoneSeconds = listOf(0, 1800, 600, 0, 0))
        val withHr = completed(
            2,
            start,
            600
        ).copy(hrEncoded = "0:130;5:130", manualZoneSeconds = listOf(0, 0, 0, 600, 0))
        val withoutZones = summarize(listOf(manual, withHr), zones = null)
        assertEquals(listOf(0L, 0L, 1800L, 600L, 0L, 0L), withoutZones.timeInZonesSec)
        assertEquals(1, withoutZones.workoutsWithManualZones)
        assertEquals(1, withoutZones.workoutsWithHeartRate)

        val zones = com.competra.domain.diary.HeartRateZones(200, null, false, listOf(100, 120, 140, 160, 180, 200))
        val withZones = summarize(listOf(manual, withHr), zones)
        // Пульс 130 — Z2, 5 + 1 с; ручные зоны тренировки с пульсом не учитываются.
        assertEquals(listOf(0L, 0L, 1806L, 600L, 0L, 0L), withZones.timeInZonesSec)
        assertEquals(1, withZones.workoutsWithManualZones)
    }

    @Test
    fun `buckets of a month sum up to the month`() {
        val workouts = listOf(
            completed(1, at("2026-11-01T09:00", moscow), 1000, 3000),
            completed(2, at("2026-11-30T21:00", moscow), 2000, 5000, SportType.CYCLING),
            completed(3, at("2026-10-31T21:00", moscow), 4000, 9000)
        )
        val period = DiaryPeriod.of(DiaryPeriodType.MONTH, LocalDate.of(2026, 11, 10))
        val buckets = volumeBuckets(workouts, period, moscow)
        val sum = buckets.fold(SportTotals.EMPTY) { acc, b -> acc + b.total }
        assertEquals(summarize(workoutsIn(workouts, period.range, moscow), null).totals, sum)
    }

    @Test
    fun `cumulative volume of a leap year has 366 days`() {
        val cumulative = cumulativeVolume(listOf(completed(1, at("2024-12-31T10:00", moscow), 600, 1000)), 2024, moscow)
        assertEquals(366, cumulative.durationSeconds.size)
        assertEquals(0L, cumulative.durationSeconds[364])
        assertEquals(600L, cumulative.durationSeconds[365])
    }

    @Test
    fun `multi-day start occupies every day in its zone`() {
        val start = MyStart(
            competitionId = "c",
            title = "Кубок",
            startDate = at("2026-12-05T10:00", moscow),
            endDate = at("2026-12-06T15:00", moscow),
            timeZoneId = "Europe/Moscow",
            address = null,
            status = CompetitionStatus.REGISTRATION_OPEN,
            controlTimeMinutes = null
        )
        assertEquals(listOf(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 6)), start.localDays())
        assertEquals(listOf(LocalDate.of(2026, 12, 5)), start.copy(endDate = null).localDays())
    }
}

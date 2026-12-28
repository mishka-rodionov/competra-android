package com.competra.domain.diary.fileimport

import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.TrackCodec
import com.competra.domain.diary.TrackPoint
import com.competra.domain.models.diary.DeviceWorkout
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutLap
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutSourceLink
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.models.sensors.HeartRateSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Дубли и объединение тренировок с часов — таблица раздела 6 спеки `watch-sync.md`. */
class DeviceWorkoutMergeTest {

    private val start = 1_795_000_000_000L
    private val link = WorkoutSourceLink(WorkoutSource.HEALTH_CONNECT, "hc-1")

    private fun track(from: Long, count: Int) =
        TrackCodec.encode(from, (0 until count).map { TrackPoint(52.0 + it * 0.0001, 104.0, from + it * 1000L) })

    private fun heartRate(from: Long, count: Int) =
        HeartRateCodec.encode(from, (0 until count).map { HeartRateSample(from + it * 1000L, 140) })

    private fun device(
        sport: SportType = SportType.RUNNING,
        startedAt: Long = start,
        duration: Int = 3600,
        points: Int = 100,
        samples: Int = 100
    ) = DeviceWorkout(
        link = link, sourceApp = "Polar Flow", sourceAppKey = "polar", sportType = sport, sportName = "Бег",
        startedAt = startedAt, durationSeconds = duration, elapsedSeconds = duration, distanceMeters = 10_000,
        elevationGainMeters = 50, trackEncoded = if (points > 0) track(
                startedAt,
                points
            ) else null, trackPointsCount = points,
        routeConsentRequired = false, heartRateEncoded = if (samples > 0) heartRate(startedAt, samples) else null,
        avgHeartRate = if (samples > 0) 140 else null, maxHeartRate = if (samples > 0) 140 else null, cadenceSpm = 172,
        cadenceRpm = null, powerWatts = null,
        laps = listOf(
            WorkoutLap(0, startOffsetSeconds = 0, endOffsetSeconds = 1800),
            WorkoutLap(1, startOffsetSeconds = 1800, endOffsetSeconds = 3600)
        ),
        notes = null
    )

    private fun existing(
        id: Long,
        source: WorkoutSource?,
        sport: SportType = SportType.RUNNING,
        startedAt: Long = start + 60_000,
        duration: Int = 3500,
        points: Int = 0,
        samples: Int = 0,
        links: List<WorkoutSourceLink> = emptyList(),
        isDeleted: Boolean = false,
        rpe: Int? = null,
        notes: String? = null
    ) = WorkoutWithDetails(
        workout = Workout(
            id = id, remoteId = id * 10, sportType = sport, status = WorkoutStatus.COMPLETED, startedAt = startedAt,
            durationSeconds = duration, distanceMeters = null, trackEncoded = if (points > 0) track(
                    startedAt,
                    points
                ) else null,
            hrEncoded = if (samples > 0) heartRate(
                    startedAt,
                    samples
                ) else null, rpe = rpe, notes = notes, source = source,
            workoutType = WorkoutType.EASY, plannedSessionId = 7, isDeleted = isDeleted
        ),
        sourceLinks = links
    )

    private fun decide(vararg workouts: WorkoutWithDetails, dismissed: Set<WorkoutSourceLink> = emptySet()) =
        DeviceWorkoutMerge.decide(device(), workouts.toList(), dismissed)

    @Test
    fun `decision table of section 6`() {
        assertEquals(DeviceMergeDecision.CreateNew, decide())
        assertEquals(DeviceMergeDecision.Dismissed, decide(dismissed = setOf(link)))
        val linked = existing(1, WorkoutSource.HEALTH_CONNECT, startedAt = start - 86_400_000, links = listOf(link))
        assertEquals(DeviceMergeDecision.UpdateLinked(linked), decide(linked))
        assertEquals(
            DeviceMergeDecision.Dismissed,
            decide(existing(1, WorkoutSource.HEALTH_CONNECT, links = listOf(link), isDeleted = true))
        )

        val phone = existing(2, WorkoutSource.APP, points = 500)
        assertEquals(DeviceMergeDecision.AskUser(phone), decide(phone))
        val manual = existing(3, WorkoutSource.MANUAL)
        assertEquals(DeviceMergeDecision.AutoFill(manual), decide(manual))
        val legacy = existing(4, null)
        assertEquals(DeviceMergeDecision.AutoFill(legacy), decide(legacy))
        val race =
            existing(
                5,
                WorkoutSource.COMPETITION,
                sport = SportType.ORIENTEERING,
                startedAt = start + 20 * 60_000,
                duration = 2400
            )
        assertEquals(DeviceMergeDecision.AutoFill(race), decide(race))

        val fileFewer = existing(6, WorkoutSource.FILE, points = 50, samples = 50)
        assertEquals(DeviceMergeDecision.OtherChannel(fileFewer, replaceData = true), decide(fileFewer))
        val fileMore = existing(6, WorkoutSource.FILE, points = 500, samples = 500)
        assertEquals(DeviceMergeDecision.OtherChannel(fileMore, replaceData = false), decide(fileMore))
        val otherPhone =
            existing(
                7,
                WorkoutSource.HEALTH_CONNECT,
                links = listOf(WorkoutSourceLink(WorkoutSource.HEALTH_CONNECT, "hc-other"))
            )
        assertEquals(DeviceMergeDecision.OtherChannel(otherPhone, replaceData = true), decide(otherPhone))
        val polar = existing(8, WorkoutSource.POLAR)
        assertEquals(DeviceMergeDecision.OtherChannel(polar, replaceData = false), decide(polar))
    }

    @Test
    fun `duplicate rule - same sport, start within 3 minutes, duration within 10 percent, running equals orienteering`() {
        assertEquals(DeviceMergeDecision.CreateNew, decide(existing(1, WorkoutSource.APP, sport = SportType.CYCLING)))
        assertEquals(
            DeviceMergeDecision.CreateNew,
            decide(existing(1, WorkoutSource.APP, startedAt = start + 4 * 60_000))
        )
        assertEquals(DeviceMergeDecision.CreateNew, decide(existing(1, WorkoutSource.APP, duration = 3000)))
        assertTrue(
            decide(existing(1, WorkoutSource.APP, sport = SportType.ORIENTEERING)) is DeviceMergeDecision.AskUser
        )
        assertEquals(
            DeviceMergeDecision.CreateNew,
            decide(
                existing(
                    1,
                    WorkoutSource.APP
                ).let { it.copy(workout = it.workout.copy(status = WorkoutStatus.IN_PROGRESS)) }
            )
        )
        // Ближайший по началу.
        val far = existing(1, WorkoutSource.MANUAL, startedAt = start + 170_000)
        val near = existing(2, WorkoutSource.MANUAL, startedAt = start + 10_000)
        assertEquals(DeviceMergeDecision.AutoFill(near), decide(far, near))
    }

    @Test
    fun `new workout carries source, app, link and details`() {
        val new = device().toNewWorkout()
        assertEquals(WorkoutSource.HEALTH_CONNECT, new.workout.source)
        assertEquals("Polar Flow", new.workout.sourceApp)
        assertEquals("hc-1", new.workout.externalId)
        assertEquals(listOf(link), new.sourceLinks)
        assertEquals(172, new.runDetails?.cadenceSpm)
        assertEquals(2, new.laps.size)
        assertEquals(WorkoutStatus.COMPLETED, new.workout.status)
    }

    @Test
    fun `auto fill keeps RPE, notes, plan and race result, adds what is missing`() {
        val manual = existing(3, WorkoutSource.MANUAL, rpe = 6, notes = "Лёгкий")
        val filled = device().fillInto(manual)
        assertEquals(6, filled.workout.rpe)
        assertEquals("Лёгкий", filled.workout.notes)
        assertEquals(7L, filled.workout.plannedSessionId)
        assertEquals(WorkoutType.EASY, filled.workout.workoutType)
        assertEquals(WorkoutSource.HEALTH_CONNECT, filled.workout.source)
        assertEquals(manual.workout.startedAt, filled.workout.startedAt)
        assertEquals(3500, filled.workout.durationSeconds)
        assertEquals(10_000, filled.workout.distanceMeters)
        assertEquals(100, TrackCodec.decode(filled.workout.startedAt!!, filled.workout.trackEncoded).size)
        assertEquals(listOf(link), filled.sourceLinks)
        // Точки часов до начала тренировки — с отрицательным смещением, абсолютное время то же.
        assertEquals(
            start,
            TrackCodec.decode(filled.workout.startedAt!!, filled.workout.trackEncoded).first().timestampMs
        )
        assertEquals(-60, filled.laps.first().startOffsetSeconds)

        val race =
            existing(
                5,
                WorkoutSource.COMPETITION,
                sport = SportType.ORIENTEERING,
                startedAt = start + 20 * 60_000,
                duration = 2400,
                points = 30
            )
        val raceFilled = device().fillInto(race)
        assertEquals(WorkoutSource.COMPETITION, raceFilled.workout.source)
        assertEquals(SportType.ORIENTEERING, raceFilled.workout.sportType)
        assertEquals(2400, raceFilled.workout.durationSeconds)
        assertEquals(race.workout.trackEncoded, raceFilled.workout.trackEncoded)
        assertEquals(100, HeartRateCodec.decode(raceFilled.workout.startedAt!!, raceFilled.workout.hrEncoded).size)
        assertEquals("Polar Flow", raceFilled.workout.sourceApp)
    }

    @Test
    fun `update of the same record changes only source data, merged workouts are only filled`() {
        val own = device().toNewWorkout().let { it.copy(
            workout = it.workout.copy(id = 1, rpe = 7, notes = "Моя заметка", sportType = SportType.ORIENTEERING)
        ) }
        val changed = device(duration = 3300, points = 0).updateLinked(own)
        assertEquals(3300, changed.workout.durationSeconds)
        assertEquals(7, changed.workout.rpe)
        assertEquals("Моя заметка", changed.workout.notes)
        assertEquals(SportType.ORIENTEERING, changed.workout.sportType)
        // Маршрут не прочитался — прежний трек остаётся.
        assertEquals(100, TrackCodec.decode(changed.workout.startedAt!!, changed.workout.trackEncoded).size)
        // Набор — как у источника: запись пропала — набор сбрасывается (прежний мог быть посчитан по высотам GPS).
        assertNull(device(points = 0).copy(elevationGainMeters = null).updateLinked(own).workout.elevationGainMeters)

        val phone = existing(2, WorkoutSource.APP, points = 500, links = listOf(link))
        val kept = device().updateLinked(phone)
        assertEquals(phone.workout.trackEncoded, kept.workout.trackEncoded)
        assertEquals(WorkoutSource.APP, kept.workout.source)
    }

    @Test
    fun `merge with a phone workout takes track and heart rate where chosen`() {
        val phone = existing(2, WorkoutSource.APP, points = 500, samples = 0, rpe = 5)
        val d = device()
        assertTrue(!DeviceWorkoutMerge.deviceTrackHasMorePoints(d, phone))
        assertTrue(DeviceWorkoutMerge.deviceHeartRateHasMoreSamples(d, phone))
        val merged = d.mergeConfirmed(phone, takeDeviceTrack = false, takeDeviceHeartRate = true)
        assertEquals(500, TrackCodec.decode(merged.workout.startedAt!!, merged.workout.trackEncoded).size)
        assertEquals(100, HeartRateCodec.decode(merged.workout.startedAt!!, merged.workout.hrEncoded).size)
        assertEquals(WorkoutSource.APP, merged.workout.source)
        assertEquals(5, merged.workout.rpe)
        assertEquals(listOf(link), merged.sourceLinks)
        assertEquals(phone.workout.startedAt, merged.workout.startedAt)

        val watchTrack = d.mergeConfirmed(phone, takeDeviceTrack = true, takeDeviceHeartRate = false)
        assertEquals(start, watchTrack.workout.startedAt)
        assertEquals(3600, watchTrack.workout.durationSeconds)
        assertEquals(100, TrackCodec.decode(start, watchTrack.workout.trackEncoded).size)
        assertNull(watchTrack.workout.hrEncoded)

        val other = d.mergeFromOtherChannel(existing(6, WorkoutSource.FILE, points = 500), replaceData = false)
        assertEquals(WorkoutSource.FILE, other.workout.source)
        assertEquals(listOf(link), other.sourceLinks)
        assertEquals("Polar Flow", other.workout.sourceApp)
    }
}

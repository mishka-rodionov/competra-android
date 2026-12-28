package com.competra.domain.diary.healthconnect

import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.TrackCodec
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Сборка тренировки из записей Health Connect (`watch-sync.md`, раздел 5.3) и сопоставление видов (раздел 5.4). */
class HealthConnectWorkoutBuilderTest {

    private val start = 1_795_000_000_000L
    private val polar = "fi.polar.polarflow"

    private fun session(
        type: String = "running",
        title: String? = "Бег",
        durationMin: Int = 60,
        pauses: List<HcInterval> = emptyList(),
        laps: List<HcLap> = emptyList(),
        route: HcRoute = HcRoute.None,
        notes: String? = null
    ) = HcExerciseSession(
        id = "hc-1", packageName = polar, exerciseType = type, title = title, notes = notes,
        startMs = start, endMs = start + durationMin * 60_000L, pauses = pauses, laps = laps, route = route
    )

    private fun built(data: HcSessionData) = (HealthConnectWorkoutBuilder.build(data) as HcBuildResult.Built).workout

    @Test
    fun `sport types follow section 5_4, session title wins over type`() {
        assertEquals(SportType.RUNNING, HealthConnectMapping.sportType("running_treadmill", null))
        assertEquals(SportType.CYCLING, HealthConnectMapping.sportType("biking_stationary", null))
        assertEquals(SportType.SKIING, HealthConnectMapping.sportType("skiing", null))
        assertEquals(SportType.STRENGTH, HealthConnectMapping.sportType("high_intensity_interval_training", null))
        assertEquals(SportType.WALKING_HIKING, HealthConnectMapping.sportType("hiking", null))
        assertEquals(SportType.OTHER, HealthConnectMapping.sportType("swimming_pool", null))
        // Polar: ориентирование — видом «Бег» с именем профиля, на русском и английском.
        assertEquals(SportType.ORIENTEERING, HealthConnectMapping.sportType("running", "Спортивное ориентирование"))
        assertEquals(SportType.ORIENTEERING, HealthConnectMapping.sportType("other_workout", "Orienteering"))
        assertEquals(SportType.ORIENTEERING, HealthConnectMapping.sportType("running", "ориентирование, лес"))
        // «Спорт в зале» — общий вид с именем профиля.
        assertEquals(SportType.STRENGTH, HealthConnectMapping.sportType("other_workout", "Спорт в зале"))
        assertEquals(SportType.STRENGTH, HealthConnectMapping.sportType("other_workout", "Strength training"))
        assertEquals(SportType.OTHER, HealthConnectMapping.sportType("other_workout", "Тренировка"))
    }

    @Test
    fun `app names and analytics keys`() {
        assertEquals("Polar Flow", HealthConnectMapping.appName(polar, "Polar Flow app"))
        assertEquals("polar", HealthConnectMapping.appKey(polar))
        assertEquals("Garmin Connect", HealthConnectMapping.appName("com.garmin.android.apps.connectmobile", null))
        assertEquals("Coros", HealthConnectMapping.appName("com.coros.coros", " Coros "))
        assertEquals("com.example", HealthConnectMapping.appName("com.example", null))
        assertEquals("other", HealthConnectMapping.appKey("com.coros.coros"))
        assertEquals("Garmin", HealthConnectMapping.shortAppName("Garmin Connect"))
        assertEquals("Samsung Health", HealthConnectMapping.shortAppName("Samsung Health"))
    }

    @Test
    fun `heart rate of another data origin is ignored, one sample per second, noise dropped`() {
        val workout = built(
            HcSessionData(
                session = session(),
                heartRate = listOf(
                    HcHeartRateSample(start + 1_000, 120, polar),
                    HcHeartRateSample(start + 1_400, 125, polar),
                    HcHeartRateSample(start + 2_000, 300, polar),
                    HcHeartRateSample(start + 3_000, 140, polar),
                    HcHeartRateSample(start + 3_000, 190, "com.sec.android.app.shealth"),
                    HcHeartRateSample(start - 60_000, 100, polar)
                ),
                appLabel = "Polar"
            )
        )
        val samples = HeartRateCodec.decode(workout.startedAt, workout.heartRateEncoded)
        assertEquals(listOf(125, 140), samples.map { it.bpm })
        assertEquals(133, workout.avgHeartRate)
        assertEquals(140, workout.maxHeartRate)
        assertEquals("Polar Flow", workout.sourceApp)
        assertEquals("polar", workout.sourceAppKey)
        assertEquals(WorkoutSource.HEALTH_CONNECT, workout.link.source)
        assertEquals("hc-1", workout.link.externalId)
    }

    @Test
    fun `pauses are subtracted once even when overlapping or outside the session`() {
        val workout = built(
            HcSessionData(
                session(
                    pauses = listOf(
                        HcInterval(start + 10 * 60_000L, start + 15 * 60_000L),
                        HcInterval(start + 14 * 60_000L, start + 16 * 60_000L),
                        HcInterval(start + 59 * 60_000L, start + 70 * 60_000L)
                    )
                )
            )
        )
        assertEquals(3600, workout.elapsedSeconds)
        assertEquals(3600 - 6 * 60 - 60, workout.durationSeconds)
    }

    @Test
    fun `no distance in session - aggregate first, then track length, elevation only from the source`() {
        val points = (0..10).map { HcRoutePoint(start + it * 60_000L, 52.0 + it * 0.001, 104.0, 400.0 + it * 2) }
        val fromTrack = built(HcSessionData(session(route = HcRoute.Points(points))))
        assertTrue(fromTrack.distanceMeters!! in 1100..1125)
        // Высоты точек есть, но набор по GPS не считается (завышен) — только запись источника.
        assertNull(fromTrack.elevationGainMeters)
        assertEquals(11, fromTrack.trackPointsCount)
        assertEquals(11, TrackCodec.decode(fromTrack.startedAt, fromTrack.trackEncoded).size)

        val aggregated =
            built(
                HcSessionData(
                    session(route = HcRoute.Points(points)),
                    distanceMeters = 1500.4,
                    elevationGainMeters = 31.0
                )
            )
        assertEquals(1500, aggregated.distanceMeters)
        assertEquals(31, aggregated.elevationGainMeters)

        val none = built(HcSessionData(session()))
        assertNull(none.distanceMeters)
        assertNull(none.trackEncoded)
        assertNull(none.elevationGainMeters)
    }

    @Test
    fun `route consent, strength without track, laps and notes`() {
        val consent = built(HcSessionData(session(route = HcRoute.ConsentRequired)))
        assertTrue(consent.routeConsentRequired)
        assertFalse(consent.hasTrack)

        val gym = built(
            HcSessionData(
                session(
                    type = "other_workout",
                    title = "Спорт в зале",
                    route = HcRoute.Points(listOf(HcRoutePoint(start, 52.0, 104.0, null)))
                ),
                distanceMeters = 300.0
            )
        )
        assertEquals(SportType.STRENGTH, gym.sportType)
        assertNull(gym.trackEncoded)
        assertNull(gym.distanceMeters)
        assertNull(gym.notes)

        val swim = built(HcSessionData(session(type = "swimming_pool", title = null, notes = "Техника")))
        assertEquals(SportType.OTHER, swim.sportType)
        assertEquals("Плавание (бассейн)\nТехника", swim.notes)

        val laps = built(
            HcSessionData(
                session(
                    title = "Интервалы 5×1 км",
                    pauses = listOf(HcInterval(start + 4 * 60_000L, start + 5 * 60_000L)),
                    laps = listOf(
                        HcLap(start, start + 5 * 60_000L, 1000.0),
                        HcLap(start + 5 * 60_000L, start + 10 * 60_000L, 1000.0)
                    )
                ),
                heartRate = listOf(
                    HcHeartRateSample(start + 60_000, 150, polar),
                    HcHeartRateSample(start + 6 * 60_000, 160, polar)
                )
            )
        )
        assertEquals("Интервалы 5×1 км", laps.notes)
        assertEquals(listOf(0 to 300, 300 to 600), laps.laps.map { it.startOffsetSeconds to it.endOffsetSeconds })
        assertEquals(listOf(240, 300), laps.laps.map { it.avgPaceSecPerKm })
        assertEquals(listOf(150, 160), laps.laps.map { it.avgHeartRate })

        val oneLap = built(HcSessionData(session(laps = listOf(HcLap(start, start + 60 * 60_000L, 10_000.0)))))
        assertTrue(oneLap.laps.isEmpty())
    }

    @Test
    fun `cadence and power only for their sports, records without duration are skipped`() {
        val run = built(HcSessionData(session(), stepsCadence = 171.6, cyclingCadence = 90.0, powerWatts = 200.0))
        assertEquals(172, run.cadenceSpm)
        assertNull(run.cadenceRpm)
        assertNull(run.powerWatts)
        val ride =
            built(
                HcSessionData(session(type = "biking"), stepsCadence = 170.0, cyclingCadence = 88.2, powerWatts = 201.0)
            )
        assertNull(ride.cadenceSpm)
        assertEquals(88, ride.cadenceRpm)
        assertEquals(201, ride.powerWatts)

        val empty = HealthConnectWorkoutBuilder.build(HcSessionData(session(durationMin = 0)))
        assertEquals(HcBuildResult.Skipped("hc-1"), empty)
        val allPaused = HealthConnectWorkoutBuilder.build(
            HcSessionData(session(durationMin = 10, pauses = listOf(HcInterval(start, start + 10 * 60_000L))))
        )
        assertTrue(allPaused is HcBuildResult.Skipped)
    }
}

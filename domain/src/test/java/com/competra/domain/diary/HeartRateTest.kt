package com.competra.domain.diary

import com.competra.domain.models.sensors.HeartRateSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HeartRateTest {

    private val base = 1_790_000_000_000L

    private fun utc(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun samples(vararg pairs: Pair<Int, Int>) = pairs.map { (sec, bpm) -> HeartRateSample(
        base + sec * 1000L,
        bpm
    ) }

    // region HeartRateCodec

    @Test
    fun `codec format is shared with eSport and web`() {
        val encoded = HeartRateCodec.encode(
            base,
            listOf(HeartRateSample(base, 72), HeartRateSample(base + 1_000, 75), HeartRateSample(base + 61_500, 152))
        )

        assertEquals("0:72;1:75;61:152", encoded)
        assertEquals(samples(0 to 72, 1 to 75, 61 to 152), HeartRateCodec.decode(base, encoded))
    }

    @Test
    fun `codec skips malformed chunks and implausible values`() {
        assertEquals(samples(3 to 140), HeartRateCodec.decode(base, "1:2:3;x:100;2:;3:140;4:300;5:10"))
        assertEquals(emptyList<HeartRateSample>(), HeartRateCodec.decode(base, null))
        assertEquals(emptyList<HeartRateSample>(), HeartRateCodec.decode(base, " "))
    }

    @Test
    fun `aggregates are rounded mean and max`() {
        assertEquals(
            HeartRateAggregates(avgBpm = 117, maxBpm = 150),
            HeartRateCodec.aggregates(samples(0 to 100, 1 to 101, 2 to 150))
        )
        assertEquals(
            HeartRateAggregates(avgBpm = 101, maxBpm = 101),
            HeartRateCodec.aggregates(samples(0 to 100, 1 to 101, 2 to 101, 3 to 101))
        )
        assertNull(HeartRateCodec.aggregates(emptyList()))
    }

    // endregion

    // region HeartRateSampler

    @Test
    fun `sampler keeps the last value per second and drops noise`() {
        val sampler = HeartRateSampler(base)
        sampler.add(HeartRateSample(base + 100, 70))
        sampler.add(HeartRateSample(base + 900, 71))
        sampler.add(HeartRateSample(base + 1_200, 72))
        sampler.add(HeartRateSample(base + 1_300, 300))
        sampler.add(HeartRateSample(base - 500, 80))
        sampler.add(HeartRateSample(base + 3_050, 90))

        assertEquals(
            listOf(
                HeartRateSample(base + 900, 71),
                HeartRateSample(base + 1_200, 72),
                HeartRateSample(base + 3_050, 90)
            ),
            sampler.samples
        )
        assertEquals("0:71;1:72;3:90", HeartRateCodec.encode(base, sampler.samples))
    }

    // endregion

    // region HeartRateZones

    @Test
    fun `zones in percent of max heart rate`() {
        val zones = HeartRateZones.from(maxHeartRate = 190, restingHeartRate = null, birthDateMs = null, nowMs = base)!!

        assertEquals(listOf(95, 114, 133, 152, 171, 190), zones.bounds)
        assertFalse(zones.isMaxEstimated)
        assertEquals(0, zones.zoneOf(94))
        assertEquals(1, zones.zoneOf(95))
        assertEquals(1, zones.zoneOf(113))
        assertEquals(2, zones.zoneOf(114))
        assertEquals(4, zones.zoneOf(170))
        assertEquals(5, zones.zoneOf(171))
        assertEquals(5, zones.zoneOf(205))
    }

    @Test
    fun `zones by heart rate reserve (Karvonen) when resting is set`() {
        val zones = HeartRateZones.from(maxHeartRate = 185, restingHeartRate = 55, birthDateMs = null, nowMs = base)!!

        // 55 + p × 130: 50 % → 120, 60 % → 133, 70 % → 146, 80 % → 159, 90 % → 172, 100 % → 185.
        assertEquals(listOf(120, 133, 146, 159, 172, 185), zones.bounds)
        assertEquals(55, zones.restingHeartRate)
    }

    @Test
    fun `half values round up like on the web`() {
        // 187 × 50 % = 93,5 → 94; 187 × 70 % = 130,9 → 131.
        assertEquals(listOf(94, 112, 131, 150, 168, 187), HeartRateZones.from(187, null, null, base)!!.bounds)
        // 50 + 135 × 50 % = 117,5 → 118.
        assertEquals(118, HeartRateZones.from(185, 50, null, base)!!.bounds[0])
    }

    @Test
    fun `max heart rate is estimated from age when not set`() {
        val now = utc(2026, 11, 29)
        val birth = utc(1986, 11, 30) // 39 полных лет — день рождения завтра

        assertEquals(39, HeartRateZones.ageYears(birth, now))
        // 208 − 0,7 × 39 = 180,7 → 181.
        val zones = HeartRateZones.from(null, null, birth, now)!!
        assertEquals(181, zones.maxHeartRate)
        assertTrue(zones.isMaxEstimated)
        // 40 лет: 208 − 28 = 180; 30 лет: 208 − 21 = 187.
        assertEquals(180, HeartRateZones.estimateMaxHeartRate(utc(1986, 11, 29), now))
        assertEquals(187, HeartRateZones.estimateMaxHeartRate(utc(1996, 1, 1), now))
    }

    @Test
    fun `no zones without max heart rate and birth date, resting above max is ignored`() {
        assertNull(HeartRateZones.from(null, 50, null, base))
        assertNull(HeartRateZones.from(null, null, 0L, base))
        assertNull(HeartRateZones.ageYears(base + 1, base))
        assertNull(HeartRateZones.from(150, 160, null, base)!!.restingHeartRate)
    }

    @Test
    fun `time in zones caps gaps and counts the last sample as one second`() {
        val zones = HeartRateZones.from(200, null, null, base)!! // 100, 120, 140, 160, 180, 200
        val samples = samples(0 to 90, 1 to 110, 2 to 110, 3 to 150, 30 to 190, 31 to 130)

        // 90 → ниже зон 1 с; 110 → Z1 1+1 с; 150 → Z3 — до следующего 27 с, но не больше 5; 190 → Z5 1 с; 130 → Z2 последний 1 с.
        assertEquals(listOf(1L, 2L, 1L, 5L, 0L, 1L), timeInZonesSec(samples, zones))
    }

    // endregion

    // region heartRateAt (сопоставление с точками трека / GPX)

    @Test
    fun `nearest sample within five seconds`() {
        val samples = samples(0 to 100, 10 to 120, 20 to 140)

        assertEquals(100, heartRateAt(samples, base - 3_000))
        assertEquals(100, heartRateAt(samples, base + 4_000))
        assertEquals(120, heartRateAt(samples, base + 6_000))
        assertEquals(100, heartRateAt(samples, base + 5_000)) // равное расстояние — более ранний
        assertEquals(140, heartRateAt(samples, base + 25_000))
        assertNull(heartRateAt(samples, base + 25_001))
        assertNull(heartRateAt(samples, base - 5_001))
        assertNull(heartRateAt(emptyList(), base))
    }

    // endregion

    // region heartRateTrackColoring

    @Test
    fun `track coloring by zones splits into chunks sharing joints`() {
        val zones = HeartRateZones.from(200, null, null, base)!!
        val points = (0..4).map { TrackPoint(55.0 + it * 0.001, 37.0, base + it * 3_000L) }
        val samples = samples(0 to 110, 3 to 112, 6 to 150, 9 to 151)

        val coloring = heartRateTrackColoring(points, samples, zones)!!

        assertTrue(coloring.byZones)
        // Отрезки 0-1, 1-2 → Z1; 2-3 → Z3; 3-4 → Z3 (пульс в начале отрезка — 9 с, 151).
        assertEquals(listOf(1, 3), coloring.chunks.map { it.level })
        assertEquals(points.subList(0, 3), coloring.chunks[0].points)
        assertEquals(points.subList(2, 5), coloring.chunks[1].points)
    }

    @Test
    fun `track coloring without zones uses min-max scale and null where no heart rate`() {
        val points = (0..3).map { TrackPoint(55.0, 37.0 + it * 0.001, base + it * 10_000L) }
        val samples = samples(0 to 100, 10 to 160)

        val coloring = heartRateTrackColoring(points, samples, zones = null)!!

        assertFalse(coloring.byZones)
        assertEquals(100, coloring.minBpm)
        assertEquals(160, coloring.maxBpm)
        assertEquals(listOf(0, HEART_RATE_COLOR_STEPS - 1, null), coloring.chunks.map { it.level })
        assertNull(heartRateTrackColoring(points.take(1), samples, null))
        assertNull(heartRateTrackColoring(points, emptyList(), null))
    }

    // endregion
}

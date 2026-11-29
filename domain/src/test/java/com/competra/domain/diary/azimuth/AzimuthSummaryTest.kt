package com.competra.domain.diary.azimuth

import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AzimuthSummaryTest {

    private fun leg(index: Int, length: Int, angular: Double?, skipped: Boolean = false, duration: Int = 100, out: Int = 0, search: Int = 0) =
        AzimuthLegResult(
            legIndex = index, fromLabel = "$index", toLabel = "${index + 1}", lengthMeters = length,
            durationSeconds = duration, maxDeviationMeters = null, meanDeviationMeters = null, rmsDeviationMeters = null,
            finishMissMeters = null, angularErrorDeg = angular, outOfCorridorSeconds = out, searchSeconds = search,
            isSkipped = skipped, hasPoorGps = false
        )

    @Test
    fun `systematic drift averages angular errors of legs longer than 100 m`() {
        val summary = AzimuthSummary.of(
            listOf(leg(0, 400, 3.0), leg(1, 300, 5.0), leg(2, 80, 20.0), leg(3, 500, null, skipped = true))
        )
        assertEquals(4.0, summary.systematicDriftDeg!!, 1e-9)
        assertEquals(1.0, summary.driftSpreadDeg!!, 1e-9)
        assertEquals(2, summary.driftLegsCount)
        assertEquals(3, summary.legsCompleted)
        assertEquals(1, summary.legsSkipped)
    }

    @Test
    fun `corridor share excludes control search time`() {
        val summary = AzimuthSummary.of(listOf(leg(0, 400, 1.0, duration = 120, out = 25, search = 20)))
        assertEquals(0.75, summary.inCorridorShare!!, 1e-9)
        assertEquals(20, summary.totalSearchSeconds)
    }

    @Test
    fun `no long legs means no drift`() {
        assertNull(AzimuthSummary.of(listOf(leg(0, 90, 4.0))).systematicDriftDeg)
    }

    @Test
    fun `declination hint only for a noticeable matching declination`() {
        val summary = AzimuthSummary.of(listOf(leg(0, 400, 11.0), leg(1, 400, 12.0)))
        assertTrue(summary.matchesDeclination(11.8))
        assertFalse(summary.matchesDeclination(8.0))
        assertFalse(AzimuthSummary.of(listOf(leg(0, 400, 1.0))).matchesDeclination(1.2))
    }
}

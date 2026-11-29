package com.competra.diary.presentation.common

import com.competra.domain.diary.TrackPoint
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.sensors.HeartRateSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxExporterTest {

    private val base = 1_790_000_000_000L

    private fun hrValues(gpx: String): List<String> =
        Regex("<gpxtpx:hr>(\\d+)</gpxtpx:hr>").findAll(gpx).map { it.groupValues[1] }.toList()

    @Test
    fun `heart rate goes to Garmin TrackPointExtension of the nearest sample within 5 s`() {
        val points = listOf(
            TrackPoint(55.0, 37.0, base),
            TrackPoint(55.001, 37.0, base + 3_000),
            TrackPoint(55.002, 37.0, base + 20_000),
            TrackPoint(55.003, 37.0, base + 31_000)
        )
        val heartRate = listOf(
            HeartRateSample(base + 1_000, 120),
            HeartRateSample(base + 4_000, 125),
            HeartRateSample(base + 26_000, 150)
        )

        val gpx = GpxExporter.buildGpx(SportType.RUNNING, points, heartRate)

        assertTrue(gpx.contains("""xmlns:gpxtpx="http://www.garmin.com/xmlschemas/TrackPointExtension/v1""""))
        // 0 с → 1 с (120); 3 с → 4 с (125); 20 с — ближайший 26 с дальше 5 с, пульса нет; 31 с → 26 с (150).
        assertEquals(listOf("120", "125", "150"), hrValues(gpx))
        assertEquals(3, Regex("<extensions>").findAll(gpx).count())
    }

    @Test
    fun `no heart rate - plain GPX without the extension namespace`() {
        val gpx = GpxExporter.buildGpx(SportType.CYCLING, listOf(TrackPoint(55.0, 37.0, base)))

        assertFalse(gpx.contains("gpxtpx"))
        assertTrue(gpx.contains("<trkpt lat=\"55.0\" lon=\"37.0\">"))
    }
}

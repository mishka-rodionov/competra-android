package com.competra.domain.diary.azimuth

import org.junit.Assert.assertEquals
import org.junit.Test

class AzimuthGeometryTest {

    private val t = AzimuthTestTracks

    @Test
    fun `progress and signed deviation on a north-bound leg`() {
        val a = t.point("С", 0.0, 0.0)
        val b = t.point("1", 0.0, 400.0)
        val leg = LegGeometry.of(a, b)

        assertEquals(400.0, leg.lengthMeters, 1e-6)
        assertEquals(0.0, leg.bearingDeg, 1e-9)

        val right = t.point("p", 10.0, 100.0)
        assertEquals(100.0, leg.progress(right.latitude, right.longitude), 1e-3)
        assertEquals(10.0, leg.deviation(right.latitude, right.longitude), 1e-3)

        val left = t.point("p", -25.0, 300.0)
        assertEquals(-25.0, leg.deviation(left.latitude, left.longitude), 1e-3)
    }

    @Test
    fun `deviation sign is relative to the direction of travel`() {
        // Перегон на запад: «справа по ходу» — это север.
        val leg = LegGeometry.of(t.point("1", 0.0, 0.0), t.point("2", -300.0, 0.0))
        assertEquals(270.0, leg.bearingDeg, 1e-9)
        val north = t.point("p", -100.0, 15.0)
        assertEquals(15.0, leg.deviation(north.latitude, north.longitude), 1e-3)
        assertEquals(100.0, leg.progress(north.latitude, north.longitude), 1e-3)
    }

    @Test
    fun `local frame round-trips coordinates`() {
        val frame = LocalFrame(55.75, 37.6)
        val lat = frame.latitude(1234.5)
        val lon = frame.longitude(-987.6)
        assertEquals(1234.5, frame.y(lat), 1e-6)
        assertEquals(-987.6, frame.x(lon), 1e-6)
    }

    @Test
    fun `angle normalization`() {
        assertEquals(-170.0, normalizeAngleDeg(190.0), 1e-9)
        assertEquals(180.0, normalizeAngleDeg(-180.0), 1e-9)
        assertEquals(10.0, normalizeAngleDeg(370.0), 1e-9)
    }
}

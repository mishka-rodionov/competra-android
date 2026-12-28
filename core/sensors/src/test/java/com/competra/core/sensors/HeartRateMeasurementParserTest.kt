package com.competra.core.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeartRateMeasurementParserTest {

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `uint8 heart rate with contact and one RR interval - example from the spec`() {
        val m = HeartRateMeasurementParser.parse(bytes(0x16, 0x48, 0x40, 0x03))!!

        assertEquals(72, m.bpm)
        assertTrue(m.isContactSupported)
        assertTrue(m.isContactDetected)
        assertFalse(m.hasNoContact)
        assertNull(m.energyExpendedKj)
        assertEquals(listOf(0x0340), m.rrIntervals)
        assertEquals(812.5, m.rrIntervalsMs.single(), 1e-9)
    }

    @Test
    fun `uint16 heart rate is little-endian`() {
        val m = HeartRateMeasurementParser.parse(bytes(0x01, 0x2C, 0x01))!!

        assertEquals(300, m.bpm)
        assertFalse(m.isContactSupported)
        assertEquals(emptyList<Int>(), m.rrIntervals)
    }

    @Test
    fun `energy expended shifts the offset before RR intervals`() {
        // flags: uint8, energy, RR; bpm 150; energy 0x0102 = 258 кДж; RR 0x0300 и 0x0310.
        val m = HeartRateMeasurementParser.parse(bytes(0x18, 0x96, 0x02, 0x01, 0x00, 0x03, 0x10, 0x03))!!

        assertEquals(150, m.bpm)
        assertEquals(258, m.energyExpendedKj)
        assertEquals(listOf(0x0300, 0x0310), m.rrIntervals)
    }

    @Test
    fun `uint16 with energy and several RR intervals`() {
        val m = HeartRateMeasurementParser.parse(
            bytes(0x19, 0x9A, 0x00, 0x10, 0x00, 0x00, 0x02, 0x10, 0x02, 0x20, 0x02)
        )!!

        assertEquals(154, m.bpm)
        assertEquals(16, m.energyExpendedKj)
        assertEquals(listOf(0x0200, 0x0210, 0x0220), m.rrIntervals)
    }

    @Test
    fun `several RR intervals without energy - Polar H10 packet`() {
        val m = HeartRateMeasurementParser.parse(bytes(0x16, 0x50, 0xB8, 0x02, 0xC4, 0x02))!!

        assertEquals(80, m.bpm)
        assertEquals(listOf(0x02B8, 0x02C4), m.rrIntervals)
        assertEquals(679.6875, m.rrIntervalsMs[0], 1e-9)
    }

    @Test
    fun `contact supported but not detected means no contact`() {
        val m = HeartRateMeasurementParser.parse(bytes(0x04, 0x00))!!

        assertTrue(m.isContactSupported)
        assertFalse(m.isContactDetected)
        assertTrue(m.hasNoContact)
    }

    @Test
    fun `contact bit without support flag is ignored`() {
        val m = HeartRateMeasurementParser.parse(bytes(0x02, 0x40))!!

        assertFalse(m.isContactSupported)
        assertFalse(m.hasNoContact)
        assertEquals(64, m.bpm)
    }

    @Test
    fun `truncated packets are rejected, odd trailing RR byte is dropped`() {
        assertNull(HeartRateMeasurementParser.parse(ByteArray(0)))
        assertNull(HeartRateMeasurementParser.parse(bytes(0x00)))
        assertNull(HeartRateMeasurementParser.parse(bytes(0x01, 0x48)))
        assertNull(HeartRateMeasurementParser.parse(bytes(0x08, 0x48, 0x01)))
        assertEquals(
            listOf(0x0340),
            HeartRateMeasurementParser.parse(bytes(0x10, 0x48, 0x40, 0x03, 0x05))!!.rrIntervals
        )
    }
}

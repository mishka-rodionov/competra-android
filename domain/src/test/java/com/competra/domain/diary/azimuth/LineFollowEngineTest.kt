package com.competra.domain.diary.azimuth

import com.competra.domain.models.diary.azimuth.AzimuthMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LineFollowEngineTest {

    private val t = AzimuthTestTracks

    /** Старт → КП1 в 400 м на север → финиш в 300 м на восток от КП1. */
    private val course = listOf(
        t.point("С", 0.0, 0.0),
        t.point("1", 0.0, 400.0),
        t.point("Ф", 300.0, 400.0)
    )

    private fun engine(mode: AzimuthMode = AzimuthMode.CORRIDOR) =
        LineFollowEngine(course, corridorHalfWidthMeters = 20, mode = mode, workoutStartedAtMs = t.STARTED_AT_MS)

    private fun LineFollowEngine.run(path: List<Triple<Int, Double, Double>>, accuracy: Double = 5.0): List<AzimuthEvent> =
        path.flatMap { (sec, x, y) -> onFix(t.fix(x, y, sec, accuracy)) }

    @Test
    fun `clean run on the lines takes every control without corridor signals`() {
        val engine = engine()
        val path = t.stand(0.0, 0.0, -1, 3).map { it.copy(first = it.first + 1) } +
            t.walk(listOf(0.0 to 0.0, 0.0 to 400.0, 300.0 to 400.0), speed = 4.0, fromSec = 4)
        val events = engine.run(path)

        val reached = events.filterIsInstance<AzimuthEvent.ControlReached>()
        assertEquals(listOf(0, 1, 2), reached.map { it.controlIndex })
        assertTrue(reached.first().isStart)
        assertTrue(reached.last().isFinish)
        assertTrue(events.last() is AzimuthEvent.CourseFinished)
        assertTrue(events.none { it is AzimuthEvent.CorridorLeft })
        assertEquals(AzimuthPhase.FINISHED, engine.state.phase)

        val legs = engine.results
        assertEquals(2, legs.size)
        assertEquals(400, legs[0].lengthMeters)
        assertEquals(300, legs[1].lengthMeters)
        legs.forEach { leg ->
            assertFalse(leg.isSkipped)
            assertTrue(abs(leg.finishMissMeters!!) <= 1)
            assertEquals(0, leg.outOfCorridorSeconds)
            assertNotNull(leg.startOffsetSeconds)
            assertTrue(leg.endOffsetSeconds!! > leg.startOffsetSeconds!!)
        }
        assertEquals(5.0, engine.medianAccuracyMeters!!, 1e-9)
    }

    @Test
    fun `parallel run 35 m to the right leaves the corridor and records the miss`() {
        val engine = engine()
        val path = listOf(Triple(0, 0.0, 0.0)) +
            t.walk(listOf(0.0 to 0.0, 35.0 to 60.0, 35.0 to 420.0, 0.0 to 400.0), speed = 4.0, fromSec = 0)
        val events = engine.run(path)

        val left = events.filterIsInstance<AzimuthEvent.CorridorLeft>()
        assertEquals(1, left.size)
        assertEquals(DeviationSide.RIGHT, left.single().side)
        assertEquals(DeviationSide.LEFT, left.single().side.correction)
        assertTrue(events.filterIsInstance<AzimuthEvent.OutOfCorridorReminder>().isNotEmpty())
        // После пересечения перпендикуляра коридор не проверяется — возврата не было.
        assertTrue(events.none { it is AzimuthEvent.CorridorReturned })

        val leg = engine.results.single()
        assertEquals(0, leg.legIndex)
        assertTrue("промах ${leg.finishMissMeters}", leg.finishMissMeters!! in 32..37)
        assertEquals(5.0, leg.angularErrorDeg!!, 0.6)
        assertTrue("макс. ${leg.maxDeviationMeters}", leg.maxDeviationMeters!! in 33..40)
        assertTrue(leg.meanDeviationMeters!! > 20)
        assertTrue(leg.outOfCorridorSeconds!! > 60)
        assertTrue(leg.searchSeconds!! in 1..20)
        assertEquals(AzimuthPhase.AT_CONTROL, engine.state.phase)
        assertEquals(1, engine.state.controlIndex)
    }

    @Test
    fun `short excursion beyond the border does not trigger the signal`() {
        val engine = engine()
        val path = listOf(Triple(0, 0.0, 0.0)) +
            t.walk(listOf(0.0 to 0.0, 0.0 to 100.0), 4.0, 0) +
            // Один фикс за границей — защита от скачка GPS (3 с).
            listOf(Triple(26, 40.0, 104.0)) +
            t.walk(listOf(0.0 to 108.0, 0.0 to 200.0), 4.0, 27)
        val events = engine.run(path, accuracy = 4.0)
        assertTrue(events.none { it is AzimuthEvent.CorridorLeft })
    }

    @Test
    fun `return to the corridor uses hysteresis`() {
        val engine = engine()
        val path = listOf(Triple(0, 0.0, 0.0)) +
            t.walk(listOf(0.0 to 0.0, -40.0 to 80.0, -40.0 to 160.0, -10.0 to 200.0, -10.0 to 260.0), 4.0, 0)
        val events = engine.run(path)
        val left = events.filterIsInstance<AzimuthEvent.CorridorLeft>().single()
        assertEquals(DeviationSide.LEFT, left.side)
        assertEquals(1, events.count { it is AzimuthEvent.CorridorReturned })
        assertFalse(engine.state.isOutOfCorridor)
    }

    @Test
    fun `skip closes the leg without a miss and starts the next one from here`() {
        val engine = engine()
        engine.run(listOf(Triple(0, 0.0, 0.0)) + t.walk(listOf(0.0 to 0.0, 0.0 to 200.0), 4.0, 0))
        val events = engine.skipControl(t.STARTED_AT_MS + 60_000L)

        val finished = events.filterIsInstance<AzimuthEvent.LegFinished>().single().result
        assertTrue(finished.isSkipped)
        assertNull(finished.finishMissMeters)
        assertNull(finished.angularErrorDeg)
        assertEquals(1, events.filterIsInstance<AzimuthEvent.LegStarted>().single().legIndex)
        assertEquals(AzimuthPhase.ON_LEG, engine.state.phase)
        // Следующий перегон — от текущего места к финишу, а не от КП1.
        val length = engine.state.legLengthMeters!!
        assertTrue("длина $length", length in 340.0..380.0)
    }

    @Test
    fun `skipping the last control finishes the course`() {
        val engine = engine()
        engine.run(listOf(Triple(0, 0.0, 0.0)) + t.walk(listOf(0.0 to 0.0, 0.0 to 400.0, 100.0 to 400.0), 4.0, 0))
        val events = engine.skipControl(t.STARTED_AT_MS + 200_000L)
        assertTrue(events.last() is AzimuthEvent.CourseFinished)
        assertEquals(2, engine.results.size)
        assertEquals(1, engine.state.skippedLegs)
    }

    @Test
    fun `poor GPS silences hints and marks the leg`() {
        val engine = engine()
        val events = mutableListOf<AzimuthEvent>()
        events += engine.run(listOf(Triple(0, 0.0, 0.0)) + t.walk(listOf(0.0 to 0.0, 0.0 to 100.0), 4.0, 0))
        // 12 с фиксы с точностью 40 м.
        for (sec in 26..37) events += engine.onFix(t.fix(0.0, 100.0 + (sec - 25) * 4.0, sec, accuracy = 40.0))
        assertTrue(events.contains(AzimuthEvent.GpsLost))
        assertEquals(AzimuthGpsStatus.POOR, engine.state.gpsStatus)
        events += engine.run(t.walk(listOf(0.0 to 150.0, 0.0 to 400.0), 4.0, 38))
        assertTrue(events.contains(AzimuthEvent.GpsRestored))
        assertTrue(engine.results.first().hasPoorGps)
    }

    @Test
    fun `no fixes at all reports lost GPS on tick`() {
        val engine = engine()
        assertTrue(engine.onTick(t.STARTED_AT_MS + 5_000L).isEmpty())
        assertEquals(listOf(AzimuthEvent.GpsLost), engine.onTick(t.STARTED_AT_MS + 10_000L))
        assertTrue(engine.onTick(t.STARTED_AT_MS + 11_000L).isEmpty())
    }

    @Test
    fun `coach warns early when leaving the control at a wrong angle`() {
        val engine = engine(AzimuthMode.COACH)
        // 20° вправо от перегона: на 40 м — 14,6 м вбок, ещё в коридоре.
        val path = listOf(Triple(0, 0.0, 0.0)) + t.walk(listOf(0.0 to 0.0, 17.1 to 47.0), 3.0, 0)
        val events = engine.run(path, accuracy = 3.0)
        val warning = events.filterIsInstance<AzimuthEvent.DirectionWarning>().first()
        assertEquals(DirectionWarningReason.EARLY_CHECK, warning.reason)
        assertEquals(DeviationSide.RIGHT, warning.side)
        assertTrue(events.none { it is AzimuthEvent.CorridorLeft })
    }

    @Test
    fun `corridor mode gives no direction warnings`() {
        val engine = engine(AzimuthMode.CORRIDOR)
        val path = listOf(Triple(0, 0.0, 0.0)) + t.walk(listOf(0.0 to 0.0, 17.1 to 47.0), 3.0, 0)
        assertTrue(engine.run(path, accuracy = 3.0).none { it is AzimuthEvent.DirectionWarning })
    }

    @Test
    fun `manual finish closes the current leg as skipped`() {
        val engine = engine()
        engine.run(listOf(Triple(0, 0.0, 0.0)) + t.walk(listOf(0.0 to 0.0, 0.0 to 200.0), 4.0, 0))
        val events = engine.finish(t.STARTED_AT_MS + 70_000L)
        assertTrue(events.filterIsInstance<AzimuthEvent.LegFinished>().single().result.isSkipped)
        assertEquals(AzimuthPhase.FINISHED, engine.state.phase)
        assertTrue(engine.onFix(t.fix(0.0, 210.0, 71)).isEmpty())
    }

    @Test
    fun `leg does not start until the runner leaves the control forward`() {
        val engine = engine()
        val events = engine.run(listOf(Triple(0, 0.0, 0.0)) + t.walk(listOf(0.0 to 0.0, 0.0 to -40.0), 2.0, 0))
        assertTrue(events.none { it is AzimuthEvent.LegStarted })
        assertEquals(AzimuthPhase.AT_CONTROL, engine.state.phase)
    }

    @Test
    fun `resume after pause restarts the no-GPS countdown`() {
        val engine = engine()
        engine.run(listOf(Triple(0, 0.0, 0.0)) + t.walk(listOf(0.0 to 0.0, 0.0 to 100.0), 4.0, 0))
        // Пауза 60 с: фиксов нет, тики не идут.
        engine.resume(t.STARTED_AT_MS + 85_000L)
        assertTrue(engine.onTick(t.STARTED_AT_MS + 86_000L).isEmpty())
        assertEquals(listOf(AzimuthEvent.GpsLost), engine.onTick(t.STARTED_AT_MS + 95_000L))
    }
}

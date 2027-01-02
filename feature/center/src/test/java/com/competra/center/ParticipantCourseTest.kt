package com.competra.center

import com.competra.center.data.splits.participantCourse
import com.competra.domain.models.Coordinates
import com.competra.domain.models.orienteering.ControlPoint
import com.competra.domain.models.orienteering.CourseFormat
import com.competra.domain.models.orienteering.Distance
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.PunchingSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Дистанция для сплитов участника у организатора — [participantCourse]. */
class ParticipantCourseTest {

    private val format = CourseFormat(OrienteeringDirection.FORWARD)
    private val distance = Distance(
        competitionId = "c1",
        lengthMeters = 3000,
        climbMeters = 50,
        controlsCount = 2,
        controlPoints = listOf(ControlPoint(31), ControlPoint(32)),
    )

    @Test
    fun `станции дистанции важнее станций системы отметки`() {
        val course = participantCourse(
            distance.copy(startControlPoint = 1, finishControlPoint = 99, startPosition = Coordinates(55.0, 37.0)),
            PunchingSystem.SPORTIDUINO,
            format
        )
        assertEquals(listOf(31, 32, 99), course.controlNumbers)
        assertEquals(1, course.startControlPoint)
        assertEquals(55.0, course.startPoint?.latitude)
    }

    @Test
    fun `незаданные станции берутся из системы отметки`() {
        val course = participantCourse(distance, PunchingSystem.SPORTIDUINO, format)
        assertEquals(listOf(31, 32, 245), course.controlNumbers)
        assertEquals(240, course.startControlPoint)
        assertNull(course.startPoint)
    }

    @Test
    fun `система отметки неизвестна - только КП дистанции`() {
        val course = participantCourse(distance, null, format)
        assertEquals(listOf(31, 32), course.controlNumbers)
        assertNull(course.startControlPoint)
    }
}

package com.competra.domain.diary.azimuth

import com.competra.domain.models.Coordinates
import com.competra.domain.models.diary.azimuth.TrainingCourseSource
import com.competra.domain.models.orienteering.ControlPoint
import com.competra.domain.models.orienteering.ControlPointRole
import com.competra.domain.models.orienteering.Distance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrainingCourseFactoryTest {

    private fun distance(
        controls: List<ControlPoint>,
        start: Coordinates? = Coordinates(
        55.0,
        37.0
    ),
        finish: Coordinates? = Coordinates(55.01, 37.01)
    ) =
        Distance(
            remoteId = 77, competitionId = "c", name = "М21", lengthMeters = 5000, climbMeters = 50,
            controlsCount = controls.size, controlPoints = controls, startPosition = start, finishPosition = finish
        )

    @Test
    fun `copies start, controls and finish`() {
        val course = TrainingCourseFactory.fromDistance(
            distance(
                listOf(
                    ControlPoint(31, latitude = 55.001, longitude = 37.001),
                    ControlPoint(32, latitude = 55.002, longitude = 37.002)
                )
            ),
            "Кубок"
        )!!
        assertEquals(listOf("С", "31", "32", "Ф"), course.points.map { it.label })
        assertEquals("Кубок — М21", course.name)
        assertEquals(TrainingCourseSource.COMPETITION_DISTANCE, course.source)
        assertEquals(77L, course.sourceDistanceRemoteId)
        assertEquals(3, course.legsCount)
    }

    @Test
    fun `hidden coordinates make the distance unavailable`() {
        assertNull(TrainingCourseFactory.fromDistance(distance(listOf(ControlPoint(31))), null))
        assertNull(
            TrainingCourseFactory.fromDistance(
                distance(listOf(ControlPoint(31, latitude = 1.0, longitude = 2.0)), start = null),
                null
            )
        )
    }

    @Test
    fun `observation controls are skipped and missing finish ends at last control`() {
        val course = TrainingCourseFactory.fromDistance(
            distance(
                listOf(
                    ControlPoint(31, latitude = 55.001, longitude = 37.001),
                    ControlPoint(40, role = ControlPointRole.OBSERVATION),
                    ControlPoint(32, latitude = 55.002, longitude = 37.002)
                ),
                finish = null
            ),
            null
        )!!
        assertEquals(listOf("С", "31", "32"), course.points.map { it.label })
    }

    @Test
    fun `manual labels`() {
        assertEquals(listOf("С", "1", "2", "Ф"), TrainingCourseFactory.manualLabels(4))
        assertEquals(listOf("С", "Ф"), TrainingCourseFactory.manualLabels(2))
    }
}

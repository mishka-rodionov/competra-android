package com.competra.domain.diary.azimuth

import com.competra.domain.models.diary.azimuth.CoursePoint
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.models.diary.azimuth.TrainingCourseSource
import com.competra.domain.models.orienteering.ControlPointRole
import com.competra.domain.models.orienteering.Distance

/** Создание тренировочной дистанции из других источников. */
object TrainingCourseFactory {

    /** Подпись старта. */
    const val START_LABEL = "С"

    /** Подпись финиша. */
    const val FINISH_LABEL = "Ф"

    /**
     * Точки дистанции соревнования для тренировки: старт, КП по порядку, финиш. `null` — у старта или
     * хотя бы одного КП нет координат (до старта соревнования сервер их не отдаёт). КП наблюдения
     * (без станции) пропускаются; финиш без координат — дистанция кончается последним КП.
     */
    fun pointsOf(distance: Distance): List<CoursePoint>? {
        val start = distance.startPosition ?: return null
        val controls = distance.controlPoints.filter { it.role != ControlPointRole.OBSERVATION && it.role != ControlPointRole.START }
        if (controls.isEmpty()) return null
        val controlPoints = controls.map { cp ->
            val lat = cp.latitude ?: return null
            val lon = cp.longitude ?: return null
            CoursePoint(if (cp.role == ControlPointRole.FINISH) FINISH_LABEL else cp.number.toString(), lat, lon)
        }
        val finish = distance.finishPosition
            ?.takeIf { controls.none { it.role == ControlPointRole.FINISH } }
            ?.let { CoursePoint(FINISH_LABEL, it.latitude, it.longitude) }
        return listOf(CoursePoint(START_LABEL, start.latitude, start.longitude)) + controlPoints + listOfNotNull(finish)
    }

    /** Можно ли тренироваться на дистанции соревнования. */
    fun canTrainOn(distance: Distance): Boolean = pointsOf(distance) != null

    /**
     * Тренировочная дистанция с дистанции соревнования: точки копируются, карта — ссылкой на тот же файл.
     *
     * @param competitionName Название соревнования — для названия тренировочной дистанции.
     */
    fun fromDistance(distance: Distance, competitionName: String?): TrainingCourse? {
        val points = pointsOf(distance) ?: return null
        val name = listOfNotNull(competitionName?.takeIf { it.isNotBlank() }, distance.name?.takeIf { it.isNotBlank() })
            .joinToString(" — ")
            .ifBlank { "Дистанция соревнования" }
        return TrainingCourse(
            name = name,
            points = points,
            map = distance.map,
            source = TrainingCourseSource.COMPETITION_DISTANCE,
            sourceDistanceRemoteId = distance.remoteId
        )
    }

    /** Подписи точек, расставленных вручную: «С», 1, 2, … и «Ф» у последней. */
    fun manualLabels(count: Int): List<String> = List(count) { index ->
        when {
            index == 0 -> START_LABEL
            index == count - 1 && count >= 2 -> FINISH_LABEL
            else -> index.toString()
        }
    }
}

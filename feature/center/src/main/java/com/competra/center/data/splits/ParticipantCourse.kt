package com.competra.center.data.splits

import com.competra.domain.models.orienteering.ControlPoint
import com.competra.domain.models.orienteering.CourseFormat
import com.competra.domain.models.orienteering.Distance
import com.competra.domain.models.orienteering.PunchingSystem
import com.competra.domain.models.orienteering.expectedSequence
import com.competra.domain.models.orienteering.startPoint

/**
 * Дистанция участника для таблицы сплитов: с ней видны пропущенные КП, порядок взятия и темп.
 *
 * @property controlPoints КП по порядку вместе с финишной станцией.
 * @property startControlPoint Код стартовой станции — её отметка не считается лишней.
 * @property startPoint Точка старта с координатами — начало первого перегона; null — координаты неизвестны.
 * @property format Формат, по которому считается результат группы.
 */
data class ParticipantCourse(
    val controlPoints: List<ControlPoint>,
    val startControlPoint: Int?,
    val startPoint: ControlPoint?,
    val format: CourseFormat
) {
    /** Номера КП по порядку дистанции. */
    val controlNumbers: List<Int> get() = controlPoints.map { it.number }
}

/**
 * Дистанция [distance] для показа сплитов. Станции, не заданные у дистанции, берутся из системы отметки
 * [punchingSystem] — так же, как при считывании чипа.
 */
fun participantCourse(distance: Distance, punchingSystem: PunchingSystem?, format: CourseFormat): ParticipantCourse =
    ParticipantCourse(
        controlPoints = distance.copy(
            finishControlPoint = distance.finishControlPoint ?: punchingSystem?.defaultFinishStationCode
        ).expectedSequence(),
        startControlPoint = distance.startControlPoint ?: punchingSystem?.defaultStartStationCode,
        startPoint = distance.startPoint(),
        format = format
    )

package com.competra.center.presentation.read_card

import com.competra.designsystem.components.DSSplitMark
import com.competra.designsystem.components.DSSplitRow
import com.competra.domain.models.orienteering.ControlPoint
import com.competra.domain.models.orienteering.controlPointDistanceMeters
import com.competra.domain.models.orienteering.paceMinPerKm
import com.competra.utils.orienteering.toPace
import com.competra.utils.orienteering.toSplitTime

/**
 * Строки таблицы сплитов из размеченных отметок чипа, порядок сохраняется.
 *
 * Темп считается по координатам соседних КП дистанции; у первого КП предыдущая точка — [startPoint].
 * В формате «по выбору» порядок посещения произвольный, и перегон между соседними по списку КП не
 * соответствует реальному пути участника — темпа там нет.
 */
internal fun splitRows(
    items: List<SplitDisplayItem>,
    startTime: Long,
    labels: SplitCourseLabels,
    coursePoints: List<ControlPoint> = emptyList(),
    startPoint: ControlPoint? = null
): List<DSSplitRow> {
    // Сплит считается от предыдущей фактической отметки, кроме сделанных до старта.
    var previousTimestamp = startTime
    return items.map { item ->
        when (item) {
            is SplitDisplayItem.Actual -> {
                val legMillis = item.split.timestamp - previousTimestamp
                if (!item.isPreStart) previousTimestamp = item.split.timestamp
                DSSplitRow(
                    controlPoint = item.split.controlPoint.toString(),
                    leg = if (item.isPreStart) NO_TIME else legMillis.toSplitTime(),
                    total = if (item.isExtra || item.isPreStart) {
                        NO_TIME
                    } else {
                        (item.split.timestamp - startTime).toSplitTime()
                    },
                    punchOrder = (item.chipIndex + 1).toString(),
                    courseOrder = item.courseOrder(labels),
                    pace = item.distanceOrdinal
                        ?.takeIf { labels.byChoiceMarker == null }
                        ?.let { legPace(it, legMillis, coursePoints, startPoint) },
                    mark = item.mark()
                )
            }
            is SplitDisplayItem.Missed -> DSSplitRow(
                controlPoint = item.cpNumber.toString(),
                punchOrder = NO_TIME,
                courseOrder = labels.byChoiceMarker?.invoke(item.cpNumber) ?: item.distanceOrdinal.toString(),
                mark = DSSplitMark.MISSED
            )
        }
    }
}

private fun SplitDisplayItem.Actual.courseOrder(labels: SplitCourseLabels): String = when {
    labels.byChoiceMarker != null -> labels.byChoiceMarker.invoke(split.controlPoint)
    distanceOrdinal != null -> distanceOrdinal.toString()
    isPreStart -> labels.preStart
    isStartPunch -> labels.start
    else -> ""
}

private fun SplitDisplayItem.Actual.mark(): DSSplitMark = when {
    isPreStart -> DSSplitMark.PRE_START
    isExtra -> DSSplitMark.EXTRA
    isOutOfOrder -> DSSplitMark.OUT_OF_ORDER
    isStartPunch -> DSSplitMark.START
    else -> DSSplitMark.NORMAL
}

/** Темп на перегоне к КП с порядковым номером [ordinal] (с единицы); null — нет координат. */
private fun legPace(
    ordinal: Int,
    legMillis: Long,
    coursePoints: List<ControlPoint>,
    startPoint: ControlPoint?
): String? {
    val legMeters = controlPointDistanceMeters(
        if (ordinal == 1) startPoint else coursePoints.getOrNull(ordinal - 2),
        coursePoints.getOrNull(ordinal - 1)
    )
    return paceMinPerKm(legMillis / MILLIS_IN_SECOND, legMeters)?.toPace()
}

private const val NO_TIME = "—"
private const val MILLIS_IN_SECOND = 1000

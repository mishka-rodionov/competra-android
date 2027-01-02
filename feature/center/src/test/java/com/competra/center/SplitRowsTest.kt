package com.competra.center

import com.competra.center.presentation.read_card.SplitCourseLabels
import com.competra.center.presentation.read_card.SplitDisplayItem
import com.competra.center.presentation.read_card.splitRows
import com.competra.designsystem.components.DSSplitMark
import com.competra.domain.models.orienteering.SplitTime
import com.competra.utils.orienteering.toSplitTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Строки общей таблицы сплитов из размеченных отметок чипа — [splitRows]. */
class SplitRowsTest {

    private val labels = SplitCourseLabels(start = "Старт", preStart = "До ст.")

    private fun punch(cp: Int, second: Long, index: Int) = SplitDisplayItem.Actual(
        split = SplitTime(cp, second * 1000),
        chipIndex = index,
        isExtra = false
    )

    @Test
    fun `leg counts from the previous punch, total from the start`() {
        val rows = splitRows(
            items = listOf(
                punch(31, 160, 0).copy(distanceOrdinal = 1),
                punch(32, 250, 1).copy(distanceOrdinal = 2)
            ),
            startTime = 100_000,
            labels = labels
        )
        assertEquals(listOf(60_000L.toSplitTime(), 90_000L.toSplitTime()), rows.map { it.leg })
        assertEquals(listOf(60_000L.toSplitTime(), 150_000L.toSplitTime()), rows.map { it.total })
        assertEquals(listOf("1", "2"), rows.map { it.courseOrder })
        assertNull(rows.first().pace)
    }

    @Test
    fun `punch before the start has no time and does not shift the first leg`() {
        val rows = splitRows(
            items = listOf(
                punch(245, 40, 0).copy(isPreStart = true),
                punch(31, 160, 1).copy(distanceOrdinal = 1)
            ),
            startTime = 100_000,
            labels = labels
        )
        assertEquals(listOf("—", "—", "До ст."), rows[0].run { listOf(leg, total, courseOrder) })
        assertEquals(DSSplitMark.PRE_START, rows[0].mark)
        assertEquals(60_000L.toSplitTime(), rows[1].leg)
    }

    @Test
    fun `extra punch keeps its leg but has no total, missed control has neither`() {
        val rows = splitRows(
            items = listOf(
                punch(55, 160, 0).copy(isExtra = true),
                SplitDisplayItem.Missed(cpNumber = 32, distanceOrdinal = 2),
                punch(33, 250, 1).copy(distanceOrdinal = 3)
            ),
            startTime = 100_000,
            labels = labels
        )
        assertEquals(60_000L.toSplitTime() to "—", rows[0].leg to rows[0].total)
        assertEquals(DSSplitMark.EXTRA, rows[0].mark)
        assertEquals(
            listOf("32", "—", "2", "", ""),
            rows[1].run { listOf(controlPoint, punchOrder, courseOrder, leg, total) }
        )
        assertEquals(DSSplitMark.MISSED, rows[1].mark)
        // Пропущенный КП не сбивает отсчёт следующего перегона.
        assertEquals(90_000L.toSplitTime(), rows[2].leg)
    }

    @Test
    fun `free order course shows the marker instead of the position`() {
        val rows = splitRows(
            items = listOf(
                punch(31, 160, 0).copy(distanceOrdinal = 1),
                SplitDisplayItem.Missed(cpNumber = 42, distanceOrdinal = 2)
            ),
            startTime = 100_000,
            labels = SplitCourseLabels(start = "Старт", preStart = "До ст.") { cp -> "${cp / 10}" }
        )
        assertEquals(listOf("3", "4"), rows.map { it.courseOrder })
    }

    @Test
    fun `highlight priority is pre-start, extra, out of order, start`() {
        val all = punch(31, 160, 0).copy(isPreStart = true, isExtra = true, isOutOfOrder = true, isStartPunch = true)
        val items = listOf(
            all,
            all.copy(isPreStart = false),
            all.copy(isPreStart = false, isExtra = false),
            all.copy(isPreStart = false, isExtra = false, isOutOfOrder = false)
        )
        assertEquals(
            listOf(DSSplitMark.PRE_START, DSSplitMark.EXTRA, DSSplitMark.OUT_OF_ORDER, DSSplitMark.START),
            splitRows(items, startTime = 100_000, labels = labels).map { it.mark }
        )
    }
}

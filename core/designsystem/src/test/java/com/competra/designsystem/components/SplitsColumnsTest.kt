package com.competra.designsystem.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Раскладка таблицы сплитов: что показать колонками, а что — под строкой. */
class SplitsColumnsTest {

    private val gap = 8.dp

    private val full = SplitsColumns(
        punchOrder = 40.dp,
        punchOrderShort = 20.dp,
        courseOrder = 40.dp,
        controlPoint = 30.dp,
        leg = 50.dp,
        legWithPace = 60.dp,
        total = 70.dp
    )

    private fun shownWidth(widths: SplitsWidths): Dp = widths.total(gap)

    @Test
    fun `all columns are shown when they fit`() {
        // 40 + 40 + 30 + 60 + 70 и четыре промежутка по 8.
        val widths = full.fit(272.dp)
        assertEquals(SplitsLayout.WIDE, widths.layout)
        assertEquals(40.dp, widths.courseOrder)
    }

    @Test
    fun `course order and pace go below when space is short`() {
        val widths = full.fit(271.dp)
        assertEquals(SplitsLayout.STACKED, widths.layout)
        assertEquals(0.dp, widths.courseOrder)
    }

    @Test
    fun `total time goes below when even fewer columns fit`() {
        // Без «Дист» и темпа нужно 20 + 30 + 50 + 70 и три промежутка по 8.
        assertEquals(SplitsLayout.STACKED, full.fit(194.dp).layout)
        val widths = full.fit(193.dp)
        assertEquals(SplitsLayout.NARROW, widths.layout)
        assertEquals(0.dp, widths.total)
    }

    @Test
    fun `spare space is shared and fills the row`() {
        listOf(400.dp, 230.dp, 180.dp).forEach { available ->
            assertEquals(available.value, shownWidth(full.fit(available)).value, 0.01f)
        }
    }

    @Test
    fun `columns never get narrower than their numbers`() {
        val widths = full.fit(50.dp)
        assertEquals(SplitsLayout.NARROW, widths.layout)
        assertEquals(30.dp, widths.controlPoint)
        assertEquals(50.dp, widths.leg)
    }

    @Test
    fun `values of the same shape are measured once`() =
        assertEquals(setOf("00:00", "0:00:00", "—"), listOf("12:34", "56:07", "1:02:03", "—").numberShapes())
}

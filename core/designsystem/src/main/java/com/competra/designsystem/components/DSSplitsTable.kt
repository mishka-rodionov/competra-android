package com.competra.designsystem.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.DSPreviewTheme
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens

/**
 * Таблица сплитов участника. Ширина колонок — по самому длинному значению, числа не переносятся и не обрезаются.
 * Когда при крупном шрифте места не хватает, часть колонок уходит мелкой строкой под значения.
 *
 * Краткий вид — КП, сплит, время. Полный ([isFull]) — для организатора: ещё порядок взятия, место по дистанции,
 * темп и подсветка нарушений. Легенду к подсветке рисует экран.
 *
 * @param rows Строки в порядке показа.
 * @param isFull Полный вид.
 * @param courseColumn Что показывает колонка [DSSplitRow.courseOrder].
 * @param horizontalPadding Боковые отступы строк: подсветка идёт до краёв таблицы.
 * @param onEdit Правка отметки, номер строки в [rows]; null — без кнопки.
 * @param onCredit Засчитать пропущенный КП, номер строки в [rows]; null — без кнопки.
 */
@Suppress("LongParameterList") // Обязательны только строки: остальное нужно лишь полному виду.
@Composable
fun DSSplitsTable(
    rows: List<DSSplitRow>,
    modifier: Modifier = Modifier,
    isFull: Boolean = false,
    courseColumn: DSSplitsCourseColumn = DSSplitsCourseColumn.ORDER,
    horizontalPadding: Dp = 0.dp,
    onEdit: ((Int) -> Unit)? = null,
    onCredit: ((Int) -> Unit)? = null
) {
    val styles = splitsStyles(isFull)
    val columns = rememberSplitsColumns(rows, isFull, courseColumn, styles)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // Кнопка правки стоит за колонками и отнимает у них место; её поле заменяет часть отступа справа.
        val editWidth = if (onEdit != null) Dimens.SIZE_TRIPLE.dp else 0.dp
        val endPadding = if (onEdit != null) Dimens.SIZE_QUARTER.dp else horizontalPadding
        val widths = columns.fit(maxWidth - horizontalPadding - endPadding - editWidth)
        val rowModifier = Modifier.fillMaxWidth().padding(start = horizontalPadding, end = endPadding)
        val table = SplitsTableSpec(widths, styles, courseColumn, rowModifier)
        Column {
            SplitsHeader(table)
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
                if (row.mark == DSSplitMark.MISSED) {
                    MissedSplitRow(row, table, onCredit?.let { { it(index) } })
                } else {
                    SplitRow(row, table, onEdit?.let { { it(index) } })
                }
            }
        }
    }
}

private val previewRows = listOf(
    DSSplitRow("31", "2:15", "2:15", punchOrder = "1", courseOrder = "1", pace = "6:40"),
    DSSplitRow("240", "12:48", "15:03", punchOrder = "2", courseOrder = "3", mark = DSSplitMark.OUT_OF_ORDER),
    DSSplitRow("99", "1:10", "—", punchOrder = "3", mark = DSSplitMark.EXTRA),
    DSSplitRow("34", "48:31", "1:04:44", punchOrder = "4", courseOrder = "4", pace = "11:05"),
    DSSplitRow("32", punchOrder = "—", courseOrder = "2", mark = DSSplitMark.MISSED)
)

@DSPreviews
@Composable
private fun DSSplitsTablePreview() {
    DSPreviewTheme {
        DSSplitsTable(rows = previewRows.filter { it.mark == DSSplitMark.NORMAL }, horizontalPadding = 16.dp)
    }
}

@DSPreviews
@Composable
private fun DSSplitsTableFullPreview() {
    DSPreviewTheme {
        DSSplitsTable(rows = previewRows, isFull = true, horizontalPadding = 16.dp, onEdit = {}, onCredit = {})
    }
}

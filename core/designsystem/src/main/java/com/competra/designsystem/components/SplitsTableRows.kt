package com.competra.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.semanticColors
import com.competra.designsystem.theme.Dimens
import com.competra.resources.R

@Composable
internal fun SplitsHeader(table: SplitsTableSpec) {
    val widths = table.widths
    val style = table.styles.header
    val color = MaterialTheme.colorScheme.onSurface
    val isWide = widths.layout == SplitsLayout.WIDE
    Row(
        modifier = table.rowModifier.padding(vertical = Dimens.SIZE_HALF.dp),
        horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP)
    ) {
        val punchOrder = if (isWide) R.string.splits_punch_order else R.string.splits_punch_order_short
        Cell(stringResource(punchOrder), widths.punchOrder, style, color)
        Cell(table.courseColumn.title(), widths.courseOrder, style, color)
        Cell(stringResource(R.string.splits_control_point), widths.controlPoint, style, color)
        Cell(stringResource(R.string.splits_leg), widths.leg, style, color, TextAlign.Center)
        Cell(stringResource(R.string.splits_total), widths.total, style, color, TextAlign.End)
    }
}

@Composable
internal fun SplitRow(row: DSSplitRow, table: SplitsTableSpec, onEdit: (() -> Unit)?) {
    val widths = table.widths
    val value = table.styles.value
    val colors = splitColors(row.mark)
    // У кнопки правки своя высота 48 dp: отступы меньше, чтобы таблица не стала выше.
    val verticalPadding = if (onEdit != null) Dimens.SIZE_QUARTER.dp else table.styles.verticalPadding
    Column(
        modifier = Modifier.background(colors.container).then(table.rowModifier).padding(vertical = verticalPadding)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Cell(row.punchOrder, widths.punchOrder, value, colors.text)
                Cell(row.courseOrder, widths.courseOrder, value.emphasized(row.mark), colors.courseOrder)
                Cell(row.controlPoint, widths.controlPoint, table.styles.controlPoint, colors.text)
                Column {
                    Cell(row.leg, widths.leg, value, colors.leg, TextAlign.Center)
                    if (row.pace != null && widths.layout == SplitsLayout.WIDE) {
                        val pace = stringResource(R.string.splits_pace, row.pace)
                        val color = MaterialTheme.colorScheme.onSurfaceVariant
                        Cell(pace, widths.leg, table.styles.pace, color, TextAlign.Center)
                    }
                }
                Cell(row.total, widths.total, value, colors.text, TextAlign.End)
            }
            if (onEdit != null) EditSplitButton(row.controlPoint, onEdit)
        }
        SplitDetails(row, table)
    }
}

@Composable
private fun EditSplitButton(controlPoint: String, onEdit: () -> Unit) {
    IconButton(onClick = onEdit) {
        Icon(
            imageVector = ImageVector.vectorResource(R.drawable.edit),
            contentDescription = stringResource(R.string.cd_edit_control_point, controlPoint),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Dimens.SIZE_BASE.dp)
        )
    }
}

/** Пропущенный КП: вместо времени — слово, рядом «Засчитать», а если тесно — под ним. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MissedSplitRow(row: DSSplitRow, table: SplitsTableSpec, onCredit: (() -> Unit)?) {
    val widths = table.widths
    val colors = splitColors(row.mark)
    Column(modifier = Modifier.background(colors.container).then(table.rowModifier).padding(vertical = 4.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = Dimens.SIZE_DOUBLE_HALF.dp)
        ) {
            Cell(row.punchOrder, widths.punchOrder, table.styles.value, colors.text)
            Cell(row.courseOrder, widths.courseOrder, table.styles.value, colors.text)
            Cell(row.controlPoint, widths.controlPoint, table.styles.controlPoint, colors.text)
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.splits_missed),
                    style = table.styles.value,
                    fontWeight = FontWeight.Bold,
                    color = colors.text,
                    maxLines = 1,
                    softWrap = false
                )
                if (onCredit != null) {
                    DSButton(
                        text = stringResource(R.string.splits_credit_action),
                        style = DSButtonStyle.TEXT,
                        size = DSButtonSize.COMPACT,
                        onClick = onCredit
                    )
                }
            }
        }
        SplitDetails(row, table)
    }
}

/** Значения колонок, которым не хватило места. */
@Composable
private fun SplitDetails(row: DSSplitRow, table: SplitsTableSpec) {
    val layout = table.widths.layout
    if (layout == SplitsLayout.WIDE) return
    val details = listOfNotNull(
        row.courseOrder.takeIf { it.isNotBlank() }?.let { table.courseColumn.detail(it) },
        row.pace?.let { stringResource(R.string.splits_detail_pace, it) },
        row.total.takeIf { layout == SplitsLayout.NARROW && it.isNotBlank() }
            ?.let { stringResource(R.string.splits_detail_total, it) }
    )
    if (details.isEmpty()) return
    Text(
        text = details.joinToString(separator = " · "),
        style = table.styles.pace,
        color = if (row.mark == DSSplitMark.NORMAL) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            splitColors(row.mark).courseOrder
        }
    )
}

/** Ячейка шириной [width]; у колонки, которой нет в раскладке, ширина нулевая — не рисуется ничего. */
@Composable
private fun Cell(
    text: String,
    width: Dp,
    style: TextStyle,
    color: Color,
    textAlign: TextAlign = TextAlign.Start
) {
    if (width <= 0.dp) return
    Text(
        text = text,
        style = style,
        color = color,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.width(width)
    )
}

@Composable
internal fun DSSplitsCourseColumn.title(): String = when (this) {
    DSSplitsCourseColumn.ORDER -> stringResource(R.string.splits_course_order)
    DSSplitsCourseColumn.SCORE -> stringResource(R.string.splits_score)
    DSSplitsCourseColumn.MARK -> ""
}

/** Значение колонки с пояснением: под строкой заголовка колонки уже не видно. Слова понятны и так. */
@Composable
private fun DSSplitsCourseColumn.detail(value: String): String = when {
    value.toIntOrNull() == null -> value
    this == DSSplitsCourseColumn.SCORE -> stringResource(R.string.splits_detail_score, value)
    else -> stringResource(R.string.splits_detail_course_order, value)
}

private fun TextStyle.emphasized(mark: DSSplitMark): TextStyle =
    if (mark == DSSplitMark.OUT_OF_ORDER) copy(fontWeight = FontWeight.Bold) else this

@Immutable
private class SplitColors(val container: Color, val text: Color, val courseOrder: Color, val leg: Color)

@Composable
private fun splitColors(mark: DSSplitMark): SplitColors {
    val scheme = MaterialTheme.colorScheme
    val semantic = semanticColors()
    fun same(container: Color, color: Color) = SplitColors(container, color, color, color)
    return when (mark) {
        DSSplitMark.NORMAL ->
            SplitColors(Color.Transparent, scheme.onSurface, scheme.onSurface, scheme.secondary)
        DSSplitMark.START ->
            SplitColors(scheme.primary.copy(alpha = 0.08f), scheme.onSurface, scheme.onSurface, scheme.secondary)
        DSSplitMark.PRE_START -> same(scheme.onSurfaceVariant.copy(alpha = 0.08f), scheme.onSurfaceVariant)
        DSSplitMark.OUT_OF_ORDER ->
            SplitColors(semantic.warningContainer, scheme.onSurface, semantic.warning, semantic.warning)
        DSSplitMark.EXTRA -> same(semantic.extraPunchContainer, semantic.extraPunch)
        DSSplitMark.MISSED -> same(semantic.missedPunchContainer, semantic.missedPunch)
    }
}

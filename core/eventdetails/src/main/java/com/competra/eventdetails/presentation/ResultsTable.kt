package com.competra.eventdetails.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.semanticColors
import com.competra.designsystem.components.clickRipple
import com.competra.designsystem.components.rememberColumnWidth
import com.competra.designsystem.theme.Dimens
import com.competra.designsystem.theme.tabularNumbers
import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.ParticipantWithResult
import com.competra.domain.models.orienteering.displayPlace
import com.competra.domain.models.orienteering.placeLabel
import com.competra.domain.models.orienteering.ranksByScore
import com.competra.resources.R

/**
 * Протокол группы: номер, участник, результат, место. Общий для результатов и онлайн-результатов.
 *
 * Ширина колонок — по самому длинному значению, числа не переносятся. Если фамилии остаётся слишком мало места
 * (крупный шрифт, узкий экран), результат и место уходят под неё.
 *
 * Для формата «по выбору» (BY_CHOICE) нажатие на строку отключено: порядок посещения КП не регламентирован, и
 * просмотр сплитов не имеет смысла. В score-О показываются очки и время вместе (победитель — по очкам), в
 * «по выбору» с минимумом КП — время.
 *
 * @param textStyle Стиль основных значений.
 */
@Suppress("LongParameterList") // Формат группы задают два поля, остальное — содержимое и вид.
@Composable
internal fun ResultsTable(
    participants: List<ParticipantWithResult>,
    direction: OrienteeringDirection,
    byChoiceMode: ByChoiceMode,
    textStyle: TextStyle,
    onParticipantClick: (ParticipantWithResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val showsScore = ranksByScore(direction, byChoiceMode)
    val rows = participants.map { item ->
        ResultRow(
            item = item,
            score = formatResultScore(item.result)
                .takeIf { showsScore && item.result?.status == ResultStatus.FINISHED },
            time = formatResultTime(item.result)
        )
    }
    val valueStyle = textStyle.tabularNumbers()
    val number = tableColumnWidth(R.string.results_number, rows.map { it.item.participant.startNumber }, valueStyle)
    val result = maxOf(
        tableColumnWidth(R.string.results_result, rows.map { it.score ?: it.time }, valueStyle),
        rememberColumnWidth(rows.filter { it.score != null }.map { it.time }, detailStyle())
    )
    // Первое место набрано жирным — по жирному и меряем.
    val place = tableColumnWidth(
        R.string.results_place,
        rows.map { it.item.placeLabel ?: NO_VALUE },
        valueStyle.copy(fontWeight = FontWeight.Bold)
    )
    BoxWithConstraints(modifier = modifier.fillMaxSize().padding(horizontal = Dimens.SIZE_BASE.dp)) {
        val nameWidth = maxWidth - number - result - place - TABLE_COLUMN_GAP * GAPS_BETWEEN_FOUR
        val table = ResultsTableSpec(number, result, place, nameWidth < minNameWidth(textStyle), valueStyle)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                ResultsTableHeader(table)
                HorizontalDivider()
            }
            items(rows) { row ->
                val isClickable = direction != OrienteeringDirection.BY_CHOICE
                ResultsTableRow(row, table, onClick = { onParticipantClick(row.item) }.takeIf { isClickable })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/** Участник и его результат готовым текстом. [score] — только в score-О у финишировавших. */
private class ResultRow(val item: ParticipantWithResult, val score: String?, val time: String)

/** Раскладка протокола. [isStacked] — результат и место стоят под фамилией. */
private class ResultsTableSpec(
    val number: Dp,
    val result: Dp,
    val place: Dp,
    val isStacked: Boolean,
    val valueStyle: TextStyle
)

@Composable
private fun ResultsTableHeader(table: ResultsTableSpec) {
    TableRow(modifier = Modifier.padding(vertical = Dimens.SIZE_TEN.dp)) {
        HeaderCell(R.string.results_number, Modifier.width(table.number))
        HeaderCell(R.string.results_participant, Modifier.weight(1f))
        if (!table.isStacked) {
            HeaderCell(R.string.results_result, Modifier.width(table.result))
            HeaderCell(R.string.results_place, Modifier.width(table.place), TextAlign.End)
        }
    }
}

@Composable
private fun ResultsTableRow(row: ResultRow, table: ResultsTableSpec, onClick: (() -> Unit)?) {
    val participant = row.item.participant
    val scheme = MaterialTheme.colorScheme
    val isFirst = row.item.result?.displayPlace == 1
    val placeColor = if (isFirst) semanticColors().firstPlace else scheme.onSurface
    val placeWeight = if (isFirst) FontWeight.Bold else FontWeight.Normal
    TableRow(
        modifier = Modifier
            .let { if (onClick != null) it.clickRipple(onClick = onClick) else it }
            .padding(vertical = Dimens.SIZE_HALFER.dp),
        verticalAlignment = if (table.isStacked) Alignment.Top else Alignment.CenterVertically
    ) {
        NumberCell(participant.startNumber, table.valueStyle, Modifier.width(table.number))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "${participant.lastName} ${participant.firstName}", style = table.valueStyle)
            if (table.isStacked) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_BASE.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    ResultTexts(row, table.valueStyle)
                    row.item.placeLabel?.let { label ->
                        // «ВК» понятно само, а числу без заголовка колонки нужна подпись.
                        val text = if (label.toIntOrNull() == null) {
                            label
                        } else {
                            stringResource(R.string.results_place_value, label)
                        }
                        NumberCell(text, table.valueStyle, color = placeColor, fontWeight = placeWeight)
                    }
                }
            }
        }
        if (!table.isStacked) {
            Column(modifier = Modifier.width(table.result)) { ResultTexts(row, table.valueStyle) }
            NumberCell(
                text = row.item.placeLabel ?: NO_VALUE,
                style = table.valueStyle,
                modifier = Modifier.width(table.place),
                color = placeColor,
                fontWeight = placeWeight,
                textAlign = TextAlign.End
            )
        }
    }
}

/** Очки и время мельче — в score-О, в остальных форматах только время или статус. */
@Composable
private fun ResultTexts(row: ResultRow, style: TextStyle) {
    val scheme = MaterialTheme.colorScheme
    if (row.score != null) {
        NumberCell(row.score, style)
        NumberCell(row.time, detailStyle(), color = scheme.onSurfaceVariant)
    } else {
        val isFinished = row.item.result?.status == ResultStatus.FINISHED
        NumberCell(row.time, style, color = if (isFinished) scheme.onSurface else scheme.onSurfaceVariant)
    }
}

private const val GAPS_BETWEEN_FOUR = 3
private const val NO_VALUE = "—"

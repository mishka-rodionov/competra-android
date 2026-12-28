package com.competra.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.CompetitionRun
import com.competra.domain.models.orienteering.RunStandingCell
import com.competra.domain.models.orienteering.RunStandingRow
import com.competra.domain.models.orienteering.RunStandings
import com.competra.utils.orienteering.toRaceTime

/**
 * Вкладки соревнования с заходами: «Итог» и каждый заход по порядку.
 *
 * @param selectedRunId выбранный заход; null — «Итог».
 */
@Composable
fun RunTabs(
    runs: List<CompetitionRun>,
    selectedRunId: String?,
    onSelect: (runId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
    ) {
        FilterChip(selected = selectedRunId == null, onClick = { onSelect(null) }, label = { Text("Итог") })
        runs.forEach { run ->
            FilterChip(
                selected = selectedRunId == run.id,
                onClick = { onSelect(run.id) },
                label = { Text(if (run.counted) run.title else "${run.title} (вне зачёта)") }
            )
        }
    }
}

/**
 * «Итог» соревнования с заходами: по группам — место, участник, время в каждом заходе (со штрафом)
 * и сумма. Место — только у тех, кто финишировал во всех зачётных заходах (docs/specs/labyrinth.md).
 */
@Composable
fun RunStandingsContent(standings: RunStandings, modifier: Modifier = Modifier) {
    val runsById = standings.runs.associateBy { it.id }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Dimens.SIZE_BASE.dp, vertical = Dimens.SIZE_HALF.dp)
    ) {
        if (standings.groups.all { it.rows.isEmpty() }) {
            item {
                Text(
                    "Результатов пока нет",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        standings.groups.filter { it.rows.isNotEmpty() }.forEach { group ->
            item(key = "g${group.groupId}") {
                Text(
                    group.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = Dimens.SIZE_BASE.dp, bottom = 4.dp)
                )
            }
            items(group.rows, key = { "g${group.groupId}_${it.participantId}" }) { row ->
                RunStandingRowView(row = row, runTitles = group.runIds.map { runsById[it]?.title.orEmpty() })
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun RunStandingRowView(row: RunStandingRow, runTitles: List<String>) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Text(
            text = row.rank?.toString() ?: if (row.isOutOfCompetition) "ВК" else "–",
            modifier = Modifier.width(32.dp),
            fontWeight = FontWeight.Bold
        )
        Column(modifier = Modifier.weight(1f)) {
            Text("${row.lastName} ${row.firstName}", style = MaterialTheme.typography.bodyLarge)
            Text(
                row.runs.zip(runTitles).joinToString("  ·  ") { (cell, title) -> "$title: ${runCellText(cell)}" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = if (row.status == ResultStatus.FINISHED) row.totalSeconds?.toRaceTime().orEmpty() else statusLabel(
                row.status
            ),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = Dimens.SIZE_HALF.dp)
        )
    }
}

/** Ячейка захода: «1:42», «1:42 (+0:30)», статус или «—» без результата. */
fun runCellText(cell: RunStandingCell): String = when (cell.status) {
    null -> "—"
    ResultStatus.FINISHED -> {
        val time = cell.totalTime?.toRaceTime().orEmpty()
        if (cell.penaltyTime > 0) "$time (+${cell.penaltyTime.toRaceTime()})" else time
    }
    else -> statusLabel(cell.status)
}

/** Короткая подпись статуса итога или захода. */
fun statusLabel(status: ResultStatus?): String = when (status) {
    ResultStatus.FINISHED -> ""
    ResultStatus.DSQ -> "снят"
    ResultStatus.OVERTIME -> "превышено КВ"
    ResultStatus.DNF -> "сошёл"
    ResultStatus.DNS -> "н/с"
    else -> "—"
}

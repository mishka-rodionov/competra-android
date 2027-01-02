package com.competra.center.presentation.chip_issue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.center.data.chip_issue.ChipIssueAction
import com.competra.center.data.chip_issue.ChipIssueRow
import com.competra.center.data.chip_issue.ChipIssueState
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.components.belowStatusBar
import com.competra.designsystem.theme.Dimens
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel

/**
 * «Выдача чипов» в режиме переиспользования (docs/specs/chip-reuse.md): касание участника → «Приложите
 * чип» → привязка; приложили чип без участника → «Кому выдать чип №N?».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChipIssueScreen(
    competitionId: String,
    viewModel: ChipIssueViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) { viewModel.load(competitionId) }
    LaunchedEffect(state.lastIssued) {
        if (state.lastIssued != null) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            DSTopBar(
                title = stringResource(R.string.screen_chip_issue_reuse),
                subtitle = state.competitionTitle
            )
            Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
                Text(
                    "Выберите участника и приложите чип — или сначала приложите чип. Чип вернётся в оборот, " +
                        "когда результат сохранят на финише.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Сейчас выдано: ${state.activeCount}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (state.runs.isNotEmpty()) {
                ChipRow {
                    Text("Заход:", style = MaterialTheme.typography.labelLarge)
                    state.runs.forEach { run ->
                        FilterChip(
                            selected = run.id == state.selectedRunId,
                            onClick = { viewModel.onAction(ChipIssueAction.SelectRun(run.id)) },
                            label = { Text(run.title) }
                        )
                    }
                }
            }
            state.lastIssued?.let { InfoCard(it, isError = false) }
            state.notClearedChip?.let { InfoCard(
                "Чип №$it не очищен — очистите на станции перед стартом",
                isError = true
            ) }
            state.notice?.let { InfoCard(
                it,
                isError = true,
                onClick = { viewModel.onAction(ChipIssueAction.DismissNotice) }
            ) }
            OutlinedTextField(
                value = state.query,
                onValueChange = { viewModel.onAction(ChipIssueAction.Search(it)) },
                label = { Text("Поиск по ФИО или номеру") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.SIZE_BASE.dp)
            )
            if (state.groups.size > 1) {
                ChipRow {
                    FilterChip(
                        selected = state.groupFilter == null,
                        onClick = { viewModel.onAction(ChipIssueAction.FilterGroup(null)) },
                        label = { Text("Все группы") }
                    )
                    state.groups.forEach { g ->
                        FilterChip(
                            selected = state.groupFilter == g.groupId,
                            onClick = { viewModel.onAction(ChipIssueAction.FilterGroup(g.groupId)) },
                            label = { Text(g.title) }
                        )
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(Dimens.SIZE_BASE.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.visibleRows, key = { it.participant.id }) { row ->
                    IssueRowCard(row, now = state.now, onClick = {
                        viewModel.onAction(ChipIssueAction.SelectParticipant(row.participant.id))
                    })
                }
            }
        }
    }

    val selected = state.rows.firstOrNull { it.participant.id == state.selectedParticipantId }
    if (selected != null) {
        ModalBottomSheet(
            modifier = Modifier.belowStatusBar(),
            onDismissRequest = { viewModel.onAction(ChipIssueAction.CancelSelection) }
        ) {
            Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
                Text("Приложите чип", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${selected.participant.lastName} ${selected.participant.firstName} · ${selected.groupTitle}")
                Spacer(Modifier.height(24.dp))
                TextButton(onClick = { viewModel.onAction(ChipIssueAction.CancelSelection) }) { Text("Отмена") }
            }
        }
    }
    state.pendingChip?.let { chip -> PendingChipSheet(chip, state, viewModel) }
    state.reassign?.let { request ->
        AlertDialog(
            onDismissRequest = { viewModel.onAction(ChipIssueAction.DismissReassign) },
            title = { Text("Перепривязать чип?") },
            text = {
                val minutes = (System.currentTimeMillis() - request.issuedAt) / 60_000
                Text("Чип №${request.chipNumber} сейчас у ${request.currentHolder} (выдан $minutes мин назад).")
            },
            confirmButton = { TextButton(
                onClick = { viewModel.onAction(ChipIssueAction.ConfirmReassign) }
            ) { Text("Перепривязать") } },
            dismissButton = { TextButton(
                onClick = { viewModel.onAction(ChipIssueAction.DismissReassign) }
            ) { Text("Отмена") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PendingChipSheet(chip: Long, state: ChipIssueState, viewModel: ChipIssueViewModel) {
    var query by remember(chip) { mutableStateOf("") }
    ModalBottomSheet(
        modifier = Modifier.belowStatusBar(),
        onDismissRequest = { viewModel.onAction(ChipIssueAction.CancelSelection) }
    ) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
            Text("Кому выдать чип №$chip?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Поиск по ФИО или номеру") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val q = query.trim().lowercase()
            LazyColumn(
                modifier = Modifier.height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(
                    state.rows.filter { !it.hasResult && (q.isEmpty() || it.searchText.contains(q)) },
                    key = { it.participant.id }
                ) { row ->
                    IssueRowCard(row, now = state.now, onClick = {
                        viewModel.onAction(ChipIssueAction.IssuePendingChipTo(row.participant.id))
                    })
                }
            }
        }
    }
}

@Composable
private fun IssueRowCard(row: ChipIssueRow, now: Long, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${row.participant.lastName} ${row.participant.firstName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    listOfNotNull(
                        row.groupTitle,
                        row.participant.startNumber.takeIf { it.isNotBlank() }?.let { "№$it" }
                    )
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val status = when {
                row.hasResult -> "результат"
                row.chipNumber != null -> "чип №${row.chipNumber} · ${(now - (row.issuedAt ?: now)) / 60_000} мин"
                else -> "без чипа"
            }
            Text(
                status,
                style = MaterialTheme.typography.labelLarge,
                color = if (row.chipNumber != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Dimens.SIZE_BASE.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { content() }
}

@Composable
internal fun InfoCard(text: String, isError: Boolean, onClick: (() -> Unit)? = null) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SIZE_BASE.dp, vertical = 4.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Text(text, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

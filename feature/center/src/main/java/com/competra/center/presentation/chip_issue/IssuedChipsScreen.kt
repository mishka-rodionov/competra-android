package com.competra.center.presentation.chip_issue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.center.data.chip_issue.IssuedChipsAction
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.components.belowStatusBar
import com.competra.designsystem.theme.Dimens
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel

/** «Выданные чипы»: чип, участник, группа, заход, сколько минут чип у участника (docs/specs/chip-reuse.md). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssuedChipsScreen(
    competitionId: String,
    viewModel: IssuedChipsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.load(competitionId) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            DSTopBar(
                title = stringResource(R.string.screen_issued_chips),
                subtitle = state.competitionTitle
            )
            Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
                Text(
                    "Сначала самые давние. Красным — чип у участника дольше КВ группы (без КВ — дольше 30 мин).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!state.isLoading && state.rows.isEmpty()) {
                Text("Все чипы возвращены", modifier = Modifier.padding(Dimens.SIZE_BASE.dp))
            }
            LazyColumn(
                contentPadding = PaddingValues(Dimens.SIZE_BASE.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.rows, key = { it.assignment.id }) { row ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (row.overdue) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "Чип №${row.assignment.chipNumber} · ${row.minutes} мин",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(row.participantName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                listOfNotNull(row.groupTitle.ifBlank { null }, row.runTitle).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = { viewModel.onAction(IssuedChipsAction.Release(row.assignment.id)) }
                                ) {
                                    Text("Освободить")
                                }
                                TextButton(
                                    onClick = { viewModel.onAction(IssuedChipsAction.StartReassign(row.assignment.id)) }
                                ) {
                                    Text("Перепривязать")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.reassigning?.let { assignment ->
        var query by remember(assignment.id) { mutableStateOf("") }
        ModalBottomSheet(
            modifier = Modifier.belowStatusBar(),
            onDismissRequest = { viewModel.onAction(IssuedChipsAction.CancelReassign) }
        ) {
            Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
                Text(
                    "Кому перепривязать чип №${assignment.chipNumber}?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Поиск по ФИО") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val q = query.trim().lowercase()
                LazyColumn(modifier = Modifier.height(360.dp)) {
                    items(
                        state.participants.filter {
                            it.id != assignment.participantId &&
                                (q.isEmpty() || "${it.lastName} ${it.firstName}".lowercase().contains(q))
                        },
                        key = { it.id }
                    ) { p ->
                        Text(
                            "${p.lastName} ${p.firstName} · ${p.groupName}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.onAction(IssuedChipsAction.ReassignTo(p.id)) }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

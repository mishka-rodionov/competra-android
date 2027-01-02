package com.competra.center.presentation.runs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.components.DSUnsavedChangesGuard
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.orienteering.CompetitionRun
import com.competra.domain.models.orienteering.Distance
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel

/**
 * Редактор заходов: заходы (название, «зачётный», порядок) и сетка «группа × заход → дистанция».
 * В мастере создания это шаг после групп ([fromWizard] — кнопка «Готово»).
 */
@Composable
fun CompetitionRunsScreen(
    competitionId: String,
    fromWizard: Boolean,
    viewModel: CompetitionRunsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.load(competitionId, fromWizard) }
    LaunchedEffect(state.message) {
        state.message?.let {
            android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_SHORT).show()
            viewModel.onAction(CompetitionRunsAction.MessageShown)
        }
    }
    DSUnsavedChangesGuard(
        hasUnsavedChanges = state.hasUnsavedChanges,
        onSaveAndLeave = { viewModel.onAction(CompetitionRunsAction.Save) }
    )
    val onAction = viewModel::onAction

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            DSTopBar(
                title = stringResource(R.string.screen_runs),
                subtitle = state.competitionTitle
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(Dimens.SIZE_BASE.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
            ) {
                item {
                    Text(
                        "Каждый участник бежит каждый заход своей группы. Итог — сумма времени (со штрафами) " +
                            "зачётных заходов. Для каждого захода выберите дистанцию групп — или одну на всех.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.distances.isEmpty() && !state.isLoading) {
                        Text(
                            "Дистанций пока нет — добавьте их в редактировании соревнования (шаг «Дистанции»).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = Dimens.SIZE_HALF.dp)
                        )
                    }
                }
                items(state.runs.runs, key = { it.id }) { run ->
                    RunCard(
                        run = run,
                        isFirst = state.runs.runs.firstOrNull()?.id == run.id,
                        isLast = state.runs.runs.lastOrNull()?.id == run.id,
                        hasResults = run.id in state.runIdsWithResults,
                        state = state,
                        onAction = onAction
                    )
                }
                item {
                    OutlinedButton(
                        onClick = { onAction(CompetitionRunsAction.AddRun) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Добавить заход") }
                }
            }
            Button(
                onClick = { onAction(CompetitionRunsAction.Save) },
                enabled = !state.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.SIZE_BASE.dp)
                    .height(56.dp),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
            ) {
                Text(if (state.fromWizard) "Готово" else "Сохранить", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RunCard(
    run: CompetitionRun,
    isFirst: Boolean,
    isLast: Boolean,
    hasResults: Boolean,
    state: CompetitionRunsState,
    onAction: (CompetitionRunsAction) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            OutlinedTextField(
                value = run.title,
                onValueChange = { onAction(CompetitionRunsAction.RenameRun(run.id, it)) },
                label = { Text("Название захода") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = run.counted,
                    onCheckedChange = { onAction(CompetitionRunsAction.SetCounted(run.id, it)) }
                )
                Text("Зачётный", modifier = Modifier.weight(1f))
                TextButton(
                    onClick = { onAction(CompetitionRunsAction.MoveRun(run.id, up = true)) },
                    enabled = !isFirst
                ) {
                    SymbolText(symbol = "↑", description = stringResource(R.string.cd_move_run_up))
                }
                TextButton(
                    onClick = { onAction(CompetitionRunsAction.MoveRun(run.id, up = false)) },
                    enabled = !isLast
                ) {
                    SymbolText(symbol = "↓", description = stringResource(R.string.cd_move_run_down))
                }
                TextButton(onClick = { onAction(CompetitionRunsAction.RemoveRun(run.id)) }, enabled = !hasResults) {
                    Text("Удалить")
                }
            }
            if (!run.counted) {
                Text(
                    "Незачётный заход (разминка) — в итог не входит",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.distances.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                DistanceDropdown(
                    label = "Одна дистанция на все группы",
                    selected = null,
                    distances = state.distances,
                    noneText = "Очистить заход",
                    placeholder = "Выбрать…",
                    onSelect = { onAction(CompetitionRunsAction.FillRun(run.id, it)) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = Dimens.SIZE_HALF.dp))
                state.groups.forEach { group ->
                    val distanceId = state.runs.distanceIdFor(run.id, group.groupId)
                    DistanceDropdown(
                        label = group.title,
                        selected = state.distances.firstOrNull { it.id == distanceId },
                        distances = state.distances,
                        noneText = "Не бежит",
                        placeholder = "Не бежит",
                        onSelect = { onAction(CompetitionRunsAction.SetCell(run.id, group.groupId, it)) }
                    )
                }
            }
        }
    }
}

/** Строка «подпись — выбранная дистанция» с выпадающим списком; [noneText] выбирает null. */
@Composable
private fun DistanceDropdown(
    label: String,
    selected: Distance?,
    distances: List<Distance>,
    noneText: String,
    placeholder: String,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box {
            TextButton(onClick = { expanded = true }) {
                Text(selected?.let { it.name ?: "Без названия" } ?: placeholder)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text(noneText) }, onClick = { expanded = false; onSelect(null) })
                distances.forEach { distance ->
                    DropdownMenuItem(
                        text = { Text(distance.name ?: "Без названия") },
                        onClick = { expanded = false; onSelect(distance.id) }
                    )
                }
            }
        }
    }
}

/** Стрелка-символ вместо иконки: диктор читает [description], а не название символа. */
@Composable
private fun SymbolText(symbol: String, description: String) {
    Text(symbol, modifier = Modifier.clearAndSetSemantics { contentDescription = description })
}

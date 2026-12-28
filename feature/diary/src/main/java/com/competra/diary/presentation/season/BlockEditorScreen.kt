package com.competra.diary.presentation.season

import com.competra.domain.diary.plan.volumeSeconds
import com.competra.diary.presentation.common.formatTotalDuration
import com.competra.diary.presentation.list.ModeChips
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSTextInput
import com.competra.designsystem.components.ExposedDropdownMenuOutlined
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.season.BlockEditorAction
import com.competra.diary.data.season.BlockEditorState
import com.competra.diary.presentation.common.DeleteConfirmationDialog
import com.competra.diary.presentation.common.ZoneSharePreset
import com.competra.diary.presentation.common.label
import com.competra.domain.diary.season.BLOCK_WEEKS_RANGE
import com.competra.domain.models.diary.TrainingPhase
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EE, d MMMM yyyy", Locale.forLanguageTag("ru"))

/** Редактор блока плана (этап 3а): фаза, недели (с — по), название, цель объёма недели, распределение по зонам, заметки. */
@Composable
fun BlockEditorScreen(
    blockId: Long?,
    seasonId: Long?,
    startDate: String?,
    viewModel: BlockEditorViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(blockId, seasonId, startDate) { viewModel.load(blockId, seasonId, startDate) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BlockEditorContent(state, viewModel::onAction)
    }
    if (state.isDeleteDialogVisible) {
        DeleteConfirmationDialog(
            title = "Удалить блок?",
            onDismiss = { viewModel.onAction(BlockEditorAction.CancelDelete) },
            onConfirm = { viewModel.onAction(BlockEditorAction.ConfirmDelete) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockEditorContent(state: BlockEditorState, onAction: (BlockEditorAction) -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.SIZE_BASE.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(BlockEditorAction.Back) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Text(
                if (state.blockId == null) "Новый блок" else "Блок плана",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Text("Фаза", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TrainingPhase.entries.forEach { phase ->
                FilterChip(
                    selected = state.phase == phase,
                    onClick = { onAction(BlockEditorAction.SelectPhase(phase)) },
                    label = { Text(phase.label()) }
                )
            }
        }

        Text("Недели", style = MaterialTheme.typography.labelLarge)
        OutlinedButton(onClick = {
            DatePickerDialog(
                context,
                { _, y, m, d -> onAction(BlockEditorAction.ChangeStart(java.time.LocalDate.of(y, m + 1, d))) },
                state.startMonday.year,
                state.startMonday.monthValue - 1,
                state.startMonday.dayOfMonth
            ).show()
        }) { Text("С ${state.startMonday.format(DATE)}") }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BLOCK_WEEKS_RANGE.forEach { weeks ->
                FilterChip(
                    selected = state.weeksCount == weeks,
                    onClick = { onAction(BlockEditorAction.ChangeWeeks(weeks)) },
                    label = { Text("$weeks") }
                )
            }
        }
        Text(
            "По ${state.endSunday.format(DATE)} · ${state.weeksCount} нед.",
            style = MaterialTheme.typography.bodySmall
        )

        if (state.overlaps.isNotEmpty()) {
            Text(
                "Пересекается с блоком «${state.overlaps.first().let { it.title ?: it.phase.label() }}»",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
            Row {
                TextButton(onClick = { onAction(BlockEditorAction.ShiftNext) }) { Text("Сдвинуть следующий блок") }
                TextButton(onClick = { onAction(BlockEditorAction.Shorten) }) { Text("Укоротить") }
            }
        }

        if (state.seasons.isNotEmpty()) {
            val options = listOf<Long?>(null) + state.seasons.map { it.id }
            ExposedDropdownMenuOutlined(
                modifier = Modifier.fillMaxWidth(),
                label = "Сезон",
                items = options,
                selectedItem = state.seasonId,
                onItemSelected = { onAction(BlockEditorAction.SelectSeason(it)) },
                itemToString = { id -> state.seasons.firstOrNull { it.id == id }?.title ?: "Вне сезона" }
            )
        }

        DSTextInput(
            modifier = Modifier.fillMaxWidth(),
            text = state.title,
            onValueChanged = { onAction(BlockEditorAction.ChangeTitle(it)) },
            label = { Text("Название, например «Объём перед сборами»") },
            singleLine = true
        )
        DSTextInput(
            modifier = Modifier.fillMaxWidth(),
            text = state.targetHoursInput,
            onValueChanged = { onAction(BlockEditorAction.ChangeTargetHours(it)) },
            label = { Text("Целевой объём недели, ч") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true
        )

        Text("Распределение по зонам", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ZoneSharePreset.entries.forEach { preset ->
                FilterChip(
                    selected = state.zonePreset == preset,
                    onClick = { onAction(BlockEditorAction.SelectZonePreset(preset)) },
                    label = { Text(preset.label) }
                )
            }
        }
        if (state.zonePreset != ZoneSharePreset.NONE) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                state.customZones.forEachIndexed { index, value ->
                    DSTextInput(
                        modifier = Modifier.weight(1f),
                        text = value,
                        onValueChanged = { onAction(BlockEditorAction.ChangeCustomZone(index, it)) },
                        label = { Text("Z${index + 1}, %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        readOnly = state.zonePreset != ZoneSharePreset.CUSTOM
                    )
                }
            }
            Text(
                "Сравнение с фактом — по «Времени в зонах» за блок, когда пульс есть хотя бы у половины тренировок.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        DSTextInput(
            modifier = Modifier.fillMaxWidth(),
            text = state.notes,
            onValueChanged = { onAction(BlockEditorAction.ChangeNotes(it)) },
            label = { Text("Заметки") }
        )
        state.error?.let { Text(
            it,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        ) }

        Spacer(Modifier.height(Dimens.SIZE_BASE.dp))
        Button(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            enabled = !state.isSaving,
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
            onClick = { onAction(BlockEditorAction.Save) }
        ) {
            if (state.isSaving) CircularProgressIndicator(
                    modifier = Modifier.height(20.dp)
                ) else Text("Сохранить", fontWeight = FontWeight.Bold)
        }
        if (state.blockId != null) {
            OutlinedButton(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                onClick = { onAction(BlockEditorAction.ShowFill(true)) }
            ) { Text("Заполнить блок из шаблона") }
            state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                onClick = { onAction(BlockEditorAction.AskDelete) }
            ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (state.isFillDialogVisible) {
        AlertDialog(
            onDismissRequest = { onAction(BlockEditorAction.ShowFill(false)) },
            title = { Text("Заполнить ${state.weeksCount} нед. из шаблона") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChips(state.fillMode) { onAction(BlockEditorAction.SelectFillMode(it)) }
                    Text(
                        "Длительности подстраиваются под цель блока (округление до 5 минут). Сначала сохраните цель недели.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.templates.isEmpty()) Text(
                            "Шаблонов пока нет",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    state.templates.forEach { template ->
                        Text(
                            "${template.title} · ${formatTotalDuration(template.volumeSeconds())}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable { onAction(
                                BlockEditorAction.FillFromTemplate(template.id)
                            ) }.padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onAction(BlockEditorAction.ShowFill(false)) }) { Text("Отмена") } }
        )
    }
}

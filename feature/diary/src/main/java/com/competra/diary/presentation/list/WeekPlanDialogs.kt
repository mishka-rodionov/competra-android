package com.competra.diary.presentation.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.competra.diary.data.list.DiaryListAction
import com.competra.diary.data.list.WeekDialog
import com.competra.diary.presentation.common.formatTotalDuration
import com.competra.domain.diary.plan.WeekCopyMode
import com.competra.domain.diary.plan.volumeSeconds
import com.competra.domain.models.diary.PlanTemplate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WEEK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"))

/** «неделю с 2 декабря» — для «Копировать …», «На …», «Заполнить …». */
private fun LocalDate.weekTitle(): String = "неделю с ${format(WEEK_FORMAT)}"

/** Диалоги недели плана (этап 3д): меню, копирование, сохранение шаблона, заполнение из шаблона. */
@Composable
internal fun WeekPlanDialogs(dialog: WeekDialog, templates: List<PlanTemplate>, onAction: (DiaryListAction) -> Unit) {
    val dismiss = { onAction(DiaryListAction.ShowWeekDialog(null)) }
    when (dialog) {
        is WeekDialog.Menu -> AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("Неделя с ${dialog.monday.format(WEEK_FORMAT)}") },
            text = {
                Column {
                    listOf(
                        "Копировать неделю…" to WeekDialog.Copy(dialog.monday, dialog.monday.plusWeeks(1)),
                        "Сохранить неделю как шаблон" to WeekDialog.SaveTemplate(dialog.monday, "Неделя ${dialog.monday.format(WEEK_FORMAT)}"),
                        "Заполнить из шаблона" to WeekDialog.FillTemplate(dialog.monday)
                    ).forEach { (text, next) ->
                        Text(
                            text,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable { onAction(
                                DiaryListAction.ShowWeekDialog(next)
                            ) }.padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = dismiss) { Text("Закрыть") } }
        )
        is WeekDialog.Copy -> AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("Копировать ${dialog.monday.weekTitle()}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { onAction(
                                DiaryListAction.ShowWeekDialog(dialog.copy(target = dialog.target.minusWeeks(1)))
                            ) }
                        ) { Text("‹") }
                        Text("На ${dialog.target.weekTitle()}", modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = { onAction(
                                DiaryListAction.ShowWeekDialog(dialog.copy(target = dialog.target.plusWeeks(1)))
                            ) }
                        ) { Text("›") }
                    }
                    ModeChips(dialog.mode) { onAction(DiaryListAction.ShowWeekDialog(dialog.copy(mode = it))) }
                    Text(
                        "Старты из Competra, пропуски и привязки не копируются.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = dialog.target != dialog.monday,
                    onClick = { onAction(DiaryListAction.ConfirmCopyWeek) }
                ) { Text("Копировать") }
            },
            dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } }
        )
        is WeekDialog.SaveTemplate -> AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("Сохранить как шаблон") },
            text = {
                OutlinedTextField(
                    value = dialog.title,
                    onValueChange = { onAction(DiaryListAction.ShowWeekDialog(dialog.copy(title = it.take(200)))) },
                    label = { Text("Название, например «Базовая неделя 6 ч»") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = dialog.title.isNotBlank(),
                    onClick = { onAction(DiaryListAction.ConfirmSaveTemplate) }
                ) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } }
        )
        is WeekDialog.FillTemplate -> AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("Заполнить ${dialog.monday.weekTitle()}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChips(dialog.mode) { onAction(DiaryListAction.ShowWeekDialog(dialog.copy(mode = it))) }
                    if (templates.isEmpty()) {
                        Text(
                            "Шаблонов пока нет — сохраните неделю как шаблон.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    templates.forEach { template ->
                        Text(
                            "${template.title} · ${template.sessions.size} трен. · ${formatTotalDuration(
                                template.volumeSeconds()
                            )}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable { onAction(
                                DiaryListAction.ConfirmFillTemplate(template.id)
                            ) }.padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = dismiss) { Text("Отмена") } }
        )
    }
}

/** «Заменить план недели» / «Добавить к плану». */
@Composable
internal fun ModeChips(mode: WeekCopyMode, onSelect: (WeekCopyMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            selected = mode == WeekCopyMode.REPLACE,
            onClick = { onSelect(WeekCopyMode.REPLACE) },
            label = { Text("Заменить план недели") }
        )
        FilterChip(
            selected = mode == WeekCopyMode.APPEND,
            onClick = { onSelect(WeekCopyMode.APPEND) },
            label = { Text("Добавить к плану") }
        )
    }
}

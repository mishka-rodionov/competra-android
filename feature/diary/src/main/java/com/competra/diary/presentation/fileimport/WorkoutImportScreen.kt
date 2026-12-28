package com.competra.diary.presentation.fileimport

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.fileimport.DuplicateDecision
import com.competra.diary.data.fileimport.ImportSession
import com.competra.diary.data.fileimport.ImportStage
import com.competra.diary.data.fileimport.WorkoutImportAction
import com.competra.diary.data.fileimport.WorkoutImportState
import com.competra.diary.presentation.common.formatWorkoutDuration
import com.competra.diary.presentation.common.label
import com.competra.diary.presentation.common.titleText
import com.competra.diary.presentation.plan.RpePicker
import com.competra.domain.diary.fileimport.ImportedWorkout
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutSource
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * «Импорт из файла»: выбор файла FIT / GPX / TCX (или файл из «Открыть с помощью Competra» — [uri]) и экран
 * проверки перед сохранением.
 */
@Composable
fun WorkoutImportScreen(uri: String?, viewModel: WorkoutImportViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) viewModel.onAction(WorkoutImportAction.FilePicked(picked.toString()))
    }
    // Без файла из другого приложения выбор открывается сразу — экран и есть «Импорт из файла».
    var pickerShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uri) {
        if (uri != null) {
            viewModel.load(uri)
        } else if (!pickerShown) {
            pickerShown = true
            picker.launch(FILE_TYPES)
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        WorkoutImportContent(state, viewModel::onAction, onPickFile = { picker.launch(FILE_TYPES) })
    }
}

/** У FIT нет своего MIME-типа (обычно `application/octet-stream`), поэтому фильтр по типу не сужается. */
private val FILE_TYPES = arrayOf("*/*")

@Composable
private fun WorkoutImportContent(
    state: WorkoutImportState,
    onAction: (WorkoutImportAction) -> Unit,
    onPickFile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SIZE_BASE.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(WorkoutImportAction.Back) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Column {
                Text("Импорт тренировки", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                state.fileName?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

        when (state.stage) {
            ImportStage.PICK -> PickFile(onPickFile, hint = null)
            ImportStage.LOADING -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.size(Dimens.SIZE_BASE.dp))
                Text("Читаю файл…")
            }
            ImportStage.ERROR -> PickFile(onPickFile, hint = state.error)
            ImportStage.REVIEW -> Review(state, onAction)
        }
    }
}

@Composable
private fun PickFile(onPickFile: () -> Unit, hint: String?) {
    hint?.let {
        Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    }
    Text(
        "Файл FIT, GPX или TCX с часов: Garmin Connect, Polar Flow, Suunto, Coros, Strava («Экспорт исходного файла»). " +
            "Файл можно и открыть из другого приложения: «Поделиться» → Competra.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    Button(
        onClick = onPickFile,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
    ) {
        Text(if (hint == null) "Выбрать файл" else "Выбрать другой файл")
    }
}

@Composable
private fun Review(state: WorkoutImportState, onAction: (WorkoutImportAction) -> Unit) {
    val single = state.sessions.singleOrNull()
    if (state.sessions.size > 1) {
        Text(
            "В файле ${state.sessions.size} тренировки — каждая сохранится отдельно (переходы мультиспорта пропущены).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    }
    state.sessions.forEachIndexed { index, session ->
        SessionCard(
            index = index,
            session = session,
            showDecisionChoice = single == null,
            onAction = onAction
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    }

    if (single?.duplicate != null) {
        // Одна тренировка с дублем — три кнопки спеки сразу сохраняют.
        Button(
            onClick = { onAction(WorkoutImportAction.SaveWithDecision(DuplicateDecision.REPLACE)) },
            enabled = !state.isSaving && single.sportType != null,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
        ) { Text("Заменить трек и пульс из файла") }
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        OutlinedButton(
            onClick = { onAction(WorkoutImportAction.SaveWithDecision(DuplicateDecision.SAVE_AS_NEW)) },
            enabled = !state.isSaving && single.sportType != null,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
        ) { Text("Сохранить как новую") }
    } else {
        Button(
            onClick = { onAction(WorkoutImportAction.Save) },
            enabled = state.canSave,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
        ) {
            val count = state.sessions.count { it.willSave }
            Text(if (state.sessions.size > 1) "Сохранить ($count)" else "Сохранить")
        }
    }
    TextButton(onClick = { onAction(WorkoutImportAction.Back) }, modifier = Modifier.fillMaxWidth()) { Text("Отмена") }
    if (state.isSaving) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionCard(
    index: Int,
    session: ImportSession,
    showDecisionChoice: Boolean,
    onAction: (WorkoutImportAction) -> Unit
) {
    val draft = session.draft
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
            Text(
                draft.startedAt.dateTimeText(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                draft.sourceText(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
            draft.recognizedLines(session.sportType).forEach { line ->
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
            Text("Вид спорта", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (draft.sportType == null) {
                Text(
                    "В файле: ${draft.sportName ?: "не указан"} — выберите вид спорта" +
                        if (showDecisionChoice) ", иначе эта тренировка не сохранится" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SportType.entries.forEach { sport ->
                    FilterChip(
                        selected = session.sportType == sport,
                        onClick = { onAction(WorkoutImportAction.SelectSport(index, sport)) },
                        label = { Text(sport.label()) }
                    )
                }
            }

            session.duplicate?.let { duplicate ->
                Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                Text(
                    "Такая тренировка уже есть (${duplicate.originText()})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    duplicate.summaryText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (duplicate.source == WorkoutSource.COMPETITION) {
                        "Замена возьмёт из файла трек, пульс, каденс и круги. Время и дистанция остаются из результатов, RPE, заметка и план — как были."
                    } else {
                        "Замена возьмёт из файла трек, пульс, каденс, круги, длительность и дистанцию. RPE, заметка и план останутся."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showDecisionChoice) {
                    DuplicateDecision.entries.forEach { decision ->
                        ChoiceRow(
                            text = decision.label(),
                            selected = session.decision == decision,
                            onClick = { onAction(WorkoutImportAction.SetDecision(index, decision)) }
                        )
                    }
                }
            }

            if (session.sportType != null && session.decision != DuplicateDecision.SKIP) {
                val keepsPlan = session.replacesDuplicate && session.duplicate?.plannedSessionId != null
                if (session.planCandidates.isNotEmpty() && !keepsPlan) {
                    Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                    Text(
                        "Это тренировка по плану?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    session.planCandidates.forEach { plan ->
                        ChoiceRow(
                            text = plan.titleText(),
                            selected = session.plannedSessionId == plan.id,
                            onClick = { onAction(WorkoutImportAction.SelectPlan(index, plan.id)) }
                        )
                    }
                    ChoiceRow(
                        text = "Нет",
                        selected = session.plannedSessionId == null,
                        onClick = { onAction(WorkoutImportAction.SelectPlan(index, null)) }
                    )
                }
                val keptRpe = session.duplicate?.rpe?.takeIf { session.replacesDuplicate }
                Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                Text(
                    "Как тяжело было? (RPE)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (keptRpe != null) {
                    Text("Останется $keptRpe — оценка уже поставлена", style = MaterialTheme.typography.bodyMedium)
                } else {
                    RpePicker(selected = session.rpe, onSelect = { onAction(WorkoutImportAction.SetRpe(index, it)) })
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(modifier = Modifier.size(Dimens.SIZE_HALF.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun DuplicateDecision.label(): String = when (this) {
    DuplicateDecision.REPLACE -> "Заменить трек и пульс из файла"
    DuplicateDecision.SAVE_AS_NEW -> "Сохранить как новую"
    DuplicateDecision.SKIP -> "Не сохранять"
}

private val DATE_TIME = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.forLanguageTag("ru"))

private fun Long.dateTimeText(): String = DATE_TIME.format(Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()))

private fun ImportedWorkout.sourceText(): String {
    val app = when (sourceApp) {
        "garmin" -> "Garmin"
        "polar" -> "Polar"
        "suunto" -> "Suunto"
        "coros" -> "Coros"
        "wahoo" -> "Wahoo"
        "strava" -> "Strava"
        else -> null
    }
    return listOfNotNull(format.name, app).joinToString(" · ")
}

/** Что распознано в файле — по строке на величину. */
private fun ImportedWorkout.recognizedLines(sport: SportType?): List<String> = buildList {
    add(
        "Длительность ${formatWorkoutDuration(durationSeconds)}" +
            if (elapsedSeconds > durationSeconds + 59) " (всего ${formatWorkoutDuration(elapsedSeconds)} с паузами)" else ""
    )
    distanceMeters?.let { add("Дистанция ${"%.2f".format(Locale.forLanguageTag("ru"), it / 1000.0)} км") }
    elevationGainMeters?.let { add("Набор высоты $it м") }
    add(if (hasTrack) "GPS-трек: $trackPointsCount точек" else "Без GPS-трека")
    add(if (avgHeartRate != null) "Пульс: средний $avgHeartRate, максимальный $maxHeartRate уд/мин" else "Без пульса")
    when (sport) {
        SportType.RUNNING -> cadenceFor(sport)?.let { add("Каденс $it шаг/мин") }
        SportType.CYCLING -> cadenceFor(sport)?.let { add("Каденс $it об/мин") }
        else -> Unit
    }
    avgPowerWatts?.takeIf { sport == SportType.CYCLING }?.let { add("Мощность $it Вт") }
    if (laps.isNotEmpty()) add("Круги: ${laps.size}")
    if (isThinned) add("Точек очень много — сохранено не больше одной в секунду")
}

private fun Workout.originText(): String = when (source) {
    WorkoutSource.APP -> "записана телефоном"
    WorkoutSource.MANUAL -> "введена вручную"
    WorkoutSource.FILE -> "импортирована из файла"
    WorkoutSource.COMPETITION -> "старт из результатов соревнования"
    WorkoutSource.HEALTH_CONNECT, WorkoutSource.POLAR -> sourceApp?.let { "получена из $it" } ?: "получена с часов"
    null -> "в дневнике"
}

private fun Workout.summaryText(): String = listOfNotNull(
    sportType.label(),
    startedAt?.dateTimeText(),
    durationSeconds?.let { formatWorkoutDuration(it) }
).joinToString(" · ")

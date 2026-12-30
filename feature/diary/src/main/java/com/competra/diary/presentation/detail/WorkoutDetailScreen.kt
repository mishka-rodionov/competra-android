package com.competra.diary.presentation.detail

import androidx.compose.ui.platform.LocalUriHandler
import com.competra.designsystem.components.DSTopBar
import com.competra.diary.presentation.common.raceResultLine
import com.competra.diary.presentation.common.competitionResultsUrl
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.competra.diary.data.detail.WorkoutDetailState
import com.competra.diary.presentation.common.HeartRateChart
import com.competra.diary.presentation.common.TimeInZones
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.diary.TrainingKind
import com.competra.diary.data.detail.WorkoutDetailAction
import com.competra.diary.presentation.common.DeleteConfirmationDialog
import com.competra.diary.presentation.common.formatWorkoutDuration
import com.competra.diary.presentation.common.label
import com.competra.diary.presentation.common.factText
import com.competra.diary.presentation.common.rpeLabel
import com.competra.diary.presentation.common.targetsText
import com.competra.diary.presentation.common.titleText
import com.competra.diary.presentation.plan.LinkToPlanDialog
import com.competra.diary.presentation.plan.RpeSheet
import com.competra.domain.models.diary.TargetIntensity
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.resources.R
import com.competra.diary.presentation.common.LapsTable
import com.competra.diary.presentation.common.sourceDetailText
import com.competra.domain.models.diary.WorkoutSource
import com.competra.utils.DateTimeFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.health.connect.client.contracts.ExerciseRouteRequestContract
import com.competra.diary.data.detail.MergeChoice
import com.competra.domain.diary.healthconnect.HealthConnectMapping
import com.competra.domain.models.diary.DeviceWorkoutDraft
import org.koin.androidx.compose.koinViewModel

@Composable
fun WorkoutDetailScreen(
    workoutId: Long,
    viewModel: WorkoutDetailViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(workoutId) {
        viewModel.load(workoutId)
    }
    // Маршрут чужого приложения — по согласию на эту тренировку (watch-sync.md, раздел 5.2).
    val routeLauncher = rememberLauncherForActivityResult(ExerciseRouteRequestContract()) { route ->
        viewModel.onAction(WorkoutDetailAction.RouteConsentResult(granted = route != null))
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            DSTopBar(title = "Тренировка")
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.SIZE_BASE.dp)
            ) {
                state.workout?.let { workout ->
                    WorkoutDetailBody(workout)

                    state.duplicateDraft?.let { draft ->
                        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                        DeviceDuplicateBanner(
                            appName = draft.device.sourceApp?.let { HealthConnectMapping.shortAppName(it) } ?: "часов",
                            onMerge = { viewModel.onAction(WorkoutDetailAction.MergeClick) },
                            onSeparate = { viewModel.onAction(WorkoutDetailAction.KeepSeparateClick) }
                        )
                    }
                    state.routeConsentExternalId?.let { externalId ->
                        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(
                                "Есть маршрут",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                enabled = !state.isLoadingRoute,
                                onClick = { routeLauncher.launch(externalId) }
                            ) {
                                Text(if (state.isLoadingRoute) "Загрузка…" else "Загрузить")
                            }
                        }
                    }

                    if (workout.workout.status == WorkoutStatus.COMPLETED) {
                        PlanAndLoadSection(state, viewModel::onAction)
                    }

                    if (state.heartRateSamples.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                        HeartRateSection(
                            state,
                            onConfigureZones = { viewModel.onAction(WorkoutDetailAction.ConfigureZonesClick) }
                        )
                    }

                    // Время по зонам, введённое вручную, — только без пульса: с пульсом зоны по нему (этап 4е).
                    val manualZones = workout.workout.manualZoneSeconds
                    if (state.heartRateSamples.isEmpty() && manualZones != null) {
                        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                        Text(
                            text = "Время по зонам",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Введено вручную",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                        TimeInZones(
                            secondsByZone = listOf(0L) + manualZones.map { it.toLong() },
                            zones = null,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (workout.laps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                        LapsTable(
                            laps = workout.laps,
                            sportType = workout.workout.sportType,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))

                    if (workout.workout.trainingKind == TrainingKind.AZIMUTH) {
                        Button(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                            onClick = { viewModel.onAction(WorkoutDetailAction.AzimuthAnalysisClick) }
                        ) {
                            Text("Разбор азимута")
                        }
                        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                    }

                    if (workout.workout.trackEncoded != null) {
                        OutlinedButton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                            onClick = { viewModel.onAction(WorkoutDetailAction.ViewTrackClick) }
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.map_24dp),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
                            Text("Посмотреть трек")
                        }
                        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        Button(
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            onClick = { viewModel.onAction(WorkoutDetailAction.EditClick) }
                        ) {
                            Text("Редактировать")
                        }
                        Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
                        OutlinedButton(
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            onClick = { viewModel.onAction(WorkoutDetailAction.DeleteClick) }
                        ) {
                            Text("Удалить")
                        }
                    }
                }
            }
        }
    }

    val draft = state.duplicateDraft
    val merge = state.mergeDialog
    if (draft != null && merge != null) {
        MergeDialog(
            choice = merge,
            draft = draft,
            onChange = { viewModel.onAction(WorkoutDetailAction.ChangeMergeChoice(it)) },
            onConfirm = { viewModel.onAction(WorkoutDetailAction.ConfirmMerge) },
            onDismiss = { viewModel.onAction(WorkoutDetailAction.DismissMerge) }
        )
    }

    state.linkCandidates?.let { candidates ->
        LinkToPlanDialog(
            candidates = candidates,
            onLink = { viewModel.onAction(WorkoutDetailAction.LinkToPlan(it)) },
            onDismiss = { viewModel.onAction(WorkoutDetailAction.DismissLinkDialog) }
        )
    }

    if (state.isRpeSheetVisible) {
        RpeSheet(
            onSelect = { rpe, _ -> viewModel.onAction(WorkoutDetailAction.SetRpe(rpe)) },
            onSkip = { viewModel.onAction(WorkoutDetailAction.DismissRpe) }
        )
    }

    if (state.isDeleteDialogVisible) {
        DeleteConfirmationDialog(
            title = "Удалить тренировку?",
            onDismiss = { viewModel.onAction(WorkoutDetailAction.CancelDeleteClick) },
            onConfirm = { viewModel.onAction(WorkoutDetailAction.ConfirmDeleteClick) }
        )
    }
}

@Composable
private fun WorkoutDetailBody(workout: WorkoutWithDetails) {
    val w = workout.workout

    DetailRow(label = "Вид спорта", value = w.sportType.label())
    w.workoutType?.let { DetailRow(label = "Тип тренировки", value = it.label()) }
    DetailRow(
        label = if (w.status == WorkoutStatus.PLANNED) "Запланирована на" else "Дата",
        value = DateTimeFormat.transformLongToDisplayDate(w.startedAt ?: w.scheduledDate)
    )

    if (w.status == WorkoutStatus.COMPLETED) {
        w.durationSeconds?.let { DetailRow(label = "Длительность", value = formatWorkoutDuration(it)) }
        w.distanceMeters?.let { DetailRow(label = "Дистанция", value = "%.1f км".format(it / 1000.0)) }
        w.elevationGainMeters?.let { DetailRow(label = "Набор высоты", value = "$it м") }
        w.avgHeartRate?.let { DetailRow(label = "Средний пульс", value = "$it уд/мин") }
        w.maxHeartRate?.let { DetailRow(label = "Максимальный пульс", value = "$it уд/мин") }

        workout.runDetails?.cadenceSpm?.let { DetailRow(label = "Каденс", value = "$it шаг/мин") }
        workout.bikeDetails?.let { details ->
            details.cadenceRpm?.let { DetailRow(label = "Каденс", value = "$it об/мин") }
            details.powerWatts?.let { DetailRow(label = "Мощность", value = "$it Вт") }
        }
        workout.skiDetails?.let { details ->
            DetailRow(label = "Стиль", value = if (details.style.name == "CLASSIC") "Классика" else "Коньковый")
        }
    }

    w.notes?.takeIf { it.isNotBlank() }?.let { notes ->
        DetailRow(label = "Заметка", value = notes)
    }
    w.sourceDetailText(workout.sourceLinks)?.let { DetailRow(label = "Источник", value = it) }
}

/**
 * «По плану: Интервалы 3×10′ Z4» (план → факт, «Отвязать») или «Привязать к плану»; RPE и нагрузка
 * (sRPE и, при пульсе, TRIMP — две меры не смешиваются).
 */
@Composable
private fun PlanAndLoadSection(state: WorkoutDetailState, onAction: (WorkoutDetailAction) -> Unit) {
    val workout = state.workout?.workout ?: return
    val plan = state.plan
    // Тренировка-старт из результатов Competra: строка результата и ссылка на протокол.
    workout.raceResultLine()?.let { line ->
        val uriHandler = LocalUriHandler.current
        DetailRow(label = "Результат старта", value = line)
        workout.sourceCompetitionId?.let { competitionId ->
            TextButton(
                onClick = { uriHandler.openUri(competitionResultsUrl(competitionId)) }
            ) { Text("Результаты соревнования") }
        }
    }
    if (plan != null) {
        DetailRow(label = "По плану", value = plan.titleText())
        val targets = plan.targetsText()
        if (targets.isNotEmpty()) {
            DetailRow(
                label = "План → факт",
                value = "$targets → ${workout.factText()}${planZoneShare(state).orEmpty()}"
            )
        }
        Row {
            TextButton(onClick = { onAction(WorkoutDetailAction.OpenPlanClick) }) { Text("Открыть план") }
            TextButton(onClick = { onAction(WorkoutDetailAction.UnlinkPlanClick) }) { Text("Отвязать") }
        }
    } else {
        TextButton(onClick = { onAction(WorkoutDetailAction.LinkPlanClick) }) { Text("Привязать к плану") }
    }

    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Как тяжело было? (RPE)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = workout.rpe?.let { "$it — ${rpeLabel(it)}" } ?: "не поставлено",
                style = MaterialTheme.typography.bodyLarge
            )
        }
        TextButton(
            onClick = { onAction(WorkoutDetailAction.RpeClick) }
        ) { Text(if (workout.rpe == null) "Поставить" else "Изменить") }
    }
    state.sessionRpe?.let { DetailRow(label = "Нагрузка (sRPE = RPE × минуты)", value = "$it") }
    state.trimp?.let { DetailRow(label = "TRIMP (минуты в зоне × номер зоны)", value = "$it") }
}

/** «, 71 % в Z2» — доля времени в целевой зоне плана, если цель — зона пульса и пульс есть. */
private fun planZoneShare(state: WorkoutDetailState): String? {
    val zone = (state.plan?.targetIntensity as? TargetIntensity.HeartRateZone)?.zone ?: return null
    val total = state.timeInZonesSec.sum().takeIf { it > 0 } ?: return null
    val inZone = state.timeInZonesSec.getOrNull(zone) ?: return null
    return ", ${Math.round(inZone * 100.0 / total)} % в Z$zone"
}

/** Разбор пульса: график с полосами зон, время в зонах и ссылка «Настроить зоны». */
@Composable
private fun HeartRateSection(state: WorkoutDetailState, onConfigureZones: () -> Unit) {
    Text(text = "Пульс", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
    HeartRateChart(samples = state.heartRateSamples, zones = state.heartRateZones, modifier = Modifier.fillMaxWidth())
    Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    val zones = state.heartRateZones
    if (zones != null) {
        Text(text = "Время в зонах", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (zones.isMaxEstimated) {
            Text(
                text = "ЧСС макс — оценка по возрасту: ${zones.maxHeartRate}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        TimeInZones(secondsByZone = state.timeInZonesSec, zones = zones, modifier = Modifier.fillMaxWidth())
    } else {
        Text(
            text = "Укажите ЧСС макс или дату рождения в профиле, чтобы видеть время в пульсовых зонах.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    TextButton(onClick = onConfigureZones) { Text("Настроить зоны") }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.padding(bottom = Dimens.SIZE_HALF.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}


/** «Есть такая же тренировка с часов (Garmin) — [Объединить] / [Это разные]» (спека `watch-sync.md`, раздел 6). */
@Composable
private fun DeviceDuplicateBanner(appName: String, onMerge: () -> Unit, onSeparate: () -> Unit) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
            Text(
                "Есть такая же тренировка с часов ($appName)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Объедините — останется одна тренировка: трек и пульс можно взять с часов или с телефона.",
                style = MaterialTheme.typography.bodySmall
            )
            Row {
                TextButton(onClick = onMerge) { Text("Объединить") }
                TextButton(onClick = onSeparate) { Text("Это разные") }
            }
        }
    }
}

/** Выбор, чей трек и чей пульс оставить при объединении; по умолчанию — где больше точек. */
@Composable
private fun MergeDialog(
    choice: MergeChoice,
    draft: DeviceWorkoutDraft,
    onChange: (MergeChoice) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val device = draft.device
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Объединить тренировки") },
        text = {
            Column {
                if (device.hasTrack || choice.phoneTrackPoints > 0) {
                    Text("Трек", style = MaterialTheme.typography.titleSmall)
                    MergeOption(
                        "С часов: ${device.trackPointsCount} точек",
                        selected = choice.deviceTrack,
                        enabled = device.hasTrack
                    ) {
                        onChange(choice.copy(deviceTrack = true))
                    }
                    MergeOption(
                        "С телефона: ${choice.phoneTrackPoints} точек",
                        selected = !choice.deviceTrack,
                        enabled = choice.phoneTrackPoints > 0
                    ) {
                        onChange(choice.copy(deviceTrack = false))
                    }
                }
                if (device.hasHeartRate || choice.phoneHeartRate) {
                    Text("Пульс", style = MaterialTheme.typography.titleSmall)
                    MergeOption("С часов", selected = choice.deviceHeartRate, enabled = device.hasHeartRate) {
                        onChange(choice.copy(deviceHeartRate = true))
                    }
                    MergeOption("С телефона", selected = !choice.deviceHeartRate, enabled = choice.phoneHeartRate) {
                        onChange(choice.copy(deviceHeartRate = false))
                    }
                }
                Text(
                    "RPE, заметка и привязка к плану останутся.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Объединить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun MergeOption(text: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.material3.RadioButton(selected = selected, onClick = onClick, enabled = enabled)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

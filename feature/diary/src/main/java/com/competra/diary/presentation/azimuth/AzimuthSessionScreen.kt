package com.competra.diary.presentation.azimuth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.MapColors
import com.competra.designsystem.colors.semanticColors
import com.competra.designsystem.components.belowStatusBar
import com.competra.designsystem.theme.Dimens
import com.competra.designsystem.theme.accentNumber
import com.competra.designsystem.theme.tabularNumbers
import com.competra.diary.data.azimuth.AzimuthSessionAction
import com.competra.diary.data.azimuth.AzimuthSessionState
import com.competra.diary.presentation.common.ColoredLine
import com.competra.domain.diary.azimuth.AzimuthGpsStatus
import com.competra.domain.diary.azimuth.AzimuthPhase
import com.competra.resources.R
import com.competra.ui.WorkoutTrackingStatus
import org.koin.androidx.compose.koinViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Экран бега азимутной тренировки: номер перегона, «в коридоре / левее 30 м», время, GPS,
 * «Пропустить КП», «Пауза», «Завершить». Карта и позиция — только на паузе.
 */
@Composable
fun AzimuthSessionScreen(viewModel: AzimuthSessionViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        SessionContent(state, viewModel::onAction)
    }
    if (state.isStopDialogVisible) FinishSheet(viewModel::onAction)
}

@Composable
private fun SessionContent(state: AzimuthSessionState, onAction: (AzimuthSessionAction) -> Unit) {
    val azimuth = state.azimuth
    if (state.isMapVisible && state.course != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            val track = remember(state.points) { listOf(ColoredLine(state.points, MapColors.plainTrack.toArgb(), 7f)) }
            AzimuthCourseMap(
                points = state.course.points,
                map = state.course.map,
                mapFilePath = state.course.mapFilePath,
                trackLines = track,
                modifier = Modifier.fillMaxSize()
            )
            FilledIconButton(
                onClick = { onAction(AzimuthSessionAction.HideMap) },
                modifier = Modifier.align(Alignment.TopStart).padding(Dimens.SIZE_BASE.dp)
            ) { Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                contentDescription = stringResource(R.string.cd_hide_map)
            ) }
            Button(
                modifier = Modifier.align(
                    Alignment.BottomCenter
                ).fillMaxWidth().padding(Dimens.SIZE_BASE.dp).height(56.dp),
                onClick = { onAction(AzimuthSessionAction.Resume) }
            ) { Text("Продолжить") }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(Dimens.SIZE_BASE.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            azimuth?.courseName ?: "Тренировка азимута",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(
            clockText(state.elapsedSeconds),
            style = MaterialTheme.typography.displaySmall.accentNumber()
        )
        Spacer(Modifier.height(24.dp))

        if (azimuth == null) {
            Text("Подключаемся…", style = MaterialTheme.typography.titleLarge)
        } else {
            val engine = azimuth.engine
            val labels = azimuth.controlLabels
            val (title, subtitle) = phaseTexts(state, labels)
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            subtitle?.let {
                Spacer(Modifier.height(6.dp))
                Text(
                    it,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(24.dp))
            if (engine.phase == AzimuthPhase.ON_LEG && !state.isBlind) CorridorBadge(
                    engine.deviationMeters,
                    engine.isOutOfCorridor,
                    azimuth.corridorHalfWidthMeters
                )
            Spacer(Modifier.height(16.dp))
            Text(
                gpsText(engine.gpsStatus),
                style = MaterialTheme.typography.bodyMedium,
                color = if (engine.gpsStatus == AzimuthGpsStatus.POOR) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                "Взято КП: ${engine.completedLegs} • пропущено: ${engine.skippedLegs} • перегонов: ${engine.legsCount}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.weight(1f))
        val phase = azimuth?.engine?.phase
        OutlinedButton(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            enabled = state.status == WorkoutTrackingStatus.RUNNING && phase != null && phase != AzimuthPhase.WAITING_START && phase != AzimuthPhase.FINISHED,
            onClick = { onAction(AzimuthSessionAction.SkipControl) }
        ) { Text("Пропустить КП") }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
            if (state.status == WorkoutTrackingStatus.PAUSED) {
                Button(
                    modifier = Modifier.weight(1f).height(56.dp),
                    onClick = { onAction(AzimuthSessionAction.Resume) }
                ) { Text("Продолжить") }
                OutlinedButton(
                    modifier = Modifier.weight(1f).height(56.dp),
                    onClick = { onAction(AzimuthSessionAction.ShowMap) }
                ) { Text("Карта") }
            } else {
                Button(
                    modifier = Modifier.weight(1f).height(56.dp),
                    onClick = { onAction(AzimuthSessionAction.Pause) }
                ) { Text("Пауза") }
            }
            Button(
                modifier = Modifier.weight(1f).height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                onClick = { onAction(AzimuthSessionAction.Finish) }
            ) { Text("Завершить") }
        }
    }
}

/** Заголовок и подпись по фазе: номер перегона называем, азимут и длину — нет. */
private fun phaseTexts(state: AzimuthSessionState, labels: List<String>): Pair<String, String?> {
    val engine = state.azimuth?.engine ?: return "" to null
    if (state.status == WorkoutTrackingStatus.PAUSED) return "Пауза" to "Карта доступна на паузе"
    return when (engine.phase) {
        AzimuthPhase.WAITING_START -> "Идите к старту" to "Сигнал прозвучит, когда вы окажетесь у старта"
        AzimuthPhase.AT_CONTROL -> {
            val label = labels.getOrNull(engine.controlIndex)
            (if (engine.controlIndex == 0) "На старте" else "КП ${label ?: ""} взят") to "Уходите на перегон ${engine.controlIndex + 1}"
        }
        AzimuthPhase.ON_LEG -> "Перегон ${(engine.legIndex ?: 0) + 1} из ${engine.legsCount}" to null
        AzimuthPhase.SEARCHING_CONTROL -> "Ищите КП ${labels.getOrNull((engine.legIndex ?: 0) + 1).orEmpty()}" to "Промах зафиксирован — найдите КП или пропустите его"
        AzimuthPhase.FINISHED -> "Финиш!" to "Сохраняем тренировку…"
    }
}

@Composable
private fun CorridorBadge(deviationMeters: Double?, isOut: Boolean, corridor: Int) {
    val d = deviationMeters ?: return
    val meters = abs(d).roundToInt()
    // d > 0 — спортсмен справа от линии: поправиться надо левее.
    val text = when {
        !isOut && abs(d) <= corridor -> "В коридоре"
        d > 0 -> "Левее $meters м"
        else -> "Правее $meters м"
    }
    val isOutside = isOut || abs(d) > corridor
    val color = if (isOutside) MaterialTheme.colorScheme.error else semanticColors().success
    val containerColor = if (isOutside) MaterialTheme.colorScheme.errorContainer else semanticColors().successContainer
    Box(
        modifier = Modifier
            .background(containerColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.headlineSmall.tabularNumbers(),
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun gpsText(status: AzimuthGpsStatus): String = when (status) {
    AzimuthGpsStatus.SEARCHING -> "GPS: поиск спутников…"
    AzimuthGpsStatus.OK -> "GPS: точный"
    AzimuthGpsStatus.POOR -> "Нет точного GPS — подсказки молчат"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinishSheet(onAction: (AzimuthSessionAction) -> Unit) {
    ModalBottomSheet(
        modifier = Modifier.belowStatusBar(),
        onDismissRequest = { onAction(AzimuthSessionAction.CancelFinish) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp).fillMaxWidth()) {
            Text("Завершить тренировку?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Текущий перегон будет засчитан как незавершённый.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(Dimens.SIZE_DOUBLE.dp))
            Button(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                onClick = { onAction(AzimuthSessionAction.ConfirmSave) }
            ) { Text("Сохранить и открыть разбор") }
            Spacer(Modifier.height(Dimens.SIZE_HALF.dp))
            OutlinedButton(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                onClick = { onAction(AzimuthSessionAction.ConfirmDiscard) }
            ) { Text("Отменить тренировку") }
            Spacer(Modifier.height(Dimens.SIZE_HALF.dp))
            OutlinedButton(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                onClick = { onAction(AzimuthSessionAction.CancelFinish) }
            ) { Text("Продолжить") }
            Spacer(Modifier.height(Dimens.SIZE_BASE.dp))
        }
    }
}

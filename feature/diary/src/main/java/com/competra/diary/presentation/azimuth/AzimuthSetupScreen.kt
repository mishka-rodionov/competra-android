package com.competra.diary.presentation.azimuth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.azimuth.AzimuthSetupAction
import com.competra.diary.data.azimuth.AzimuthSetupState
import com.competra.diary.data.azimuth.OfflineMapStatus
import com.competra.domain.diary.azimuth.AzimuthDefaults
import com.competra.domain.models.diary.azimuth.AzimuthCueChannel
import com.competra.domain.models.diary.azimuth.AzimuthMode
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import kotlin.math.roundToInt

/** Подготовка к тренировке азимута: дистанция на карте, перегоны, режим, коридор, сигналы, «Начать». */
@Composable
fun AzimuthSetupScreen(
    courseId: Long,
    plannedSessionId: Long? = null,
    viewModel: AzimuthSetupViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    // Перезагрузка при каждом возврате на экран — после правки точек в редакторе.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, courseId) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) viewModel.load(
                courseId,
                plannedSessionId
            ) }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        SetupContent(state, viewModel::onAction)
    }
    state.blockedMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { viewModel.onAction(AzimuthSetupAction.DismissBlocked) },
            confirmButton = { TextButton(
                onClick = { viewModel.onAction(AzimuthSetupAction.DismissBlocked) }
            ) { Text("Понятно") } },
            title = { Text("Нельзя начать") },
            text = { Text(message) }
        )
    }
}

@Composable
private fun SetupContent(state: AzimuthSetupState, onAction: (AzimuthSetupAction) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.SIZE_BASE.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onAction(AzimuthSetupAction.Back) }, modifier = Modifier.offset(x = (-12).dp)) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Text(
                state.course?.name ?: "Подготовка",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onAction(AzimuthSetupAction.EditCourse) }) { Text("Точки") }
        }
        if (state.isMissing) {
            Text("Дистанция не найдена.", modifier = Modifier.padding(Dimens.SIZE_BASE.dp))
            return
        }
        val course = state.course ?: run {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AzimuthCourseMap(
                points = course.points,
                map = course.map,
                mapFilePath = course.mapFilePath,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clipToBounds()
            )
            OfflineMapLine(state.offlineMap) { onAction(AzimuthSetupAction.RetryMap) }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Перегоны", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    state.legs.forEachIndexed { index, leg ->
                        if (index > 0) HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(
                                "${leg.fromLabel} → ${leg.toLabel}",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                lengthText(leg.lengthMeters),
                                modifier = Modifier.weight(0.8f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "${bearingText(leg.magneticBearingDeg)} магн.",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        "Азимут — магнитный, как покажет компас. Во время бега номер, азимут и длину перегона приложение не объявляет.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SectionTitle("Режим")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AzimuthMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { onAction(AzimuthSetupAction.SelectMode(mode)) },
                        label = { Text(mode.label()) }
                    )
                }
            }
            Text(
                state.mode.description(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (state.mode != AzimuthMode.BLIND) {
                SectionTitle("Коридор: ±${state.corridorHalfWidthMeters} м от линии")
                Slider(
                    value = state.corridorHalfWidthMeters.toFloat(),
                    onValueChange = { onAction(AzimuthSetupAction.CorridorChanged(((it / 5f).roundToInt() * 5))) },
                    valueRange = AzimuthDefaults.MIN_CORRIDOR_HALF_WIDTH_M.toFloat()..AzimuthDefaults.MAX_CORRIDOR_HALF_WIDTH_M.toFloat(),
                    steps = (AzimuthDefaults.MAX_CORRIDOR_HALF_WIDTH_M - AzimuthDefaults.MIN_CORRIDOR_HALF_WIDTH_M) / 5 - 1
                )
            }

            SectionTitle("Сигналы")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AzimuthCueChannel.entries.forEach { channel ->
                    FilterChip(
                        selected = state.cueChannel == channel,
                        onClick = { onAction(AzimuthSetupAction.SelectChannel(channel)) },
                        label = { Text(channel.label()) }
                    )
                }
            }
            OutlinedButton(onClick = { onAction(AzimuthSetupAction.TestCues) }) { Text("Проверить звук") }
            CueHints(state)

            Text(
                "Телефон лучше держать на плече или на руке, а не в рюкзаке: так GPS точнее. Телефоны с двухчастотным GPS (L5) точнее остальных.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(Modifier.height(8.dp))
        }
        Button(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.SIZE_BASE.dp)
                .height(56.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
            onClick = { onAction(AzimuthSetupAction.Start) }
        ) { Text("Начать") }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun OfflineMapLine(status: OfflineMapStatus, onRetry: () -> Unit) {
    val (text, retry) = when (status) {
        OfflineMapStatus.NO_MAP -> "Без карты-растра: подложка — OpenStreetMap" to false
        OfflineMapStatus.DOWNLOADING -> "Сохраняем карту для работы без интернета…" to false
        OfflineMapStatus.STORED -> "Карта сохранена для работы без интернета" to false
        OfflineMapStatus.FAILED -> "Карту не удалось сохранить. Тренироваться можно и без неё — подложка нужна только для разбора" to true
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (retry) TextButton(onClick = onRetry) { Text("Повторить") }
    }
}

@Composable
private fun CueHints(state: AzimuthSetupState) {
    val hints = buildList {
        if (state.cueChannel == AzimuthCueChannel.SOUND && !state.headphonesConnected) {
            add("Для подсказки стороны нужны наушники: без них «левее» звучит ниже, «правее» — выше.")
        }
        if (state.cueChannel == AzimuthCueChannel.VOICE && state.voiceAvailable == false) {
            add("На телефоне нет русского голоса — вместо голоса будут тоны.")
        }
        if (state.cueChannel != AzimuthCueChannel.VIBRATION) {
            add("Для безопасности — один наушник или наушники с костной проводимостью.")
        }
    }
    hints.forEach { Text(
        it,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    ) }
}

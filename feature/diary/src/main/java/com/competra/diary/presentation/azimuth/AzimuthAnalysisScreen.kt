package com.competra.diary.presentation.azimuth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.azimuth.AzimuthAnalysisAction
import com.competra.diary.data.azimuth.AzimuthAnalysisState
import com.competra.domain.diary.azimuth.DeviationLevel
import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

/** Разбор азимутной тренировки: карта, итоги, профиль перегона, таблица перегонов. */
@Composable
fun AzimuthAnalysisScreen(workoutId: Long, viewModel: AzimuthAnalysisViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(workoutId) { viewModel.load(workoutId) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AnalysisContent(state, viewModel::onAction)
    }
}

@Composable
private fun AnalysisContent(state: AzimuthAnalysisState, onAction: (AzimuthAnalysisAction) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.SIZE_BASE.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onAction(AzimuthAnalysisAction.Back) }, modifier = Modifier.offset(x = (-12).dp)) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Text(
                state.course?.name ?: "Разбор азимута",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return
        }
        val legs = state.workout?.azimuthLegs.orEmpty()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.course?.let { course ->
                AzimuthCourseMap(
                    points = course.points,
                    map = course.map,
                    mapFilePath = course.mapFilePath,
                    trackLines = state.trackLines,
                    highlightLeg = state.selectedLeg,
                    modifier = Modifier.fillMaxWidth().height(320.dp).clipToBounds()
                )
                Legend(state.corridor)
            }
            SummaryCard(state)
            val profile = state.profiles.firstOrNull { it.legIndex == state.selectedLeg }
            if (profile != null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        val leg = legs.firstOrNull { it.legIndex == profile.legIndex }
                        Text(
                            "Профиль перегона ${leg?.let { "${it.fromLabel} → ${it.toLabel}" } ?: profile.legIndex + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        DeviationProfileChart(profile, state.corridor, Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                }
            }
            Text("Перегоны", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            legs.forEach { leg ->
                LegRow(
                    leg,
                    selected = leg.legIndex == state.selectedLeg
                ) { onAction(AzimuthAnalysisAction.SelectLeg(leg.legIndex)) }
            }
            if (legs.isEmpty()) {
                Text(
                    "Ни один перегон не начат.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.course?.isDeleted == false) {
                OutlinedButton(
                    onClick = { onAction(AzimuthAnalysisAction.RunAgain) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Пробежать ещё раз")
                }
            }
            Box(Modifier.height(Dimens.SIZE_BASE.dp))
        }
    }
}

@Composable
private fun Legend(corridor: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(
            DeviationLevel.INSIDE to "до $corridor м",
            DeviationLevel.NEAR to "до ${corridor * 2} м",
            DeviationLevel.FAR to "дальше",
            DeviationLevel.NONE to "поиск КП"
        ).forEach { (level, label) ->
            Box(Modifier.size(10.dp).background(Color(deviationLevelColor(level)), RoundedCornerShape(2.dp)))
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SummaryCard(state: AzimuthAnalysisState) {
    val summary = state.summary ?: return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val drift = summary.systematicDriftDeg
            Text("Систематический увод", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    drift == null -> "Нужен хотя бы один взятый перегон длиннее 100 м"
                    abs(drift) < 0.05 -> "Увода нет: в среднем 0° ± %.1f°".format(summary.driftSpreadDeg ?: 0.0)
                    else -> "Уводит ${if (drift > 0) "вправо" else "влево"} на %.1f° ± %.1f° (перегонов: %d)"
                        .format(abs(drift), summary.driftSpreadDeg ?: 0.0, summary.driftLegsCount)
                },
                style = MaterialTheme.typography.bodyLarge
            )
            val declination = state.declinationDeg
            if (declination != null && summary.matchesDeclination(declination)) {
                Text(
                    "Увод совпадает со склонением (%.1f°) — проверьте, что ориентируете карту по магнитным линиям.".format(
                        declination
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            summary.inCorridorShare?.let {
                Text("В коридоре: ${(it * 100).roundToInt()}% времени", style = MaterialTheme.typography.bodyMedium)
            }
            Text("Поиск КП: ${clockText(summary.totalSearchSeconds)}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Взято КП: ${summary.legsCompleted}, пропущено: ${summary.legsSkipped}",
                style = MaterialTheme.typography.bodyMedium
            )
            if (summary.hasPoorGps) {
                Text(
                    "На отмеченных перегонах был неточный GPS — эти отрезки в расчёт не вошли.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            state.workout?.workout?.medianGpsAccuracyMeters?.let {
                Text(
                    "Точность GPS (медиана): %.0f м".format(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LegRow(leg: AzimuthLegResult, selected: Boolean, onClick: () -> Unit) {
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = container)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row {
                Text(
                    "${leg.fromLabel} → ${leg.toLabel}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${leg.lengthMeters} м • ${leg.durationSeconds?.let { clockText(it) } ?: "—"}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (leg.isSkipped) {
                Text(
                    "КП пропущен",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text(
                    "Промах у КП: ${deviationText(leg.finishMissMeters)} • ${angleText(leg.angularErrorDeg)}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                "Макс.: ${deviationText(
                    leg.maxDeviationMeters
                )} • среднее: ${deviationText(
                    leg.meanDeviationMeters
                )} • СКО: ${leg.rmsDeviationMeters?.let { "$it м" } ?: "—"}",
                style = MaterialTheme.typography.bodySmall
            )
            val outShare = leg.durationSeconds?.takeIf { it > 0 }?.let { d -> leg.outOfCorridorSeconds?.let { (it * 100.0 / d).roundToInt() } }
            Text(
                "Вне коридора: ${leg.outOfCorridorSeconds?.let { clockText(it) } ?: "—"}${outShare?.let { " ($it%)" } ?: ""} • поиск КП: ${leg.searchSeconds?.let { clockText(it) } ?: "—"}",
                style = MaterialTheme.typography.bodySmall
            )
            if (leg.hasPoorGps) {
                Text(
                    "Неточный GPS на перегоне",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

package com.competra.diary.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.competra.designsystem.colors.chartColors
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.zones.BandComparison
import com.competra.domain.diary.zones.IntensityBand
import com.competra.domain.diary.zones.ManualZonePreset
import com.competra.domain.diary.zones.ZoneTargetComparison
import com.competra.domain.diary.zones.ZoneTimeTotals
import com.competra.domain.diary.zones.manualZonePresetMinutes
import com.competra.domain.models.diary.WorkoutType
import com.competra.resources.R
import com.competra.ui.components.heartRateZoneColor
import com.competra.ui.components.heartRateZoneLabel

/*
 * Ручные зоны и полосы «цель | факт» (этап 4е, раздел 13.3 спеки `training-plan-stages-3-4.md`). Цвета отклонений —
 * из `PlanComplianceColors`, рядом с цветом всегда числа. Те же правила в вебе — `src/features/diary/ZonesViews.tsx`.
 */

/** Пустые поля минут Z1..Z5. */
val EMPTY_MANUAL_ZONE_INPUTS: List<String> = List(HeartRateZones.ZONE_COUNT) { "" }

/** Поля минут из сохранённых секунд; не введены — пустые поля. */
fun manualZoneInputsOf(seconds: List<Int>?): List<String> =
    seconds?.takeIf { it.size == HeartRateZones.ZONE_COUNT }?.map { if (it == 0) "" else Math.floorDiv(it + 30, 60).toString() }
        ?: EMPTY_MANUAL_ZONE_INPUTS

/** Секунды Z1..Z5 из полей минут; все пустые или нули — `null` (не введены). Пустое поле — 0. */
fun manualZoneSecondsOf(inputs: List<String>): List<Int>? {
    val minutes = inputs.map { it.trim().toIntOrNull() ?: 0 }
    return minutes.takeIf { m -> m.any { it != 0 } }?.map { it * 60 }
}

/** Название заготовки. */
fun ManualZonePreset.label(): String = when (this) {
    ManualZonePreset.EASY -> "Лёгкая"
    ManualZonePreset.LONG -> "Длительная"
    ManualZonePreset.RECOVERY -> "Восстановление"
    ManualZonePreset.TEMPO -> "Темповая"
    ManualZonePreset.INTERVALS -> "Интервалы"
}

/** Название полосы. */
fun IntensityBand.label(): String = when (this) {
    IntensityBand.EASY -> "Лёгкая"
    IntensityBand.MODERATE -> "Средняя"
    IntensityBand.HARD -> "Тяжёлая"
}

/** Зоны полосы — подпись «Z1–Z2». */
private fun IntensityBand.zonesText(): String = when (this) {
    IntensityBand.EASY -> "Z1–Z2"
    IntensityBand.MODERATE -> "Z3"
    IntensityBand.HARD -> "Z4–Z5"
}

/**
 * Блок «Время по зонам» у тренировки без пульса: пять полей минут Z1..Z5 с подписями зон и быстрые заготовки по типу
 * тренировки (заготовка только заполняет поля). Заготовка типа [workoutType] — первой; без длительности
 * [durationSeconds] заготовок нет.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManualZonesInput(
    inputs: List<String>,
    onChange: (List<String>) -> Unit,
    durationSeconds: Int?,
    workoutType: WorkoutType?,
    error: String?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Время по зонам", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            "Без пульсометра: сколько минут было в каждой зоне. Необязательно.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val typePreset = ManualZonePreset.forType(workoutType)
        val presets = listOfNotNull(typePreset) + ManualZonePreset.entries.filter { it != typePreset }
        if (durationSeconds != null && durationSeconds > 0) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { preset ->
                    AssistChip(
                        onClick = {
                            manualZonePresetMinutes(preset, durationSeconds)?.let { minutes ->
                                onChange(minutes.map { if (it == 0) "" else it.toString() })
                            }
                        },
                        label = { Text(preset.label()) }
                    )
                }
            }
        }
        inputs.forEachIndexed { index, value ->
            val zone = index + 1
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .height(40.dp)
                        .background(heartRateZoneColor(zone, chartColors()), RoundedCornerShape(3.dp))
                )
                Text(
                    heartRateZoneLabel(zone),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { text ->
                        val digits = text.filter { it.isDigit() }.take(4)
                        onChange(inputs.mapIndexed { i, old -> if (i == index) digits else old })
                    },
                    singleLine = true,
                    suffix = { Text("мин") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(120.dp)
                )
            }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

/** Покрытие времени в зонах: «по 7 из 9 тренировок: 5 по пульсу, 2 вручную». */
fun ZoneTimeTotals.coverageText(): String = zoneCoverageText(workoutsCount, byHeartRate, manual)

/**
 * Покрытие времени в зонах: «по 7 из 9 тренировок: 5 по пульсу, 2 вручную»; только по пульсу — «по 5 из 9 тренировок с
 * пульсом», только вручную — «по 2 из 9 тренировок вручную».
 */
fun zoneCoverageText(workoutsCount: Int, byHeartRate: Int, manual: Int): String {
    val base = "по ${byHeartRate + manual} из $workoutsCount ${trainingsWord(workoutsCount)}"
    return when {
        byHeartRate > 0 && manual > 0 -> "$base: $byHeartRate по пульсу, $manual вручную"
        manual > 0 -> "$base вручную"
        else -> "$base с пульсом"
    }
}

/** «тренировки» / «тренировок» после «из N». */
private fun trainingsWord(count: Int): String = if (count % 10 == 1 && count % 100 != 11) "тренировки" else "тренировок"

/**
 * Сравнение распределения недели или блока с целью блока: три полосы «Лёгкая: цель 80 % → 72 %» — факт цветом
 * отклонения (≤ 5 п. п. зелёный, ≤ 10 жёлтый, больше оранжевый), полоска факта с чертой цели. Мало данных — подпись
 * «Мало данных по зонам: по 2 из 6 тренировок».
 */
@Composable
fun ZoneTargetBars(comparison: ZoneTargetComparison, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (comparison.isInsufficient) {
            val t = comparison.totals
            Text(
                "Мало данных по зонам: по ${t.coveredWorkouts} из ${t.workoutsCount} ${trainingsWord(t.workoutsCount)}",
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
            return@Column
        }
        comparison.bands.forEach { BandRow(it) }
        Text(comparison.totals.coverageText(), style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

@Composable
private fun BandRow(band: BandComparison) {
    val color = band.level.color() ?: MaterialTheme.colorScheme.onSurface
    val description = stringResource(
        R.string.cd_zone_band,
        band.band.label(),
        band.targetPercent,
        band.factPercent
    )
    Column(modifier = Modifier.semantics { contentDescription = description }) {
        Text(
            buildAnnotatedString {
                append("${band.band.label()} (${band.band.zonesText()}): цель ${band.targetPercent} % → ")
                withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append("${band.factPercent} %") }
            },
            style = MaterialTheme.typography.bodySmall
        )
        TargetBar(fraction = band.factPercent / 100f, target = band.targetPercent / 100f, color = color)
    }
}

/** Полоска факта цветом отклонения и вертикальная черта цели. */
@Composable
private fun TargetBar(fraction: Float, target: Float, color: Color) {
    var widthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .onSizeChanged { widthPx = it.width }
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color, RoundedCornerShape(5.dp))
        )
        val x = with(density) { (widthPx * target.coerceIn(0f, 1f)).toDp() } - 1.dp
        Box(
            modifier = Modifier
                .offset(x = x.coerceAtLeast(0.dp))
                .width(2.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.onSurface)
        )
    }
}

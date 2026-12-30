package com.competra.diary.presentation.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.chartColors
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.MAX_HEART_RATE_SAMPLE_GAP_SEC
import com.competra.domain.models.sensors.HeartRateSample
import com.competra.ui.components.heartRateZoneColor
import com.competra.ui.components.heartRateZoneLabel
import kotlin.math.roundToInt

/**
 * График пульса по времени. Есть зоны — под линией цветные полосы зон. Разрывы дольше
 * [MAX_HEART_RATE_SAMPLE_GAP_SEC] (обрыв связи, пауза) не соединяются.
 */
@Composable
fun HeartRateChart(samples: List<HeartRateSample>, zones: HeartRateZones?, modifier: Modifier = Modifier) {
    if (samples.size < 2) return
    val lineColor = MaterialTheme.colorScheme.onSurface
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val colors = chartColors()
    val minBpm = minOf(samples.minOf { it.bpm }, zones?.bounds?.first() ?: Int.MAX_VALUE) - 5
    val maxBpm = maxOf(samples.maxOf { it.bpm }, zones?.maxHeartRate ?: 0) + 5
    val t0 = samples.first().timestampMs
    val duration = (samples.last().timestampMs - t0).coerceAtLeast(1L)

    Column(modifier = modifier) {
        Row {
            Column(modifier = Modifier.height(160.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text("$maxBpm", style = MaterialTheme.typography.labelSmall, color = axisColor)
                Text("$minBpm", style = MaterialTheme.typography.labelSmall, color = axisColor)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) {
                fun y(bpm: Int): Float = size.height * (1f - (bpm - minBpm).toFloat() / (maxBpm - minBpm))
                fun x(t: Long): Float = size.width * (t - t0).toFloat() / duration

                zones?.let {
                    for (zone in 1..HeartRateZones.ZONE_COUNT) {
                        val top = if (zone == HeartRateZones.ZONE_COUNT) maxBpm else it.bounds[zone]
                        val bottom = it.bounds[zone - 1]
                        drawRect(
                            color = heartRateZoneColor(zone, colors).copy(alpha = 0.18f),
                            topLeft = Offset(0f, y(top)),
                            size = Size(size.width, y(bottom) - y(top))
                        )
                    }
                }

                val path = Path()
                samples.forEachIndexed { i, sample ->
                    val px = x(sample.timestampMs)
                    val py = y(sample.bpm)
                    val gap = i > 0 && sample.timestampMs - samples[i - 1].timestampMs > MAX_HEART_RATE_SAMPLE_GAP_SEC * 1000
                    if (i == 0 || gap) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(path, color = lineColor, style = Stroke(width = 2.dp.toPx()))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0:00", style = MaterialTheme.typography.labelSmall, color = axisColor)
            Text(
                formatWorkoutDuration((duration / 1000).toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = axisColor
            )
        }
    }
}

/** Время в пяти зонах: горизонтальные полосы с минутами и процентами. [secondsByZone] — индекс 0 ниже зон, 1..5. */
@Composable
fun TimeInZones(secondsByZone: List<Long>, zones: HeartRateZones?, modifier: Modifier = Modifier) {
    val total = secondsByZone.sum().coerceAtLeast(1L)
    val colors = chartColors()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (zone in HeartRateZones.ZONE_COUNT downTo 0) {
            val seconds = secondsByZone.getOrElse(zone) { 0L }
            if (zone == 0 && seconds == 0L) continue
            val fraction = seconds.toFloat() / total
            // Без зон в профиле (только ручные зоны, этап 4е) — без диапазона пульса.
            val range = zones?.let {
                when (zone) {
                    0 -> "< ${it.bounds[0]}"
                    HeartRateZones.ZONE_COUNT -> "${it.bounds[zone - 1]}+"
                    else -> "${it.bounds[zone - 1]}–${it.bounds[zone] - 1}"
                }
            }
            Column {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        listOfNotNull(heartRateZoneLabel(zone), range).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${formatMinutes(seconds)} · ${(fraction * 100).roundToInt()} %",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(heartRateZoneColor(zone, colors), RoundedCornerShape(5.dp))
                    )
                }
            }
        }
    }
}

private fun formatMinutes(seconds: Long): String {
    val minutes = seconds / 60
    return if (minutes > 0) "$minutes мин" else "$seconds с"
}

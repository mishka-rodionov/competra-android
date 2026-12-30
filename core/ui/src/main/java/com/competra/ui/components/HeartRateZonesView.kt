package com.competra.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.ChartColors
import com.competra.designsystem.colors.MapColors
import com.competra.designsystem.colors.chartColors
import com.competra.domain.diary.HeartRateZones

/** Цвет пульсовой зоны для полосок и меток: 0 — ниже первой зоны, 1..5 — зоны. Для линий на карте — [MapColors]. */
fun heartRateZoneColor(zone: Int, colors: ChartColors): Color =
    colors.heartRateZones.getOrElse(zone) { colors.heartRateZones.first() }

/** Цвет пульсовой зоны для числа пульса и иконки рядом с ним. */
fun heartRateZoneTextColor(zone: Int, colors: ChartColors): Color =
    colors.heartRateZoneTexts.getOrElse(zone) { colors.heartRateZoneTexts.first() }

/** Подпись зоны: «Z1 Восстановление». */
fun heartRateZoneLabel(zone: Int): String = when (zone) {
    1 -> "Z1 Восстановление"
    2 -> "Z2 Аэробная"
    3 -> "Z3 Темповая"
    4 -> "Z4 Пороговая"
    5 -> "Z5 Максимальная"
    else -> "Ниже Z1"
}

/** Границы пяти зон списком: цвет, название и диапазон уд/мин. */
@Composable
fun HeartRateZonesList(zones: HeartRateZones, modifier: Modifier = Modifier) {
    val colors = chartColors()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (zone in 1..HeartRateZones.ZONE_COUNT) {
            val from = zones.bounds[zone - 1]
            val range = if (zone == HeartRateZones.ZONE_COUNT) "$from+" else "$from–${zones.bounds[zone] - 1}"
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(heartRateZoneColor(zone, colors), RoundedCornerShape(3.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    heartRateZoneLabel(zone),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Text("$range уд/мин", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

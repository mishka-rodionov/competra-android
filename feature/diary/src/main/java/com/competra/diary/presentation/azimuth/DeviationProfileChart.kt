package com.competra.diary.presentation.azimuth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.chartColors
import com.competra.designsystem.colors.semanticColors
import com.competra.domain.diary.azimuth.LegProfile
import kotlin.math.abs
import kotlin.math.max

/**
 * Профиль перегона: отклонение `d` (вверх — справа от линии) от продвижения `s`, полоса коридора ±W,
 * вертикаль — перпендикуляр через КП. Поиск КП — серым. Видно, где копилась ошибка.
 */
@Composable
fun DeviationProfileChart(profile: LegProfile, corridor: Int, modifier: Modifier = Modifier) {
    val lineColor = MaterialTheme.colorScheme.primary
    val axisColor = MaterialTheme.colorScheme.outline
    val bandColor = semanticColors().success.copy(alpha = 0.12f)
    val searchColor = chartColors().noData
    val points = profile.points
    val maxS = max(profile.lengthMeters, points.maxOfOrNull { it.progressMeters } ?: 0.0).coerceAtLeast(1.0)
    val minS = (points.minOfOrNull { it.progressMeters } ?: 0.0).coerceAtMost(0.0)
    val maxD = max(corridor * 2.0, points.maxOfOrNull { abs(it.deviationMeters) } ?: 0.0) * 1.1

    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                "справа ↑",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                "±${corridor} м — коридор",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
            fun x(s: Double) = ((s - minS) / (maxS - minS) * size.width).toFloat()
            fun y(d: Double) = (size.height / 2 - d / maxD * size.height / 2).toFloat()

            drawRect(
                bandColor,
                topLeft = Offset(0f, y(corridor.toDouble())),
                size = Size(size.width, y(-corridor.toDouble()) - y(corridor.toDouble()))
            )
            drawLine(axisColor, Offset(0f, y(0.0)), Offset(size.width, y(0.0)), strokeWidth = 1.5f)
            drawLine(
                axisColor,
                Offset(x(profile.lengthMeters), 0f),
                Offset(x(profile.lengthMeters), size.height),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )
            if (points.size > 1) {
                val leg = Path()
                val search = Path()
                var legStarted = false
                var searchStarted = false
                points.forEach { p ->
                    val px = x(p.progressMeters)
                    val py = y(p.deviationMeters)
                    if (!p.isSearch) {
                        if (legStarted) leg.lineTo(px, py) else leg.moveTo(px, py).also { legStarted = true }
                    } else {
                        if (!searchStarted) {
                            // Поиск продолжает линию перегона от последней точки до перпендикуляра.
                            val last = points.lastOrNull { !it.isSearch }
                            if (last != null) search.moveTo(
                                    x(last.progressMeters),
                                    y(last.deviationMeters)
                                ) else search.moveTo(px, py)
                            searchStarted = true
                        }
                        search.lineTo(px, py)
                    }
                }
                drawPath(search, searchColor, style = Stroke(width = 3f))
                drawPath(leg, lineColor, style = Stroke(width = 4f))
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                "слева ↓  •  0 м",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                "КП — ${lengthText(profile.lengthMeters)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

package com.competra.diary.presentation.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.chartColors
import com.competra.diary.data.stats.VolumeMetric
import com.competra.diary.presentation.common.WEEKDAY_SHORT
import com.competra.diary.presentation.common.color
import com.competra.diary.presentation.common.formatDistanceKm
import com.competra.diary.presentation.common.formatTotalDuration
import com.competra.domain.diary.load.LoadBucket
import com.competra.domain.diary.stats.DiaryPeriodType
import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.SportTotals
import com.competra.domain.diary.stats.VolumeBucket
import com.competra.domain.models.diary.SportType

private val CHART_HEIGHT = 160.dp

/** Первые буквы месяцев — подписи столбиков года. */
private val MONTH_LETTERS = listOf("Я", "Ф", "М", "А", "М", "И", "И", "А", "С", "О", "Н", "Д")

/** Значение корзины для выбранной меры. */
internal fun SportTotals.value(metric: VolumeMetric): Long = when (metric) {
    VolumeMetric.TIME -> durationSeconds
    VolumeMetric.DISTANCE -> distanceMeters
}

/** Подпись значения: «5 ч 20 мин» или «42,3 км». */
internal fun formatMetric(value: Long, metric: VolumeMetric): String = when (metric) {
    VolumeMetric.TIME -> formatTotalDuration(value)
    VolumeMetric.DISTANCE -> formatDistanceKm(value)
}

/**
 * Столбики объёма: по дням недели или по неделям месяца / года, каждый разбит по цветам видов спорта
 * (снизу вверх в порядке [SportType]). [planned] — план той же корзины (сумма целей плановых в той же
 * мере): рисуется контуром поверх, факт — заливкой. Свой Canvas, как `HeartRateCharts.kt`.
 */
@Composable
fun VolumeBarChart(
    buckets: List<VolumeBucket>,
    periodType: DiaryPeriodType,
    metric: VolumeMetric,
    modifier: Modifier = Modifier,
    planned: List<Long> = emptyList()
) {
    if (buckets.isEmpty()) return
    val maxValue = maxOf(buckets.maxOf { it.total.value(metric) }, planned.maxOrNull() ?: 0L)
    val planColor = MaterialTheme.colorScheme.onSurface
    val sportColors = chartColors().sports
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Column(modifier = modifier) {
        Text(
            text = if (maxValue > 0) "макс. ${formatMetric(maxValue, metric)}" else "нет данных",
            style = MaterialTheme.typography.labelSmall,
            color = axisColor
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(CHART_HEIGHT)
        ) {
            drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            if (maxValue <= 0) return@Canvas
            val slot = size.width / buckets.size
            val barWidth = (slot * 0.7f).coerceAtLeast(1f)
            val radius = CornerRadius(minOf(barWidth / 4f, 3.dp.toPx()))
            buckets.forEachIndexed { index, bucket ->
                var top = size.height
                val left = index * slot + (slot - barWidth) / 2f
                SportType.entries.forEach { sport ->
                    val v = bucket.bySport[sport]?.value(metric) ?: 0L
                    if (v <= 0L) return@forEach
                    val h = size.height * v / maxValue
                    drawRoundRect(
                        color = sport.color(sportColors),
                        topLeft = Offset(left, top - h),
                        size = Size(barWidth, h),
                        cornerRadius = radius
                    )
                    top -= h
                }
                val plan = planned.getOrNull(index) ?: 0L
                if (plan > 0L) {
                    val h = size.height * plan / maxValue
                    drawRoundRect(
                        color = planColor,
                        topLeft = Offset(left, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = radius,
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                        )
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            buckets.forEachIndexed { index, bucket ->
                val label = when (periodType) {
                    DiaryPeriodType.WEEK -> WEEKDAY_SHORT[index]
                    DiaryPeriodType.MONTH -> "${bucket.range.start.dayOfMonth}"
                    // Год: буква месяца у первой недели месяца (по понедельнику) — неделя 1 января
                    // может относиться к прошлому году.
                    DiaryPeriodType.YEAR -> {
                        val month = bucket.range.start.monthValue
                        if (index == 0 || buckets[index - 1].range.start.monthValue != month) MONTH_LETTERS[month - 1] else ""
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = axisColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Накопительный объём «с начала года»: этот год сплошной линией (до сегодня, если год текущий),
 * прошлый — пунктиром.
 *
 * @param current Значения этого года по дням.
 * @param previous Значения прошлого года по дням.
 * @param currentDays Сколько дней этого года рисовать.
 */
@Composable
fun CumulativeChart(
    current: List<Long>,
    previous: List<Long>,
    currentDays: Int,
    metric: VolumeMetric,
    currentLabel: String,
    previousLabel: String,
    modifier: Modifier = Modifier
) {
    val currentColor = MaterialTheme.colorScheme.primary
    val previousColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val shownCurrent = current.take(currentDays.coerceIn(0, current.size))
    val maxValue = maxOf(shownCurrent.maxOrNull() ?: 0L, previous.maxOrNull() ?: 0L)
    Column(modifier = modifier) {
        Text(
            text = if (maxValue > 0) "макс. ${formatMetric(maxValue, metric)}" else "нет данных",
            style = MaterialTheme.typography.labelSmall,
            color = previousColor
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(CHART_HEIGHT)
        ) {
            drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            if (maxValue <= 0) return@Canvas
            val days = maxOf(current.size, previous.size).coerceAtLeast(2)
            fun line(values: List<Long>): Path = Path().apply {
                values.forEachIndexed { i, v ->
                    val x = size.width * i / (days - 1)
                    val y = size.height * (1f - v.toFloat() / maxValue)
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(
                line(previous),
                color = previousColor,
                style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            )
            drawPath(line(shownCurrent), color = currentColor, style = Stroke(width = 2.5.dp.toPx()))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem(currentColor, "$currentLabel · ${formatMetric(shownCurrent.lastOrNull() ?: 0L, metric)}")
            LegendItem(previousColor, "$previousLabel · ${formatMetric(previous.lastOrNull() ?: 0L, metric)}")
        }
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(width = 16.dp, height = 3.dp)) { drawRect(color) }
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = text, style = MaterialTheme.typography.labelSmall)
    }
}

/** Легенда цветов видов спорта под столбиками. */
@Composable
fun SportLegend(sports: List<SportType>, labelOf: (SportType) -> String, modifier: Modifier = Modifier) {
    val colors = chartColors().sports
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        sports.forEach { sport ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp)) {
                    Canvas(modifier = Modifier.size(8.dp)) { drawCircle(sport.color(colors)) }
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = labelOf(sport), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * Столбики нагрузки sRPE по тем же корзинам, что и объём (дни недели или недели месяца / года). Тренировки
 * без RPE в столбик не входят — покрытие подписывается под графиком.
 */
@Composable
fun LoadBarChart(buckets: List<LoadBucket>, periodType: DiaryPeriodType, modifier: Modifier = Modifier) {
    if (buckets.isEmpty()) return
    val maxValue = buckets.maxOf { it.load.sessionRpe }
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val barColor = MaterialTheme.colorScheme.tertiary
    Column(modifier = modifier) {
        Text(
            text = if (maxValue > 0) "макс. $maxValue" else "нет оценок RPE",
            style = MaterialTheme.typography.labelSmall,
            color = axisColor
        )
        Canvas(modifier = Modifier.fillMaxWidth().height(CHART_HEIGHT * 0.75f)) {
            drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            if (maxValue <= 0) return@Canvas
            val slot = size.width / buckets.size
            val barWidth = (slot * 0.7f).coerceAtLeast(1f)
            val radius = CornerRadius(minOf(barWidth / 4f, 3.dp.toPx()))
            buckets.forEachIndexed { index, bucket ->
                val v = bucket.load.sessionRpe
                if (v <= 0L) return@forEachIndexed
                val h = size.height * v / maxValue
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(index * slot + (slot - barWidth) / 2f, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = radius
                )
            }
        }
        BucketLabels(buckets.map { it.range }, periodType, axisColor)
    }
}

/** Подписи корзин: дни недели, числа понедельников месяца или буквы месяцев года. */
@Composable
private fun BucketLabels(ranges: List<LocalDateRange>, periodType: DiaryPeriodType, color: Color) {
    Row(modifier = Modifier.fillMaxWidth()) {
        ranges.forEachIndexed { index, range ->
            val label = when (periodType) {
                DiaryPeriodType.WEEK -> WEEKDAY_SHORT[index]
                DiaryPeriodType.MONTH -> "${range.start.dayOfMonth}"
                DiaryPeriodType.YEAR -> {
                    val month = range.start.monthValue
                    if (index == 0 || ranges[index - 1].start.monthValue != month) MONTH_LETTERS[month - 1] else ""
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

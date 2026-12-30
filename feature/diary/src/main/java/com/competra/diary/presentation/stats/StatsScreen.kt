package com.competra.diary.presentation.stats

import com.competra.designsystem.colors.chartColors
import com.competra.designsystem.theme.tabularNumbers
import com.competra.diary.presentation.common.zoneCoverageText
import com.competra.domain.models.diary.SkipReason
import com.competra.diary.presentation.common.label
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.stats.StatsAction
import com.competra.diary.data.stats.StatsState
import com.competra.diary.data.stats.VolumeMetric
import com.competra.diary.presentation.common.TimeInZones
import com.competra.diary.presentation.common.color
import com.competra.diary.presentation.common.formatDistanceKm
import com.competra.diary.presentation.common.formatTotalDuration
import com.competra.diary.presentation.common.coverageText
import com.competra.diary.presentation.common.summaryText
import com.competra.diary.presentation.common.workoutsCountText
import com.competra.diary.presentation.common.shortLabel
import com.competra.diary.presentation.common.shortTitle
import com.competra.diary.presentation.common.title
import com.competra.domain.diary.stats.DiaryPeriod
import com.competra.domain.diary.stats.DiaryPeriodType
import com.competra.domain.diary.stats.SportTotals
import com.competra.domain.diary.stats.percentChange
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import java.time.YearMonth
import kotlin.math.roundToInt

/** «Статистика» дневника: итоги, объём, виды спорта, время в зонах, накопительный объём за год. */
@Composable
fun StatsScreen(viewModel: StatsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        StatsContent(state, viewModel::onAction)
    }
}

@Composable
private fun StatsContent(state: StatsState, onAction: (StatsAction) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SIZE_BASE.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_BASE.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(StatsAction.BackClick) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Text(
                text = "Статистика",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onAction(StatsAction.OpenForm) }) { Text("Форма") }
        }

        PeriodTypeSwitch(state.period.type) { onAction(StatsAction.SelectPeriodType(it)) }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(StatsAction.PreviousPeriod) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_chevron_forward_24px),
                    contentDescription = "Прошлый период",
                    modifier = Modifier.rotate(180f)
                )
            }
            Text(
                text = state.period.title(state.today.year),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onAction(StatsAction.NextPeriod) }, enabled = !state.isCurrentPeriod) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_chevron_forward_24px),
                    contentDescription = "Следующий период",
                    modifier = Modifier.alpha(if (state.isCurrentPeriod) 0.3f else 1f)
                )
            }
        }

        if (state.isLoading || state.summary == null) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(Dimens.SIZE_DOUBLE.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Column
        }
        val summary = state.summary

        if (state.availableSports.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
            ) {
                FilterChip(
                    selected = state.sportFilter == null,
                    onClick = { onAction(StatsAction.SelectSport(null)) },
                    label = { Text("Все") }
                )
                state.availableSports.forEach { sport ->
                    FilterChip(
                        selected = state.sportFilter == sport,
                        onClick = { onAction(StatsAction.SelectSport(sport)) },
                        label = { Text(sport.shortLabel()) },
                        leadingIcon = { Box(
                            modifier = Modifier.size(8.dp).background(sport.color(chartColors().sports), CircleShape)
                        ) }
                    )
                }
            }
        }

        SummaryTiles(summary.totals, state.previousTotals, state.period.type)

        if (summary.workoutsCount == 0) {
            Text(
                text = "В этом периоде нет выполненных тренировок",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Section(title = "Объём") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf(
                    VolumeMetric.TIME to "Время",
                    VolumeMetric.DISTANCE to "Км"
                ).forEachIndexed { index, (metric, label) ->
                    SegmentedButton(
                        selected = state.volumeMetric == metric,
                        onClick = { onAction(StatsAction.SelectMetric(metric)) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 2)
                    ) { Text(label) }
                }
            }
            val planned = state.loadBuckets.map {
                if (state.volumeMetric == VolumeMetric.TIME) it.plannedDurationSeconds else it.plannedDistanceMeters
            }
            VolumeBarChart(
                buckets = state.buckets,
                periodType = state.period.type,
                metric = state.volumeMetric,
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.SIZE_HALF.dp),
                planned = planned
            )
            if (summary.bySport.size > 1) {
                SportLegend(
                    summary.bySport.keys.toList(),
                    labelOf = { it.shortLabel() },
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            state.planProgress.summaryText()?.let { plan ->
                Text(
                    text = "$plan\nПлан — пунктирный контур, факт — заливка",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Dimens.SIZE_HALF.dp)
                )
            }
        }

        // Пропуски с причиной за период (этап 3г): «Болезнь — 2, работа — 1».
        state.planProgress.skippedByReason.takeIf { it.isNotEmpty() }?.let { skips ->
            Section(title = "Пропуски") {
                SkipReason.entries.forEach { reason ->
                    skips[reason]?.let { count ->
                        Text(
                            "${reason.label().replaceFirstChar { it.uppercase() }} — $count",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Text(
                    "Пропущенные с причиной не считаются невыполненными.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (state.load.workoutsCount > 0) {
            Section(
                title = if (state.period.type == DiaryPeriodType.WEEK) "Нагрузка по дням" else "Нагрузка по неделям"
            ) {
                LoadBarChart(
                    buckets = state.loadBuckets,
                    periodType = state.period.type,
                    modifier = Modifier.fillMaxWidth()
                )
                val load = state.load
                Text(
                    text = if (load.hasSessionRpe) "sRPE (RPE × минуты): ${load.sessionRpe} · ${load.coverageText()}"
                    else "Поставьте RPE после тренировок — нагрузка считается по оценке «Как тяжело было?»",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Dimens.SIZE_HALF.dp)
                )
                load.trimp?.takeIf { load.workoutsWithHeartRate > 0 }?.let { trimp ->
                    Text(
                        text = "TRIMP по пульсу: $trimp · по ${load.workoutsWithHeartRate} из ${workoutsCountText(
                            load.workoutsCount
                        )} с пульсом",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (summary.bySport.isNotEmpty()) {
            Section(title = "По видам спорта") {
                val totalDuration = summary.durationSeconds
                summary.bySport.entries.sortedByDescending { it.value.durationSeconds }.forEach { (sport, totals) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(10.dp).background(sport.color(chartColors().sports), CircleShape))
                        Text(
                            text = sport.shortLabel(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(start = Dimens.SIZE_HALF.dp)
                        )
                        val share = if (totalDuration > 0) " · ${(totals.durationSeconds * 100.0 / totalDuration).roundToInt()} %" else ""
                        Text(
                            text = formatTotalDuration(totals.durationSeconds) + share,
                            style = MaterialTheme.typography.bodyMedium.tabularNumbers()
                        )
                    }
                }
            }
        }

        Section(title = "Время в зонах") {
            val zones = state.zones
            val timeInZones = summary.timeInZonesSec
            val manualCount = summary.workoutsWithManualZones
            val heartRateCount = if (zones != null) summary.workoutsWithHeartRate else 0
            when {
                timeInZones == null -> {
                    Text(
                        text = "Задайте ЧСС макс в профиле, чтобы видеть время в пульсовых зонах.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { onAction(StatsAction.ConfigureZonesClick) }) { Text("Настроить зоны") }
                }
                heartRateCount + manualCount == 0 -> Text(
                    text = "В этом периоде нет тренировок с пульсом или временем по зонам",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> {
                    TimeInZones(secondsByZone = timeInZones, zones = zones, modifier = Modifier.fillMaxWidth())
                    // Покрытие с ручными зонами: «по 7 из 9 тренировок: 5 по пульсу, 2 вручную» (этап 4е).
                    Text(
                        text = zoneCoverageText(summary.workoutsCount, heartRateCount, manualCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Dimens.SIZE_HALF.dp)
                    )
                    if (zones == null) {
                        TextButton(
                            onClick = { onAction(StatsAction.ConfigureZonesClick) }
                        ) { Text("Настроить зоны пульса") }
                    }
                }
            }
        }

        val cumulative = state.cumulative
        val previousCumulative = state.previousCumulative
        if (state.period.type == DiaryPeriodType.YEAR && cumulative != null && previousCumulative != null) {
            val year = state.period.range.start.year
            val shownDays = if (year == state.today.year) state.today.dayOfYear else cumulative.durationSeconds.size
            Section(title = "С начала года") {
                CumulativeChart(
                    current = if (state.volumeMetric == VolumeMetric.TIME) cumulative.durationSeconds else cumulative.distanceMeters,
                    previous = if (state.volumeMetric == VolumeMetric.TIME) previousCumulative.durationSeconds else previousCumulative.distanceMeters,
                    currentDays = shownDays,
                    metric = state.volumeMetric,
                    currentLabel = "$year",
                    previousLabel = "${year - 1}",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PeriodTypeSwitch(type: DiaryPeriodType, onSelect: (DiaryPeriodType) -> Unit) {
    val options =
        listOf(DiaryPeriodType.WEEK to "Неделя", DiaryPeriodType.MONTH to "Месяц", DiaryPeriodType.YEAR to "Год")
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = type == value,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
            ) { Text(label) }
        }
    }
}

/** Четыре плитки с разницей к прошлому периоду той же длины. */
@Composable
private fun SummaryTiles(current: SportTotals, previous: SportTotals, type: DiaryPeriodType) {
    val previousLabel = when (type) {
        DiaryPeriodType.WEEK -> "к прошлой неделе"
        DiaryPeriodType.MONTH -> "к прошлому месяцу"
        DiaryPeriodType.YEAR -> "к прошлому году"
    }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
            Tile(
                "Тренировок",
                "${current.workoutsCount}",
                percentChange(current.workoutsCount.toLong(), previous.workoutsCount.toLong()),
                previousLabel,
                Modifier.weight(1f)
            )
            Tile(
                "Время",
                formatTotalDuration(current.durationSeconds),
                percentChange(current.durationSeconds, previous.durationSeconds),
                previousLabel,
                Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
            Tile(
                "Дистанция",
                formatDistanceKm(current.distanceMeters),
                percentChange(current.distanceMeters, previous.distanceMeters),
                previousLabel,
                Modifier.weight(1f)
            )
            Tile(
                "Набор высоты",
                "${current.elevationGainMeters} м",
                percentChange(current.elevationGainMeters, previous.elevationGainMeters),
                previousLabel,
                Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun Tile(label: String, value: String, change: Int?, previousLabel: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(text = value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            // У прошлого периода нет данных — разницу не показываем.
            if (change != null) {
                Text(
                    text = "${if (change > 0) "+" else ""}$change % $previousLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = Dimens.SIZE_HALF.dp)
        )
        content()
    }
}

/** Заголовок периода: «23–29 нояб», «Ноябрь 2026», «2026». */
private fun DiaryPeriod.title(currentYear: Int): String = when (type) {
    DiaryPeriodType.WEEK -> range.shortTitle(currentYear)
    DiaryPeriodType.MONTH -> YearMonth.from(range.start).title()
    DiaryPeriodType.YEAR -> "${range.start.year}"
}

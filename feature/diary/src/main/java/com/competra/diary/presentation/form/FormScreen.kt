package com.competra.diary.presentation.form

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.chartColors
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.form.FormAction
import com.competra.diary.data.form.FormRange
import com.competra.diary.data.form.FormState
import com.competra.diary.presentation.common.color
import com.competra.diary.presentation.common.freshnessText
import com.competra.diary.presentation.common.label
import com.competra.domain.diary.form.FormDay
import com.competra.domain.diary.form.freshnessZone
import com.competra.domain.diary.form.roundHalfUp
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.RacePriority
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"))

/**
 * «Форма» (этап 3б): фитнес (CTL) линией, усталость (ATL) тонкой линией, свежесть (TSB) столбиками ±, дни стартов
 * флажками, прогноз к старту пунктиром. Нажатие на график — значения дня.
 */
@Composable
fun FormScreen(viewModel: FormViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        FormContent(state, viewModel::onAction)
    }
}

@Composable
private fun FormContent(state: FormState, onAction: (FormAction) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.SIZE_BASE.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_BASE.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(FormAction.Back) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Text(text = "Форма", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(Dimens.SIZE_DOUBLE.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Column
        }
        if (state.series.isEmpty()) {
            Text(
                "Форма появится после первых тренировок. Поставьте RPE после тренировки — так она считается точнее.",
                style = MaterialTheme.typography.bodyMedium
            )
            return@Column
        }

        state.today?.let { TodayCard(it) }
        if (state.isSettling) {
            Text(
                "Форма уточняется: мало истории (меньше 42 дней) — фитнес пока занижен.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            FormRange.entries.forEachIndexed { index, range ->
                SegmentedButton(
                    selected = state.range == range,
                    onClick = { onAction(FormAction.SelectRange(range)) },
                    shape = SegmentedButtonDefaults.itemShape(index, FormRange.entries.size)
                ) { Text(if (range == FormRange.DAYS_90) "90 дней" else "Сезон") }
            }
        }

        FormChart(
            series = state.series,
            forecast = state.forecast,
            races = state.races,
            onSelect = { onAction(FormAction.SelectDay(it)) },
            modifier = Modifier.fillMaxWidth().height(240.dp)
        )
        Legend()
        (state.selected ?: state.today)?.let { DayDetails(it) }

        state.raceForecast?.let { forecast ->
            val zone = freshnessZone(forecast.day)
            val priority = forecast.race.racePriority?.let { " (${it.name})" }.orEmpty()
            val text = buildString {
                append(
                    "К старту ${forecast.race.plannedDate.format(
                        DAY_FORMAT
                    )}$priority: свежесть ${forecast.day.freshnessText() ?: "—"}"
                )
                zone?.let { append(" — в зоне «${it.label()}»") }
            }
            InfoCard(title = forecast.race.title ?: "Ближайший старт", text = text)
            if (forecast.needsTaper) {
                Text(
                    "Снизьте объём последних 10 дней примерно на 30 %, чтобы прийти на старт свежим.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Text(
            "По ${state.workoutsWithRpe} из ${state.workoutsCount} тренировок — оценка спортсмена, остальные — по типу тренировки.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Фитнес (CTL) — нагрузка sRPE (RPE × минуты), усреднённая за ~6 недель; усталость (ATL) — за неделю; " +
                "свежесть (TSB) — разница утром дня, долей от фитнеса.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TodayCard(day: FormDay) {
    val zone = freshnessZone(day)
    InfoCard(
        title = "Форма ${roundHalfUp(day.ctl)}",
        text = listOfNotNull(
            "усталость ${roundHalfUp(day.atl)}",
            day.freshnessText()?.let { "свежесть $it" },
            zone?.label()
        ).joinToString(" · "),
        accent = zone?.color(chartColors().form)
    )
}

@Composable
private fun InfoCard(title: String, text: String, accent: Color? = null) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(modifier = Modifier.padding(Dimens.SIZE_BASE.dp), verticalAlignment = Alignment.CenterVertically) {
            if (accent != null) {
                Box(modifier = Modifier.padding(end = Dimens.SIZE_BASE.dp).size(12.dp).padding(0.dp)) {
                    Canvas(modifier = Modifier.size(12.dp)) { drawCircle(accent) }
                }
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DayDetails(day: FormDay) {
    Text(
        buildString {
            append(day.date.format(DAY_FORMAT))
            if (day.isForecast) append(" (прогноз)")
            append(
                ": нагрузка ${roundHalfUp(
                    day.load
                )} · фитнес ${roundHalfUp(day.ctl)} · усталость ${roundHalfUp(day.atl)}"
            )
            day.freshnessText()?.let { append(" · свежесть $it") }
        },
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun Legend() {
    val colors = chartColors().form
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_BASE.dp)) {
        listOf(
            colors.fitness to "Фитнес",
            colors.fatigue to "Усталость",
            colors.freshnessPositive to "Свежесть"
        ).forEach { (color, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(10.dp).padding(end = 4.dp)
                ) { Canvas(Modifier.size(10.dp)) { drawCircle(color) } }
                Text(" $text", style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(
            "пунктир — прогноз",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** График формы на Canvas: верхняя часть — CTL и ATL, нижняя — столбики TSB вокруг нуля. */
@Composable
private fun FormChart(
    series: List<FormDay>,
    forecast: List<FormDay>,
    races: List<PlannedSession>,
    onSelect: (FormDay?) -> Unit,
    modifier: Modifier = Modifier
) {
    val days = series + forecast
    if (days.isEmpty()) return
    val maxLoad = days.maxOf { maxOf(it.ctl, it.atl) }.coerceAtLeast(1.0)
    val maxTsb = days.maxOf { kotlin.math.abs(it.tsb) }.coerceAtLeast(1.0)
    val first = days.first().date
    val raceDays = races.filter { !it.plannedDate.isBefore(first) && !it.plannedDate.isAfter(days.last().date) }
    val grid = MaterialTheme.colorScheme.outlineVariant
    val colors = chartColors()
    val form = colors.form
    Canvas(
        modifier = modifier.pointerInput(days) {
            detectTapGestures { offset ->
                val index = (offset.x / size.width * days.size).toInt().coerceIn(0, days.size - 1)
                onSelect(days[index])
            }
        }
    ) {
        val step = size.width / days.size
        val lineHeight = size.height * 0.62f
        val tsbTop = lineHeight + 8f
        val tsbHeight = size.height - tsbTop
        val zeroY = tsbTop + tsbHeight / 2
        drawLine(grid, Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = 1f)
        drawLine(grid, Offset(0f, lineHeight), Offset(size.width, lineHeight), strokeWidth = 1f)

        days.forEachIndexed { i, day ->
            val h = (day.tsb / maxTsb * tsbHeight / 2).toFloat()
            val base = if (day.tsb >= 0) form.freshnessPositive else form.freshnessNegative
            val color = base.copy(alpha = if (day.isForecast) 0.35f else 0.8f)
            val top = if (h >= 0) zeroY - h else zeroY
            drawRect(
                color,
                topLeft = Offset(i * step + step * 0.15f, top),
                size = Size(step * 0.7f, kotlin.math.abs(h))
            )
        }

        fun y(value: Double) = (lineHeight - value / maxLoad * (lineHeight - 4f)).toFloat()
        fun path(values: List<Pair<Int, Double>>): Path = Path().apply {
            values.forEachIndexed { k, (i, v) ->
                val x = i * step + step / 2
                if (k == 0) moveTo(x, y(v)) else lineTo(x, y(v))
            }
        }
        val split = series.size
        val dashed = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        drawPath(path(days.take(split).mapIndexed { i, d -> i to d.atl }), form.fatigue, style = Stroke(width = 2f))
        drawPath(path(days.take(split).mapIndexed { i, d -> i to d.ctl }), form.fitness, style = Stroke(width = 5f))
        if (forecast.isNotEmpty()) {
            val tail = (split - 1 until days.size).map { it to days[it] }
            drawPath(
                path(tail.map { it.first to it.second.ctl }),
                form.fitness,
                style = Stroke(width = 4f, pathEffect = dashed)
            )
            drawPath(
                path(tail.map { it.first to it.second.atl }),
                form.fatigue,
                style = Stroke(width = 2f, pathEffect = dashed)
            )
        }

        raceDays.forEach { race ->
            val index = java.time.temporal.ChronoUnit.DAYS.between(first, race.plannedDate).toInt()
            val x = index * step + step / 2
            val flag = when (race.racePriority) {
                RacePriority.A -> 14f
                RacePriority.C -> 7f
                else -> 10f
            }
            val color = if (race.racePriority == RacePriority.A) colors.mainRace else grid
            drawLine(color, Offset(x, 0f), Offset(x, lineHeight), strokeWidth = 2f)
            drawRect(color, topLeft = Offset(x, 0f), size = Size(flag * 1.4f, flag))
        }
    }
}


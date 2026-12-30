package com.competra.diary.presentation.season

import com.competra.designsystem.colors.chartColors
import com.competra.diary.presentation.common.ZoneTargetBars
import com.competra.domain.diary.plan.volumeSeconds
import android.app.DatePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSTextInput
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.season.SeasonAction
import com.competra.diary.data.season.SeasonDraft
import com.competra.diary.data.season.SeasonState
import com.competra.diary.presentation.common.DeleteConfirmationDialog
import com.competra.diary.presentation.common.color
import com.competra.diary.presentation.common.formatTotalDuration
import com.competra.diary.presentation.common.label
import com.competra.diary.presentation.common.summaryText
import com.competra.domain.diary.form.roundHalfUp
import com.competra.domain.diary.season.SeasonWeek
import com.competra.domain.diary.season.blockProgress
import com.competra.domain.diary.season.mondayOf
import com.competra.domain.models.diary.RacePriority
import com.competra.domain.models.diary.TrainingBlock
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("ru"))
private val FULL_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru"))
private val WEEK_WIDTH = 26.dp

/**
 * «Сезон» (этап 3а): выбор сезона, годовой график по неделям (факт заливкой по видам спорта, план пунктирным
 * контуром, цель блока чертой, полоса фаз, флажки стартов, линия фитнеса) и блоки с итогами.
 */
@Composable
fun SeasonScreen(viewModel: SeasonViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        SeasonContent(state, viewModel::onAction)
    }
    state.draft?.let { SeasonDialog(it, viewModel::onAction) }
    if (state.isDeleteDialogVisible) {
        DeleteConfirmationDialog(
            title = "Удалить сезон? Блоки останутся вне сезона",
            onDismiss = { viewModel.onAction(SeasonAction.CancelDeleteSeason) },
            onConfirm = { viewModel.onAction(SeasonAction.ConfirmDeleteSeason) }
        )
    }
}

@Composable
private fun SeasonContent(state: SeasonState, onAction: (SeasonAction) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.SIZE_BASE.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_BASE.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(SeasonAction.Back) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Text(
                "Сезон",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onAction(SeasonAction.NewSeason) }) { Text("Новый сезон") }
        }
        if (state.isLoading) {
            Box(
                Modifier.fillMaxWidth().padding(Dimens.SIZE_DOUBLE.dp),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
            return@Column
        }
        val season = state.selectedSeason
        if (season == null) {
            Text(
                "Разметьте сезон блоками по 1–8 недель с фазой и целевым объёмом — годовой график покажет план и факт по неделям.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedButton(onClick = { onAction(SeasonAction.NewSeason) }) { Text("Создать сезон") }
            return@Column
        }

        if (state.seasons.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
            ) {
                state.seasons.forEach { s ->
                    FilterChip(
                        selected = s.id == season.id,
                        onClick = { onAction(SeasonAction.SelectSeason(s.id)) },
                        label = { Text(s.title) }
                    )
                }
            }
        }
        Column {
            Text(season.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "${season.startDate.format(FULL_FORMAT)} — ${season.endDate.format(FULL_FORMAT)}" + (season.goal?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row {
                TextButton(onClick = { onAction(SeasonAction.EditSeason) }) { Text("Изменить") }
                TextButton(
                    onClick = { onAction(SeasonAction.AskDeleteSeason) }
                ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            }
        }

        AnnualChart(state.weeks, state.today, onSelect = { onAction(SeasonAction.SelectWeek(it)) })
        Text(
            "Заливка — факт, пунктир — план, черта — цель блока, полоса — фаза, флажки — старты (A крупный красный), линия — фитнес.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        state.selectedWeek?.let { week ->
            WeekDetails(week)
            // Распределение недели против цели блока (этап 4е).
            state.weekZones[week.monday]?.let { ZoneTargetBars(it, modifier = Modifier.fillMaxWidth()) }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Блоки",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onAction(SeasonAction.AddBlock()) }) { Text("Добавить блок") }
        }
        if (state.blocks.isEmpty()) {
            Text(
                "Блоков пока нет",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        state.blocks.forEach { block ->
            BlockCard(block, state, onClick = { onAction(SeasonAction.OpenBlock(block.id)) })
        }

        Text("Шаблоны", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (state.templates.isEmpty()) {
            Text(
                "Сохраните неделю как шаблон в «Дневнике» (долгое нажатие на заголовок недели или «Неделя…» в календаре).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        state.templates.forEach { template ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${template.title} · ${template.sessions.size} трен. · ${formatTotalDuration(
                        template.volumeSeconds()
                    )}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onAction(SeasonAction.DeleteTemplate(template.id)) }) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun BlockCard(block: TrainingBlock, state: SeasonState, onClick: () -> Unit) {
    val progress = blockProgress(block, state.weeks, state.today)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(modifier = Modifier.padding(Dimens.SIZE_BASE.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(
                    width = 6.dp,
                    height = 40.dp
                ).background(block.phase.color(chartColors().phases), RoundedCornerShape(3.dp))
            )
            Spacer(Modifier.width(Dimens.SIZE_BASE.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    block.title ?: block.phase.label(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${block.startDate.format(DAY_FORMAT)} — ${block.endDate.format(DAY_FORMAT)}" +
                        (block.targetWeeklyDurationSeconds?.let { " · цель ${formatTotalDuration(it.toLong())} в неделю" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(progress.summaryText(block.phase), style = MaterialTheme.typography.bodySmall)
                // Полосы «цель | факт» распределения по зонам (этап 4е).
                state.blockZones[block.id]?.let { comparison ->
                    ZoneTargetBars(comparison, modifier = Modifier.fillMaxWidth().padding(top = Dimens.SIZE_HALF.dp))
                }
                if (block.id in state.overlapping) {
                    Text(
                        "Пересекается с другим блоком",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekDetails(week: SeasonWeek) {
    Text(
        buildString {
            append("Неделя с ${week.monday.format(DAY_FORMAT)}: факт ${formatTotalDuration(week.factSeconds)}")
            if (week.planSeconds > 0) append(" · план ${formatTotalDuration(week.planSeconds)}")
            week.targetSeconds?.let { append(" · цель блока ${formatTotalDuration(it)}") }
            week.block?.let { append(" · ${it.phase.label()}") }
            week.ctl?.let { append(" · фитнес ${roundHalfUp(it)}") }
            if (week.races.isNotEmpty()) append(" · старты: ${week.races.joinToString { it.title ?: "старт" }}")
            if (week.illnessSkips > 0) append(" · пропуски по болезни: ${week.illnessSkips}")
        },
        style = MaterialTheme.typography.bodySmall
    )
}

/** Годовой график: столбик недели, листается горизонтально, текущая неделя по центру при открытии. */
@Composable
private fun AnnualChart(weeks: List<SeasonWeek>, today: LocalDate, onSelect: (SeasonWeek) -> Unit) {
    if (weeks.isEmpty()) return
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val weekPx = with(density) { WEEK_WIDTH.toPx() }
    val currentIndex = weeks.indexOfFirst { it.monday == mondayOf(today) }
    LaunchedEffect(weeks.size, currentIndex) {
        if (currentIndex >= 0) scroll.scrollTo(
                (currentIndex * weekPx - scroll.viewportSize / 2f + weekPx / 2).toInt().coerceAtLeast(0)
            )
    }
    val maxSeconds = weeks.maxOf { maxOf(it.factSeconds, it.planSeconds, it.targetSeconds ?: 0L) }.coerceAtLeast(3600L)
    val maxCtl = weeks.mapNotNull { it.ctl }.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    val outline = MaterialTheme.colorScheme.onSurfaceVariant
    val todayLine = MaterialTheme.colorScheme.primary
    val colors = chartColors()
    Box(modifier = Modifier.fillMaxWidth().horizontalScroll(scroll)) {
        Canvas(
            modifier = Modifier
                .width(WEEK_WIDTH * weeks.size)
                .height(220.dp)
                .pointerInput(weeks) {
                    detectTapGestures { offset -> weeks.getOrNull((offset.x / weekPx).toInt())?.let(onSelect) }
                }
        ) {
            val flagsTop = 24f
            val barsBottom = size.height - 30f
            val phaseTop = barsBottom + 6f
            val barArea = barsBottom - flagsTop
            fun y(seconds: Long) = barsBottom - (seconds.toFloat() / maxSeconds * barArea)
            val dashed = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            weeks.forEachIndexed { i, week ->
                val left = i * weekPx + weekPx * 0.18f
                val width = weekPx * 0.64f
                var bottom = barsBottom
                week.factBySport.forEach { (sport, seconds) ->
                    val h = seconds.toFloat() / maxSeconds * barArea
                    drawRect(sport.color(colors.sports), topLeft = Offset(left, bottom - h), size = Size(width, h))
                    bottom -= h
                }
                if (week.planSeconds > 0) {
                    val top = y(week.planSeconds)
                    drawRect(
                        outline,
                        topLeft = Offset(left, top),
                        size = Size(width, barsBottom - top),
                        style = Stroke(2f, pathEffect = dashed)
                    )
                }
                week.targetSeconds?.let { target ->
                    val ty = y(target)
                    drawLine(
                        colors.weekTarget,
                        Offset(i * weekPx + 2f, ty),
                        Offset((i + 1) * weekPx - 2f, ty),
                        strokeWidth = 3f
                    )
                }
                week.block?.let { block ->
                    drawRect(
                        block.phase.color(colors.phases),
                        topLeft = Offset(i * weekPx, phaseTop),
                        size = Size(weekPx, 10f)
                    )
                }
                week.races.forEach { race ->
                    val (flag, color) = when (race.racePriority) {
                        RacePriority.A -> 16f to colors.mainRace
                        RacePriority.C -> 8f to colors.otherRace
                        else -> 12f to colors.otherRace
                    }
                    val x = i * weekPx + weekPx / 2
                    drawLine(color, Offset(x, flagsTop - flag - 4f), Offset(x, flagsTop), strokeWidth = 2f)
                    drawRect(color, topLeft = Offset(x, flagsTop - flag - 4f), size = Size(flag, flag * 0.7f))
                }
                if (week.illnessSkips >= 3) {
                    drawCircle(colors.illness, radius = 5f, center = Offset(i * weekPx + weekPx / 2, barsBottom + 24f))
                }
                if (week.monday == mondayOf(today)) {
                    drawLine(
                        todayLine,
                        Offset(i * weekPx, flagsTop),
                        Offset(i * weekPx, barsBottom),
                        strokeWidth = 1.5f
                    )
                }
            }
            val ctlPath = Path()
            var started = false
            weeks.forEachIndexed { i, week ->
                val ctl = week.ctl ?: return@forEachIndexed
                val x = i * weekPx + weekPx / 2
                val cy = barsBottom - (ctl / maxCtl * barArea).toFloat()
                if (!started) ctlPath.moveTo(x, cy) else ctlPath.lineTo(x, cy)
                started = true
            }
            if (started) drawPath(ctlPath, colors.form.fitness, style = Stroke(width = 3f))
        }
    }
}

@Composable
private fun SeasonDialog(draft: SeasonDraft, onAction: (SeasonAction) -> Unit) {
    val context = LocalContext.current
    fun pick(date: LocalDate, onPicked: (LocalDate) -> Unit) {
        DatePickerDialog(
            context,
            { _, y, m, d -> onPicked(LocalDate.of(y, m + 1, d)) },
            date.year,
            date.monthValue - 1,
            date.dayOfMonth
        ).show()
    }
    AlertDialog(
        onDismissRequest = { onAction(SeasonAction.CancelDraft) },
        title = { Text(if (draft.seasonId == null) "Новый сезон" else "Сезон") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
                DSTextInput(
                    modifier = Modifier.fillMaxWidth(),
                    text = draft.title,
                    onValueChanged = { onAction(SeasonAction.ChangeDraft(draft.copy(title = it))) },
                    label = { Text("Название") },
                    singleLine = true
                )
                OutlinedButton(
                    onClick = { pick(
                        draft.startDate
                    ) { onAction(SeasonAction.ChangeDraft(draft.copy(startDate = it))) } }
                ) {
                    Text("С ${draft.startDate.format(FULL_FORMAT)}")
                }
                OutlinedButton(
                    onClick = { pick(draft.endDate) { onAction(SeasonAction.ChangeDraft(draft.copy(endDate = it))) } }
                ) {
                    Text("По ${draft.endDate.format(FULL_FORMAT)}")
                }
                DSTextInput(
                    modifier = Modifier.fillMaxWidth(),
                    text = draft.goal,
                    onValueChanged = { onAction(SeasonAction.ChangeDraft(draft.copy(goal = it))) },
                    label = { Text("Цель, например «ЧР по спринту, топ-10»") }
                )
                draft.error?.let { Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                ) }
            }
        },
        confirmButton = { TextButton(onClick = { onAction(SeasonAction.SaveDraft) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = { onAction(SeasonAction.CancelDraft) }) { Text("Отмена") } }
    )
}

package com.competra.diary.presentation.list

import androidx.compose.ui.res.stringResource
import com.competra.diary.presentation.common.ZoneTargetBars
import com.competra.diary.data.list.WeekDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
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
import com.competra.diary.data.list.DiaryListAction
import com.competra.diary.data.list.DiaryListState
import com.competra.diary.presentation.common.WEEKDAY_SHORT
import com.competra.diary.presentation.common.dayTitle
import com.competra.diary.presentation.common.shortTitle
import com.competra.diary.presentation.common.summaryText
import com.competra.diary.presentation.common.title
import com.competra.domain.diary.stats.monthGrid
import com.competra.diary.presentation.common.summaryText
import com.competra.diary.presentation.plan.PlannedMark
import com.competra.domain.diary.plan.PlannedSessionStatus
import com.competra.domain.diary.plan.PlanCompliance
import com.competra.domain.diary.plan.complianceOf
import com.competra.diary.presentation.common.fillColor
import com.competra.diary.presentation.common.percentText
import com.competra.diary.presentation.common.summaryAnnotated
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import com.competra.domain.diary.plan.plannedSessionStatus
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.livetrack.MyStart
import com.competra.resources.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/** Первый месяц, до которого листается календарь (страница 0 пейджера). */
private val FIRST_MONTH: YearMonth = YearMonth.of(2000, 1)

/** Сколько месяцев в пейджере: 2000–2100. */
private const val MONTHS_COUNT = 101 * 12

/** Ширина полоски выполнения плана под числом дня. */
private val COMPLIANCE_STRIP_WIDTH = 22.dp

/** Меток тренировок в ячейке, дальше — «+2». */
private const val MAX_MARKS = 3

private fun YearMonth.toPage(): Int = (year - FIRST_MONTH.year) * 12 + (monthValue - 1)
private fun pageToMonth(page: Int): YearMonth = FIRST_MONTH.plusMonths(page.toLong())

/**
 * Календарь «Дневника»: месячная сетка (свайп и стрелки), под ней итог недели выбранного дня,
 * тренировки и старты дня и кнопка «Запланировать на этот день».
 */
@Composable
internal fun DiaryCalendar(state: DiaryListState, onAction: (DiaryListAction) -> Unit) {
    val pagerState = rememberPagerState(initialPage = YearMonth.from(state.selectedDate).toPage()) { MONTHS_COUNT }
    val scope = rememberCoroutineScope()
    val shownMonth = pageToMonth(pagerState.currentPage)

    // Перелистнули месяц — выбранный день переезжает в этот месяц (сегодня или первое число).
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.distinctUntilChanged().collect { page ->
            onAction(DiaryListAction.ShowMonth(pageToMonth(page)))
        }
    }

    fun goTo(month: YearMonth) {
        scope.launch { pagerState.animateScrollToPage(month.toPage()) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp),
        contentPadding = PaddingValues(bottom = Dimens.SIZE_BASE.dp)
    ) {
        item(key = "month_header") {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { goTo(shownMonth.minusMonths(1)) }) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_chevron_forward_24px),
                        contentDescription = stringResource(R.string.cd_previous_month),
                        modifier = Modifier.rotate(180f)
                    )
                }
                Text(
                    text = shownMonth.title(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                if (shownMonth != YearMonth.from(state.today)) {
                    TextButton(onClick = {
                        onAction(DiaryListAction.SelectDate(state.today))
                        goTo(YearMonth.from(state.today))
                    }) { Text("Сегодня") }
                }
                IconButton(onClick = { goTo(shownMonth.plusMonths(1)) }) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_chevron_forward_24px),
                        contentDescription = stringResource(R.string.cd_next_month)
                    )
                }
            }
        }

        item(key = "weekdays") {
            Row(modifier = Modifier.fillMaxWidth()) {
                WEEKDAY_SHORT.forEach { day ->
                    Text(
                        text = day,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "grid") {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) { page ->
                val month = pageToMonth(page)
                MonthGrid(
                    month = month,
                    state = state,
                    onDayClick = { date ->
                        onAction(DiaryListAction.SelectDate(date))
                        if (YearMonth.from(date) != month) goTo(YearMonth.from(date))
                    }
                )
            }
        }

        item(key = "week_summary") {
            Column(modifier = Modifier.padding(top = Dimens.SIZE_HALF.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Неделя ${state.selectedWeek.shortTitle(state.today.year)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    // Копирование недели и шаблоны (этап 3д).
                    TextButton(
                        onClick = { onAction(
                            DiaryListAction.ShowWeekDialog(WeekDialog.Menu(state.selectedWeek.start))
                        ) }
                    ) {
                        Text("Неделя…")
                    }
                }
                // План недели — с процентом цветом шкалы выполнения (этап 4д).
                listOfNotNull(
                    AnnotatedString(state.selectedWeekTotals.summaryText()),
                    state.selectedWeekPlan.progress.summaryAnnotated(),
                    state.selectedWeekPlan.load.summaryText(
                        state.selectedWeekPlan.loadChange
                    )?.let { AnnotatedString(it) }
                ).forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // Неделя внутри блока с целью по зонам: полосы «цель | факт» (этап 4е).
                state.selectedWeekZones?.let { comparison ->
                    Text(
                        text = "Интенсивность против цели блока",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(top = Dimens.SIZE_HALF.dp)
                    )
                    ZoneTargetBars(comparison, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item(key = "day_title") {
            Text(
                text = state.selectedDate.dayTitle(state.today),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = Dimens.SIZE_HALF.dp)
            )
        }

        val dayWorkouts = state.workoutsByDay[state.selectedDate].orEmpty()
        val dayStarts = state.startsByDay[state.selectedDate].orEmpty()
        val dayPlanned = state.plannedByDay[state.selectedDate].orEmpty()
        plannedItems(dayPlanned, state, onAction)
        items(dayWorkouts, key = { "w_${it.id}" }) { workout ->
            WorkoutCard(workout = workout, onClick = { onAction(DiaryListAction.OpenWorkoutDetails(workout.id)) })
        }
        items(dayStarts, key = { "s_${it.competitionId}" }) { start ->
            StartCard(start = start, onClick = { onAction(DiaryListAction.OpenStart(start.competitionId)) })
        }
        val isPast = state.selectedDate.isBefore(state.today)
        if (dayWorkouts.isEmpty() && dayStarts.isEmpty() && dayPlanned.isEmpty() && isPast) {
            item(key = "day_empty") {
                Text(
                    text = "В этот день тренировок нет",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item(key = "add_on_day") {
            OutlinedButton(
                onClick = { onAction(DiaryListAction.AddOnSelectedDay) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_add_24px),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isPast) "Добавить тренировку за этот день" else "Запланировать на этот день")
            }
        }
    }
}

/** Сетка месяца: недели с понедельника, дни соседних месяцев — бледные. */
@Composable
private fun MonthGrid(month: YearMonth, state: DiaryListState, onDayClick: (LocalDate) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        monthGrid(month).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                week.days.forEach { date ->
                    DayCell(
                        date = date,
                        inMonth = YearMonth.from(date) == month,
                        isToday = date == state.today,
                        isSelected = date == state.selectedDate,
                        workouts = state.workoutsByDay[date].orEmpty(),
                        // Выполненная плановая видна закрашенной меткой своей тренировки — контур не дублируем.
                        planned = state.plannedByDay[date].orEmpty()
                            .map { it to plannedSessionStatus(it, state.linkedWorkouts[it.id], state.today) }
                            .filter { it.second != PlannedSessionStatus.DONE },
                        hasStart = state.startsByDay[date].orEmpty().isNotEmpty(),
                        // Выполнение плановых дня с долей (этап 4д) — полоска под числом.
                        compliance = state.plannedByDay[date].orEmpty()
                            .mapNotNull { complianceOf(it, state.linkedWorkouts[it.id], state.today) }
                            .filter { it.percent != null },
                        onClick = { onDayClick(date) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Ячейка дня: число, под ним полоска выполнения плана (по отрезку на каждую выполненную плановую с долей, цветом
 * шкалы этапа 4д; проценты — в карточках дня и в подписи для TalkBack), до трёх меток тренировок («+2» дальше),
 * флажок старта в углу.
 */
@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    workouts: List<Workout>,
    planned: List<Pair<PlannedSession, PlannedSessionStatus>>,
    hasStart: Boolean,
    compliance: List<PlanCompliance>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    var cell = modifier
        .height(52.dp)
        .alpha(if (inMonth) 1f else 0.4f)
        .background(
            if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
            shape
        )
    if (isToday) cell = cell.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
    Box(modifier = cell.clickable(onClick = onClick)) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 4.dp)
        )
        if (compliance.isNotEmpty()) {
            val description = stringResource(
                R.string.cd_plan_compliance,
                compliance.joinToString(", ") { it.percentText().orEmpty() }
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 26.dp)
                    .width(COMPLIANCE_STRIP_WIDTH)
                    .height(3.dp)
                    .semantics { contentDescription = description },
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                compliance.forEach { item ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                item.fillColor() ?: MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(1.5.dp)
                            )
                    )
                }
            }
        }
        if (hasStart) {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_flag_24px),
                contentDescription = stringResource(R.string.cd_start_day),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(12.dp)
            )
        }
        val marksCount = workouts.size + planned.size
        if (marksCount > 0) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                workouts.take(MAX_MARKS).forEach { SportMark(it, size = 7.dp) }
                planned.take((MAX_MARKS - workouts.size).coerceAtLeast(0)).forEach { (session, status) ->
                    PlannedMark(session, status, size = 7.dp)
                }
                if (marksCount > MAX_MARKS) {
                    Text(
                        text = "+${marksCount - MAX_MARKS}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Старт из «Моих стартов» в выбранный день: название и место, нажатие — карточка соревнования. */
@Composable
private fun StartCard(start: MyStart, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(modifier = Modifier.padding(Dimens.SIZE_BASE.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_flag_24px),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(end = Dimens.SIZE_BASE.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = start.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                start.address?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_chevron_forward_24px),
                contentDescription = null
            )
        }
    }
}

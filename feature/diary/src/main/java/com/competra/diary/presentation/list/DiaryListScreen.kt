package com.competra.diary.presentation.list

import androidx.compose.runtime.key
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.res.stringResource
import com.competra.designsystem.colors.chartColors
import com.competra.diary.data.list.WeekDialog
import com.competra.diary.presentation.plan.SkipDialog
import com.competra.diary.presentation.common.cardText
import com.competra.domain.diary.form.freshnessZone
import com.competra.diary.presentation.common.raceResultLine
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import com.competra.diary.presentation.common.summaryAnnotated
import com.competra.domain.diary.plan.complianceOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.list.DiaryListAction
import com.competra.diary.data.list.DiaryListState
import com.competra.diary.data.list.DiaryViewMode
import com.competra.diary.data.list.AfterWorkoutPrompt
import androidx.compose.material3.TextButton
import com.competra.diary.presentation.common.needsDeviceRpe
import com.competra.diary.presentation.common.deviceSourceShortLabel
import com.competra.diary.data.list.WeekPlanSummary
import com.competra.diary.presentation.plan.PlanPromptDialog
import com.competra.diary.presentation.plan.PlannedSessionCard
import com.competra.diary.presentation.plan.RpeSheet
import com.competra.domain.diary.plan.plannedSessionStatus
import com.competra.domain.models.diary.PlannedSession
import com.competra.diary.presentation.common.DeleteConfirmationDialog
import com.competra.diary.presentation.common.color
import com.competra.diary.presentation.common.formatWorkoutDuration
import com.competra.diary.presentation.common.label
import com.competra.diary.presentation.common.shortTitle
import com.competra.diary.presentation.common.summaryText
import com.competra.domain.diary.stats.DiaryWeekGroup
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.resources.R
import com.competra.utils.DateTimeFormat
import org.koin.androidx.compose.koinViewModel

@Composable
fun DiaryListScreen(viewModel: DiaryListViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()

    // LocalLifecycleOwner здесь — lifecycle конкретного NavBackStackEntry этого роута,
    // а не Activity, поэтому ON_RESUME срабатывает и при возврате из редактора/карточки
    // тренировки (Compose Navigation не перевызывает composable-лямбду при pop back stack).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.loadWorkouts()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        DiaryListContent(state, viewModel::onAction)
    }

    state.deletingWorkout?.let { workout ->
        DeleteConfirmationDialog(
            title = "Удалить тренировку?",
            onDismiss = { viewModel.onAction(DiaryListAction.HideDeleteDialog) },
            onConfirm = { viewModel.onAction(DiaryListAction.DeleteWorkout(workout)) }
        )
    }

    state.skipping?.let { session ->
        SkipDialog(
            session = session,
            onConfirm = { reason, note -> viewModel.onAction(DiaryListAction.ConfirmSkip(reason, note)) },
            onDismiss = { viewModel.onAction(DiaryListAction.CancelSkip) }
        )
    }
    state.weekDialog?.let { WeekPlanDialogs(it, state.templates, viewModel::onAction) }

    // После live-тренировки: «Как тяжело было?», затем «Это тренировка по плану «…»?».
    when (val prompt = state.afterWorkout) {
        // Ключ — тренировка: поля зон шторки не переходят к следующей тренировке с часов.
        is AfterWorkoutPrompt.Rpe -> key(prompt.workoutId) {
            RpeSheet(
                onSelect = { rpe, zones -> viewModel.onAction(DiaryListAction.SetAfterWorkoutRpe(rpe, zones)) },
                onSkip = { zones -> viewModel.onAction(DiaryListAction.SkipAfterWorkoutRpe(zones)) },
                title = prompt.device?.let { device ->
                    if (device.total > 1) "Новые тренировки с часов: ${device.index} из ${device.total}" else "Новая тренировка с часов"
                } ?: prompt.raceTitle?.let { "Как тяжело было на старте «$it»?" } ?: "Как тяжело было?",
                subtitle = prompt.device?.let { "${it.summary}\nКак тяжело было?" },
                onLater = prompt.device?.let { { viewModel.onAction(DiaryListAction.PostponeDeviceWorkouts) } },
                zones = prompt.zones
            )
        }
        is AfterWorkoutPrompt.Plan -> PlanPromptDialog(
            candidates = prompt.candidates,
            onLink = { viewModel.onAction(DiaryListAction.LinkAfterWorkout(it)) },
            onDismiss = { viewModel.onAction(DiaryListAction.DismissAfterWorkoutPlan) }
        )
        null -> Unit
    }
}

@Composable
private fun DiaryListContent(state: DiaryListState, onAction: (DiaryListAction) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.SIZE_BASE.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Dimens.SIZE_BASE.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Тренировочный дневник",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onAction(DiaryListAction.OpenSeason) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_date_range_24px),
                    contentDescription = stringResource(R.string.cd_season),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = { onAction(DiaryListAction.OpenStats) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_bar_chart_24px),
                    contentDescription = stringResource(R.string.cd_statistics),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = { onAction(DiaryListAction.OpenSensors) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_favorite_24px),
                    contentDescription = stringResource(R.string.cd_heart_rate_sensor),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = { onAction(DiaryListAction.OpenDeviceConnections) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_watch_24px),
                    contentDescription = stringResource(R.string.cd_devices),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (state.showDeviceHint) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.SIZE_HALF.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Row(modifier = Modifier.padding(Dimens.SIZE_HALF.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Тренировки с часов можно получать автоматически",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onAction(DiaryListAction.OpenDeviceConnections) }) { Text("Подключить") }
                    TextButton(onClick = { onAction(DiaryListAction.DismissDeviceHint) }) { Text("Скрыть") }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Dimens.SIZE_BASE.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
        ) {
            Button(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                onClick = { onAction(DiaryListAction.OpenWorkoutTypePicker) },
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_directions_run_24px),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Начать тренировку", fontSize = 16.sp)
            }
            // «Добавить вручную» → «Ввести вручную» или «Импорт из файла» (FIT / GPX / TCX с часов).
            var addMenuOpen by remember { mutableStateOf(false) }
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    onClick = { addMenuOpen = true },
                    shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_add_24px),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Добавить вручную", fontSize = 16.sp)
                }
                DropdownMenu(expanded = addMenuOpen, onDismissRequest = { addMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Ввести вручную") },
                        onClick = {
                            addMenuOpen = false
                            onAction(DiaryListAction.OpenCreateWorkout)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Импорт из файла") },
                        onClick = {
                            addMenuOpen = false
                            onAction(DiaryListAction.OpenImport)
                        }
                    )
                }
            }
        }

        state.formToday?.let { form ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.SIZE_BASE.dp)
                    .clickable { onAction(DiaryListAction.OpenForm) },
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Row(modifier = Modifier.padding(Dimens.SIZE_BASE.dp), verticalAlignment = Alignment.CenterVertically) {
                    freshnessZone(form)?.let { zone ->
                        Box(modifier = Modifier.size(10.dp).background(zone.color(chartColors().form), CircleShape))
                        Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
                    }
                    Text(form.cardText(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        "Подробнее",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        ViewModeSwitch(
            mode = state.viewMode,
            onSelect = { onAction(DiaryListAction.SetViewMode(it)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Dimens.SIZE_BASE.dp)
        )

        state.inProgressWorkout?.let { inProgress ->
            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
            InProgressBanner(
                workout = inProgress,
                isAlive = state.isTrackingAlive,
                onAction = onAction
            )
        }

        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

        val contentMode = when {
            state.isLoading -> DiaryContentMode.LOADING
            state.viewMode == DiaryViewMode.CALENDAR -> DiaryContentMode.CALENDAR
            state.workouts.isEmpty() && state.upcomingPlanned.isEmpty() -> DiaryContentMode.EMPTY
            else -> DiaryContentMode.LIST
        }

        Crossfade(targetState = contentMode, label = "diary_list_content") { mode ->
            when (mode) {
                DiaryContentMode.LOADING -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                DiaryContentMode.EMPTY -> EmptyDiaryView(onAddPlanned = { onAction(DiaryListAction.AddPlanned) })
                DiaryContentMode.LIST -> WorkoutWeeksList(state, onAction)
                DiaryContentMode.CALENDAR -> DiaryCalendar(state, onAction)
            }
        }
    }
}

private enum class DiaryContentMode { LOADING, EMPTY, LIST, CALENDAR }

/** Переключатель «Список | Календарь». */
@Composable
private fun ViewModeSwitch(mode: DiaryViewMode, onSelect: (DiaryViewMode) -> Unit, modifier: Modifier = Modifier) {
    val options = listOf(DiaryViewMode.LIST to "Список", DiaryViewMode.CALENDAR to "Календарь")
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = mode == value,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
            ) {
                Text(label)
            }
        }
    }
}

/** Список по неделям: «Запланировано» сверху, дальше недели с закреплённым заголовком и итогом. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkoutWeeksList(state: DiaryListState, onAction: (DiaryListAction) -> Unit) {
    val groups = state.groups
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp),
        contentPadding = PaddingValues(bottom = Dimens.SIZE_BASE.dp)
    ) {
        item(key = "add_planned") {
            OutlinedButton(
                onClick = { onAction(DiaryListAction.AddPlanned) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_add_24px),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Запланировать тренировку")
            }
        }
        if (state.upcomingPlanned.isNotEmpty() || groups.upcoming.isNotEmpty()) {
            stickyHeader(key = "upcoming") { GroupHeader(title = "Запланировано", subtitle = null) }
            plannedItems(state.upcomingPlanned, state, onAction)
            workoutItems(groups.upcoming, onAction)
        }
        groups.weeks.forEach { week ->
            stickyHeader(key = "week_${week.range.start}") {
                WeekHeader(week, state.weekPlans[week.range.start], state.today.year) {
                    onAction(DiaryListAction.ShowWeekDialog(WeekDialog.Menu(week.range.start)))
                }
            }
            workoutItems(week.workouts, onAction)
        }
        if (groups.undated.isNotEmpty()) {
            stickyHeader(key = "undated") { GroupHeader(title = "Без даты", subtitle = null) }
            workoutItems(groups.undated, onAction)
        }
    }
}

/** Карточки плановых — в «Запланировано» и под календарём. */
internal fun LazyListScope.plannedItems(
    sessions: List<PlannedSession>,
    state: DiaryListState,
    onAction: (DiaryListAction) -> Unit
) {
    items(sessions, key = { "p_${it.id}" }) { session ->
        val linked = state.linkedWorkouts[session.id]
        PlannedSessionCard(
            session = session,
            status = plannedSessionStatus(session, linked, state.today),
            linked = linked,
            onClick = { onAction(DiaryListAction.OpenPlannedSession(session)) },
            onAction = { onAction(DiaryListAction.PlannedSessionButton(session, it)) },
            resultLine = linked?.raceResultLine() ?: session.sourceCompetitionId?.let { state.raceResults[it]?.resultLine },
            compliance = complianceOf(session, linked, state.today)
        )
    }
}

private fun LazyListScope.workoutItems(workouts: List<Workout>, onAction: (DiaryListAction) -> Unit) {
    items(workouts, key = { it.id }) { workout ->
        WorkoutCard(
            workout = workout,
            onClick = { onAction(DiaryListAction.OpenWorkoutDetails(workout.id)) },
            modifier = Modifier.animateItem(placementSpec = tween(durationMillis = 300))
        )
    }
}

@Composable
private fun WeekHeader(week: DiaryWeekGroup, plan: WeekPlanSummary?, currentYear: Int, onLongPress: () -> Unit) {
    // План недели — с процентом цветом шкалы выполнения (этап 4д).
    val lines = listOfNotNull(
        AnnotatedString(week.totals.summaryText()),
        plan?.progress?.summaryAnnotated(),
        plan?.load?.summaryText(plan.loadChange)?.let { AnnotatedString(it) }
    )
    // Долгое нажатие на заголовок недели — «Копировать неделю…» и шаблоны (этап 3д).
    Box(modifier = Modifier.combinedClickable(onClick = {}, onLongClick = onLongPress)) {
        GroupHeader(
            title = week.range.shortTitle(currentYear),
            subtitle = buildAnnotatedString {
                lines.forEachIndexed { index, line ->
                    if (index > 0) append("\n")
                    append(line)
                }
            }
        )
    }
}

/** Закреплённый заголовок группы списка: фон экрана, чтобы карточки под ним не просвечивали. */
@Composable
private fun GroupHeader(title: String, subtitle: AnnotatedString?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(vertical = Dimens.SIZE_HALF.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Карточка тренировки — в списке и под календарём. */
@Composable
internal fun WorkoutCard(
    workout: Workout,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .padding(Dimens.SIZE_BASE.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SportMark(workout, modifier = Modifier.padding(end = Dimens.SIZE_BASE.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = workout.sportType.label(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (workout.status == WorkoutStatus.PLANNED) {
                        Text(
                            text = "  •  запланировано",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (workout.plannedSessionId != null) {
                        Text(
                            text = "  •  по плану",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    workout.deviceSourceShortLabel()?.let { app ->
                        Text(
                            text = "  •  $app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (workout.needsDeviceRpe) {
                        Text(
                            text = "  •  без RPE",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = DateTimeFormat.transformLongToDisplayDate(workout.startedAt ?: workout.scheduledDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val summary = workoutSummary(workout)
                if (summary.isNotEmpty()) {
                    Text(
                        text = summary,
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

/** Метка вида спорта: выполненная — закрашенный кружок, запланированная — контур того же цвета. */
@Composable
internal fun SportMark(workout: Workout, modifier: Modifier = Modifier, size: Dp = 12.dp) {
    val color = workout.sportType.color(chartColors().sports)
    val base = modifier.size(size)
    if (workout.status == WorkoutStatus.PLANNED) {
        Box(modifier = base.border(width = 2.dp, color = color, shape = CircleShape))
    } else {
        Box(modifier = base.background(color, CircleShape))
    }
}

private fun workoutSummary(workout: Workout): String {
    val distanceKm = workout.distanceMeters?.takeIf { it > 0 }?.let { it / 1000.0 }
    val durationSeconds = workout.durationSeconds
    return buildString {
        if (distanceKm != null) append("%.1f км".format(distanceKm))
        if (durationSeconds != null) {
            if (isNotEmpty()) append(" • ")
            append(formatWorkoutDuration(durationSeconds))
        }
        workout.rpe?.let {
            if (isNotEmpty()) append(" • ")
            append("RPE $it")
        }
    }
}

@Composable
private fun EmptyDiaryView(onAddPlanned: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Тренировок пока нет.\nДобавьте первую тренировку вручную или запланируйте её.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = onAddPlanned, modifier = Modifier.padding(top = Dimens.SIZE_BASE.dp)) {
            Text("Запланировать тренировку")
        }
    }
}

@Composable
private fun InProgressBanner(
    workout: Workout,
    isAlive: Boolean,
    onAction: (DiaryListAction) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            modifier = Modifier
                .padding(Dimens.SIZE_BASE.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isAlive) "Тренировка в процессе" else "Незавершённая тренировка",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = workout.sportType.label(),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (isAlive) {
                Button(onClick = { onAction(DiaryListAction.OpenInProgressWorkout) }) {
                    Text("Открыть")
                }
            } else {
                OutlinedButton(onClick = { onAction(DiaryListAction.FinalizeInProgressWorkout) }) {
                    Text("Завершить")
                }
            }
        }
    }
}

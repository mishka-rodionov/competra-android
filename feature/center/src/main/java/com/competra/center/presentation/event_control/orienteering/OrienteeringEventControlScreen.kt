package com.competra.center.presentation.event_control.orienteering

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.core.layout.WindowSizeClass
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.competra.center.presentation.common.GroupsWithoutDistanceBanner
import com.competra.center.presentation.common.GroupsWithoutControlTimeBanner
import com.competra.center.presentation.common.RefreshStatusBar
import com.competra.designsystem.colors.semanticColors
import com.competra.designsystem.components.DSBottomDialog
import com.competra.designsystem.components.DSTextInput
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.components.clickRipple
import com.competra.designsystem.theme.Dimens
import com.competra.center.data.event_control.OrientEventControlAction
import com.competra.center.data.event_control.OrienteeringEventControlState
import com.competra.designsystem.theme.accentNumber
import com.competra.domain.models.Competition
import com.competra.domain.models.KindOfSport
import com.competra.domain.models.orienteering.CompetitionStatus
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.PunchingSystem
import com.competra.domain.models.orienteering.ResultsStatus
import com.competra.domain.models.orienteering.CompetitionDiscipline
import com.competra.domain.models.orienteering.StartTimeMode
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel

/**
 * Главный экран управления событием по ориентированию.
 */
@Composable
fun OrienteeringEventControlScreen(
    viewModel: OrienteeringEventControlViewModel = koinViewModel(),
    windowSizeClass: WindowSizeClass
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.onAction(OrientEventControlAction.Reload)
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!state.isCompetitionRunning && !state.isTimerRunning) {
                viewModel.onAction(OrientEventControlAction.StopService)
            }
        }
    }

    OrienteeringEventControlScreenContent(
        state = state,
        onAction = viewModel::onAction
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrienteeringEventControlScreenContent(
    state: OrienteeringEventControlState,
    onAction: (OrientEventControlAction) -> Unit
) {
    val scrollState = rememberScrollState()

    val startTimeMode = state.competition?.startTimeMode
    val isByStartStation = startTimeMode == StartTimeMode.BY_START_STATION
    // Для старта по стартовой станции жеребьёвки не бывает вообще — секции, зависящие от неё
    // (выдача чипов, старт), открываются сразу, без условия isDrawConducted.
    val isDrawConducted = state.isDrawConducted || isByStartStation
    val isFinishRegistration = state.competition?.isFinishRegistration == true
    val isChipReuse = state.competition?.chipReuse == true
    val isLabyrinth = state.competition?.discipline == CompetitionDiscipline.LABYRINTH
    val showStartSection = !state.isFinished && isDrawConducted &&
        (state.isCompetitionRunning || state.allChipsDistributed)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column {
            DSTopBar(title = state.competitionTitle)
            PullToRefreshBox(
                isRefreshing = state.refresh.isPullRefresh,
                onRefresh = { onAction(OrientEventControlAction.Refresh) },
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(Dimens.SIZE_BASE.dp)
                ) {
                    if (isFinishRegistration) {
                        Text(
                            text = "Регистрация на финише — участников вносите при считывании чипа",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    RefreshStatusBar(state = state.refresh)

                    Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))

                    if (!state.isFinished && state.groupsWithoutControlTime.isNotEmpty()) {
                        GroupsWithoutControlTimeBanner(
                            titles = state.groupsWithoutControlTime,
                            hint = "Задайте КВ в редактировании соревнования — у групп (шаг «Группы») или у всего соревнования."
                        )
                        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                    }

                    if (!state.isFinished && state.groupsWithoutDistance.isNotEmpty()) {
                        GroupsWithoutDistanceBanner(
                            titles = state.groupsWithoutDistance,
                            message = "До старта назначьте дистанции в редактировании соревнования (шаг «Группы») " +
                                "или в вебе — без них не провести жеребьёвку по дистанциям и не посчитать результаты по чипам."
                        )
                        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                    }

                    // Сканирование чипа финишировавшего участника. Очистка, проверка и запись чипов —
                    // в «Центр» → «Станции и чипы», здесь их нет.
                    SectionHeader(title = "Панель управления")
                    OrienteeringEventControlContent(onAction)
                    if (state.unassignedReadsCount > 0) {
                        UnassignedReadsRow(
                            count = state.unassignedReadsCount,
                            onClick = { onAction(OrientEventControlAction.OpenOrientReadCard) }
                        )
                    }

                    Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))

                    // Баннеры статуса — только когда соревнование запущено
                    if (state.isCompetitionRunning) {
                        if (state.isTimerRunning) {
                            CountdownBanner(
                                countdownMillis = state.countdownMillis,
                                onCancel = { onAction(OrientEventControlAction.CancelCountdown) }
                            )
                        } else {
                            if (!state.isTimerRunning) {
                                StopwatchBanner(elapsedMillis = state.stopwatchMillis)
                                Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                            }
                            if (state.allParticipantsFinished) {
                                AllParticipantsFinishedBanner()
                            } else {
                                CompetitionStartedBanner()
                            }
                        }
                        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                    }

                    // Регистрация — до запуска соревнования. Завершение регистрации запрещает участникам
                    // отменять заявку, после чего организатор спокойно правит стартовый протокол.
                    if (!state.isFinished && !state.isCompetitionRunning) {
                        SectionHeader(title = "Регистрация")
                        RegistrationSection(
                            isRegistrationClosed = state.isRegistrationClosed,
                            onCloseRegistration = { onAction(OrientEventControlAction.ShowCloseRegistrationDialog) }
                        )
                        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                    }

                    // Список разделов с прогрессивным раскрытием
                    SectionHeader(title = "Разделы")

                    // 1. Стартовый протокол — всегда. В режиме «Регистрация на финише» стартового
                    // протокола нет: это список внесённых на финише участников (исправить ФИО, группу).
                    NavigationRow(
                        text = if (isFinishRegistration) "Участники" else "Стартовый протокол",
                        onClick = { onAction(OrientEventControlAction.OpenParticipantLists) }
                    )

                    // 2. Жеребьёвка — если добавлены участники и соревнование не запущено. При старте по
                    // стартовой станции жеребьёвки не бывает вообще — время старта берётся из отметки на чипе.
                    if (!state.isFinished && !state.isCompetitionRunning && state.participantGroups.isNotEmpty() && !isByStartStation) {
                        NavigationRow(
                            text = "Жеребьёвка",
                            onClick = { onAction(OrientEventControlAction.OpenDrawParticipants) }
                        )
                    }

                    // 3. Стартовая решётка — после жеребьёвки (до запуска как предпросмотр и во время старта).
                    // Без жеребьёвки (BY_START_STATION) концепция стартовых минут неприменима — скрываем.
                    if (isDrawConducted && !isByStartStation) {
                        NavigationRow(
                            text = "Стартовая решётка",
                            onClick = { onAction(OrientEventControlAction.OpenStartGrid) }
                        )
                    }

                    // 4. Выдача чипов — после жеребьёвки и до завершения: во время соревнования нужна
                    // для дозаявленных участников и замены чипа. В режиме «Регистрация на финише» выдача
                    // необязательна: в ней можно заранее записать чип заявленным участникам, а не
                    // записанный чип привязывается на финише (вкладка «Уже заявлен»). Старт не блокирует.
                    if (!state.isFinished && isDrawConducted) {
                        NavigationRow(
                            text = if (isChipReuse) "Выдача чипов на старте" else "Выдача чипов",
                            onClick = { onAction(OrientEventControlAction.OpenGetOrienteeringChip) }
                        )
                    }

                    // 4а. Переиспользование чипов: сколько чипов сейчас на руках у участников.
                    if (isChipReuse && (state.issuedChipsCount > 0 || state.isCompetitionRunning)) {
                        NavigationRow(
                            text = "Выдано чипов: ${state.issuedChipsCount}",
                            onClick = { onAction(OrientEventControlAction.OpenIssuedChips) }
                        )
                    }

                    // 4б. Заходы лабиринта и дистанции групп по заходам.
                    if (isLabyrinth || state.runsCount > 0) {
                        NavigationRow(
                            text = if (state.runsCount > 0) "Заходы (${state.runsCount})" else "Заходы",
                            onClick = { onAction(OrientEventControlAction.OpenRuns) }
                        )
                    }

                    // 5. Результаты — после завершения или во время соревнования (текущие финишные результаты)
                    if (state.isFinished || state.isCompetitionRunning) {
                        NavigationRow(
                            text = "Результаты",
                            onClick = { onAction(OrientEventControlAction.OpenResults) }
                        )
                    }

                    // 6. Заявки на привязку результатов — спортсмены, внесённые вручную, просят привязать
                    // результаты к своим профилям. Раздел показываем, только если есть поданные заявки.
                    state.pendingLinkRequests?.takeIf { it > 0 }?.let { pending ->
                        NavigationRow(
                            text = "Заявки на привязку результатов ($pending)",
                            onClick = { onAction(OrientEventControlAction.OpenLinkRequests) }
                        )
                    }

                    // Секция старта/завершения
                    if (showStartSection) {
                        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                        SectionHeader(title = "Старт")

                        if (!state.isCompetitionRunning) {
                            val canLaunch = startTimeMode == StartTimeMode.USER_SET ||
                                startTimeMode == StartTimeMode.STRICT ||
                                startTimeMode == StartTimeMode.BY_START_STATION

                            if (startTimeMode == StartTimeMode.USER_SET) {
                                DSTextInput(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = state.countdownTimerInput,
                                    label = { Text(stringResource(R.string.label_countdown_timer)) },
                                    onValueChanged = { onAction(
                                        OrientEventControlAction.UpdateCountdownTimerInput(it)
                                    ) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                            }

                            if (!state.allChipsDistributed) {
                                Text(
                                    text = "Не все участники получили чипы",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(bottom = Dimens.SIZE_HALF.dp)
                                )
                            }

                            if (canLaunch) {
                                Button(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp),
                                    onClick = { onAction(OrientEventControlAction.ShowStartConfirmDialog) },
                                    enabled = state.allChipsDistributed,
                                    shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Text(
                                        if (isByStartStation) "ОТКРЫТЬ СТАРТ" else "ЗАПУСТИТЬ ТАЙМЕР",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (state.isCompetitionRunning) {
                            Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                            Button(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp),
                                onClick = { onAction(OrientEventControlAction.ShowStopConfirmDialog) },
                                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("ЗАВЕРШИТЬ СОРЕВНОВАНИЕ", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))
                }
            }
        }
    }

    if (state.isShowStartConfirmDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        DSBottomDialog(
            sheetState = sheetState,
            onDismiss = { onAction(OrientEventControlAction.HideStartConfirmDialog) },
            sheetContent = {
                StartConfirmContent(
                    isByStartStation = isByStartStation,
                    onConfirm = { onAction(OrientEventControlAction.StartCompetition) },
                    onCancel = { onAction(OrientEventControlAction.HideStartConfirmDialog) }
                )
            }
        )
    }

    if (state.isShowCloseRegistrationDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        DSBottomDialog(
            sheetState = sheetState,
            onDismiss = { onAction(OrientEventControlAction.HideCloseRegistrationDialog) },
            sheetContent = {
                CloseRegistrationConfirmContent(
                    onConfirm = { onAction(OrientEventControlAction.CloseRegistration) },
                    onCancel = { onAction(OrientEventControlAction.HideCloseRegistrationDialog) }
                )
            }
        )
    }

    if (state.isShowStopConfirmDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        DSBottomDialog(
            sheetState = sheetState,
            onDismiss = { onAction(OrientEventControlAction.HideStopConfirmDialog) },
            sheetContent = {
                StopConfirmContent(
                    unassignedReadsCount = state.unassignedReadsCount,
                    notReturnedChips = if (isChipReuse) state.issuedChipsCount else 0,
                    onConfirm = { onAction(OrientEventControlAction.StopCompetition) },
                    onReview = {
                        onAction(OrientEventControlAction.HideStopConfirmDialog)
                        onAction(OrientEventControlAction.OpenOrientReadCard)
                    },
                    onCancel = { onAction(OrientEventControlAction.HideStopConfirmDialog) }
                )
            }
        )
    }
}

@Composable
private fun StartConfirmContent(
    isByStartStation: Boolean = false,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(Dimens.SIZE_BASE.dp)
            .fillMaxWidth()
    ) {
        Text(
            text = if (isByStartStation) "Открыть старт?" else "Запустить соревнование?",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        Text(
            text = if (isByStartStation) {
                "Участники смогут начинать дистанцию по своей отметке на стартовой станции — общего времени старта нет."
            } else {
                "Участники начнут стартовать согласно расписанию. Убедитесь, что всё готово."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))
        Button(
            onClick = onConfirm,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
        ) {
            Text(if (isByStartStation) "Открыть старт" else "Запустить", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
        ) {
            Text("Отмена", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    }
}

@Composable
private fun StopConfirmContent(
    unassignedReadsCount: Int = 0,
    notReturnedChips: Int = 0,
    onConfirm: () -> Unit,
    onReview: () -> Unit = {},
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(Dimens.SIZE_BASE.dp)
            .fillMaxWidth()
    ) {
        Text(
            text = "Завершить соревнование?",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        Text(
            text = "Всем участникам без финишного результата будет присвоен статус DNF.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (notReturnedChips > 0) {
            Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
            Text(
                text = "${chipsWord(notReturnedChips)} не возвращены — проверьте «Выданные чипы».",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (unassignedReadsCount > 0) {
            Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
            Text(
                text = "Осталось неразобранных считываний: $unassignedReadsCount — они не попадут в результаты.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
            Button(
                onClick = onReview,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
            ) {
                Text("Разобрать", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))
        Button(
            onClick = onConfirm,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
            Text(if (unassignedReadsCount > 0) "Всё равно завершить" else "Завершить", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
        ) {
            Text("Отмена", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    }
}

/**
 * Секция регистрации: кнопка досрочного завершения регистрации или отметка, что она уже закрыта.
 */
@Composable
private fun RegistrationSection(isRegistrationClosed: Boolean, onCloseRegistration: () -> Unit) {
    if (isRegistrationClosed) {
        Text(
            text = "Регистрация завершена. Участники не могут зарегистрироваться или отменить регистрацию.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        OutlinedButton(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            onClick = onCloseRegistration,
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
        ) {
            Text("Завершить регистрацию", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CloseRegistrationConfirmContent(onConfirm: () -> Unit, onCancel: () -> Unit) {
    Column(
        modifier = Modifier
            .padding(Dimens.SIZE_BASE.dp)
            .fillMaxWidth()
    ) {
        Text(
            text = "Завершить регистрацию?",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        Text(
            text = "Участники больше не смогут зарегистрироваться или отменить регистрацию. " +
                "Стартовый протокол сможете менять только вы. " +
                "Открыть регистрацию снова можно в настройках соревнования.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))
        Button(
            onClick = onConfirm,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
        ) {
            Text("Завершить", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
        ) {
            Text("Отмена", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = Dimens.SIZE_HALF.dp)
    )
}

/**
 * Баннер обратного отсчёта — показывается пока идёт таймер до старта.
 */
@Composable
private fun CountdownBanner(countdownMillis: Long, onCancel: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        ),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.SIZE_BASE.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "До старта",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // Округление вверх, как у отсчёта сервиса и «Стартовой решётки»: 00:00 — это уже гонг
            val totalSeconds = (countdownMillis + MILLIS_IN_SECOND - 1) / MILLIS_IN_SECOND
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            Text(
                text = "%02d:%02d".format(minutes, seconds),
                style = MaterialTheme.typography.displayMedium.accentNumber(),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
            ) {
                Text("Отменить старт", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * Баннер «Соревнование начато, старт дан» — показывается после истечения таймера.
 */
@Composable
private fun CompetitionStartedBanner() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.SIZE_BASE.dp, vertical = Dimens.SIZE_BASER.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
            Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
            Text(
                text = "Соревнование начато • Старт дан",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun AllParticipantsFinishedBanner() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        ),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.SIZE_BASE.dp, vertical = Dimens.SIZE_BASER.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(MaterialTheme.colorScheme.tertiary, CircleShape)
            )
            Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
            Text(
                text = "Все участники финишировали",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

@Composable
private fun ControlActionButton(text: String, icon: Int, onClick: () -> Unit) {
    OutlinedButton(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        onClick = onClick,
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(icon),
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun NavigationRow(text: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickRipple(onClick = onClick),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = Dimens.SIZE_BASE.dp, vertical = Dimens.SIZE_BASER.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_chevron_forward_24px),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Панель управления соревнованием: кнопка «Сканировать» — считать чип финишировавшего участника
 * и посчитать результат.
 */
@Composable
fun OrienteeringEventControlContent(userAction: (OrientEventControlAction) -> Unit) {
    ScanChipButton(onClick = { userAction(OrientEventControlAction.OpenOrientReadCard) })
}

/** Строка «Неразобранные считывания: N» — открывает экран считывания, где их разбирают. */
/** «1 чип», «3 чипа», «5 чипов». */
private fun chipsWord(n: Int): String {
    val mod100 = n % 100
    val mod10 = n % 10
    val word = when {
        mod100 in 11..14 -> "чипов"
        mod10 == 1 -> "чип"
        mod10 in 2..4 -> "чипа"
        else -> "чипов"
    }
    return "$n $word"
}

@Composable
private fun UnassignedReadsRow(count: Int, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickRipple(onClick = onClick),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
            Text(
                text = "Неразобранные считывания: $count",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Чипы, ещё не привязанные к участникам. Нажмите, чтобы разобрать",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun ScanChipButton(onClick: () -> Unit) {
    val color = semanticColors().scan
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickRipple(onClick = onClick),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        colors = CardDefaults.cardColors(containerColor = semanticColors().scanContainer),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(Dimens.SIZE_BASE.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(color.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_contactless_24px),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(Dimens.SIZE_BASE.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Сканировать",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                Text(
                    text = "Считать чип финишировавшего участника и посчитать результат",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Баннер секундомера соревнования — показывает прошедшее время в формате ЧЧ:ММ:СС.сс.
 */
@Composable
private fun StopwatchBanner(elapsedMillis: Long) {
    val hours = elapsedMillis / 3_600_000L
    val minutes = (elapsedMillis % 3_600_000L) / 60_000L
    val seconds = (elapsedMillis % 60_000L) / 1_000L
    val hundredths = (elapsedMillis % 1_000L) / 10
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
        ),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
    ) {
        Text(
            text = "%02d:%02d:%02d.%02d".format(hours, minutes, seconds, hundredths),
            style = MaterialTheme.typography.displaySmall.accentNumber(),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.SIZE_HALF.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Preview(name = "Compact", showBackground = true)
@Composable
fun OrienteeringEventControlScreenPreviewCompact() {
    MaterialTheme {
        OrienteeringEventControlContent(userAction = {})
    }
}

@Preview(showBackground = true)
@Preview(name = "Крупный шрифт", showBackground = true, fontScale = 1.5f)
@Composable
fun OrienteeringEventControlScreenPreview() {
    MaterialTheme {
        OrienteeringEventControlScreenContent(
            state = OrienteeringEventControlState(
                competitionTitle = "Чемпионат города по ориентированию",
                isTimerRunning = true,
                countdownMillis = 120000L,
                competition = OrienteeringCompetition(
                    competitionId = "1",
                    competition = Competition(
                        title = "Чемпионат города по ориентированию",
                        startDate = System.currentTimeMillis(),
                        kindOfSport = KindOfSport.Orienteering,
                        status = CompetitionStatus.DRAFT,
                        resultsStatus = ResultsStatus.NOT_PUBLISHED,
                        timeZoneId = "Europe/Moscow"
                    ),
                    direction = OrienteeringDirection.FORWARD,
                    punchingSystem = PunchingSystem.PUNCH,
                    startTimeMode = StartTimeMode.USER_SET
                )
            ),
            onAction = {}
        )
    }
}

private const val MILLIS_IN_SECOND = 1000L

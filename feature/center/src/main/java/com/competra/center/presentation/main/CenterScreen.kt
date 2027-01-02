package com.competra.center.presentation.main

import androidx.compose.foundation.background
import com.competra.designsystem.components.DSButton
import com.competra.designsystem.components.DSCard
import com.competra.designsystem.components.DSCardStyle
import com.competra.designsystem.components.DSConfirmSheet
import com.competra.designsystem.components.DSEmptyState
import com.competra.designsystem.components.DSErrorState
import com.competra.designsystem.components.DSNavigationCard
import com.competra.designsystem.components.DSRoundIconButton
import com.competra.designsystem.components.NetworkImage
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.competra.designsystem.theme.DSPreviewTheme
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.center.data.CenterEffects
import com.competra.center.data.main.CenterState
import com.competra.center.data.refresh.RemoteRefreshState
import com.competra.center.presentation.common.RefreshStatusBar
import com.competra.domain.models.Competition
import com.competra.domain.models.Coordinates
import com.competra.domain.models.KindOfSport
import com.competra.domain.models.orienteering.CompetitionStatus
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.PunchingSystem
import com.competra.domain.models.orienteering.ResultsStatus
import com.competra.domain.models.orienteering.StartTimeMode
import com.competra.resources.R
import com.competra.ui.components.toFractionalRect
import com.competra.utils.DateTimeFormat
import org.koin.androidx.compose.koinViewModel

/**
 * Главный экран раздела "Центр" для управления событиями пользователя.
 */
@Composable
fun CenterScreen(viewModel: CenterViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    val handleEffects = remember { viewModel::handleEffects }

    // Каждый показ экрана (вход на вкладку, возврат из соревнования или из фона): локальные
    // данные видны сразу, сервер опрашивается в фоне не чаще раза в 30 секунд.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        CenterScreenContent(state, handleEffects)
    }

    state.deletingCompetition?.let { competition ->
        DSConfirmSheet(
            title = "Удалить соревнование?",
            message = competition.competition.title,
            confirmText = stringResource(R.string.action_delete),
            isDanger = true,
            onConfirm = { handleEffects(CenterEffects.DeleteCompetition(competition)) },
            onDismiss = { handleEffects(CenterEffects.HideDeleteCompetitionDialog) }
        )
    }
}

/**
 * Контент экрана в зависимости от авторизации.
 */
@Composable
private fun CenterScreenContent(state: CenterState, handleEffects: (CenterEffects) -> Unit) {
    if (state.isAuthed) {
        AuthorizedCenterContent(state, handleEffects)
    } else {
        UnauthorizedCenterView(handleEffects)
    }
}

/**
 * Вид экрана для авторизованного пользователя.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthorizedCenterContent(state: CenterState, handleEffects: (CenterEffects) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.SIZE_BASE.dp)
    ) {
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

        Text(
            text = "Управление событиями",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        RefreshStatusBar(state = state.refresh)

        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))

        // Кнопка создания нового события
        DSButton(
            text = "Создать новое событие",
            modifier = Modifier.fillMaxWidth(),
            iconLeft = R.drawable.ic_add_24px,
            onClick = { handleEffects(CenterEffects.OpenKindOfSports) }
        )

        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        StationToolsEntryCard(onClick = { handleEffects(CenterEffects.OpenStationTools) })

        Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))

        PullToRefreshBox(
            isRefreshing = state.refresh.isPullRefresh,
            onRefresh = { handleEffects(CenterEffects.Refresh) },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                // Локальная БД отвечает мгновенно — до первого ответа просто пусто, без заглушки.
                !state.isLocalLoaded -> Unit
                state.controlledEvents.isEmpty() -> EmptyControlledEventsView(
                    refresh = state.refresh,
                    onRetry = { handleEffects(CenterEffects.Refresh) }
                )
                else -> Column {
                    Text(
                        text = "Мои старты (${state.controlledEvents.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    ControlledEventsList(state, handleEffects)
                }
            }
        }
    }
}

/**
 * Список событий, которыми управляет пользователь.
 */
@Composable
private fun ControlledEventsList(state: CenterState, userAction: (CenterEffects) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp),
        contentPadding = PaddingValues(bottom = Dimens.SIZE_BASE.dp)
    ) {
        itemsIndexed(state.controlledEvents) { _, item ->
            EventControlCard(item.competition, item.competitionId, item, userAction)
        }
    }
}

/**
 * Карточка управляемого события.
 */
@Composable
private fun EventControlCard(
    competition: Competition,
    eventId: String,
    orienteeringCompetition: OrienteeringCompetition,
    userAction: (CenterEffects) -> Unit
) {
    DSCard(onClick = { userAction.invoke(CenterEffects.OpenOrienteeringEventControl(eventId)) }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Миниатюра события
            NetworkImage(
                url = competition.imageUrl,
                cropRect = competition.imageCropRect?.toFractionalRect(),
                contentDescription = null,
                fullscreenOnClick = false,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(Dimens.SIZE_HALF.dp))
            )

            Spacer(modifier = Modifier.width(Dimens.SIZE_BASE.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = competition.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_location_on_24px),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = competition.address ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = ImageVector.vectorResource(
                            R.drawable.ic_date_range_24px
                        ), // Исправлено на правильный ресурс если доступен, иначе ic_date_range
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = DateTimeFormat.transformLongToDisplayDate(competition.startDate),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            if (competition.status != CompetitionStatus.FINISHED) {
                // Кнопка редактирования настроек события
                DSRoundIconButton(
                    icon = ImageVector.vectorResource(R.drawable.edit),
                    contentDescription = stringResource(R.string.cd_edit_competition),
                    onClick = { userAction.invoke(CenterEffects.OpenOrienteeringEditor(eventId)) }
                )
            }

            // Кнопка удаления события. Для завершённых соревнований обычно скрыта,
            // но тестовые соревнования можно удалять в любом статусе.
            if (competition.status != CompetitionStatus.FINISHED || competition.isTest) {
                DSRoundIconButton(
                    icon = ImageVector.vectorResource(R.drawable.delete),
                    contentDescription = stringResource(R.string.cd_delete_competition),
                    onClick = { userAction.invoke(CenterEffects.ShowDeleteCompetitionDialog(orienteeringCompetition)) },
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    contentColor = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/**
 * Экран для неавторизованного пользователя.
 */
@Composable
private fun UnauthorizedCenterView(handleEffects: (CenterEffects) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SIZE_BASE.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        DSEmptyState(
            title = "Станьте организатором",
            icon = ImageVector.vectorResource(R.drawable.ic_build_24px),
            subtitle = "Войдите в аккаунт, чтобы создавать свои соревнования и управлять участниками.",
            action = {
                DSButton(
                    text = stringResource(R.string.center_login_action),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { handleEffects(CenterEffects.OpenLogin) }
                )
            }
        )
        // Инструменты оборудования не требуют аккаунта — судья может настроить станции без входа.
        StationToolsEntryCard(onClick = { handleEffects(CenterEffects.OpenStationTools) })
    }
}

/**
 * Вход в инструменты «Станции и чипы»: чтение/проверка, очистка и запись чипов, настройка станций.
 */
@Composable
private fun StationToolsEntryCard(onClick: () -> Unit) {
    DSNavigationCard(
        text = stringResource(R.string.center_station_tools),
        onClick = onClick,
        icon = ImageVector.vectorResource(R.drawable.ic_build_24px),
        subtitle = stringResource(R.string.center_station_tools_subtitle),
        style = DSCardStyle.OUTLINED
    )
}

/**
 * Заглушка, если в локальной БД у организатора нет событий. Пока идёт первая загрузка с сервера
 * (новое устройство, переустановка) — индикатор в области списка вместо «нет событий».
 * Прокручиваемая, чтобы работал жест pull-to-refresh.
 */
@Composable
private fun EmptyControlledEventsView(refresh: RemoteRefreshState, onRetry: () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = viewportHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (refresh.isRefreshing && refresh.lastUpdatedAt == null) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                    Text(
                        text = "Загружаем ваши события…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                } else if (refresh.isFailed && refresh.lastUpdatedAt == null) {
                    // Список с сервера ещё ни разу не загрузился (новое устройство без связи) —
                    // «нет событий» было бы неправдой: они могут быть на сервере.
                    DSErrorState(
                        title = stringResource(R.string.center_error_title),
                        subtitle = stringResource(R.string.center_error_subtitle),
                        onRetry = onRetry
                    )
                } else {
                    DSEmptyState(
                        title = stringResource(R.string.center_empty_title),
                        icon = ImageVector.vectorResource(R.drawable.ic_date_range_24px),
                        subtitle = stringResource(R.string.center_empty_subtitle)
                    )
                }
            }
        }
    }
}

// Поправка для ресурса иконки даты, если в предыдущих шагах использовался ic_date_range_24px
private val R.datasource_ic_date_range_24px: Int get() = R.drawable.ic_date_range_24px

@DSPreviews
@Composable
private fun CenterScreenAuthPreview() = DSPreviewTheme {
    CenterScreenContent(
        state = CenterState(
            isAuthed = true,
            isLocalLoaded = true,
            refresh = RemoteRefreshState(lastUpdatedAt = System.currentTimeMillis()),
            controlledEvents = listOf(
                OrienteeringCompetition(
                    competitionId = "1",
                    competition = Competition(
                        title = "Чемпионат города по ориентированию",
                        startDate = System.currentTimeMillis(),
                        endDate = System.currentTimeMillis() + 86400000L,
                        address = "Москва, Парк Сокольники",
                        kindOfSport = KindOfSport.Orienteering,
                        description = "",
                        mainOrganizerId = "123",
                        coordinates = Coordinates(latitude = 0.0, longitude = 0.0),
                        status = CompetitionStatus.DRAFT,
                        resultsStatus = ResultsStatus.NOT_PUBLISHED,
                        timeZoneId = "Europe/Moscow"
                    ),
                    direction = OrienteeringDirection.FORWARD,
                    punchingSystem = PunchingSystem.PUNCH,
                    startTimeMode = StartTimeMode.STRICT
                )
            )
        ),
        handleEffects = {}
    )
}

@DSPreviews
@Composable
private fun CenterScreenUnauthorizedPreview() = DSPreviewTheme {
    CenterScreenContent(state = CenterState(isAuthed = false), handleEffects = {})
}

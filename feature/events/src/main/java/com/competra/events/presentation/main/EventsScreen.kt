package com.competra.events.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.competra.designsystem.components.DSButton
import com.competra.designsystem.components.DSButtonSize
import com.competra.designsystem.components.DSButtonStyle
import com.competra.designsystem.components.DSCard
import com.competra.designsystem.components.DSCardStyle
import com.competra.designsystem.components.DSEmptyState
import com.competra.designsystem.components.DSErrorRow
import com.competra.designsystem.components.DSErrorState
import com.competra.designsystem.components.DSStatusChip
import com.competra.designsystem.components.DSStatusChipStyle
import com.competra.designsystem.theme.DSPreviewTheme
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.Competition
import com.competra.domain.models.Coordinates
import com.competra.domain.models.KindOfSport
import com.competra.domain.models.orienteering.CompetitionStatus
import com.competra.domain.models.orienteering.ResultsStatus
import com.competra.resources.R
import com.competra.events.data.main.EventsAction
import com.competra.events.data.main.TodayStart
import com.competra.eventdetails.presentation.live_track_runner.LiveTrackConsentDialog
import com.competra.eventdetails.presentation.live_track_runner.LiveTrackPermissionsEffect
import com.competra.events.presentation.filter.EventsFilterBottomSheet
import com.competra.utils.DateTimeFormat
import androidx.compose.material3.IconButton
import androidx.compose.ui.res.stringResource
import com.competra.ui.labels.CompetitionStatusChip
import com.competra.ui.labels.competitionStatusColor
import com.competra.ui.labels.labelRes
import com.competra.utils.foreignZoneOffset
import com.competra.utils.toUtcLabel
import java.time.ZoneId
import org.koin.androidx.compose.koinViewModel

/**
 * Экран списка событий. Список обновляется жестом pull-to-refresh.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(viewModel: EventsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    val events = viewModel.events.collectAsLazyPagingItems()
    val refreshState = events.loadState.refresh

    Column(modifier = Modifier.fillMaxSize()) {
        EventsFilterBar(
            isFilterActive = !state.appliedFilter.isEmpty,
            onOpenFilter = { viewModel.onAction(EventsAction.OpenFilterDialog) },
            onResetFilter = { viewModel.onAction(EventsAction.ResetFilter) }
        )

        // Над списком, а не в нём: карточка нужна и когда список не загрузился (нет сети на старте).
        state.todayStarts.forEach { todayStart ->
            TodayStartCard(
                todayStart = todayStart,
                onAction = viewModel::onAction,
                modifier = Modifier.padding(
                    start = Dimens.SIZE_BASE.dp,
                    end = Dimens.SIZE_BASE.dp,
                    bottom = Dimens.SIZE_HALF.dp
                )
            )
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = {
                viewModel.onAction(EventsAction.Refresh)
                events.refresh()
            },
            modifier = Modifier.fillMaxSize()
        ) {
            // Ошибку на весь экран показываем, только если показать нечего: при неудачном
            // обновлении уже загруженный список остаётся (о сбое сообщит глобальный диалог).
            if (refreshState is LoadState.Error && events.itemCount == 0) {
                EventsStateContainer {
                    DSErrorState(
                        title = stringResource(R.string.events_error_title),
                        subtitle = stringResource(R.string.events_error_subtitle),
                        onRetry = { events.retry() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else if (events.itemCount == 0 && refreshState !is LoadState.Loading) {
                EventsStateContainer {
                    EventsEmptyState(
                        isFilterActive = !state.appliedFilter.isEmpty,
                        onResetFilter = { viewModel.onAction(EventsAction.ResetFilter) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALFER.dp), // Отступ между карточками 12 dp
                    contentPadding = PaddingValues(
                        horizontal = Dimens.SIZE_BASE.dp, // Поля по бокам 16 dp
                        vertical = Dimens.SIZE_HALFER.dp   // Поля сверху/снизу 12 dp
                    )
                ) {
                    items(count = events.itemCount, key = events.itemKey { it.id }) { index ->
                        events[index]?.let { item ->
                            EventItem(item, userAction = viewModel::onAction)
                        }
                    }
                    item {
                        EventsAppendFooter(
                            loadState = events.loadState.append,
                            onRetry = { events.retry() }
                        )
                    }
                }
            }
        }
    }

    state.liveTrackConsentFor?.let {
        LiveTrackConsentDialog(
            onAccept = { viewModel.onAction(EventsAction.LiveTrackConsentAccepted) },
            onDismiss = { viewModel.onAction(EventsAction.LiveTrackConsentDismissed) }
        )
    }
    LiveTrackPermissionsEffect(viewModel.liveTrackPermissionRequests) { granted ->
        viewModel.onAction(EventsAction.LiveTrackPermissionsResult(granted))
    }

    if (state.isFilterDialogOpen) {
        EventsFilterBottomSheet(
            initialFilter = state.appliedFilter,
            onApply = { viewModel.onAction(EventsAction.ApplyFilter(it)) },
            onDismiss = { viewModel.onAction(EventsAction.CloseFilterDialog) }
        )
    }
}

/**
 * Карточка «Сегодня старт»: соревнование пользователя на сегодня из локального кэша и кнопка
 * онлайн-трека, которая работает без интернета. Тап по карточке открывает детали соревнования.
 */
@Composable
private fun TodayStartCard(
    todayStart: TodayStart,
    onAction: (EventsAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val start = todayStart.start
    val session = todayStart.session
    DSCard(
        modifier = modifier,
        style = DSCardStyle.ACCENT,
        onClick = { onAction(EventsAction.EventClick(start.competitionId)) }
    ) {
        Text(
            text = stringResource(R.string.today_start_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_QUARTER.dp))
        Text(
            text = start.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(
                R.string.today_start_time,
                DateTimeFormat.transformLongToTime(start.startDate, start.zone)
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        if (todayStart.isTrackInProgress) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(
                        if (session?.isRecording == true) R.string.today_start_recording else R.string.today_start_uploading
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                DSButton(
                    text = stringResource(R.string.today_start_open_track),
                    style = DSButtonStyle.SECONDARY,
                    size = DSButtonSize.COMPACT,
                    onClick = { onAction(EventsAction.OpenLiveTrack(start.competitionId)) }
                )
            }
        } else {
            DSButton(
                text = stringResource(R.string.today_start_track_button),
                modifier = Modifier.fillMaxWidth(),
                onClick = { onAction(EventsAction.StartLiveTrack(start.competitionId)) }
            )
            Spacer(modifier = Modifier.height(Dimens.SIZE_QUARTER.dp))
            Text(
                text = stringResource(R.string.today_start_track_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/**
 * Прокручиваемая обёртка для пустого состояния и ошибки на весь экран: без вложенной прокрутки
 * жест pull-to-refresh на них не срабатывает.
 */
@Composable
private fun EventsStateContainer(content: @Composable () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                // Не ниже экрана, но может быть выше: при крупном шрифте содержимое не сжимается, а прокручивается.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = viewportHeight),
                    contentAlignment = Alignment.Center
                ) { content() }
            }
        }
    }
}

/** Футер списка: спиннер во время догрузки следующей страницы, кнопка повтора при ошибке. */
@Composable
private fun EventsAppendFooter(loadState: LoadState, onRetry: () -> Unit) {
    when (loadState) {
        is LoadState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.SIZE_BASE.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        }
        is LoadState.Error -> DSErrorRow(
            text = stringResource(R.string.events_error_title),
            onRetry = onRetry,
            modifier = Modifier.padding(vertical = Dimens.SIZE_HALF.dp)
        )
        else -> Unit
    }
}

@Composable
private fun EventsEmptyState(
    isFilterActive: Boolean,
    onResetFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val titleRes = if (isFilterActive) {
        R.string.events_empty_filter_title
    } else {
        R.string.events_empty_title
    }
    val subtitleRes = if (isFilterActive) {
        R.string.events_empty_filter_subtitle
    } else {
        R.string.events_empty_subtitle
    }

    DSEmptyState(
        title = stringResource(titleRes),
        icon = ImageVector.vectorResource(R.drawable.ic_info_24px),
        modifier = modifier,
        subtitle = stringResource(subtitleRes),
        action = if (isFilterActive) {
            {
                DSButton(
                    text = stringResource(R.string.filter_reset),
                    style = DSButtonStyle.SECONDARY,
                    size = DSButtonSize.COMPACT,
                    onClick = onResetFilter
                )
            }
        } else {
            null
        }
    )
}

@Composable
private fun EventsFilterBar(
    isFilterActive: Boolean,
    onOpenFilter: () -> Unit,
    onResetFilter: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SIZE_HALF.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isFilterActive) {
            IconButton(onClick = onResetFilter) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.filter_off),
                    contentDescription = stringResource(R.string.filter_reset),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        IconButton(onClick = onOpenFilter) {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.filter),
                contentDescription = stringResource(R.string.filter_open),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * Карточка события в списке.
 *
 * @param event Модель данных соревнования.
 * @param userAction Коллбэк для обработки действий пользователя.
 * @param index Индекс элемента в списке.
 */
@Composable
fun EventItem(
    event: Competition,
    userAction: (EventsAction) -> Unit
) {
    val accent = competitionStatusColor(event.status)
    // У карточки события и рамка, и тень. Отступы — внутри: полоса статуса идёт до края.
    DSCard(
        style = DSCardStyle.OUTLINED,
        elevation = Dimens.ELEVATION_CARD.dp,
        onClick = { userAction.invoke(EventsAction.EventClick(event.id)) },
        contentPadding = PaddingValues()
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            // Боковая акцент-полоса по статусу соревнования
            Box(
                modifier = Modifier
                    .width(Dimens.SIZE_HALF.dp)
                    .fillMaxHeight()
                    .background(accent)
            )

            Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
                // Верхняя строка: бейдж вида спорта + статус
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DSStatusChip(
                        text = stringResource(event.kindOfSport.labelRes()),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        style = DSStatusChipStyle.LABEL
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    CompetitionStatusChip(event.status)
                }

                Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))

                // Заголовок
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(Dimens.SIZE_SIX.dp))

                // Дата и время
                val eventZone = runCatching { java.time.ZoneId.of(event.timeZoneId) }
                    .getOrDefault(java.time.ZoneId.systemDefault())
                MetaRow(
                    iconRes = com.competra.resources.R.drawable.ic_date_range_24px,
                    text = DateTimeFormat.transformLongToDisplayDate(event.startDate, eventZone) +
                        " " + DateTimeFormat.transformLongToTime(event.startDate, eventZone) +
                        foreignZoneSuffix(event.startDate, eventZone)
                )

                if (!event.address.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(Dimens.SIZE_QUARTER.dp))
                    MetaRow(
                        iconRes = com.competra.resources.R.drawable.ic_location_on_24px,
                        text = event.address ?: ""
                    )
                }
            }
        }
    }
}

/**
 * Пояс соревнования в скобках — « (МСК)» или « (UTC+5)», только если часы там идут иначе, чем на
 * телефоне. Иначе пустая строка: время и так местное.
 */
@Composable
private fun foreignZoneSuffix(timestamp: Long, eventZone: ZoneId): String {
    val offset = foreignZoneOffset(timestamp, eventZone) ?: return ""
    val label = if (eventZone.id == MOSCOW_ZONE_ID) stringResource(R.string.time_zone_moscow) else offset.toUtcLabel()
    return " ($label)"
}

private const val MOSCOW_ZONE_ID = "Europe/Moscow"

/** Строка мета-информации: иконка + текст (дата, место). */
@Composable
private fun MetaRow(iconRes: Int, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(Dimens.SIZE_QUARTER.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@DSPreviews
@Composable
fun EventItemPreview() {
    val mockEvent = Competition(
        title = "Чемпионат по спортивному ориентированию \"Осенний лес 2024\"",
        startDate = System.currentTimeMillis(),
        endDate = System.currentTimeMillis() + 86400000L,
        kindOfSport = KindOfSport.Orienteering,
        description = "Традиционные соревнования в живописном лесу. Вас ждут интересные дистанции различной сложности, электронная отметка и горячий чай на финише. Приглашаются все желающие!",
        address = "Загородный парк, г. Владимир",
        mainOrganizerId = "125",
        coordinates = Coordinates(0.0, 0.0),
        status = CompetitionStatus.DRAFT,
        resultsStatus = ResultsStatus.NOT_PUBLISHED,
        timeZoneId = "Europe/Moscow"
    )

    DSPreviewTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            EventItem(
                event = mockEvent,
                userAction = {}
            )
        }
    }
}

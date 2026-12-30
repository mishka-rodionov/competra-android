package com.competra.eventdetails.presentation.results

import androidx.compose.ui.res.stringResource
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.theme.tabularNumbers
import com.competra.domain.models.orienteering.placeLabel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.competra.resources.R
import com.competra.ui.components.TeamStandingsContent
import com.competra.ui.components.RunStandingsContent
import com.competra.ui.components.RunTabs
import com.competra.ui.components.ResultsModeToggle
import com.competra.designsystem.components.clickRipple
import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.ranksByScore
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.domain.models.orienteering.ParticipantWithResult
import com.competra.domain.models.orienteering.displayPlace
import com.competra.eventdetails.presentation.SplitsBottomSheet
import com.competra.eventdetails.presentation.formatResultScore
import com.competra.eventdetails.presentation.formatResultTime
import com.competra.domain.models.participant_link.LinkRequestSource
import com.competra.eventdetails.presentation.result_links.LinkRequestConfirmDialog
import com.competra.eventdetails.presentation.result_links.label
import com.competra.eventdetails.presentation.result_links.linkDetails
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/**
 * Экран результатов события.
 * Отображает результаты участников, сгруппированные по категориям (табам).
 *
 * @param eventId Идентификатор события.
 * @param viewModel Вьюмодель экрана.
 */
@Composable
fun EventResultsScreen(
    eventId: String,
    viewModel: EventResultsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(eventId) {
        viewModel.loadResults(eventId)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DSTopBar(title = stringResource(R.string.screen_results), subtitle = state.competitionTitle)
        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.groupsWithResults.isEmpty() && state.runStandings == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Результаты недоступны",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                val groups = state.groupsWithResults
                val pagerState = rememberPagerState(pageCount = { groups.size })
                val scope = rememberCoroutineScope()

                Column(modifier = Modifier.fillMaxSize()) {
                    LinkBanner(link = state.link, onAction = viewModel::onAction)
                    if (state.runs.isNotEmpty()) {
                        RunTabs(
                            runs = state.runs,
                            selectedRunId = state.selectedRunId,
                            onSelect = { viewModel.onAction(EventResultsAction.SelectRun(it)) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    val runStandings = state.runStandings
                    val teamStandings = state.teamStandings
                    if (teamStandings != null) {
                        ResultsModeToggle(
                            showTeam = state.showTeamStandings,
                            onChange = { viewModel.onAction(EventResultsAction.ShowTeamStandings(it)) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    if (runStandings != null && state.selectedRunId == null) {
                        RunStandingsContent(standings = runStandings, modifier = Modifier.weight(1f))
                    } else if (teamStandings != null && state.showTeamStandings) {
                        TeamStandingsContent(standings = teamStandings, modifier = Modifier.weight(1f))
                    } else {
                        ScrollableTabRow(
                            selectedTabIndex = pagerState.currentPage,
                            edgePadding = 16.dp,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary
                        ) {
                            groups.forEachIndexed { index, groupWithResults ->
                                Tab(
                                    selected = pagerState.currentPage == index,
                                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                                    text = { Text(text = groupWithResults.group.title) }
                                )
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f)
                        ) { page ->
                            Column(modifier = Modifier.fillMaxSize()) {
                                // remoteId, а не groupId — в этом remote-only потоке локальный groupId
                                // не заполняется (см. ParticipantGroupResponse.toDomain()) и одинаков
                                // у всех групп, поэтому именно remoteId уникально идентифицирует группу.
                                val groupRemoteId = groups[page].group.remoteId
                                if (groupRemoteId != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = {
                                                viewModel.onAction(
                                                    EventResultsAction.OpenGroupSplitsTable(
                                                        eventId = eventId,
                                                        groupId = groupRemoteId
                                                    )
                                                )
                                            }
                                        ) {
                                            Text(text = "Сплиты")
                                        }
                                        // Для формата "по выбору" общего порядка КП нет — вместо графика
                                        // отставания от лидера по времени показываем график набора очков
                                        // во времени (победитель определяется по сумме баллов, а не по
                                        // времени на перегонах). В «по выбору» с минимумом КП нет ни
                                        // баллов, ни общего порядка — графика нет.
                                        val groupFormat = state.formats.of(groupRemoteId ?: 0L)
                                        val isByChoice = groupFormat.direction == OrienteeringDirection.BY_CHOICE
                                        if (!isByChoice ||
                                            groupFormat.byChoiceMode == ByChoiceMode.SCORE
                                        ) TextButton(
                                            onClick = {
                                                val action = if (isByChoice) {
                                                    EventResultsAction.OpenScoreGraph(
                                                        eventId = eventId,
                                                        groupId = groupRemoteId
                                                    )
                                                } else {
                                                    EventResultsAction.OpenRaceGraph(
                                                        eventId = eventId,
                                                        groupId = groupRemoteId
                                                    )
                                                }
                                                viewModel.onAction(action)
                                            }
                                        ) {
                                            Text(text = "График")
                                        }
                                    }
                                }
                                ResultsList(
                                    participants = groups[page].participants,
                                    direction = state.formats.of(groupRemoteId ?: 0L).direction,
                                    byChoiceMode = state.formats.of(groupRemoteId ?: 0L).byChoiceMode,
                                    onParticipantClick = { viewModel.onAction(EventResultsAction.ShowSplits(it)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedParticipant?.let { selected ->
        val allParticipants = state.groupsWithResults.flatMap { group -> group.participants.map { it.participant } }
        SplitsBottomSheet(
            participantWithResult = selected,
            onDismiss = { viewModel.onAction(EventResultsAction.HideSplits) },
            footer = linkFooter(
                selected = selected,
                allParticipants = allParticipants,
                link = state.link,
                onAction = viewModel::onAction
            )
        )
    }

    state.link.confirmTarget?.let { target ->
        LinkRequestConfirmDialog(
            lines = listOf(target.label),
            isSending = state.link.isSending,
            onConfirm = { viewModel.onAction(EventResultsAction.ConfirmLink) },
            onDismiss = { viewModel.onAction(EventResultsAction.DismissLink) }
        )
    }

    if (state.link.unlinkParticipantId != null) {
        AlertDialog(
            onDismissRequest = { viewModel.onAction(EventResultsAction.CancelUnlink) },
            title = { Text("Отвязать результат от профиля?") },
            text = { Text(
                "Результат пропадёт из вашего профиля. Чтобы привязать его снова, понадобится новая заявка организатору."
            ) },
            confirmButton = {
                TextButton(onClick = { viewModel.onAction(EventResultsAction.ConfirmUnlink) }) {
                    Text("Отвязать", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.onAction(EventResultsAction.CancelUnlink) }) { Text("Отмена") }
            }
        )
    }
}

/**
 * Над протоколом: «похоже, здесь есть ваш результат» (подсказка по имени), либо статус уже
 * поданной заявки. Незалогиненным и тем, у кого ничего не нашлось, не показывается.
 */
@Composable
private fun LinkBanner(link: ResultLinkState, onAction: (EventResultsAction) -> Unit) {
    val pending = link.pendingRequest
    val suggestion = link.suggestion
    when {
        pending != null -> Text(
            text = "Заявка на привязку результата «${pending.participantLastName} ${pending.participantFirstName}» " +
                "к вашему профилю на рассмотрении у организатора",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        suggestion != null -> {
            val details = linkDetails(
                "${suggestion.lastName} ${suggestion.firstName}".trim(),
                suggestion.groupName,
                suggestion.result.label()
            )
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Похоже, здесь есть ваш результат: $details",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            onAction(
                                EventResultsAction.RequestLink(
                                    LinkTarget(suggestion.participantId, details, LinkRequestSource.SUGGESTION)
                                )
                            )
                        }
                    ) { Text("Это я") }
                }
            }
        }
    }
}

/**
 * Блок привязки в шите участника: «Это ваш результат · отвязать», «заявка на рассмотрении» или
 * ручной вход «Это мой результат» — для случаев, когда организатор записал человека иначе, чем
 * в профиле, и подсказка по имени не сработала. null — показывать нечего.
 */
private fun linkFooter(
    selected: ParticipantWithResult,
    allParticipants: List<OrienteeringParticipant>,
    link: ResultLinkState,
    onAction: (EventResultsAction) -> Unit
): (@Composable () -> Unit)? {
    val userId = link.currentUserId ?: return null
    val participant = selected.participant
    if (participant.userId == userId) {
        return {
            Column {
                Text("Это ваш результат — он привязан к вашему профилю", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { onAction(EventResultsAction.AskUnlink(participant.id)) }) {
                    Text("Это не мой результат — отвязать", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    // Привязан к кому-то другому, или пользователь уже есть в протоколе этого соревнования.
    if (participant.userId.isNotBlank()) return null
    if (allParticipants.any { it.userId == userId }) return null
    val pending = link.pendingRequest
    if (pending != null) {
        if (pending.participantId != participant.id) return null
        return {
            Text(
                "Заявка на привязку этого результата к вашему профилю на рассмотрении у организатора",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    val label = linkDetails(
        "${participant.lastName} ${participant.firstName}".trim(),
        participant.groupName,
        selected.result?.displayPlace?.let { "$it место" }
    )
    return {
        OutlinedButton(
            onClick = { onAction(
                EventResultsAction.RequestLink(LinkTarget(participant.id, label, LinkRequestSource.MANUAL))
            ) }
        ) { Text("Это мой результат") }
    }
}

/**
 * Список результатов для конкретной группы.
 *
 * @param participants Список участников с их результатами.
 */
@Composable
private fun ResultsList(
    participants: List<ParticipantWithResult>,
    direction: OrienteeringDirection = OrienteeringDirection.FORWARD,
    byChoiceMode: ByChoiceMode = ByChoiceMode.DEFAULT,
    onParticipantClick: (ParticipantWithResult) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        item {
            ResultsHeader()
        }
        items(participants) { item ->
            ResultItem(
                item = item,
                direction = direction,
                byChoiceMode = byChoiceMode,
                onClick = { onParticipantClick(item) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/**
 * Заголовок таблицы результатов.
 */
@Composable
private fun ResultsHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Text(text = "№", modifier = Modifier.weight(0.1f), fontWeight = FontWeight.Bold)
        Text(text = "Участник", modifier = Modifier.weight(0.5f), fontWeight = FontWeight.Bold)
        Text(text = "Результат", modifier = Modifier.weight(0.3f), fontWeight = FontWeight.Bold)
        Text(text = "Место", modifier = Modifier.weight(0.1f), fontWeight = FontWeight.Bold)
    }
}

/**
 * Строка результата участника.
 *
 * Для формата "по выбору" (BY_CHOICE) клик по строке отключён — просмотр сплитов не имеет
 * смысла (порядок посещения КП не регламентирован). В score-О вместо времени показываются баллы
 * и время вместе (приоритет в определении победителя у баллов), в «по выбору» с минимумом КП — время.
 *
 * @param item Данные участника и его результата.
 */
@Composable
private fun ResultItem(
    item: ParticipantWithResult,
    direction: OrienteeringDirection = OrienteeringDirection.FORWARD,
    byChoiceMode: ByChoiceMode = ByChoiceMode.DEFAULT,
    onClick: () -> Unit
) {
    val isByChoice = direction == OrienteeringDirection.BY_CHOICE
    val showsScore = ranksByScore(direction, byChoiceMode)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (isByChoice) it else it.clickRipple(onClick = onClick) }
            .padding(vertical = 12.dp)
    ) {
        Text(
            text = item.participant.startNumber,
            modifier = Modifier.weight(0.1f),
            style = LocalTextStyle.current.tabularNumbers()
        )
        Text(
            text = "${item.participant.lastName} ${item.participant.firstName}",
            modifier = Modifier.weight(0.5f)
        )
        if (showsScore && item.result?.status == ResultStatus.FINISHED) {
            Column(modifier = Modifier.weight(0.3f)) {
                Text(
                    text = formatResultScore(item.result),
                    fontWeight = FontWeight.Bold,
                    style = LocalTextStyle.current.tabularNumbers()
                )
                Text(
                    text = formatResultTime(item.result),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(
                text = formatResultTime(item.result),
                modifier = Modifier.weight(0.3f),
                style = LocalTextStyle.current.tabularNumbers()
            )
        }
        Text(
            text = item.placeLabel ?: "-",
            modifier = Modifier.weight(0.1f),
            style = LocalTextStyle.current.tabularNumbers()
        )
    }
}


@Preview(showBackground = true)
@Preview(name = "Крупный шрифт", showBackground = true, fontScale = 1.5f)
@Composable
private fun EventResultsPreview() {
    val mockParticipants = listOf(
        ParticipantWithResult(
            participant = OrienteeringParticipant(
                id = "id1",
                userId = "user_1",
                firstName = "Иван",
                lastName = "Иванов",
                groupId = 1,
                groupName = "М21",
                competitionId = "1",
                commandName = "Команда А",
                startNumber = "101",
                startTime = 0L,
                chipNumber = "12345",
                comment = "",
                isChipGiven = true
            ),
            result = OrienteeringResult(
                id = 1,
                competitionId = "1",
                groupId = 1,
                participantId = "id1",
                totalTime = 1800L,
                rank = 1,
                status = ResultStatus.REGISTERED
            )
        ),
        ParticipantWithResult(
            participant = OrienteeringParticipant(
                id = "id2",
                userId = "user_2",
                firstName = "Петр",
                lastName = "Петров",
                groupId = 1,
                groupName = "М21",
                competitionId = "1",
                commandName = "Команда Б",
                startNumber = "102",
                startTime = 0L,
                chipNumber = "54321",
                comment = "",
                isChipGiven = true
            ),
            result = OrienteeringResult(
                id = 2,
                competitionId = "1",
                groupId = 1,
                participantId = "id2",
                totalTime = 1950L,
                rank = 2,
                status = ResultStatus.FINISHED
            )
        )
    )
    MaterialTheme {
        ResultsList(participants = mockParticipants, onParticipantClick = {})
    }
}

package com.competra.eventdetails.presentation.results

import androidx.compose.ui.res.stringResource
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.theme.DSPreviewTheme
import com.competra.designsystem.theme.DSPreviews
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.competra.resources.R
import com.competra.ui.components.TeamStandingsContent
import com.competra.ui.components.RunStandingsContent
import com.competra.ui.components.RunTabs
import com.competra.ui.components.ResultsModeToggle
import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.domain.models.orienteering.ParticipantWithResult
import com.competra.domain.models.orienteering.displayPlace
import com.competra.eventdetails.presentation.ResultsTable
import com.competra.eventdetails.presentation.SplitsBottomSheet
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
                                ResultsTable(
                                    participants = groups[page].participants,
                                    direction = state.formats.of(groupRemoteId ?: 0L).direction,
                                    byChoiceMode = state.formats.of(groupRemoteId ?: 0L).byChoiceMode,
                                    textStyle = MaterialTheme.typography.bodyLarge,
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

@DSPreviews
@Composable
private fun EventResultsPreview() {
    val mockParticipants = listOf(
        previewResult("Иван", "Иванов", "101", rank = 1),
        previewResult("Петр", "Петров", "102", rank = 2)
    )
    DSPreviewTheme {
        ResultsTable(
            participants = mockParticipants,
            direction = OrienteeringDirection.FORWARD,
            byChoiceMode = ByChoiceMode.DEFAULT,
            textStyle = MaterialTheme.typography.bodyLarge,
            onParticipantClick = {}
        )
    }
}

private fun previewResult(firstName: String, lastName: String, startNumber: String, rank: Int) = ParticipantWithResult(
    participant = OrienteeringParticipant(
        id = startNumber,
        userId = "",
        firstName = firstName,
        lastName = lastName,
        groupId = 1,
        groupName = "М21",
        competitionId = "1",
        commandName = "Команда А",
        startNumber = startNumber,
        startTime = 0L,
        chipNumber = "12345",
        comment = "",
        isChipGiven = true
    ),
    result = OrienteeringResult(
        id = 1,
        competitionId = "1",
        groupId = 1,
        participantId = startNumber,
        totalTime = 3600L + rank * 120L,
        rank = rank,
        status = ResultStatus.FINISHED
    )
)

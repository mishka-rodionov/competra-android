package com.competra.eventdetails.presentation.live_results

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.res.stringResource
import com.competra.designsystem.colors.semanticColors
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.theme.tabularNumbers
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import com.competra.ui.components.ResultsModeToggle
import com.competra.designsystem.theme.DSPreviewTheme
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.Gender
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.GroupWithParticipantsAndResults
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.domain.models.orienteering.ParticipantWithResult
import com.competra.domain.models.orienteering.SplitTime
import com.competra.eventdetails.presentation.ResultsTable
import com.competra.eventdetails.presentation.SplitsBottomSheet
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Экран онлайн-результатов соревнования.
 * Автоматически обновляется каждые 30 секунд.
 * Доступен без авторизации.
 *
 * @param eventId Идентификатор соревнования.
 */
@Composable
fun LiveResultsScreen(
    eventId: String,
    viewModel: LiveResultsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(eventId) {
        viewModel.startPolling(eventId)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LiveResultsHeader(competitionTitle = state.competitionTitle, lastUpdated = state.lastUpdated)

            when {
                state.isLoading && state.groupsWithResults.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.groupsWithResults.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Результаты пока не поступали",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    val groups = state.groupsWithResults
                    val pagerState = rememberPagerState(pageCount = { groups.size })
                    val scope = rememberCoroutineScope()

                    val teamStandings = state.teamStandings
                    if (teamStandings != null) {
                        ResultsModeToggle(
                            showTeam = state.showTeamStandings,
                            onChange = { viewModel.onAction(LiveResultsAction.ShowTeamStandings(it)) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    if (teamStandings != null && state.showTeamStandings) {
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
                            ResultsTable(
                                participants = groups[page].participants,
                                direction = state.formats.of(groups[page].group.remoteId ?: 0L).direction,
                                byChoiceMode = state.formats.of(groups[page].group.remoteId ?: 0L).byChoiceMode,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                onParticipantClick = { viewModel.onAction(LiveResultsAction.ShowSplits(it)) }
                            )
                        }
                    }
                }
            }
        }
    }

    state.selectedParticipant?.let { selected ->
        SplitsBottomSheet(
            participantWithResult = selected,
            onDismiss = { viewModel.onAction(LiveResultsAction.HideSplits) }
        )
    }
}

@Composable
private fun LiveResultsHeader(competitionTitle: String, lastUpdated: Long?) {
    DSTopBar(
        title = stringResource(R.string.screen_live_results),
        subtitle = competitionTitle,
        actions = { LiveUpdateInfo(lastUpdated = lastUpdated) }
    )
}

/** Метка LIVE и время последнего обновления справа в шапке. */
@Composable
private fun LiveUpdateInfo(lastUpdated: Long?) {
    Column(
        modifier = Modifier.padding(end = Dimens.SIZE_HALFER.dp),
        horizontalAlignment = Alignment.End
    ) {
        Box(
            modifier = Modifier
                .background(semanticColors().live, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "LIVE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = semanticColors().onLive
            )
        }
        if (lastUpdated != null) {
            val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(lastUpdated))
            Text(
                text = timeStr,
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun previewParticipant(
    id: String,
    firstName: String,
    lastName: String,
    startNumber: String,
    startTime: Long = 1_700_000_000_000L
) = OrienteeringParticipant(
    id = id,
    userId = "",
    firstName = firstName,
    lastName = lastName,
    groupId = 1,
    groupName = "М21",
    competitionId = "1",
    commandName = "",
    startNumber = startNumber,
    startTime = startTime,
    chipNumber = "",
    comment = "",
    isChipGiven = true
)

private fun previewResult(
    participantId: String,
    totalTime: Long?,
    rank: Int?,
    status: ResultStatus,
    splits: List<SplitTime>? = null
) = OrienteeringResult(
    id = 1,
    competitionId = "1",
    groupId = 1,
    participantId = participantId,
    startTime = 1_700_000_000_000L,
    finishTime = if (totalTime != null) 1_700_000_000_000L + totalTime * 1000 else null,
    totalTime = totalTime,
    rank = rank,
    status = status,
    splits = splits
)

private fun previewGroup(title: String, gender: Gender? = null) = ParticipantGroup(
    groupId = 1,
    competitionId = "1",
    title = title,
    gender = gender,
    distanceId = 1
)

private val previewParticipantsM21 = listOf(
    ParticipantWithResult(
        participant = previewParticipant("1", "Иван", "Иванов", "101"),
        result = previewResult(
            participantId = "1",
            totalTime = 3723L,
            rank = 1,
            status = ResultStatus.FINISHED,
            splits = listOf(
                SplitTime(31, 1_700_000_000_000L + 720_000),
                SplitTime(32, 1_700_000_000_000L + 1_800_000),
                SplitTime(33, 1_700_000_000_000L + 3_723_000)
            )
        )
    ),
    ParticipantWithResult(
        participant = previewParticipant("2", "Петр", "Петров", "102"),
        result = previewResult("2", 4015L, 2, ResultStatus.FINISHED)
    ),
    ParticipantWithResult(
        participant = previewParticipant("3", "Алексей", "Сидоров", "103"),
        result = previewResult("3", null, null, ResultStatus.STARTED)
    ),
    ParticipantWithResult(
        participant = previewParticipant("4", "Мария", "Козлова", "104"),
        result = previewResult("4", null, null, ResultStatus.DNS)
    )
)

@DSPreviews
@Composable
private fun LiveResultsListPreview() {
    DSPreviewTheme { PreviewResultsTable(previewParticipantsM21) }
}

@Composable
private fun PreviewResultsTable(participants: List<ParticipantWithResult>, modifier: Modifier = Modifier) {
    ResultsTable(
        participants = participants,
        direction = OrienteeringDirection.FORWARD,
        byChoiceMode = ByChoiceMode.DEFAULT,
        textStyle = MaterialTheme.typography.bodyMedium,
        onParticipantClick = {},
        modifier = modifier
    )
}

@Preview(showBackground = true, name = "Заголовок — с временем обновления")
@Composable
private fun LiveResultsHeaderPreview() {
    MaterialTheme {
        LiveResultsHeader(competitionTitle = "Кубок города", lastUpdated = System.currentTimeMillis())
    }
}

@Preview(showBackground = true, name = "Заголовок — без времени")
@Composable
private fun LiveResultsHeaderNoTimePreview() {
    MaterialTheme {
        LiveResultsHeader(competitionTitle = "Кубок города", lastUpdated = null)
    }
}

@Preview(showBackground = true, name = "Пустое состояние")
@Composable
private fun LiveResultsEmptyPreview() {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                LiveResultsHeader(competitionTitle = "Кубок города", lastUpdated = null)
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Результаты пока не поступали",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Загрузка")
@Composable
private fun LiveResultsLoadingPreview() {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                LiveResultsHeader(competitionTitle = "Кубок города", lastUpdated = null)
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Экран с группами")
@Preview(name = "Крупный шрифт", showBackground = true, fontScale = 1.5f)
@Composable
private fun LiveResultsWithGroupsPreview() {
    val groups = listOf(
        GroupWithParticipantsAndResults(
            group = previewGroup("М21", Gender.MALE),
            participants = previewParticipantsM21
        ),
        GroupWithParticipantsAndResults(
            group = previewGroup("Ж21", Gender.FEMALE),
            participants = previewParticipantsM21.map { it.copy(participant = it.participant.copy(groupName = "Ж21")) }
        )
    )
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                LiveResultsHeader(competitionTitle = "Кубок города", lastUpdated = System.currentTimeMillis())
                val pagerState = rememberPagerState(pageCount = { groups.size })
                val scope = rememberCoroutineScope()
                ScrollableTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    edgePadding = 16.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    groups.forEachIndexed { index, g ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = { Text(text = g.group.title) }
                        )
                    }
                }
                HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
                    PreviewResultsTable(groups[page].participants)
                }
            }
        }
    }
}

package com.competra.center.presentation.score_graph

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.competra.designsystem.components.DSTopBar
import com.competra.ui.components.ScoreGraphChart
import com.competra.ui.labels.groupGraphTitle
import org.koin.androidx.compose.koinViewModel

@Composable
fun ScoreGraphScreen(
    groupId: Long,
    competitionId: String,
    runId: String?,
    viewModel: ScoreGraphViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(groupId, competitionId, runId) {
        viewModel.load(groupId, competitionId, runId)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            DSTopBar(title = groupGraphTitle(state.groupTitle), subtitle = state.competitionTitle)
            when {
                state.isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                state.data == null || state.data!!.series.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Нет финишировавших участников для построения графика",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                else -> ScoreGraphChart(
                    data = state.data!!,
                    visibleParticipantIds = state.visibleParticipantIds,
                    highlightedParticipantId = state.highlightedParticipantId,
                    onToggleVisibility = viewModel::toggleParticipantVisibility,
                    onToggleHighlight = viewModel::toggleHighlight,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

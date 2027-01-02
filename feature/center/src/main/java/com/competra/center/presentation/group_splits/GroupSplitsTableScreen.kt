package com.competra.center.presentation.group_splits

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import com.competra.ui.components.GroupSplitsTableContent
import com.competra.ui.labels.groupSplitsTitle
import org.koin.androidx.compose.koinViewModel

@Composable
fun GroupSplitsTableScreen(
    groupId: Long,
    competitionId: String,
    runId: String?,
    viewModel: GroupSplitsTableViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(groupId, competitionId, runId) {
        viewModel.load(groupId, competitionId, runId)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            DSTopBar(title = groupSplitsTitle(state.groupTitle), subtitle = state.competitionTitle)
            when {
                state.isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                state.table == null || state.table!!.rows.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Сплиты по группе отсутствуют",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                else -> GroupSplitsTableContent(
                    table = state.table!!,
                    direction = state.direction,
                    byChoiceMode = state.byChoiceMode
                )
            }
        }
    }
}

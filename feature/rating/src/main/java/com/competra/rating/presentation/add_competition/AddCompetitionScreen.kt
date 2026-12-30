package com.competra.rating.presentation.add_competition

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.Competition
import com.competra.rating.data.add_competition.AddCompetitionAction
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel

@Composable
fun AddCompetitionScreen(ratingId: String, viewModel: AddCompetitionViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(ratingId) { viewModel.initialize(ratingId) }

    Scaffold(
        topBar = { DSTopBar(title = stringResource(R.string.rating_add_competition_title)) }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { viewModel.onAction(AddCompetitionAction.QueryChanged(it)) },
                label = { Text(stringResource(R.string.rating_add_competition_search_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.SIZE_BASE.dp, vertical = Dimens.SIZE_HALF.dp)
            )

            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.competitions.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.rating_add_competition_empty))
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp),
                        contentPadding = PaddingValues(horizontal = Dimens.SIZE_BASE.dp, vertical = Dimens.SIZE_HALF.dp)
                    ) {
                        items(state.competitions, key = { it.id }) { competition ->
                            CompetitionItem(
                                competition = competition,
                                onClick = { viewModel.onAction(AddCompetitionAction.CompetitionClick(competition.id)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompetitionItem(competition: Competition, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
            Text(text = competition.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

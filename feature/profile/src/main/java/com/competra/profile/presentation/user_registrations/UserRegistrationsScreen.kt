package com.competra.profile.presentation.user_registrations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.components.NetworkImage
import com.competra.designsystem.components.clickRipple
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.profile.data.user_registrations.UserRegistrationsAction
import com.competra.profile.data.user_registrations.UserRegistrationsState
import com.competra.ui.BaseAction
import com.competra.ui.components.toFractionalRect
import com.competra.utils.DateTimeFormat
import org.koin.androidx.compose.koinViewModel

/**
 * Экран «Предстоящие старты»: список соревнований, на которые пользователь зарегистрирован участником.
 *
 * @param viewModel Вьюмодель экрана.
 */
@Composable
fun UserRegistrationsScreen(
    viewModel: UserRegistrationsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()

    UserRegistrationsContent(
        state = state,
        onAction = viewModel::onAction
    )
}

@Composable
private fun UserRegistrationsContent(
    state: UserRegistrationsState,
    onAction: (BaseAction) -> Unit
) {
    Scaffold(
        topBar = { DSTopBar(title = "Предстоящие старты") }
    ) { padding ->
        if (state.registrations.isEmpty() && !state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(Dimens.SIZE_BASE.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Вы пока не зарегистрированы ни на один старт",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
        ) {
            items(state.registrations) { competition ->
                RegistrationCard(
                    competition = competition,
                    onClick = {
                        val eventId = competition.competition.id.ifEmpty { return@RegistrationCard }
                        onAction(UserRegistrationsAction.OnItemClick(eventId))
                    }
                )
            }
        }
    }
}

@Composable
private fun RegistrationCard(
    competition: OrienteeringCompetition,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickRipple { onClick() },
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
            NetworkImage(
                url = competition.competition.imageUrl,
                cropRect = competition.competition.imageCropRect?.toFractionalRect(),
                contentDescription = null,
                fullscreenOnClick = false,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(Dimens.SIZE_HALF.dp))
            )

            Spacer(modifier = Modifier.width(Dimens.SIZE_BASE.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = competition.competition.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = DateTimeFormat.transformLongToDisplayDate(competition.competition.startDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

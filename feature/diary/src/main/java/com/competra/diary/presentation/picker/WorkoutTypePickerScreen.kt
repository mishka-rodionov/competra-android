package com.competra.diary.presentation.picker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.picker.WorkoutTypePickerAction
import com.competra.diary.data.picker.WorkoutTypePickerState
import com.competra.diary.presentation.common.iconRes
import com.competra.diary.presentation.common.label
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TrainingKind
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel

/**
 * «Какая тренировка?» — квадратные плитки видов спорта. Бег, велоспорт и лыжи сразу начинают
 * запись трека; спортивное ориентирование открывает шторку: обычная тренировка или тренировка азимута.
 */
@Composable
fun WorkoutTypePickerScreen(viewModel: WorkoutTypePickerViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        WorkoutTypePickerContent(viewModel::onAction)
    }
    if (state.isOrienteeringSheetVisible) {
        OrienteeringSheet(viewModel::onAction)
    }
}

@Composable
private fun WorkoutTypePickerContent(onAction: (WorkoutTypePickerAction) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SIZE_BASE.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(WorkoutTypePickerAction.Back) }, modifier = Modifier.offset(x = (-12).dp)) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Text("Какая тренировка?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        // «Сила / ОФП» — без трека: записывается вручную, плитки записи у неё нет.
        SportType.entries.filter { it.isLiveRecordable }.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { sport ->
                    SportTile(
                        sportType = sport,
                        modifier = Modifier.weight(1f),
                        onClick = { onAction(WorkoutTypePickerAction.SelectSport(sport)) }
                    )
                }
                // Нечётное число видов — пустое место, чтобы плитка осталась квадратной в половину ширины.
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SportTile(sportType: SportType, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.aspectRatio(1f),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(sportType.iconRes()),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = sportType.label(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrienteeringSheet(onAction: (WorkoutTypePickerAction) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onAction(WorkoutTypePickerAction.DismissOrienteering) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = Dimens.SIZE_BASE.dp)
                .padding(bottom = Dimens.SIZE_DOUBLE.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
        ) {
            Text(
                text = SportType.ORIENTEERING.label(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(Dimens.SIZE_HALF.dp))
            KindOption(
                title = "Обычная тренировка",
                description = "Запись трека, темпа и пульса — бег с картой по лесу.",
                onClick = { onAction(WorkoutTypePickerAction.StartOrienteering(TrainingKind.REGULAR)) }
            )
            KindOption(
                title = "Тренировка азимута",
                description = "С картой и компасом по прямой между КП, телефон в кармане подскажет, если уводит.",
                onClick = { onAction(WorkoutTypePickerAction.StartOrienteering(TrainingKind.AZIMUTH)) }
            )
        }
    }
}

@Composable
private fun KindOption(title: String, description: String, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp)
    ) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

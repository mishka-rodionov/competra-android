package com.competra.diary.presentation.azimuth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.azimuth.AzimuthCoursesAction
import com.competra.diary.data.azimuth.AzimuthCoursesState
import com.competra.diary.presentation.common.DeleteConfirmationDialog
import com.competra.domain.diary.azimuth.LegGeometry
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.models.diary.azimuth.TrainingCourseSource
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel

/** «Тренировка азимута»: мои тренировочные дистанции и создание новой. */
@Composable
fun AzimuthCoursesScreen(plannedSessionId: Long? = null, viewModel: AzimuthCoursesViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(plannedSessionId) { viewModel.setPlannedSession(plannedSessionId) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AzimuthCoursesContent(state, viewModel::onAction)
    }
    state.deletingCourse?.let {
        DeleteConfirmationDialog(
            title = "Удалить дистанцию «${it.name}»?",
            onDismiss = { viewModel.onAction(AzimuthCoursesAction.CancelDelete) },
            onConfirm = { viewModel.onAction(AzimuthCoursesAction.ConfirmDelete) }
        )
    }
}

@Composable
private fun AzimuthCoursesContent(state: AzimuthCoursesState, onAction: (AzimuthCoursesAction) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Dimens.SIZE_BASE.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(AzimuthCoursesAction.Back) }, modifier = Modifier.offset(x = (-12).dp)) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Text("Тренировка азимута", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            "Бегите с картой и компасом, телефон в кармане. Приложение сравнит ваш путь с прямой между КП и подскажет, если уводит.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
            Button(
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                onClick = { onAction(AzimuthCoursesAction.CreateOnMap) }
            ) { Text("Создать на карте") }
            OutlinedButton(
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                onClick = { onAction(AzimuthCoursesAction.FromCompetition) }
            ) { Text("С соревнования") }
        }
        Text(
            "С прошедшего соревнования: откройте соревнование и нажмите «Тренироваться на этой дистанции».",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Мои тренировочные дистанции",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        when {
            state.isLoading -> Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
            state.courses.isEmpty() -> Text(
                "Пока пусто. Создайте дистанцию на карте — касанием расставьте старт, КП и финиш.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.courses, key = { it.id }) { course ->
                    CourseCard(
                        course = course,
                        onClick = { onAction(AzimuthCoursesAction.OpenCourse(course)) },
                        onDelete = { onAction(AzimuthCoursesAction.AskDelete(course)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseCard(course: TrainingCourse, onClick: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(course.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val length = course.points.zipWithNext { a, b -> LegGeometry.of(a, b).lengthMeters }.sum()
                val source = if (course.source == TrainingCourseSource.COMPETITION_DISTANCE) " • с соревнования" else ""
                Text(
                    "КП: ${(course.points.size - 2).coerceAtLeast(0)} • ${lengthText(length)}$source",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (course.map != null) {
                    Text(
                        "С картой",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(imageVector = ImageVector.vectorResource(R.drawable.delete), contentDescription = "Удалить")
            }
        }
    }
}

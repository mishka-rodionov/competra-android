package com.competra.diary.presentation.plan

import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.RacePriority
import com.competra.diary.presentation.common.label
import com.competra.diary.presentation.common.hint
import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSTextInput
import com.competra.designsystem.components.ExposedDropdownMenuOutlined
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.plan.IntensityKind
import com.competra.diary.data.plan.PlannedSessionEditorAction
import com.competra.diary.data.plan.PlannedSessionEditorState
import com.competra.diary.presentation.common.DeleteConfirmationDialog
import com.competra.diary.presentation.common.dayTitle
import com.competra.diary.presentation.common.label
import com.competra.diary.presentation.common.rpeLabel
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TargetIntensity
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate

/**
 * Редактор плановой тренировки: день, вид спорта, тип, задание, цели (длительность, дистанция) и
 * интенсивность (зона пульса или RPE). Для ориентирования — «Тренировка азимута» и дистанция заранее.
 */
@Composable
fun PlannedSessionEditorScreen(
    plannedSessionId: Long?,
    date: String?,
    fromCalendar: Boolean,
    viewModel: PlannedSessionEditorViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(plannedSessionId, date) { viewModel.load(plannedSessionId, date, fromCalendar) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        PlannedSessionEditorContent(state, viewModel::onAction)
    }

    if (state.isDeleteDialogVisible) {
        DeleteConfirmationDialog(
            title = "Удалить плановую тренировку?",
            onDismiss = { viewModel.onAction(PlannedSessionEditorAction.CancelDelete) },
            onConfirm = { viewModel.onAction(PlannedSessionEditorAction.ConfirmDelete) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlannedSessionEditorContent(
    state: PlannedSessionEditorState,
    onAction: (PlannedSessionEditorAction) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SIZE_BASE.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(PlannedSessionEditorAction.Back) }) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = "Назад"
                )
            }
            Text(
                text = if (state.plannedSessionId == null) "Запланировать тренировку" else "Плановая тренировка",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        FieldGap()

        DSTextInput(
            modifier = Modifier.fillMaxWidth(),
            text = state.date.dayTitle(LocalDate.now()),
            onValueChanged = {},
            readOnly = true,
            label = { Text("День") }
        )
        if (state.isFromCompetition) {
            Text(
                "Старт из Competra: день, вид спорта и тип берутся из соревнования",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else OutlinedButton(onClick = {
            DatePickerDialog(
                context,
                { _, year, month, day -> onAction(
                    PlannedSessionEditorAction.ChangeDate(LocalDate.of(year, month + 1, day))
                ) },
                state.date.year,
                state.date.monthValue - 1,
                state.date.dayOfMonth
            ).show()
        }) { Text("Изменить день") }
        FieldGap()

        if (!state.isFromCompetition) {
            ExposedDropdownMenuOutlined(
                modifier = Modifier.fillMaxWidth(),
                label = "Вид спорта",
                items = SportType.entries,
                selectedItem = state.sportType,
                onItemSelected = { onAction(PlannedSessionEditorAction.SelectSportType(it)) },
                itemToString = { it.label() }
            )
            FieldGap()
        }

        if (state.sportType == SportType.ORIENTEERING && !state.isFromCompetition) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Тренировка азимута", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = state.isAzimuth,
                    onCheckedChange = { onAction(PlannedSessionEditorAction.SetAzimuth(it)) }
                )
            }
            if (state.isAzimuth) {
                val options = listOf<Long?>(null) + state.courses.map { it.id }
                ExposedDropdownMenuOutlined(
                    modifier = Modifier.fillMaxWidth(),
                    label = "Тренировочная дистанция",
                    items = options,
                    selectedItem = state.trainingCourseId,
                    onItemSelected = { onAction(PlannedSessionEditorAction.SelectCourse(it)) },
                    itemToString = { id -> state.courses.firstOrNull { it.id == id }?.name ?: "Выбрать при старте" }
                )
            }
            FieldGap()
        }

        if (!state.isAzimuth && !state.isFromCompetition) {
            ExposedDropdownMenuOutlined(
                modifier = Modifier.fillMaxWidth(),
                label = "Тип тренировки",
                items = WORKOUT_TYPES,
                selectedItem = state.workoutType,
                onItemSelected = { onAction(PlannedSessionEditorAction.SelectWorkoutType(it)) },
                itemToString = { it.label() }
            )
            FieldGap()
        }

        if (state.workoutType == WorkoutType.RACE) {
            Text("Приоритет старта", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
                RacePriority.entries.forEach { priority ->
                    FilterChip(
                        selected = state.racePriority == priority,
                        onClick = { onAction(PlannedSessionEditorAction.SelectRacePriority(priority)) },
                        label = { Text(priority.label()) }
                    )
                }
            }
            Text(
                state.racePriority.hint(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FieldGap()
        }

        DSTextInput(
            modifier = Modifier.fillMaxWidth(),
            text = state.title,
            onValueChanged = { onAction(PlannedSessionEditorAction.ChangeTitle(it)) },
            label = { Text("Коротко, например «3×10′ Z4»") },
            singleLine = true
        )
        FieldGap()
        DSTextInput(
            modifier = Modifier.fillMaxWidth(),
            text = state.description,
            onValueChanged = { onAction(PlannedSessionEditorAction.ChangeDescription(it)) },
            label = { Text("Задание") }
        )
        FieldGap()

        Text("Цель", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            DSTextInput(
                modifier = Modifier.weight(1f),
                text = state.durationMinutesInput,
                onValueChanged = { onAction(PlannedSessionEditorAction.ChangeDuration(it)) },
                label = { Text("Длительность, мин") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
            if (state.sportType.hasDistance) {
                Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
                DSTextInput(
                    modifier = Modifier.weight(1f),
                    text = state.distanceKmInput,
                    onValueChanged = { onAction(PlannedSessionEditorAction.ChangeDistance(it)) },
                    label = { Text("Дистанция, км") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        }
        FieldGap()

        Text("Интенсивность", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
            listOf(
                IntensityKind.NONE to "Не задана",
                IntensityKind.HEART_RATE_ZONE to "Зона пульса",
                IntensityKind.RPE to "RPE"
            )
                .forEach { (kind, text) ->
                    FilterChip(
                        selected = state.intensityKind == kind,
                        onClick = { onAction(PlannedSessionEditorAction.SelectIntensityKind(kind)) },
                        label = { Text(text) }
                    )
                }
        }
        val range = when (state.intensityKind) {
            IntensityKind.NONE -> null
            IntensityKind.HEART_RATE_ZONE -> TargetIntensity.ZONE_RANGE
            IntensityKind.RPE -> TargetIntensity.RPE_RANGE
        }
        if (range != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                range.forEach { value ->
                    FilterChip(
                        selected = state.intensityValue == value,
                        onClick = { onAction(PlannedSessionEditorAction.SelectIntensityValue(value)) },
                        label = { Text(
                            if (state.intensityKind == IntensityKind.HEART_RATE_ZONE) "Z$value" else "$value"
                        ) }
                    )
                }
            }
            if (state.intensityKind == IntensityKind.RPE) {
                state.intensityValue?.let {
                    Text(
                        "$it — ${rpeLabel(it)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        state.error?.let {
            Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))
        Button(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            enabled = !state.isSaving,
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
            onClick = { onAction(PlannedSessionEditorAction.Save) }
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text("Сохранить", fontWeight = FontWeight.Bold)
            }
        }
        if (state.plannedSessionId != null) {
            Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
            OutlinedButton(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                onClick = { onAction(PlannedSessionEditorAction.AskDelete) }
            ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
        }
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    }
}

package com.competra.diary.presentation.editor

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.competra.designsystem.components.DSTextInput
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.components.DSUnsavedChangesGuard
import com.competra.designsystem.components.ExposedDropdownMenuOutlined
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.editor.WorkoutEditorAction
import com.competra.diary.data.editor.WorkoutEditorState
import com.competra.diary.presentation.common.label
import com.competra.diary.presentation.plan.PlanPromptDialog
import com.competra.diary.presentation.plan.RpePicker
import com.competra.diary.presentation.common.ManualZonesInput
import com.competra.diary.data.editor.totalDurationSeconds
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.SkiStyle
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.utils.DateTimeFormat
import org.koin.androidx.compose.koinViewModel
import java.util.Calendar

@Composable
fun WorkoutEditorScreen(
    workoutId: Long?,
    date: String? = null,
    status: String? = null,
    plannedSessionId: Long? = null,
    viewModel: WorkoutEditorViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(workoutId, date, status, plannedSessionId) {
        viewModel.load(workoutId, date, status, plannedSessionId)
    }
    DSUnsavedChangesGuard(
        hasUnsavedChanges = state.hasUnsavedChanges,
        onSaveAndLeave = { if (!state.isSaving) viewModel.onAction(WorkoutEditorAction.Save) }
    )

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            DSTopBar(title = if (state.workoutId == null) "Новая тренировка" else "Редактирование тренировки")
            WorkoutEditorContent(state, viewModel::onAction)
        }
    }

    if (state.planPrompt.isNotEmpty()) {
        PlanPromptDialog(
            candidates = state.planPrompt,
            onLink = { viewModel.onAction(WorkoutEditorAction.LinkToPlan(it.id)) },
            onDismiss = { viewModel.onAction(WorkoutEditorAction.DismissPlanPrompt) }
        )
    }
}

@Composable
private fun WorkoutEditorContent(state: WorkoutEditorState, onAction: (WorkoutEditorAction) -> Unit) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SIZE_BASE.dp)
    ) {
        state.plannedSessionTitle?.let { title ->
            Text(
                text = "По плану: $title",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
        }

        ExposedDropdownMenuOutlined(
            modifier = Modifier.fillMaxWidth(),
            label = "Вид спорта",
            items = SportType.entries,
            selectedItem = state.sportType,
            onItemSelected = { onAction(WorkoutEditorAction.SelectSportType(it)) },
            itemToString = { it.label() }
        )

        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

        // Статуса «Запланирована» больше нет: план — отдельная плановая тренировка (календарь, «Запланировать»).
        ExposedDropdownMenuOutlined(
            modifier = Modifier.fillMaxWidth(),
            label = "Тип тренировки",
            items = listOf<WorkoutType?>(null) + WorkoutType.entries,
            selectedItem = state.workoutType,
            onItemSelected = { onAction(WorkoutEditorAction.SelectWorkoutType(it)) },
            itemToString = { it?.label() ?: "Не указан" }
        )

        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

        DSTextInput(
            modifier = Modifier.fillMaxWidth(),
            text = DateTimeFormat.transformLongToDisplayDate(state.dateMillis),
            onValueChanged = {},
            readOnly = true,
            label = { Text("Дата") },
            trailingIcon = null
        )

        Row {
            Button(onClick = {
                val calendar = Calendar.getInstance().apply { timeInMillis = state.dateMillis }
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        val picked = Calendar.getInstance().apply { set(year, month, day) }
                        onAction(WorkoutEditorAction.ChangeDate(picked.timeInMillis))
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)
                ).show()
            }) {
                Text("Изменить дату")
            }
        }

        if (state.status == WorkoutStatus.COMPLETED) {
            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

            Text(text = "Длительность", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                DSTextInput(
                    modifier = Modifier.weight(1f),
                    text = state.durationHoursInput,
                    onValueChanged = { onAction(WorkoutEditorAction.ChangeDurationHours(it)) },
                    label = { Text("Часы") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
                DSTextInput(
                    modifier = Modifier.weight(1f),
                    text = state.durationMinutesInput,
                    onValueChanged = { onAction(WorkoutEditorAction.ChangeDurationMinutes(it)) },
                    label = { Text("Минуты") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
                DSTextInput(
                    modifier = Modifier.weight(1f),
                    text = state.durationSecondsInput,
                    onValueChanged = { onAction(WorkoutEditorAction.ChangeDurationSeconds(it)) },
                    label = { Text("Секунды") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }

            if (state.sportType.hasDistance) {
            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

            DSTextInput(
                modifier = Modifier.fillMaxWidth(),
                text = state.distanceKmInput,
                onValueChanged = { onAction(WorkoutEditorAction.ChangeDistance(it)) },
                label = { Text("Дистанция, км") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

            DSTextInput(
                modifier = Modifier.fillMaxWidth(),
                text = state.elevationGainInput,
                onValueChanged = { onAction(WorkoutEditorAction.ChangeElevationGain(it)) },
                label = { Text("Набор высоты, м") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
            }

            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

            SportSpecificFields(state, onAction)

            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
            Text(text = "Как тяжело было? (RPE)", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(4.dp))
            RpePicker(selected = state.rpe, onSelect = { onAction(WorkoutEditorAction.SelectRpe(it)) })

            // Время по зонам вручную — только без пульса: с пульсом зоны считаются по нему (этап 4е).
            if (!state.hasHeartRate) {
                Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
                ManualZonesInput(
                    inputs = state.manualZoneInputs,
                    onChange = { onAction(WorkoutEditorAction.ChangeManualZones(it)) },
                    durationSeconds = state.totalDurationSeconds(),
                    workoutType = state.workoutType,
                    error = state.manualZonesError,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

        DSTextInput(
            modifier = Modifier.fillMaxWidth(),
            text = state.notes,
            onValueChanged = { onAction(WorkoutEditorAction.ChangeNotes(it)) },
            label = { Text("Заметка") }
        )

        Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))

        Button(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = !state.isSaving,
            shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            onClick = { onAction(WorkoutEditorAction.Save) }
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(text = "Сохранить", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
    }
}

@Composable
private fun SportSpecificFields(state: WorkoutEditorState, onAction: (WorkoutEditorAction) -> Unit) {
    when (state.sportType) {
        SportType.RUNNING, SportType.ORIENTEERING -> DSTextInput(
            modifier = Modifier.fillMaxWidth(),
            text = state.cadenceSpmInput,
            onValueChanged = { onAction(WorkoutEditorAction.ChangeCadenceSpm(it)) },
            label = { Text("Каденс, шаг/мин") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )
        SportType.CYCLING -> Column {
            DSTextInput(
                modifier = Modifier.fillMaxWidth(),
                text = state.cadenceRpmInput,
                onValueChanged = { onAction(WorkoutEditorAction.ChangeCadenceRpm(it)) },
                label = { Text("Каденс, об/мин") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
            DSTextInput(
                modifier = Modifier.fillMaxWidth(),
                text = state.powerWattsInput,
                onValueChanged = { onAction(WorkoutEditorAction.ChangePowerWatts(it)) },
                label = { Text("Мощность, Вт") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
        }
        SportType.STRENGTH, SportType.WALKING_HIKING, SportType.OTHER -> Unit
        SportType.SKIING -> Row(modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = state.skiStyle == SkiStyle.CLASSIC,
                onClick = { onAction(WorkoutEditorAction.SelectSkiStyle(SkiStyle.CLASSIC)) },
                label = { Text("Классика") },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
            FilterChip(
                selected = state.skiStyle == SkiStyle.SKATE,
                onClick = { onAction(WorkoutEditorAction.SelectSkiStyle(SkiStyle.SKATE)) },
                label = { Text("Коньковый") },
                modifier = Modifier.weight(1f)
            )
        }
    }
}


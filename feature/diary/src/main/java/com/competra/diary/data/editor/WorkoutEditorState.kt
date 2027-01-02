package com.competra.diary.data.editor

import com.competra.domain.models.diary.SkiStyle
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.PlannedSession
import com.competra.ui.BaseState
import com.competra.diary.presentation.common.EMPTY_MANUAL_ZONE_INPUTS

/**
 * Состояние формы создания/редактирования тренировки.
 *
 * Числовые поля хранятся как сырой пользовательский ввод (String), чтобы не терять
 * промежуточные некорректные значения при вводе — валидация/парсинг происходит при сохранении.
 *
 * @property workoutType Тип тренировки; null — не указан.
 * @property rpe Субъективная тяжесть 1–10; null — не поставлена.
 * @property plannedSessionId Плановая, по которой записана тренировка (локальный id).
 * @property plannedSessionTitle Название этой плановой — «По плану: …» в шапке формы.
 * @property planPrompt Плановые для вопроса «Это тренировка по плану «…»?» после сохранения; пусто — вопроса нет.
 * @property manualZoneInputs Минуты Z1..Z5 блока «Время по зонам» (этап 4е), сырой ввод; пустое поле — 0.
 * @property hasHeartRate У тренировки есть пульс — зоны считаются по нему, блок ручных зон не показывается.
 * @property manualZonesError Ошибка проверки ручных зон («Сумма по зонам больше длительности тренировки»).
 * @property savedForm Загруженные значения [formFields], с ними сравниваются правки; null — ещё не загружены.
 */
data class WorkoutEditorState(
    val workoutId: Long? = null,
    val sportType: SportType = SportType.RUNNING,
    val status: WorkoutStatus = WorkoutStatus.COMPLETED,
    val dateMillis: Long = System.currentTimeMillis(),
    val durationHoursInput: String = "",
    val durationMinutesInput: String = "",
    val durationSecondsInput: String = "",
    val distanceKmInput: String = "",
    val elevationGainInput: String = "",
    val notes: String = "",
    val cadenceSpmInput: String = "",
    val cadenceRpmInput: String = "",
    val powerWattsInput: String = "",
    val skiStyle: SkiStyle = SkiStyle.CLASSIC,
    val workoutType: WorkoutType? = null,
    val rpe: Int? = null,
    val plannedSessionId: Long? = null,
    val plannedSessionTitle: String? = null,
    val planPrompt: List<PlannedSession> = emptyList(),
    val manualZoneInputs: List<String> = EMPTY_MANUAL_ZONE_INPUTS,
    val hasHeartRate: Boolean = false,
    val manualZonesError: String? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val savedForm: List<Any?>? = null
) : BaseState {

    /** Поля, которые правит пользователь: по ним видно, есть ли что терять при выходе. */
    val formFields: List<Any?>
        get() = listOf(
            sportType, dateMillis, workoutType, rpe, skiStyle, notes,
            durationHoursInput, durationMinutesInput, durationSecondsInput,
            distanceKmInput, elevationGainInput,
            cadenceSpmInput, cadenceRpmInput, powerWattsInput, manualZoneInputs
        )

    /** Есть ли правки, которые пропадут при выходе. Вернули прежнее значение — правки нет. */
    val hasUnsavedChanges: Boolean get() = !isSaved && savedForm != null && savedForm != formFields
}

/**
 * Суммирует часы/минуты/секунды в общее число секунд. Незаполненное поле трактуется как 0.
 * Если пользователь вообще не тронул ни одно из трёх полей — возвращает null (длительность
 * не указана), а не 0.
 */
fun WorkoutEditorState.totalDurationSeconds(): Int? {
    if (durationHoursInput.isBlank() && durationMinutesInput.isBlank() && durationSecondsInput.isBlank()) {
        return null
    }
    val hours = durationHoursInput.toIntOrNull() ?: 0
    val minutes = durationMinutesInput.toIntOrNull() ?: 0
    val seconds = durationSecondsInput.toIntOrNull() ?: 0
    return hours * 3600 + minutes * 60 + seconds
}

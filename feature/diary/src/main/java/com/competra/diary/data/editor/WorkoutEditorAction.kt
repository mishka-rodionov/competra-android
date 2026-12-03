package com.competra.diary.data.editor

import com.competra.domain.models.diary.SkiStyle
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.competra.ui.BaseAction

/** Действия на экране создания/редактирования тренировки. */
sealed class WorkoutEditorAction : BaseAction {
    data class SelectSportType(val sportType: SportType) : WorkoutEditorAction()
    data class SelectStatus(val status: WorkoutStatus) : WorkoutEditorAction()
    data class ChangeDate(val dateMillis: Long) : WorkoutEditorAction()
    data class ChangeDurationHours(val value: String) : WorkoutEditorAction()
    data class ChangeDurationMinutes(val value: String) : WorkoutEditorAction()
    data class ChangeDurationSeconds(val value: String) : WorkoutEditorAction()
    data class ChangeDistance(val value: String) : WorkoutEditorAction()
    data class ChangeElevationGain(val value: String) : WorkoutEditorAction()
    data class ChangeNotes(val value: String) : WorkoutEditorAction()
    data class ChangeCadenceSpm(val value: String) : WorkoutEditorAction()
    data class ChangeCadenceRpm(val value: String) : WorkoutEditorAction()
    data class ChangePowerWatts(val value: String) : WorkoutEditorAction()
    data class SelectSkiStyle(val style: SkiStyle) : WorkoutEditorAction()

    /** Тип тренировки; null — «Не указан». */
    data class SelectWorkoutType(val workoutType: WorkoutType?) : WorkoutEditorAction()

    /** RPE 1–10; null — снять оценку. */
    data class SelectRpe(val rpe: Int?) : WorkoutEditorAction()
    /** Минуты Z1..Z5 блока «Время по зонам» — после ввода или заготовки (этап 4е). */
    data class ChangeManualZones(val inputs: List<String>) : WorkoutEditorAction()
    data object Save : WorkoutEditorAction()

    /** Ответ «Да» на вопрос «Это тренировка по плану «…»?» после сохранения — привязать к [plannedSessionId]. */
    data class LinkToPlan(val plannedSessionId: Long) : WorkoutEditorAction()

    /** Ответ «Нет» — закрыть вопрос и выйти из редактора. */
    data object DismissPlanPrompt : WorkoutEditorAction()
}

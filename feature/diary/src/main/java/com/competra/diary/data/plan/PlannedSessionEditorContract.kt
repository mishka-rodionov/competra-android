package com.competra.diary.data.plan

import com.competra.domain.models.diary.RacePriority
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.ui.BaseAction
import com.competra.ui.BaseState
import java.time.LocalDate

/** Как задана целевая интенсивность в форме. */
enum class IntensityKind { NONE, HEART_RATE_ZONE, RPE }

/**
 * Форма плановой тренировки. Числа — сырым вводом (как в редакторе тренировки), разбор при сохранении.
 *
 * @property plannedSessionId Правка существующей; null — новая.
 * @property isAzimuth Тренировка азимута (только для ориентирования).
 * @property trainingCourseId Тренировочная дистанция азимута, выбранная заранее (локальный id); null — выбрать при старте.
 * @property courses Мои тренировочные дистанции — выбор для азимута.
 * @property durationMinutesInput Целевая длительность, минуты.
 * @property distanceKmInput Целевая дистанция, км.
 * @property intensityValue Зона 1–5 или RPE 1–10 — по [intensityKind].
 * @property racePriority Приоритет старта A / B / C (у типа «Старт»).
 * @property isFromCompetition Старт из регистрации на соревнование Competra: день, вид спорта и тип — от соревнования.
 * @property fromCalendar Открыт из «Запланировать на этот день» (аналитика `source`).
 * @property isDeleteDialogVisible Показан диалог удаления.
 * @property error Ошибка проверки формы.
 * @property savedForm Загруженные значения [formFields], с ними сравниваются правки; null — ещё не загружены.
 */
data class PlannedSessionEditorState(
    val plannedSessionId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val sportType: SportType = SportType.RUNNING,
    val workoutType: WorkoutType = WorkoutType.EASY,
    val isAzimuth: Boolean = false,
    val trainingCourseId: Long? = null,
    val courses: List<TrainingCourse> = emptyList(),
    val title: String = "",
    val description: String = "",
    val durationMinutesInput: String = "",
    val distanceKmInput: String = "",
    val intensityKind: IntensityKind = IntensityKind.NONE,
    val intensityValue: Int? = null,
    val racePriority: RacePriority = RacePriority.B,
    val isFromCompetition: Boolean = false,
    val fromCalendar: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleteDialogVisible: Boolean = false,
    val error: String? = null,
    val savedForm: List<Any?>? = null
) : BaseState {

    /** Поля, которые правит пользователь: по ним видно, есть ли что терять при выходе. */
    val formFields: List<Any?>
        get() = listOf(
            date, sportType, workoutType, isAzimuth, trainingCourseId,
            title, description, durationMinutesInput, distanceKmInput,
            intensityKind, intensityValue, racePriority
        )

    /** Есть ли правки, которые пропадут при выходе. Вернули прежнее значение — правки нет. */
    val hasUnsavedChanges: Boolean get() = savedForm != null && savedForm != formFields
}

/** Действия редактора плановой тренировки. */
sealed class PlannedSessionEditorAction : BaseAction {
    data class ChangeDate(val date: LocalDate) : PlannedSessionEditorAction()
    data class SelectSportType(val sportType: SportType) : PlannedSessionEditorAction()
    data class SelectWorkoutType(val workoutType: WorkoutType) : PlannedSessionEditorAction()
    data class SetAzimuth(val enabled: Boolean) : PlannedSessionEditorAction()

    /** Дистанция азимута; null — «Выбрать при старте». */
    data class SelectCourse(val courseId: Long?) : PlannedSessionEditorAction()
    data class ChangeTitle(val value: String) : PlannedSessionEditorAction()
    data class ChangeDescription(val value: String) : PlannedSessionEditorAction()
    data class ChangeDuration(val value: String) : PlannedSessionEditorAction()
    data class ChangeDistance(val value: String) : PlannedSessionEditorAction()
    data class SelectIntensityKind(val kind: IntensityKind) : PlannedSessionEditorAction()
    data class SelectIntensityValue(val value: Int) : PlannedSessionEditorAction()
    data class SelectRacePriority(val priority: RacePriority) : PlannedSessionEditorAction()
    data object Save : PlannedSessionEditorAction()
    data object AskDelete : PlannedSessionEditorAction()
    data object CancelDelete : PlannedSessionEditorAction()
    data object ConfirmDelete : PlannedSessionEditorAction()
}

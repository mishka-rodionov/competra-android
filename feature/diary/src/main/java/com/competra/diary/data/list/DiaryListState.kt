package com.competra.diary.data.list

import com.competra.domain.diary.stats.DiaryListGroups
import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.SportTotals
import com.competra.domain.diary.stats.weekOf
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.livetrack.MyStart
import com.competra.ui.BaseState
import java.time.LocalDate

/**
 * Состояние «Дневника»: список по неделям и месячный календарь.
 *
 * @property workouts Все тренировки (запланированные и выполненные) из лёгкого запроса — без трека и пульса.
 * @property groups Список, разбитый по неделям, и группа «Запланировано».
 * @property workoutsByDay Тренировки по дням для месячной сетки.
 * @property startsByDay Соревнования из «Моих стартов» по дням (флажок в ячейке).
 * @property viewMode «Список» или «Календарь» — выбор запоминается ([DiaryViewPreferences]).
 * @property today Сегодня по часам устройства.
 * @property selectedDate Выбранный в календаре день.
 * @property selectedWeekTotals Итог недели выбранного дня.
 * @property isLoading Флаг только самой первой загрузки (спиннер на весь экран). Последующие
 *   фоновые перезагрузки (после сохранения/удаления/возврата на экран) его не трогают — список
 *   обновляется без промежуточного исчезновения контента.
 * @property deletingWorkout Тренировка, для которой показан диалог подтверждения удаления.
 * @property inProgressWorkout Незавершённая live-тренировка, если есть (исключена из [workouts]).
 * @property isTrackingAlive true — сервис трекинга ещё жив (можно подключиться), false — сервис
 *   мёртв (например, приложение перезапустили) и [inProgressWorkout] можно только завершить вручную.
 */
data class DiaryListState(
    val workouts: List<Workout> = emptyList(),
    val groups: DiaryListGroups = DiaryListGroups(emptyList(), emptyList(), emptyList()),
    val workoutsByDay: Map<LocalDate, List<Workout>> = emptyMap(),
    val startsByDay: Map<LocalDate, List<MyStart>> = emptyMap(),
    val viewMode: DiaryViewMode = DiaryViewMode.LIST,
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = today,
    val selectedWeekTotals: SportTotals = SportTotals.EMPTY,
    val isLoading: Boolean = true,
    val deletingWorkout: Workout? = null,
    val inProgressWorkout: Workout? = null,
    val isTrackingAlive: Boolean = false
) : BaseState {

    /** Неделя выбранного дня. */
    val selectedWeek: LocalDateRange get() = weekOf(selectedDate)
}

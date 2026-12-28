package com.competra.diary.data.list

import com.competra.domain.diary.zones.ZoneTargetComparison
import com.competra.diary.presentation.plan.ManualZonesPromptInfo
import com.competra.domain.models.diary.PlanTemplate
import com.competra.domain.diary.plan.WeekCopyMode
import com.competra.domain.diary.form.FormDay
import com.competra.domain.models.diary.RaceResult
import com.competra.domain.diary.stats.DiaryListGroups
import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.SportTotals
import com.competra.domain.diary.stats.weekOf
import com.competra.domain.diary.load.LoadSummary
import com.competra.domain.diary.plan.PlanProgress
import com.competra.domain.models.diary.PlannedSession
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
 * @property plannedSessions Плановые тренировки (не удалённые).
 * @property plannedByDay Плановые по дням для месячной сетки и дня под ней.
 * @property linkedWorkouts Плановая → выполненная по ней тренировка (статус «Выполнена», факт рядом с планом).
 * @property upcomingPlanned Плановые на сегодня и позже, ещё не выполненные — группа «Запланировано».
 * @property weekPlans План и факт, нагрузка недели — по понедельнику недели (заголовки списка).
 * @property selectedWeekPlan То же для недели выбранного в календаре дня.
 * @property selectedWeekZones Распределение по зонам недели выбранного дня против цели блока (этап 4е); `null` — неделя
 *   вне блока, у блока нет цели или тренировок нет.
 * @property raceResults Результаты пользователя на соревнованиях Competra по id соревнования — строка результата
 *   на карточке плановой «Старт», пока тренировка-старт не пришла синком.
 * @property formToday Форма на сегодня (CTL / ATL / TSB, этап 3б) — карточка «Форма 412 · свежесть −12 %».
 * @property skipping Плановая, для которой открыт диалог «Пропущу…» (этап 3г).
 * @property weekDialog Действия с неделей плана: меню, копирование, шаблоны (этап 3д).
 * @property templates Шаблоны недели.
 * @property afterWorkout Шторка RPE или вопрос о плане после только что сохранённой live-тренировки.
 * @property deviceQueue Новые тренировки с часов без RPE, о которых ещё спросим в шторке (`watch-sync.md`, раздел 4).
 * @property showDeviceHint Подсказка «Тренировки с часов можно получать автоматически».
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
    val isTrackingAlive: Boolean = false,
    val plannedSessions: List<PlannedSession> = emptyList(),
    val plannedByDay: Map<LocalDate, List<PlannedSession>> = emptyMap(),
    val linkedWorkouts: Map<Long, Workout> = emptyMap(),
    val upcomingPlanned: List<PlannedSession> = emptyList(),
    val weekPlans: Map<LocalDate, WeekPlanSummary> = emptyMap(),
    val selectedWeekPlan: WeekPlanSummary = WeekPlanSummary.EMPTY,
    val selectedWeekZones: ZoneTargetComparison? = null,
    val raceResults: Map<String, RaceResult> = emptyMap(),
    val formToday: FormDay? = null,
    val skipping: PlannedSession? = null,
    val weekDialog: WeekDialog? = null,
    val templates: List<PlanTemplate> = emptyList(),
    val afterWorkout: AfterWorkoutPrompt? = null,
    val deviceQueue: List<Long> = emptyList(),
    val showDeviceHint: Boolean = false
) : BaseState {

    /** Неделя выбранного дня. */
    val selectedWeek: LocalDateRange get() = weekOf(selectedDate)
}

/**
 * План и факт и нагрузка недели: «План 6 ч · сделано 4 ч 40 мин (78 %) · 4 из 5» и «Нагрузка 988 · +12 % к
 * прошлой · по 3 из 4 тренировок».
 *
 * @property loadChange Разница sRPE с прошлой неделей, %; null — у прошлой недели нагрузки нет.
 */
data class WeekPlanSummary(val progress: PlanProgress, val load: LoadSummary, val loadChange: Int?) {
    companion object {
        val EMPTY = WeekPlanSummary(PlanProgress(0, 0, 0, 0, null), LoadSummary(0, 0, 0), null)
    }
}

/** Что показать после только что сохранённой live-тренировки. */
sealed interface AfterWorkoutPrompt {
    val workoutId: Long

    /**
     * Шторка «Как тяжело было?». [raceTitle] — у тренировки-старта, пришедшей с сервера: «Как тяжело было на
     * старте «…»?». [device] — новая тренировка с часов из шторки «2 новые тренировки с часов». [zones] — у тренировки без
     * пульса: блок «Время по зонам» (этап 4е); `null` — пульс есть (или ещё не проверено).
     */
    data class Rpe(
        override val workoutId: Long,
        val raceTitle: String? = null,
        val device: DevicePromptInfo? = null,
        val zones: ManualZonesPromptInfo? = null
    ) : AfterWorkoutPrompt

    /** Вопрос «Это тренировка по плану «…»?» — одна или несколько плановых. */
    data class Plan(override val workoutId: Long, val candidates: List<PlannedSession>) : AfterWorkoutPrompt
}

/** Диалоги недели плана (этап 3д); [monday] — понедельник недели. */
sealed interface WeekDialog {
    val monday: LocalDate

    /** «Копировать неделю…», «Сохранить неделю как шаблон», «Заполнить из шаблона». */
    data class Menu(override val monday: LocalDate) : WeekDialog

    /** Копирование на неделю [target] — по умолчанию следующую. */
    data class Copy(
        override val monday: LocalDate,
        val target: LocalDate,
        val mode: WeekCopyMode = WeekCopyMode.REPLACE
    ) : WeekDialog

    /** Название нового шаблона. */
    data class SaveTemplate(override val monday: LocalDate, val title: String) : WeekDialog

    /** Выбор шаблона для недели. */
    data class FillTemplate(override val monday: LocalDate, val mode: WeekCopyMode = WeekCopyMode.APPEND) : WeekDialog
}

/**
 * Тренировка с часов в шторке новых тренировок: «Новая тренировка с часов (1 из 2)» и что это за тренировка.
 *
 * @property index Номер с 1.
 * @property total Сколько новых в этой порции.
 * @property summary «Бег · Polar · 28 нояб., 08:54 · 59 мин».
 */
data class DevicePromptInfo(val index: Int, val total: Int, val summary: String)

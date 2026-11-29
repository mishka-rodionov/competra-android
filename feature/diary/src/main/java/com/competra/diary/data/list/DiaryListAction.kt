package com.competra.diary.data.list

import com.competra.domain.models.diary.Workout
import com.competra.ui.BaseAction
import java.time.LocalDate
import java.time.YearMonth

/** Действия на экране «Дневник» (список и календарь). */
sealed class DiaryListAction : BaseAction {

    /** Открыть «Мой пульсометр». */
    data object OpenSensors : DiaryListAction()

    /** Открыть «Статистику». */
    data object OpenStats : DiaryListAction()

    /** Открыть форму создания новой тренировки. */
    data object OpenCreateWorkout : DiaryListAction()

    /** Открыть карточку тренировки. */
    data class OpenWorkoutDetails(val workoutId: Long) : DiaryListAction()

    /** Показать диалог подтверждения удаления. */
    data class ShowDeleteDialog(val workout: Workout) : DiaryListAction()

    /** Скрыть диалог подтверждения удаления. */
    data object HideDeleteDialog : DiaryListAction()

    /** Удалить тренировку (soft-delete, выгрузится на сервер фоновым синком). */
    data class DeleteWorkout(val workout: Workout) : DiaryListAction()

    /** «Начать тренировку» — экран выбора тренировки (вид спорта и тип). */
    data object OpenWorkoutTypePicker : DiaryListAction()

    /** Подключиться к уже идущей live-тренировке (сервис жив). */
    data object OpenInProgressWorkout : DiaryListAction()

    /** Завершить осиротевшую live-тренировку вручную (сервис мёртв, данные — из чек-пойнта). */
    data object FinalizeInProgressWorkout : DiaryListAction()

    /** Переключатель «Список | Календарь». */
    data class SetViewMode(val mode: DiaryViewMode) : DiaryListAction()

    /** Нажат день в календаре. */
    data class SelectDate(val date: LocalDate) : DiaryListAction()

    /**
     * Календарь перелистнут на [month]. Если выбранный день не в этом месяце — выбирается сегодня
     * (для текущего месяца) или первое число.
     */
    data class ShowMonth(val month: YearMonth) : DiaryListAction()

    /** «Запланировать на этот день» / «Добавить тренировку за этот день» — редактор с датой выбранного дня. */
    data object AddOnSelectedDay : DiaryListAction()

    /** Открыть соревнование из «Моих стартов». */
    data class OpenStart(val competitionId: String) : DiaryListAction()
}

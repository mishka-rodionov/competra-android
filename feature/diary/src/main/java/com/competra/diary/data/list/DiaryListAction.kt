package com.competra.diary.data.list

import com.competra.domain.models.diary.SkipReason
import com.competra.diary.presentation.plan.PlanCardAction
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.Workout
import com.competra.ui.BaseAction
import java.time.LocalDate
import java.time.YearMonth

/** Действия на экране «Дневник» (список и календарь). */
sealed class DiaryListAction : BaseAction {

    /** Открыть «Мой пульсометр». */
    data object OpenSensors : DiaryListAction()

    /** «Часы и сервисы» (`watch-sync.md`, раздел 4). */
    data object OpenDeviceConnections : DiaryListAction()

    /** «Позже» в шторке новых тренировок с часов — до следующих новых не появится. */
    data object PostponeDeviceWorkouts : DiaryListAction()

    /** Скрыть подсказку «Тренировки с часов можно получать автоматически». */
    data object DismissDeviceHint : DiaryListAction()

    /** Открыть «Статистику». */
    data object OpenStats : DiaryListAction()

    /** Открыть «Сезон» — годовой график и блоки. */
    data object OpenSeason : DiaryListAction()

    /** Открыть «Форму» (карточка формы на главной). */
    data object OpenForm : DiaryListAction()

    /** Открыть форму создания новой тренировки. */
    data object OpenCreateWorkout : DiaryListAction()

    /** «Добавить вручную» → «Импорт из файла» (FIT / GPX / TCX). */
    data object OpenImport : DiaryListAction()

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

    /**
     * «Запланировать на этот день» (сегодня и позже — редактор плановой) / «Добавить тренировку за этот день»
     * (прошедший день — редактор выполненной).
     */
    data object AddOnSelectedDay : DiaryListAction()

    /** «Запланировать тренировку» в списке — редактор плановой на сегодня. */
    data object AddPlanned : DiaryListAction()

    /** Открыть плановую (редактор). */
    data class OpenPlannedSession(val session: PlannedSession) : DiaryListAction()

    /** Кнопка на карточке плановой: «Начать» или «Записать». */
    data class PlannedSessionButton(val session: PlannedSession, val action: PlanCardAction) : DiaryListAction()

    /** Шторка после тренировки: поставлен RPE; [manualZoneSeconds] — время по зонам, если введено (этап 4е). */
    data class SetAfterWorkoutRpe(val rpe: Int, val manualZoneSeconds: List<Int>? = null) : DiaryListAction()

    /** Шторка после тренировки: «Пропустить» (или «Сохранить без оценки» — с [manualZoneSeconds]). */
    data class SkipAfterWorkoutRpe(val manualZoneSeconds: List<Int>? = null) : DiaryListAction()

    /** Вопрос о плане после тренировки: «Да» / выбор из списка. */
    data class LinkAfterWorkout(val session: PlannedSession) : DiaryListAction()

    /** Вопрос о плане после тренировки: «Нет». */
    data object DismissAfterWorkoutPlan : DiaryListAction()

    /** «Пропущу…»: причина и заметка. */
    data class ConfirmSkip(val reason: SkipReason, val note: String?) : DiaryListAction()

    /** Закрыть диалог «Пропущу…». */
    data object CancelSkip : DiaryListAction()

    /** Открыть или сменить диалог недели плана (этап 3д); null — закрыть. */
    data class ShowWeekDialog(val dialog: WeekDialog?) : DiaryListAction()

    /** Скопировать неделю по открытому диалогу. */
    data object ConfirmCopyWeek : DiaryListAction()

    /** Сохранить неделю как шаблон по открытому диалогу. */
    data object ConfirmSaveTemplate : DiaryListAction()

    /** Заполнить неделю из шаблона [templateId]. */
    data class ConfirmFillTemplate(val templateId: Long) : DiaryListAction()

    /** Открыть соревнование из «Моих стартов». */
    data class OpenStart(val competitionId: String) : DiaryListAction()
}

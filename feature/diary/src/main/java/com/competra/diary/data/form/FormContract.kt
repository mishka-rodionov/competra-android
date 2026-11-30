package com.competra.diary.data.form

import com.competra.domain.diary.form.FormDay
import com.competra.domain.models.diary.PlannedSession
import com.competra.ui.BaseAction
import com.competra.ui.BaseState
import java.time.LocalDate

/** Отрезок графика «Формы»: 90 дней или текущий сезон (по умолчанию — с 1 ноября). */
enum class FormRange { DAYS_90, SEASON }

/**
 * Прогноз свежести к старту по плану (раздел 4.5 спеки).
 *
 * @property race Плановая «Старт», к которой считается прогноз.
 * @property day Прогноз на утро дня старта.
 * @property needsTaper Прогноз ниже зоны «Свежесть» — подсказка снизить объём последних 10 дней.
 */
data class RaceForecast(val race: PlannedSession, val day: FormDay, val needsTaper: Boolean)

/**
 * Состояние экрана «Форма».
 *
 * @property series Ряд за выбранный отрезок.
 * @property forecast Прогноз от завтра до ближайшего старта (A, иначе любого) — пунктиром.
 * @property today Форма на сегодня.
 * @property races Дни стартов из плана — флажки.
 * @property workoutsCount Тренировок в расчёте.
 * @property workoutsWithRpe Из них с оценкой спортсмена.
 * @property isSettling Меньше 42 дней истории — «Форма уточняется».
 * @property selected Выбранный на графике день.
 */
data class FormState(
    val isLoading: Boolean = true,
    val range: FormRange = FormRange.DAYS_90,
    val series: List<FormDay> = emptyList(),
    val forecast: List<FormDay> = emptyList(),
    val today: FormDay? = null,
    val raceForecast: RaceForecast? = null,
    val races: List<PlannedSession> = emptyList(),
    val workoutsCount: Int = 0,
    val workoutsWithRpe: Int = 0,
    val isSettling: Boolean = true,
    val selected: FormDay? = null,
    val todayDate: LocalDate = LocalDate.now()
) : BaseState

/** Действия экрана «Форма». */
sealed class FormAction : BaseAction {
    data object Back : FormAction()
    data class SelectRange(val range: FormRange) : FormAction()
    data class SelectDay(val day: FormDay?) : FormAction()
}

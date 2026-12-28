package com.competra.diary.presentation.common

import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.SportTotals
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToLong

/** Короткие названия месяцев в родительном падеже: «30 нояб – 6 дек». Те же — в вебе (`diaryFormat.ts`). */
private val SHORT_MONTHS = listOf("янв", "февр", "мар", "апр", "мая", "июн", "июл", "авг", "сент", "окт", "нояб", "дек")

/** Месяцы в именительном падеже — заголовок календаря «Декабрь 2026». */
private val MONTH_NAMES = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)

/** Месяцы в родительном падеже — «1 декабря». */
private val MONTH_GENITIVE = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря"
)

private val WEEKDAYS = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")

/** Подписи колонок месячной сетки. */
val WEEKDAY_SHORT = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

/** «Декабрь 2026». */
fun YearMonth.title(): String = "${MONTH_NAMES[monthValue - 1]} $year"

/** «Вторник, 1 декабря» (год — если не текущий). */
fun LocalDate.dayTitle(today: LocalDate): String = buildString {
    append(WEEKDAYS[dayOfWeek.value - 1])
    append(", ")
    append(dayOfMonth).append(' ').append(MONTH_GENITIVE[monthValue - 1])
    if (year != today.year) append(' ').append(year)
}

/** Короткий отрезок дат: «1–7 дек», «30 нояб – 6 дек», с годом — если он не [currentYear]. */
fun LocalDateRange.shortTitle(currentYear: Int): String {
    val withYear = start.year != currentYear || endInclusive.year != currentYear
    fun day(
        d: LocalDate,
        year: Boolean
    ) = "${d.dayOfMonth} ${SHORT_MONTHS[d.monthValue - 1]}" + if (year) " ${d.year}" else ""
    return when {
        start == endInclusive -> day(start, withYear)
        start.year == endInclusive.year && start.month == endInclusive.month ->
            "${start.dayOfMonth}–${day(endInclusive, withYear)}"
        start.year == endInclusive.year -> "${day(start, false)} – ${day(endInclusive, withYear)}"
        else -> "${day(start, true)} – ${day(endInclusive, true)}"
    }
}

/** «1 тренировка», «3 тренировки», «5 тренировок». */
fun workoutsCountText(count: Int): String {
    val mod10 = count % 10
    val mod100 = count % 100
    val word = when {
        mod10 == 1 && mod100 != 11 -> "тренировка"
        mod10 in 2..4 && mod100 !in 12..14 -> "тренировки"
        else -> "тренировок"
    }
    return "$count $word"
}

/** Суммарное время без секунд: «5 ч 20 мин», «45 мин», «0 мин». */
fun formatTotalDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return when {
        hours > 0 && minutes > 0 -> "$hours ч $minutes мин"
        hours > 0 -> "$hours ч"
        else -> "$minutes мин"
    }
}

/** Дистанция в км с одним знаком и запятой: «42,3 км». */
fun formatDistanceKm(meters: Long): String {
    val tenths = (meters / 100.0).roundToLong()
    return String.format(Locale.ROOT, "%d,%d км", tenths / 10, tenths % 10)
}

/** Итог недели или дня: «4 тренировки · 5 ч 20 мин · 42,3 км»; пустые части опускаются. */
fun SportTotals.summaryText(): String {
    if (workoutsCount == 0) return "Нет выполненных тренировок"
    return buildList {
        add(workoutsCountText(workoutsCount))
        if (durationSeconds > 0) add(formatTotalDuration(durationSeconds))
        if (distanceMeters > 0) add(formatDistanceKm(distanceMeters))
    }.joinToString(" · ")
}

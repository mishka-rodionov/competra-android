package com.competra.domain.diary.stats

import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Отрезок календарных дат включительно: неделя, месяц, год или корзина графика.
 *
 * Расчёт календаря и статистики продублирован в вебе (`competra-web-ts/src/lib/diaryStats.ts`),
 * общие тестовые примеры — `domain/src/test/resources/diary/stats-fixtures.json`.
 *
 * @property start Первый день.
 * @property endInclusive Последний день (входит в отрезок).
 */
data class LocalDateRange(val start: LocalDate, val endInclusive: LocalDate) {

    init {
        require(!endInclusive.isBefore(start)) { "endInclusive $endInclusive is before start $start" }
    }

    /** День входит в отрезок. */
    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(endInclusive)

    /** Число дней в отрезке. */
    val dayCount: Int get() = ChronoUnit.DAYS.between(start, endInclusive).toInt() + 1

    /** Все дни отрезка по порядку. */
    val days: List<LocalDate> get() = (0 until dayCount).map { start.plusDays(it.toLong()) }

    /** Общая часть с [other]; `null` — отрезки не пересекаются. */
    fun intersect(other: LocalDateRange): LocalDateRange? {
        val from = maxOf(start, other.start)
        val to = minOf(endInclusive, other.endInclusive)
        return if (to.isBefore(from)) null else LocalDateRange(from, to)
    }

    /** Начало первого дня в поясе [zone], Unix ms. */
    fun startMillis(zone: ZoneId): Long = start.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Начало дня после последнего в поясе [zone], Unix ms (граница не входит в отрезок). */
    fun endMillisExclusive(zone: ZoneId): Long = endInclusive.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
}

/** Неделя дня [date]: понедельник–воскресенье (ISO 8601, российский стандарт). */
fun weekOf(date: LocalDate): LocalDateRange {
    val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return LocalDateRange(monday, monday.plusDays(6))
}

/** Календарный месяц дня [date]. */
fun monthOf(date: LocalDate): LocalDateRange =
    LocalDateRange(date.withDayOfMonth(1), date.with(TemporalAdjusters.lastDayOfMonth()))

/** Календарный год дня [date]: итоги года режутся точно по 1 января. */
fun yearOf(date: LocalDate): LocalDateRange =
    LocalDateRange(date.withDayOfYear(1), date.with(TemporalAdjusters.lastDayOfYear()))

/**
 * Недели месячной сетки календаря: с недели первого дня месяца по неделю последнего (4–6 строк).
 * Дни соседних месяцев входят в крайние недели целиком.
 */
fun monthGrid(month: YearMonth): List<LocalDateRange> {
    val first = weekOf(month.atDay(1)).start
    val last = weekOf(month.atEndOfMonth()).start
    val weeks = ChronoUnit.WEEKS.between(first, last).toInt() + 1
    return (0 until weeks).map { weekOf(first.plusWeeks(it.toLong())) }
}

/** Длина периода статистики. */
enum class DiaryPeriodType { WEEK, MONTH, YEAR }

/**
 * Период статистики: неделя, месяц или год.
 *
 * @property type Длина периода.
 * @property range Дни периода.
 */
data class DiaryPeriod(val type: DiaryPeriodType, val range: LocalDateRange) {

    /** Период той же длины на [steps] вперёд (отрицательное — назад). */
    fun shift(steps: Int): DiaryPeriod {
        val n = steps.toLong()
        val anchor = when (type) {
            DiaryPeriodType.WEEK -> range.start.plusWeeks(n)
            DiaryPeriodType.MONTH -> range.start.plusMonths(n)
            DiaryPeriodType.YEAR -> range.start.plusYears(n)
        }
        return of(type, anchor)
    }

    /** Предыдущий период той же длины — для сравнения «+12 %». */
    fun previous(): DiaryPeriod = shift(-1)

    /** Следующий период той же длины. */
    fun next(): DiaryPeriod = shift(1)

    companion object {
        /** Период длины [type], в который входит [date]. */
        fun of(type: DiaryPeriodType, date: LocalDate): DiaryPeriod = DiaryPeriod(
            type,
            when (type) {
                DiaryPeriodType.WEEK -> weekOf(date)
                DiaryPeriodType.MONTH -> monthOf(date)
                DiaryPeriodType.YEAR -> yearOf(date)
            }
        )
    }
}

/**
 * Календарный день тренировки в поясе [zone] (поясе устройства): у выполненной — по `startedAt`,
 * у запланированной — по `scheduledDate`. `null` — у тренировки нет ни одной даты.
 */
fun Workout.localDate(zone: ZoneId): LocalDate? {
    val millis = if (status == WorkoutStatus.PLANNED) scheduledDate ?: startedAt else startedAt ?: scheduledDate
    return millis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
}

/** Тренировка идёт в итоги и статистику: выполнена, не удалена и у неё есть время начала. */
fun Workout.isCountedInStats(): Boolean = status == WorkoutStatus.COMPLETED && !isDeleted && startedAt != null

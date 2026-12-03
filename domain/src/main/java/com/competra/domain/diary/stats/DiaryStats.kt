package com.competra.domain.diary.stats

import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.zones.zoneTimeTotals
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Суммы по выполненным тренировкам. Незаполненные поля (нет дистанции, нет длительности) считаются нулём:
 * среднего этап 1 не показывает, поэтому пустые поля его не портят.
 *
 * @property workoutsCount Число тренировок.
 * @property durationSeconds Суммарная длительность, с.
 * @property distanceMeters Суммарная дистанция, м.
 * @property elevationGainMeters Суммарный набор высоты, м.
 */
data class SportTotals(
    val workoutsCount: Int = 0,
    val durationSeconds: Long = 0,
    val distanceMeters: Long = 0,
    val elevationGainMeters: Long = 0
) {
    /** Сумма двух итогов. */
    operator fun plus(other: SportTotals): SportTotals = SportTotals(
        workoutsCount = workoutsCount + other.workoutsCount,
        durationSeconds = durationSeconds + other.durationSeconds,
        distanceMeters = distanceMeters + other.distanceMeters,
        elevationGainMeters = elevationGainMeters + other.elevationGainMeters
    )

    /** В итоге нет ни одной тренировки. */
    val isEmpty: Boolean get() = workoutsCount == 0

    companion object {
        /** Пустой итог. */
        val EMPTY = SportTotals()
    }
}

/** Вклад одной тренировки в итоги (без проверки, идёт ли она в статистику). */
fun Workout.totals(): SportTotals = SportTotals(
    workoutsCount = 1,
    durationSeconds = durationSeconds?.toLong() ?: 0L,
    distanceMeters = distanceMeters?.toLong() ?: 0L,
    elevationGainMeters = elevationGainMeters?.toLong() ?: 0L
)

/** Итог тренировок, которые идут в статистику ([isCountedInStats]); остальные пропускаются. */
fun totalsOf(workouts: Iterable<Workout>): SportTotals =
    workouts.filter { it.isCountedInStats() }.fold(SportTotals.EMPTY) { acc, w -> acc + w.totals() }

/** Итоги по видам спорта в порядке [SportType]; виды без тренировок не входят. */
fun totalsBySport(workouts: Iterable<Workout>): Map<SportType, SportTotals> {
    val grouped = workouts.filter { it.isCountedInStats() }.groupBy { it.sportType }
    return SportType.entries.mapNotNull { sport -> grouped[sport]?.let { sport to totalsOf(it) } }.toMap()
}

/**
 * Итог за период по выполненным тренировкам.
 *
 * @property workoutsCount Число тренировок.
 * @property durationSeconds Суммарная длительность, с.
 * @property distanceMeters Суммарная дистанция, м.
 * @property elevationGainMeters Суммарный набор высоты, м.
 * @property bySport Итоги по видам спорта (в порядке [SportType], только виды с тренировками).
 * @property timeInZonesSec Время в зонах за период, с: индекс 0 — ниже первой зоны, 1..5 — зоны; по пульсу и
 *   вручную (этап 4е). `null` — зон нет в профиле и ручных зон в периоде нет.
 * @property workoutsWithHeartRate Сколько тренировок периода с пульсом — подпись покрытия
 *   «по 7 из 9 тренировок: 5 по пульсу, 2 вручную».
 * @property workoutsWithManualZones Сколько тренировок периода с ручными зонами (и без пульса — пульс главнее).
 */
data class DiaryPeriodSummary(
    val workoutsCount: Int,
    val durationSeconds: Long,
    val distanceMeters: Long,
    val elevationGainMeters: Long,
    val bySport: Map<SportType, SportTotals>,
    val timeInZonesSec: List<Long>?,
    val workoutsWithHeartRate: Int,
    val workoutsWithManualZones: Int = 0
) {
    /** Те же суммы одним итогом. */
    val totals: SportTotals get() = SportTotals(workoutsCount, durationSeconds, distanceMeters, elevationGainMeters)
}

/**
 * Итог по тренировкам [workouts] (обычно уже отобранным по периоду — [workoutsIn]). В расчёт идут только
 * выполненные, не удалённые, со `startedAt`. Время в зонах — по **текущим** зонам [zones] из `hrEncoded`
 * каждой тренировки (агрегаты не хранятся: зоны в профиле могут поменяться) плюс ручные зоны тренировок без
 * пульса (этап 4е, [zoneTimeTotals]). Тренировки без пульса и ручных зон в объём входят, в распределение по
 * зонам — нет.
 */
fun summarize(workouts: List<Workout>, zones: HeartRateZones?): DiaryPeriodSummary {
    val counted = workouts.filter { it.isCountedInStats() }
    val totals = totalsOf(counted)
    val withHeartRate = counted.count { w -> HeartRateCodec.decode(w.startedAt!!, w.hrEncoded).isNotEmpty() }
    val zoneTime = zoneTimeTotals(counted, zones)
    val timeInZones = zoneTime.secondsByZone.takeIf { zones != null || zoneTime.manual > 0 }
    return DiaryPeriodSummary(
        workoutsCount = totals.workoutsCount,
        durationSeconds = totals.durationSeconds,
        distanceMeters = totals.distanceMeters,
        elevationGainMeters = totals.elevationGainMeters,
        bySport = totalsBySport(counted),
        timeInZonesSec = timeInZones,
        workoutsWithHeartRate = withHeartRate,
        workoutsWithManualZones = zoneTime.manual
    )
}

/** Тренировки, чей день ([localDate] в поясе [zone]) попадает в [range]. */
fun workoutsIn(workouts: Iterable<Workout>, range: LocalDateRange, zone: ZoneId): List<Workout> =
    workouts.filter { w -> w.localDate(zone)?.let { it in range } == true }

/**
 * Корзина графика объёма: день (для недели) или неделя (для месяца и года).
 *
 * @property range Дни корзины.
 * @property bySport Итоги по видам спорта — столбик разбит по цветам видов.
 */
data class VolumeBucket(val range: LocalDateRange, val bySport: Map<SportType, SportTotals>) {
    /** Итог корзины по всем видам спорта. */
    val total: SportTotals get() = bySport.values.fold(SportTotals.EMPTY) { acc, t -> acc + t }
}

/**
 * Корзины объёма для графика: дни недели, недели месяца или недели года.
 *
 * - **Неделя** — семь дней.
 * - **Месяц** — недели, задевающие месяц, обрезанные по его дням: сумма столбиков равна итогу месяца.
 * - **Год** — недели, чей понедельник в этом году, целиком: неделя на границе года относится к году
 *   своего понедельника (итоги года при этом режутся точно по 1 января, см. [yearOf]).
 */
fun volumeBuckets(workouts: List<Workout>, period: DiaryPeriod, zone: ZoneId): List<VolumeBucket> {
    val ranges = bucketRanges(period)
    val byDay = workouts.filter { it.isCountedInStats() }.groupBy { it.localDate(zone)!! }
    return ranges.map { range ->
        VolumeBucket(range, totalsBySport(range.days.flatMap { byDay[it].orEmpty() }))
    }
}

/**
 * Дни корзин графика периода: дни недели, недели месяца (обрезанные по месяцу) или недели года (по году
 * понедельника, целиком) — общие для объёма ([volumeBuckets]) и нагрузки (`loadBuckets`).
 */
fun bucketRanges(period: DiaryPeriod): List<LocalDateRange> = when (period.type) {
    DiaryPeriodType.WEEK -> period.range.days.map { LocalDateRange(it, it) }
    DiaryPeriodType.MONTH -> monthGrid(YearMonth.from(period.range.start))
        .mapNotNull { it.intersect(period.range) }
    DiaryPeriodType.YEAR -> {
        val firstMonday = period.range.start.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
        generateSequence(firstMonday) { it.plusWeeks(1) }
            .takeWhile { !it.isAfter(period.range.endInclusive) }
            .map { weekOf(it) }
            .toList()
    }
}

/**
 * Накопительный объём с начала года по дням.
 *
 * @property durationSeconds Длительность с 1 января по день `i` включительно (индекс — день года − 1).
 * @property distanceMeters Дистанция с 1 января по день `i` включительно.
 */
data class CumulativeVolume(val durationSeconds: List<Long>, val distanceMeters: List<Long>)

/** Накопительный объём года [year] — линия «с начала года» на графике года. */
fun cumulativeVolume(workouts: List<Workout>, year: Int, zone: ZoneId): CumulativeVolume {
    val range = yearOf(LocalDate.of(year, 1, 1))
    val days = range.dayCount
    val duration = LongArray(days)
    val distance = LongArray(days)
    workoutsIn(workouts, range, zone).filter { it.isCountedInStats() }.forEach { w ->
        val index = w.localDate(zone)!!.dayOfYear - 1
        duration[index] += w.durationSeconds?.toLong() ?: 0L
        distance[index] += w.distanceMeters?.toLong() ?: 0L
    }
    for (i in 1 until days) {
        duration[i] += duration[i - 1]
        distance[i] += distance[i - 1]
    }
    return CumulativeVolume(duration.toList(), distance.toList())
}

/**
 * Разница с прошлым периодом в процентах, округление половины вверх (`floor(x + 0.5)`, как `Math.round`
 * в вебе). `null` — у прошлого периода нет данных, разницу не показываем.
 */
fun percentChange(current: Long, previous: Long): Int? {
    if (previous <= 0L) return null
    return Math.round((current - previous) * 100.0 / previous).toInt()
}

/**
 * Неделя списка «по неделям».
 *
 * @property range Понедельник–воскресенье.
 * @property workouts Тренировки недели, новые сверху.
 * @property totals Итог недели по выполненным.
 */
data class DiaryWeekGroup(val range: LocalDateRange, val workouts: List<Workout>, val totals: SportTotals)

/**
 * Список дневника, разбитый по неделям.
 *
 * @property upcoming Запланированные на сегодня и позже — отдельной группой «Запланировано» сверху,
 *   ближайшие первыми.
 * @property weeks Недели с тренировками, новые сверху.
 * @property undated Тренировки без даты (на всякий случай — редактор дату всегда ставит).
 */
data class DiaryListGroups(
    val upcoming: List<Workout>,
    val weeks: List<DiaryWeekGroup>,
    val undated: List<Workout>
)

/** Раскладывает тренировки (кроме идущей live-тренировки) по группам списка. */
fun groupByWeeks(workouts: List<Workout>, today: LocalDate, zone: ZoneId): DiaryListGroups {
    val visible = workouts.filter { !it.isDeleted && it.status != WorkoutStatus.IN_PROGRESS }
    val (dated, undated) = visible.partition { it.localDate(zone) != null }
    val (upcoming, past) = dated.partition { it.status == WorkoutStatus.PLANNED && !it.localDate(zone)!!.isBefore(today) }
    val weeks = past
        .groupBy { weekOf(it.localDate(zone)!!) }
        .map { (range, items) ->
            DiaryWeekGroup(range, items.sortedByDescending { it.sortMillis() }, totalsOf(items))
        }
        .sortedByDescending { it.range.start }
    return DiaryListGroups(
        upcoming = upcoming.sortedBy { it.sortMillis() },
        weeks = weeks,
        undated = undated
    )
}

/** Тренировки по дням (для месячной сетки): удалённые и идущая live-тренировка не показываются. */
fun workoutsByDay(workouts: Iterable<Workout>, zone: ZoneId): Map<LocalDate, List<Workout>> =
    workouts
        .filter { !it.isDeleted && it.status != WorkoutStatus.IN_PROGRESS }
        .mapNotNull { w -> w.localDate(zone)?.let { it to w } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, items) -> items.sortedBy { it.sortMillis() } }

private fun Workout.sortMillis(): Long =
    (if (status == WorkoutStatus.PLANNED) scheduledDate ?: startedAt else startedAt ?: scheduledDate) ?: 0L

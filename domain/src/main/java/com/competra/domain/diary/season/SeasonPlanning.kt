package com.competra.domain.diary.season

import com.competra.domain.diary.form.FormDay
import com.competra.domain.diary.stats.isCountedInStats
import com.competra.domain.diary.stats.localDate
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.Season
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/*
 * Сезон, блоки и годовой график (спека `training-plan-stages-3-4.md`, раздел 3). Порт в вебе —
 * `competra-web-ts/src/lib/seasonPlan.ts`.
 */

/** Блок — от 1 до 8 целых недель. */
val BLOCK_WEEKS_RANGE = 1..8

/** Сезон по умолчанию: с 1 ноября по 31 октября, в который попадает [today]; название — по году окончания. */
fun defaultSeason(today: LocalDate): Season {
    val startYear = if (today.month >= Month.NOVEMBER) today.year else today.year - 1
    return Season(
        title = "Сезон ${startYear + 1}",
        startDate = LocalDate.of(startYear, Month.NOVEMBER, 1),
        endDate = LocalDate.of(startYear + 1, Month.OCTOBER, 31)
    )
}

/** Понедельник недели дня. */
fun mondayOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** Даты блока, приведённые к целым неделям: понедельник недели начала — воскресенье недели конца. */
fun snapToWeeks(start: LocalDate, end: LocalDate): Pair<LocalDate, LocalDate> {
    val from = mondayOf(minOf(start, end))
    val to = maxOf(start, end).with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    return from to to
}

/** Число недель блока. */
fun TrainingBlock.weeksCount(): Int = ((ChronoUnit.DAYS.between(startDate, endDate) + 1) / 7).toInt()

/** День входит в блок. */
operator fun TrainingBlock.contains(date: LocalDate): Boolean = !date.isBefore(startDate) && !date.isAfter(endDate)

/** Блоки пересекаются. */
fun TrainingBlock.overlaps(
    other: TrainingBlock
): Boolean = !startDate.isAfter(other.endDate) && !other.startDate.isAfter(endDate)

/** Id блоков, пересекающихся с другим блоком, — предупреждение в годовом графике и редакторе. */
fun overlappingBlockIds(blocks: List<TrainingBlock>): Set<Long> {
    val active = blocks.filterNot { it.isDeleted }
    return active.filter { a -> active.any { b -> b.id != a.id && a.overlaps(b) } }.map { it.id }.toSet()
}

/** Блоки, с которыми пересечётся [candidate] (кроме него самого). */
fun overlapsWith(candidate: TrainingBlock, blocks: List<TrainingBlock>): List<TrainingBlock> =
    blocks.filter { !it.isDeleted && it.id != candidate.id && candidate.overlaps(it) }

/**
 * Неделя годового графика.
 *
 * @property monday Понедельник недели.
 * @property factBySport Факт по видам спорта, с — заливкой.
 * @property planSeconds Сумма целевых длительностей плановых недели — пунктирным контуром.
 * @property block Блок недели — цель чертой, фаза полосой.
 * @property races Плановые «Старт» недели — флажки по приоритету.
 * @property ctl Фитнес понедельника недели; `null` — истории ещё нет.
 * @property illnessSkips Плановых недели, пропущенных по болезни (значок при ≥ 3).
 */
data class SeasonWeek(
    val monday: LocalDate,
    val factBySport: Map<SportType, Long>,
    val planSeconds: Long,
    val block: TrainingBlock?,
    val races: List<PlannedSession>,
    val ctl: Double?,
    val illnessSkips: Int = 0
) {
    val factSeconds: Long get() = factBySport.values.sum()

    /** Цель блока на неделю, с. */
    val targetSeconds: Long? get() = block?.targetWeeklyDurationSeconds?.toLong()
}

/** Понедельники недель сезона (не больше 53). */
fun seasonMondays(season: Season): List<LocalDate> =
    generateSequence(mondayOf(season.startDate)) { it.plusWeeks(1) }
        .takeWhile { !it.isAfter(season.endDate) }
        .take(53)
        .toList()

/**
 * Недели годового графика сезона: факт по видам спорта, план, блок, старты и фитнес понедельника ([form] — ряд
 * формы, покрывающий сезон; дни вне ряда дают `null`).
 */
fun seasonWeeks(
    season: Season,
    workouts: List<Workout>,
    plan: List<PlannedSession>,
    blocks: List<TrainingBlock>,
    form: List<FormDay>,
    zone: ZoneId,
    illnessSkipsByWeek: Map<LocalDate, Int> = emptyMap()
): List<SeasonWeek> {
    val factByWeek = workouts.filter { it.isCountedInStats() }
        .mapNotNull { w -> w.localDate(zone)?.let { mondayOf(it) to w } }
        .groupBy({ it.first }, { it.second })
    val planByWeek = plan.filterNot { it.isDeleted }.groupBy { mondayOf(it.plannedDate) }
    val ctlByDay = form.associate { it.date to it.ctl }
    val activeBlocks = blocks.filterNot { it.isDeleted }
    return seasonMondays(season).map { monday ->
        val fact = factByWeek[monday].orEmpty()
            .groupBy { it.sportType }
            .mapValues { (_, list) -> list.sumOf { (it.durationSeconds ?: 0).toLong() } }
            .filterValues { it > 0 }
        val weekPlan = planByWeek[monday].orEmpty()
        SeasonWeek(
            monday = monday,
            factBySport = SportType.entries.mapNotNull { sport -> fact[sport]?.let { sport to it } }.toMap(),
            planSeconds = weekPlan.sumOf { (it.targetDurationSeconds ?: 0).toLong() },
            block = activeBlocks.firstOrNull { monday in it },
            races = weekPlan.filter { it.workoutType == WorkoutType.RACE },
            ctl = ctlByDay[monday],
            illnessSkips = illnessSkipsByWeek[monday] ?: 0
        )
    }
}

/**
 * Итог блока: «Развивающий, 3 из 4 недель: 18 ч 40 мин из 20 ч (93 %)».
 *
 * @property weeksPassed Недель блока, которые уже начались к [today].
 * @property doneSeconds Факт за начавшиеся недели.
 * @property targetSeconds Цель за начавшиеся недели; `null` — цель объёма не задана.
 * @property percent `done / target`, округление половины вверх.
 */
data class BlockProgress(
    val weeksPassed: Int,
    val weeksCount: Int,
    val doneSeconds: Long,
    val targetSeconds: Long?,
    val percent: Int?
)

/** Итог блока [block] на [today] по неделям годового графика [weeks]. */
fun blockProgress(block: TrainingBlock, weeks: List<SeasonWeek>, today: LocalDate): BlockProgress {
    val passed = weeks.filter { it.monday in block && !it.monday.isAfter(today) }
    val done = passed.sumOf { it.factSeconds }
    val target = block.targetWeeklyDurationSeconds?.let { it.toLong() * passed.size }
    val percent = target?.takeIf { it > 0 }?.let { Math.round(done * 100.0 / it).toInt() }
    return BlockProgress(passed.size, block.weeksCount(), done, target, percent)
}

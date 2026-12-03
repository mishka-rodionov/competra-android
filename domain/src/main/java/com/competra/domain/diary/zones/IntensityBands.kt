package com.competra.domain.diary.zones

import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.plan.PlanComplianceLevel
import com.competra.domain.diary.season.contains
import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.workoutsIn
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.models.diary.Workout
import java.time.LocalDate
import java.time.ZoneId

/*
 * Полосы интенсивности и сравнение распределения с целью блока (этап 4е, раздел 13.3). Порт в вебе —
 * `src/lib/diaryZones.ts`, общие примеры — `src/test/resources/diary/zones-fixtures.json`.
 */

/** Пороги сравнения с целью блока — в одном месте, как `PlanComplianceDefaults`. */
object ZoneTargetDefaults {
    /** Отклонение полосы не больше стольких п. п. (включительно) — зелёный. */
    const val GREEN_MAX_DEVIATION: Int = 5

    /** Отклонение не больше стольких п. п. (включительно) — жёлтый; больше — оранжевый. */
    const val YELLOW_MAX_DEVIATION: Int = 10

    /** Сравнение показывается, только если данные по зонам есть у тренировок с такой долей времени периода, %. */
    const val MIN_COVERAGE_PERCENT: Int = 50

    /** Подсказка 4г «Распределение не по плану блока»: тяжёлая полоса выше цели больше чем на столько п. п. */
    const val HINT_HARD_EXCESS: Int = 10
}

/** Полоса интенсивности, как у Garmin и в модели 80/20. */
enum class IntensityBand {
    /** «Лёгкая» — Z1 + Z2. */
    EASY,

    /** «Средняя» — Z3. */
    MODERATE,

    /** «Тяжёлая» — Z4 + Z5. */
    HARD
}

/**
 * Три полосы из времени в зонах [secondsByZone] (индекс 0 — ниже Z1, в полосы не входит; 1..5 — зоны): лёгкая = Z1 +
 * Z2, средняя = Z3, тяжёлая = Z4 + Z5. Порядок — [IntensityBand].
 */
fun bandSeconds(secondsByZone: List<Long>): List<Long> {
    fun zone(i: Int) = secondsByZone.getOrElse(i) { 0L }
    return listOf(zone(1) + zone(2), zone(3), zone(4) + zone(5))
}

/**
 * Цель блока `targetZoneShare` (пять долей Z1..Z5, сумма 100) в тех же трёх полосах: «80/20» (45 / 35 / 5 / 10 / 5) →
 * 80 / 5 / 15. Цель не задана или не пять долей — `null`.
 */
fun targetBands(targetZoneShare: List<Int>?): List<Int>? {
    val share = targetZoneShare?.takeIf { it.size == HeartRateZones.ZONE_COUNT } ?: return null
    return listOf(share[0] + share[1], share[2], share[3] + share[4])
}

/** Доли полос в процентах от времени в Z1..Z5, каждая округлена половиной вверх; времени нет — `null`. */
fun bandPercents(secondsByZone: List<Long>): List<Int>? {
    val bands = bandSeconds(secondsByZone)
    val total = bands.sum().takeIf { it > 0 } ?: return null
    return bands.map { Math.round(it * 100.0 / total).toInt() }
}

/** Уровень отклонения полосы от цели в п. п. (по модулю): ≤ 5 — зелёный, ≤ 10 — жёлтый, больше — оранжевый. */
fun bandDeviationLevel(deviation: Int): PlanComplianceLevel = when {
    deviation <= ZoneTargetDefaults.GREEN_MAX_DEVIATION -> PlanComplianceLevel.GREEN
    deviation <= ZoneTargetDefaults.YELLOW_MAX_DEVIATION -> PlanComplianceLevel.YELLOW
    else -> PlanComplianceLevel.ORANGE
}

/**
 * Полоса «цель | факт»: «Лёгкая: цель 80 % → 72 %».
 *
 * @property deviation `|факт − цель|`, п. п. — по показанным (округлённым) процентам, чтобы цвет совпадал с подписью.
 */
data class BandComparison(
    val band: IntensityBand,
    val targetPercent: Int,
    val factPercent: Int,
    val deviation: Int,
    val level: PlanComplianceLevel
)

/**
 * Сравнение распределения периода (неделя, блок) с целью блока.
 *
 * @property targetBands Цель в полосах, %.
 * @property bands Полосы «цель | факт»; пусто — мало данных ([isInsufficient]).
 * @property totals Время в зонах периода — для подписи покрытия.
 */
data class ZoneTargetComparison(
    val targetBands: List<Int>,
    val bands: List<BandComparison>,
    val totals: ZoneTimeTotals
) {
    /** Данные по зонам есть меньше чем у половины времени периода — сравнение не показывается: «Мало данных по зонам». */
    val isInsufficient: Boolean get() = bands.isEmpty()
}

/**
 * Сравнение времени в зонах [totals] с целью блока [targetZoneShare]. `null` — цели нет или в периоде нет выполненных
 * тренировок (показывать нечего). Данные по зонам покрывают меньше [ZoneTargetDefaults.MIN_COVERAGE_PERCENT] %
 * времени периода (или времени в Z1..Z5 нет) — сравнение с пустыми полосами ([ZoneTargetComparison.isInsufficient]).
 */
fun compareWithTarget(totals: ZoneTimeTotals, targetZoneShare: List<Int>?): ZoneTargetComparison? {
    val target = targetBands(targetZoneShare) ?: return null
    if (totals.workoutsCount == 0) return null
    val enough = totals.durationSeconds > 0 &&
        totals.coveredDurationSeconds * 100 >= totals.durationSeconds * ZoneTargetDefaults.MIN_COVERAGE_PERCENT
    val fact = bandPercents(totals.secondsByZone).takeIf { enough }
        ?: return ZoneTargetComparison(target, emptyList(), totals)
    val bands = IntensityBand.entries.map { band ->
        val deviation = kotlin.math.abs(fact[band.ordinal] - target[band.ordinal])
        BandComparison(band, target[band.ordinal], fact[band.ordinal], deviation, bandDeviationLevel(deviation))
    }
    return ZoneTargetComparison(target, bands, totals)
}

/**
 * Превышение тяжёлой полосы над целью, п. п., если оно больше [ZoneTargetDefaults.HINT_HARD_EXCESS]; иначе (и при
 * «мало данных») — `null`. Для подсказки 4г «Распределение не по плану блока».
 */
fun hardExcessOverTarget(comparison: ZoneTargetComparison?): Int? {
    val hard = comparison?.bands?.getOrNull(IntensityBand.HARD.ordinal) ?: return null
    return (hard.factPercent - hard.targetPercent).takeIf { it > ZoneTargetDefaults.HINT_HARD_EXCESS }
}

/**
 * Правило подсказки 4г (раздел 13.3, пока не показывается): тяжёлая полоса выше цели блока больше чем на 10 п. п.
 * две недели подряд — [previousWeek] и [currentWeek]. «Тяжёлой работы больше плана блока две недели подряд (25 % при
 * цели 15 %)».
 */
fun isHardAboveTargetTwoWeeks(previousWeek: ZoneTargetComparison?, currentWeek: ZoneTargetComparison?): Boolean =
    hardExcessOverTarget(previousWeek) != null && hardExcessOverTarget(currentWeek) != null

/**
 * Распределение блока [block] против его цели: тренировки с начала блока по [today] (или по конец блока, если он прошёл).
 * `null` — блок ещё не начался, цели нет или выполненных тренировок нет. [workouts] — с подставленным пульсом
 * (см. [zoneTimeOf]); день тренировки — в поясе [zone].
 */
fun blockZoneComparison(
    block: TrainingBlock,
    workouts: List<Workout>,
    zones: HeartRateZones?,
    today: LocalDate,
    zone: ZoneId
): ZoneTargetComparison? {
    if (block.isDeleted || block.targetZoneShare == null || today.isBefore(block.startDate)) return null
    val range = LocalDateRange(block.startDate, minOf(block.endDate, today))
    return compareWithTarget(zoneTimeTotals(workoutsIn(workouts, range, zone), zones), block.targetZoneShare)
}

/**
 * Распределение недели [week] против цели блока, в который неделя входит (по понедельнику). `null` — неделя вне блоков,
 * у блока нет цели или выполненных тренировок нет.
 */
fun weekZoneComparison(
    week: LocalDateRange,
    blocks: List<TrainingBlock>,
    workouts: List<Workout>,
    zones: HeartRateZones?,
    zone: ZoneId
): ZoneTargetComparison? {
    val block = blocks.firstOrNull { !it.isDeleted && week.start in it } ?: return null
    val target = block.targetZoneShare ?: return null
    return compareWithTarget(zoneTimeTotals(workoutsIn(workouts, week, zone), zones), target)
}

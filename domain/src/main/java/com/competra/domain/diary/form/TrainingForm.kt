package com.competra.domain.diary.form

import com.competra.domain.diary.stats.isCountedInStats
import com.competra.domain.diary.stats.localDate
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.RacePriority
import com.competra.domain.models.diary.TargetIntensity
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutType
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.exp
import kotlin.math.floor

/*
 * Форма спортсмена — фитнес (CTL), усталость (ATL) и свежесть (TSB) по дневной нагрузке sRPE (спека
 * `training-plan-stages-3-4.md`, раздел 4). Считается на клиенте и не хранится. Порт в вебе —
 * `competra-web-ts/src/lib/trainingForm.ts`, общие примеры — `domain/src/test/resources/diary/form-fixtures.json`
 * (копия — `competra-web-ts/scripts/diary-form-fixtures.json`). Меняются вместе.
 */

/** Постоянная времени фитнеса (CTL), дней. */
const val CTL_DAYS = 42

/** Постоянная времени усталости (ATL), дней. */
const val ATL_DAYS = 7

/** Пока история короче — «Форма уточняется: мало истории» (CTL занижен). */
const val FORM_SETTLING_DAYS = 42

/** Зона свежести не показывается, пока фитнес ниже (меньше двух недель истории). */
const val MIN_CTL_FOR_ZONE = 50.0

/** Личная калибровка оценки по типу — от стольких тренировок одного типа с RPE. */
const val CALIBRATION_MIN_WORKOUTS = 10

/** Коэффициент экспоненциального среднего `k = 1 − e^(−1/τ)`. */
fun decay(days: Int): Double = 1.0 - exp(-1.0 / days)

/**
 * Оценочный RPE тренировки без оценки спортсмена — по типу (раздел 4.3): лёгкая и восстановление — 3,
 * длительная и техника — 4, сила — 5, темповая — 6, интервалы — 7, старт — 8, другое и «не указан» — 4.
 */
fun defaultRpe(type: WorkoutType?): Int = when (type) {
    WorkoutType.EASY, WorkoutType.RECOVERY -> 3
    WorkoutType.LONG, WorkoutType.TECHNIQUE -> 4
    WorkoutType.STRENGTH -> 5
    WorkoutType.TEMPO -> 6
    WorkoutType.INTERVALS -> 7
    WorkoutType.RACE -> 8
    WorkoutType.OTHER, null -> 4
}

/**
 * Личная калибровка: медиана RPE спортсмена по типу тренировки, если оценок этого типа не меньше
 * [CALIBRATION_MIN_WORKOUTS]. «Не указан» считается вместе с «Другое».
 */
data class RpeCalibration(val medians: Map<WorkoutType, Double> = emptyMap()) {

    /** RPE для тренировки без оценки: медиана спортсмена или оценка по типу. */
    fun estimate(type: WorkoutType?): Double = medians[type ?: WorkoutType.OTHER] ?: defaultRpe(type).toDouble()

    companion object {
        val NONE = RpeCalibration()
    }
}

/** Калибровка по выполненным тренировкам с RPE. */
fun rpeCalibration(workouts: Iterable<Workout>): RpeCalibration {
    val byType = workouts
        .filter { it.isCountedInStats() && it.rpe in 1..10 }
        .groupBy({ it.workoutType ?: WorkoutType.OTHER }, { it.rpe!! })
    return RpeCalibration(
        byType.filterValues { it.size >= CALIBRATION_MIN_WORKOUTS }.mapValues { (_, values) -> median(values) }
    )
}

private fun median(values: List<Int>): Double {
    val sorted = values.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle].toDouble() else (sorted[middle - 1] + sorted[middle]) / 2.0
}

/**
 * Нагрузка по дням для формы.
 *
 * @property loads sRPE дня — сумма `RPE × минуты` выполненных тренировок дня (без RPE — оценка по типу).
 * @property workoutsCount Тренировок в расчёте.
 * @property workoutsWithRpe Из них с оценкой спортсмена — подпись «по 28 из 34 тренировок — оценка спортсмена».
 * @property firstDay Первый день с тренировкой — начало расчёта; `null` — тренировок нет.
 */
data class DailyLoads(
    val loads: Map<LocalDate, Double>,
    val workoutsCount: Int,
    val workoutsWithRpe: Int,
    val firstDay: LocalDate?
)

/**
 * Нагрузка дня по выполненным тренировкам [workouts] (день — локальная дата `startedAt` в [zone]). Удалённые,
 * идущие и без длительности не считаются. Значения дробные: округление — только при показе.
 */
fun dailyLoads(workouts: Iterable<Workout>, zone: ZoneId, calibration: RpeCalibration): DailyLoads {
    val loads = sortedMapOf<LocalDate, Double>()
    var count = 0
    var withRpe = 0
    workouts.filter { it.isCountedInStats() }.forEach { workout ->
        val seconds = workout.durationSeconds?.takeIf { it > 0 } ?: return@forEach
        val day = workout.localDate(zone) ?: return@forEach
        val ownRpe = workout.rpe?.takeIf { it in 1..10 }
        val rpe = ownRpe?.toDouble() ?: calibration.estimate(workout.workoutType)
        loads[day] = (loads[day] ?: 0.0) + rpe * seconds / 60.0
        count++
        if (ownRpe != null) withRpe++
    }
    return DailyLoads(loads, count, withRpe, loads.keys.firstOrNull())
}

/**
 * День формы.
 *
 * @property load Нагрузка дня (sRPE).
 * @property ctl Фитнес после дня.
 * @property atl Усталость после дня.
 * @property tsb Свежесть утром дня — по вчерашним CTL и ATL.
 * @property isForecast День прогноза по плану.
 */
data class FormDay(
    val date: LocalDate,
    val load: Double,
    val ctl: Double,
    val atl: Double,
    val tsb: Double,
    val isForecast: Boolean = false
) {
    /** Острая и хроническая нагрузка `ATL / CTL`; `null` при нулевом фитнесе. */
    val acwr: Double? get() = atl.takeIf { ctl > 0.0 }?.div(ctl)
}

/**
 * Ряд формы на дни [from]…[to]. Расчёт идёт от первого дня с тренировкой ([DailyLoads.firstDay]) с нулевыми
 * CTL и ATL: `X_d = X_{d−1} + (L_d − X_{d−1})·k`, свежесть `TSB_d = CTL_{d−1} − ATL_{d−1}`. Дни до начала
 * истории в ряд не попадают; тренировок нет — пустой ряд.
 */
fun formSeries(loads: DailyLoads, from: LocalDate, to: LocalDate): List<FormDay> {
    val start = loads.firstDay ?: return emptyList()
    if (to.isBefore(start)) return emptyList()
    return step(start, to, ctl = 0.0, atl = 0.0, isForecast = false) { loads.loads[it] ?: 0.0 }
        .filter { !it.date.isBefore(from) }
}

private fun step(
    from: LocalDate,
    to: LocalDate,
    ctl: Double,
    atl: Double,
    isForecast: Boolean,
    loadOf: (LocalDate) -> Double
): List<FormDay> {
    val kCtl = decay(CTL_DAYS)
    val kAtl = decay(ATL_DAYS)
    var prevCtl = ctl
    var prevAtl = atl
    val days = mutableListOf<FormDay>()
    var date = from
    while (!date.isAfter(to)) {
        val load = loadOf(date)
        val newCtl = prevCtl + (load - prevCtl) * kCtl
        val newAtl = prevAtl + (load - prevAtl) * kAtl
        days += FormDay(date, load, newCtl, newAtl, prevCtl - prevAtl, isForecast)
        prevCtl = newCtl
        prevAtl = newAtl
        date = date.plusDays(1)
    }
    return days
}

/** Целевой RPE плановой: RPE как есть, зона Z1..Z5 → 2, 3, 5, 7, 9, иначе оценка по типу. */
fun targetRpe(
    session: PlannedSession,
    calibration: RpeCalibration
): Double = when (val intensity = session.targetIntensity) {
    is TargetIntensity.Rpe -> intensity.value.toDouble()
    is TargetIntensity.HeartRateZone -> ZONE_RPE[intensity.zone - 1].toDouble()
    null -> calibration.estimate(session.workoutType)
}

private val ZONE_RPE = listOf(2, 3, 5, 7, 9)

/** Ожидаемая нагрузка плановой: `минуты цели × целевой RPE`; без целевой длительности — 0. */
fun plannedLoad(session: PlannedSession, calibration: RpeCalibration): Double =
    (session.targetDurationSeconds ?: 0) / 60.0 * targetRpe(session, calibration)

/**
 * Прогноз формы от дня после конца ряда [series] до [until] включительно (раздел 4.5): нагрузка дня — сумма
 * ожидаемых нагрузок неудалённых плановых дня. Ничего не хранится — пересчитывается при каждом изменении плана.
 */
fun forecast(
    series: List<FormDay>,
    plan: List<PlannedSession>,
    until: LocalDate,
    calibration: RpeCalibration
): List<FormDay> {
    val last = series.lastOrNull() ?: return emptyList()
    val byDay = plan.filterNot { it.isDeleted }.groupBy { it.plannedDate }
    return step(last.date.plusDays(1), until, last.ctl, last.atl, isForecast = true) { day ->
        byDay[day].orEmpty().sumOf { plannedLoad(it, calibration) }
    }
}

/** Зона свежести по доле `TSB / CTL` (раздел 4.4). */
enum class FreshnessZone {
    /** < −30 % — «Высокая усталость». */
    HIGH_FATIGUE,

    /** −30 … −10 % — «Развивающая нагрузка». */
    BUILDING,

    /** −10 … +10 % — «Поддержание». */
    MAINTAINING,

    /** +10 … +25 % — «Свежесть — готов к старту». */
    FRESH,

    /** > +25 % — «Потеря формы» (долгий отдых). */
    DETRAINING
}

/** Свежесть долей от фитнеса, %: `TSB / CTL × 100`; `null` при нулевом фитнесе. */
fun freshnessRatio(day: FormDay): Double? = day.tsb.takeIf { day.ctl > 0.0 }?.div(day.ctl)?.times(100.0)

/**
 * Зона свежести дня; `null` — фитнес ниже [MIN_CTL_FOR_ZONE]. Границы: ровно −30 % — «развивающая», ровно −10 %
 * и +10 % — «поддержание», ровно +25 % — «свежесть».
 */
fun freshnessZone(day: FormDay): FreshnessZone? {
    if (day.ctl < MIN_CTL_FOR_ZONE) return null
    val r = freshnessRatio(day) ?: return null
    return when {
        r < -30.0 -> FreshnessZone.HIGH_FATIGUE
        r < -10.0 -> FreshnessZone.BUILDING
        r <= 10.0 -> FreshnessZone.MAINTAINING
        r <= 25.0 -> FreshnessZone.FRESH
        else -> FreshnessZone.DETRAINING
    }
}

/** Округление половины вверх — как при показе (в вебе `Math.round`). */
fun roundHalfUp(value: Double): Long = floor(value + 0.5).toLong()

/** История короче [FORM_SETTLING_DAYS] дней на [today] — форма уточняется. */
fun isSettling(loads: DailyLoads, today: LocalDate): Boolean =
    loads.firstDay?.let { ChronoUnit.DAYS.between(it, today) < FORM_SETTLING_DAYS } ?: true

/**
 * Ближайший старт для прогноза: плановая «Старт» после [today] — сначала с приоритетом A, иначе любая
 * ближайшая. `null` — стартов в плане нет.
 */
fun nextRace(plan: List<PlannedSession>, today: LocalDate): PlannedSession? {
    val races = plan.filter { !it.isDeleted && it.workoutType == WorkoutType.RACE && it.plannedDate.isAfter(today) }
        .sortedWith(compareBy({ it.plannedDate }, { it.sortOrder }))
    return races.firstOrNull { it.racePriority == RacePriority.A } ?: races.firstOrNull()
}

/**
 * Форма на сегодня и ряд за [days] дней — для карточки на главной «Дневника» и экрана «Форма».
 *
 * @property series Ряд от `today − days + 1` до [today] (или от начала истории).
 * @property today Форма на сегодня; `null` — тренировок нет.
 * @property loads Нагрузка по дням и покрытие оценками спортсмена.
 * @property calibration Личная калибровка оценки по типу.
 */
data class FormSnapshot(
    val series: List<FormDay>,
    val today: FormDay?,
    val loads: DailyLoads,
    val calibration: RpeCalibration
)

/** Форма по тренировкам [workouts] на [today] (пояс [zone]) с рядом за [days] дней. */
fun formSnapshot(workouts: List<Workout>, zone: ZoneId, today: LocalDate, days: Long): FormSnapshot {
    val calibration = rpeCalibration(workouts)
    val loads = dailyLoads(workouts, zone, calibration)
    val series = formSeries(loads, today.minusDays(days - 1), today)
    return FormSnapshot(series, series.lastOrNull()?.takeIf { it.date == today }, loads, calibration)
}

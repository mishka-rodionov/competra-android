package com.competra.domain.diary.load

import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.stats.DiaryPeriod
import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.bucketRanges
import com.competra.domain.diary.stats.isCountedInStats
import com.competra.domain.diary.stats.localDate
import com.competra.domain.diary.timeInZonesSec
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.Workout
import java.time.ZoneId

/*
 * Нагрузка тренировки (спека `training-plan.md`, раздел 2 и 6.2). Не хранится — считается на лету:
 * дёшево и не устаревает при смене зон в профиле. Две меры с разными шкалами **не смешиваются**:
 *
 * - sRPE (Foster) — `RPE × минуты`; основная, работает без пульсометра;
 * - TRIMP (Edwards) — `Σ минуты в зоне i × i`; дополнительная, только у тренировок с пульсом.
 *
 * Расчёт продублирован в вебе (`competra-web-ts/src/lib/trainingLoad.ts`), общие примеры —
 * `domain/src/test/resources/diary/load-fixtures.json`. Округление — половина вверх (`Math.round`).
 */

/** sRPE тренировки: `RPE × длительность в минутах`; `null` — нет RPE или длительности. */
fun Workout.sessionRpe(): Int? {
    val value = rpe?.takeIf { it in 1..10 } ?: return null
    val seconds = durationSeconds?.takeIf { it > 0 } ?: return null
    return Math.round(value * seconds / 60.0).toInt()
}

/**
 * TRIMP по времени в зонах ([timeInZonesSec]: индекс 0 — ниже первой зоны, не считается; 1..5 — зоны):
 * `Σ минуты в зоне i × i`.
 */
fun trimp(timeInZonesSec: List<Long>): Int =
    Math.round(timeInZonesSec.withIndex().drop(1).sumOf { (zone, sec) -> sec / 60.0 * zone }).toInt()

/** TRIMP тренировки по текущим зонам [zones]; `null` — нет зон или пульса (нужен полный `hrEncoded`). */
fun Workout.trimp(zones: HeartRateZones?): Int? {
    val z = zones ?: return null
    val start = startedAt ?: return null
    val samples = HeartRateCodec.decode(start, hrEncoded).takeIf { it.isNotEmpty() } ?: return null
    return trimp(timeInZonesSec(samples, z))
}

/**
 * Нагрузка за отрезок (неделя, период статистики).
 *
 * @property sessionRpe Сумма sRPE тренировок с RPE.
 * @property workoutsWithRpe Тренировок с RPE — подпись покрытия «нагрузка по 4 из 5 тренировок».
 * @property workoutsCount Всего выполненных тренировок.
 * @property trimp Сумма TRIMP тренировок с пульсом; `null` — зон нет в профиле.
 * @property workoutsWithHeartRate Тренировок с пульсом — подпись покрытия TRIMP.
 */
data class LoadSummary(
    val sessionRpe: Long,
    val workoutsWithRpe: Int,
    val workoutsCount: Int,
    val trimp: Long? = null,
    val workoutsWithHeartRate: Int = 0
) {
    /** Ни у одной тренировки нет RPE — нагрузку sRPE не показываем. */
    val hasSessionRpe: Boolean get() = workoutsWithRpe > 0
}

/**
 * Нагрузка тренировок [workouts] (обычно уже отобранных по отрезку). В расчёт идут выполненные, не удалённые,
 * со `startedAt`; без RPE — в sRPE не входят. TRIMP считается, только если переданы [zones] (нужен пульс —
 * в лёгком списке его нет, поэтому календарь и список показывают только sRPE).
 */
fun loadOf(workouts: Iterable<Workout>, zones: HeartRateZones? = null): LoadSummary {
    val counted = workouts.filter { it.isCountedInStats() }
    val rpeValues = counted.mapNotNull { it.sessionRpe() }
    val trimpValues = zones?.let { z -> counted.mapNotNull { it.trimp(z) } }
    return LoadSummary(
        sessionRpe = rpeValues.sumOf { it.toLong() },
        workoutsWithRpe = rpeValues.size,
        workoutsCount = counted.size,
        trimp = trimpValues?.sumOf { it.toLong() },
        workoutsWithHeartRate = trimpValues?.size ?: 0
    )
}

/** Нагрузка тренировок, чей день в поясе [zone] попадает в [range]. */
fun loadIn(
    workouts: Iterable<Workout>,
    range: LocalDateRange,
    zone: ZoneId,
    zones: HeartRateZones? = null
): LoadSummary =
    loadOf(workouts.filter { w -> w.localDate(zone)?.let { it in range } == true }, zones)

/**
 * Корзина графика «Нагрузка» и плана на графике объёма — те же корзины, что у объёма ([bucketRanges]).
 *
 * @property range Дни корзины.
 * @property load Нагрузка корзины (sRPE).
 * @property plannedDurationSeconds Сумма целевых длительностей плановых корзины — контур столбика.
 * @property plannedDistanceMeters Сумма целевых дистанций плановых корзины.
 */
data class LoadBucket(
    val range: LocalDateRange,
    val load: LoadSummary,
    val plannedDurationSeconds: Long,
    val plannedDistanceMeters: Long
)

/** Корзины нагрузки и плана периода: дни недели или недели месяца / года. */
fun loadBuckets(
    workouts: List<Workout>,
    sessions: List<PlannedSession>,
    period: DiaryPeriod,
    zone: ZoneId
): List<LoadBucket> {
    val activeSessions = sessions.filter { !it.isDeleted }
    return bucketRanges(period).map { range ->
        val planned = activeSessions.filter { it.plannedDate in range }
        LoadBucket(
            range = range,
            load = loadIn(workouts, range, zone),
            plannedDurationSeconds = planned.sumOf { it.targetDurationSeconds?.toLong() ?: 0L },
            plannedDistanceMeters = planned.sumOf { it.targetDistanceMeters?.toLong() ?: 0L }
        )
    }
}

package com.competra.domain.diary.zones

import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.stats.isCountedInStats
import com.competra.domain.diary.timeInZonesSec
import com.competra.domain.models.diary.Workout

/*
 * Время в зонах за период с ручными зонами (этап 4е, раздел 13.3): по пульсу + вручную. Порт в вебе —
 * `src/lib/diaryZones.ts`.
 */

/** Откуда время в зонах тренировки. */
enum class ZoneTimeSource {
    /** По пульсу (`hrEncoded`) и текущим зонам профиля. */
    HEART_RATE,

    /** Введено вручную (`manualZoneSeconds`). */
    MANUAL
}

/**
 * Время в зонах одной тренировки.
 *
 * @property secondsByZone Секунды: индекс 0 — ниже первой зоны (у ручных всегда 0), 1..5 — зоны.
 */
data class WorkoutZoneTime(val secondsByZone: List<Long>, val source: ZoneTimeSource)

/**
 * Время в зонах тренировки [workout] по зонам профиля [zones]. **Пульс главнее:** есть пульс — зоны по пульсу, ручные
 * хранятся, но не учитываются (и при отсутствии зон в профиле тоже — тогда `null`). Пульса нет — ручные зоны, если
 * введены. `null` — данных по зонам нет.
 *
 * У лёгкого списка тренировок (`getWorkoutsLight`) `hrEncoded` пуст: перед расчётом подставь пульс периода
 * (`getHeartRates`), иначе тренировка с пульсом посчитается по ручным зонам.
 */
fun zoneTimeOf(workout: Workout, zones: HeartRateZones?): WorkoutZoneTime? {
    val samples = workout.startedAt?.let { HeartRateCodec.decode(it, workout.hrEncoded) }.orEmpty()
    if (samples.isNotEmpty()) {
        return zones?.let { WorkoutZoneTime(timeInZonesSec(samples, it), ZoneTimeSource.HEART_RATE) }
    }
    val manual = manualZonesOf(workout.manualZoneSeconds) ?: return null
    return WorkoutZoneTime(listOf(0L) + manual.map { it.toLong() }, ZoneTimeSource.MANUAL)
}

/**
 * Время в зонах за период.
 *
 * @property secondsByZone Сумма по тренировкам с данными по зонам, с: индекс 0 — ниже первой зоны, 1..5 — зоны.
 * @property workoutsCount Выполненных тренировок периода.
 * @property byHeartRate Из них с зонами по пульсу.
 * @property manual Из них с ручными зонами.
 * @property durationSeconds Длительность всех тренировок периода, с.
 * @property coveredDurationSeconds Длительность тренировок с данными по зонам, с — для порога «мало данных».
 */
data class ZoneTimeTotals(
    val secondsByZone: List<Long>,
    val workoutsCount: Int,
    val byHeartRate: Int,
    val manual: Int,
    val durationSeconds: Long,
    val coveredDurationSeconds: Long
) {
    /** Тренировок с данными по зонам — «по 7 из 9 тренировок». */
    val coveredWorkouts: Int get() = byHeartRate + manual

    /** Время в зонах Z1..Z5 (без времени ниже Z1). */
    val zonedSeconds: Long get() = secondsByZone.drop(1).sum()

    companion object {
        /** Пустой период. */
        val EMPTY = ZoneTimeTotals(List(HeartRateZones.ZONE_COUNT + 1) { 0L }, 0, 0, 0, 0, 0)
    }
}

/** Время в зонах по тренировкам [workouts] (в расчёт идут только выполненные — `isCountedInStats`). */
fun zoneTimeTotals(workouts: List<Workout>, zones: HeartRateZones?): ZoneTimeTotals {
    val counted = workouts.filter { it.isCountedInStats() }
    val sum = LongArray(HeartRateZones.ZONE_COUNT + 1)
    var byHeartRate = 0
    var manual = 0
    var covered = 0L
    counted.forEach { w ->
        val time = zoneTimeOf(w, zones) ?: return@forEach
        time.secondsByZone.forEachIndexed { i, sec -> sum[i] += sec }
        when (time.source) {
            ZoneTimeSource.HEART_RATE -> byHeartRate++
            ZoneTimeSource.MANUAL -> manual++
        }
        covered += (w.durationSeconds ?: 0).toLong()
    }
    return ZoneTimeTotals(
        secondsByZone = sum.toList(),
        workoutsCount = counted.size,
        byHeartRate = byHeartRate,
        manual = manual,
        durationSeconds = counted.sumOf { (it.durationSeconds ?: 0).toLong() },
        coveredDurationSeconds = covered
    )
}

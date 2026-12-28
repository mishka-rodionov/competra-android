package com.competra.domain.diary.azimuth

import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Итоги азимутной тренировки по сохранённым перегонам (спека, раздел 7.2). Порт — web `src/lib/azimuth.ts`.
 *
 * @property systematicDriftDeg Систематический увод: среднее угловых ошибок по перегонам длиннее
 *   [AzimuthDefaults.SYSTEMATIC_DRIFT_MIN_LEG_M], `+` — вправо; `null` — таких перегонов нет.
 * @property driftSpreadDeg Разброс угловых ошибок (стандартное отклонение).
 * @property driftLegsCount По скольким перегонам посчитан увод.
 * @property inCorridorShare Доля времени в коридоре (0–1) без поиска КП; `null` — нет данных.
 * @property totalSearchSeconds Суммарное время поиска КП.
 * @property legsCompleted Взятых КП.
 * @property legsSkipped Пропущенных КП.
 * @property hasPoorGps Хоть на одном перегоне был плохой GPS.
 */
data class AzimuthSummary(
    val systematicDriftDeg: Double?,
    val driftSpreadDeg: Double?,
    val driftLegsCount: Int,
    val inCorridorShare: Double?,
    val totalSearchSeconds: Int,
    val legsCompleted: Int,
    val legsSkipped: Int,
    val hasPoorGps: Boolean
) {
    /**
     * Совпадает ли увод с магнитным склонением района [declinationDeg] (восточное — `+`): тогда
     * подсказка «проверьте, что ориентируете карту по магнитным линиям». Склонение считает `:feature`
     * (`android.hardware.GeomagneticField`), в `:domain` его нет.
     */
    fun matchesDeclination(declinationDeg: Double): Boolean {
        val drift = systematicDriftDeg ?: return false
        return abs(declinationDeg) >= AzimuthDefaults.DECLINATION_MIN_DEG &&
            abs(drift - declinationDeg) < AzimuthDefaults.DECLINATION_MATCH_DEG
    }

    companion object {

        /** Считает итоги по перегонам [legs]. */
        fun of(legs: List<AzimuthLegResult>): AzimuthSummary {
            val errors = legs
                .filter { !it.isSkipped && it.lengthMeters > AzimuthDefaults.SYSTEMATIC_DRIFT_MIN_LEG_M }
                .mapNotNull { it.angularErrorDeg }
            val mean = if (errors.isEmpty()) null else errors.sum() / errors.size
            val spread = mean?.let { m -> sqrt(errors.sumOf { (it - m) * (it - m) } / errors.size) }

            var corridorSeconds = 0
            var outSeconds = 0
            for (leg in legs) {
                val duration = leg.durationSeconds ?: continue
                corridorSeconds += (duration - (leg.searchSeconds ?: 0)).coerceAtLeast(0)
                outSeconds += leg.outOfCorridorSeconds ?: 0
            }
            val share = if (corridorSeconds > 0) (1.0 - outSeconds.toDouble() / corridorSeconds).coerceIn(
                    0.0,
                    1.0
                ) else null

            return AzimuthSummary(
                systematicDriftDeg = mean,
                driftSpreadDeg = spread,
                driftLegsCount = errors.size,
                inCorridorShare = share,
                totalSearchSeconds = legs.sumOf { it.searchSeconds ?: 0 },
                legsCompleted = legs.count { !it.isSkipped },
                legsSkipped = legs.count { it.isSkipped },
                hasPoorGps = legs.any { it.hasPoorGps }
            )
        }
    }
}

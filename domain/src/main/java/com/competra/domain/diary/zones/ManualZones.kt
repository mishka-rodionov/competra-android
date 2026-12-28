package com.competra.domain.diary.zones

import com.competra.domain.diary.HeartRateZones
import com.competra.domain.models.diary.WorkoutType

/*
 * Время по зонам вручную у тренировки без пульсометра (спека `training-plan-stages-3-4.md`, этап 4е, раздел 13.3).
 * Хранится пятью целыми секундами Z1..Z5 (`workouts.manualZoneSeconds`, JSON `[0,1800,600,0,0]`). Порт в вебе —
 * `competra-web-ts/src/lib/diaryZones.ts`, общие примеры — `src/test/resources/diary/zones-fixtures.json`.
 */

/** Пороги и доли ручных зон — в одном месте. */
object ManualZoneDefaults {
    /** Сумма по зонам может превышать длительность тренировки не больше чем на столько секунд (округление минут). */
    const val DURATION_TOLERANCE_SECONDS: Int = 60

    /** «Темповая»: доля Z2, %; остальное — Z3. */
    const val TEMPO_Z2_PERCENT: Int = 30

    /** «Интервалы»: разминка и заминка вместе — Z1 и Z2 по столько процентов; остальное — Z4. */
    const val INTERVALS_Z1_PERCENT: Int = 15

    /** «Интервалы»: доля Z2 (разминка и заминка), %. */
    const val INTERVALS_Z2_PERCENT: Int = 15

    /** Текст ошибки проверки суммы. */
    const val SUM_ERROR: String = "Сумма по зонам больше длительности тренировки"

    /** Текст ошибки отрицательного значения. */
    const val NEGATIVE_ERROR: String = "Время в зоне не может быть отрицательным"
}

/** Ручные зоны из JSON колонки или API: ровно пять значений ≥ 0, не все нули; иначе — `null` («не введены»). */
fun manualZonesOf(seconds: List<Int>?): List<Int>? =
    seconds?.takeIf { s -> s.size == HeartRateZones.ZONE_COUNT && s.all { it >= 0 } && s.any { it > 0 } }

/** JSON для Room: `[0,1800,600,0,0]`; неподходящее значение — `null`. */
fun encodeManualZones(seconds: List<Int>?): String? = manualZonesOf(seconds)?.joinToString(",", "[", "]")

/** Разбор JSON из Room; битое значение — `null`. */
fun decodeManualZones(json: String?): List<Int>? = json
    ?.trim()?.removePrefix("[")?.removeSuffix("]")
    ?.split(",")?.map { it.trim().toIntOrNull() ?: return null }
    ?.let(::manualZonesOf)

/**
 * Проверка ручных зон [seconds] (пять значений Z1..Z5) против длительности [durationSeconds]: каждое ≥ 0, сумма не
 * больше длительности + [ManualZoneDefaults.DURATION_TOLERANCE_SECONDS]. Длительности нет — сумма не проверяется.
 *
 * @return Текст ошибки или `null`, если значения допустимы.
 */
fun validateManualZones(seconds: List<Int>, durationSeconds: Int?): String? {
    if (seconds.any { it < 0 }) return ManualZoneDefaults.NEGATIVE_ERROR
    val limit = durationSeconds?.takeIf { it > 0 }?.let { it.toLong() + ManualZoneDefaults.DURATION_TOLERANCE_SECONDS }
        ?: return null
    return if (seconds.sumOf { it.toLong() } > limit) ManualZoneDefaults.SUM_ERROR else null
}

/** Быстрая заготовка ручных зон по типу тренировки. Только заполняет поля — спортсмен правит. */
enum class ManualZonePreset {
    /** «Лёгкая»: всё время в Z2. */
    EASY,

    /** «Длительная»: всё время в Z2. */
    LONG,

    /** «Восстановление»: всё время в Z1. */
    RECOVERY,

    /** «Темповая»: 30 % Z2, 70 % Z3. */
    TEMPO,

    /** «Интервалы»: разминка и заминка в Z1–Z2 (по 15 %), остальное Z4. */
    INTERVALS;

    companion object {
        /** Заготовка для типа тренировки; у типов без заготовки (техника, сила, старт, другое) — `null`. */
        fun forType(type: WorkoutType?): ManualZonePreset? = when (type) {
            WorkoutType.EASY -> EASY
            WorkoutType.LONG -> LONG
            WorkoutType.RECOVERY -> RECOVERY
            WorkoutType.TEMPO -> TEMPO
            WorkoutType.INTERVALS -> INTERVALS
            else -> null
        }
    }
}

/**
 * Минуты Z1..Z5 заготовки [preset] для тренировки длительностью [durationSeconds]. Всего минут — длительность,
 * округлённая до минуты половиной вверх; доли округляются так же, остаток уходит в основную зону заготовки, чтобы
 * сумма совпала с длительностью. Длительности нет — `null` (заготовка недоступна).
 */
fun manualZonePresetMinutes(preset: ManualZonePreset, durationSeconds: Int?): List<Int>? {
    val total = durationSeconds?.takeIf { it > 0 }?.let { Math.floorDiv(it + 30, 60) }?.takeIf { it > 0 } ?: return null
    fun share(percent: Int) = Math.floorDiv(total * percent + 50, 100)
    return when (preset) {
        ManualZonePreset.EASY, ManualZonePreset.LONG -> listOf(0, total, 0, 0, 0)
        ManualZonePreset.RECOVERY -> listOf(total, 0, 0, 0, 0)
        ManualZonePreset.TEMPO -> share(
            ManualZoneDefaults.TEMPO_Z2_PERCENT
        ).let { z2 -> listOf(0, z2, total - z2, 0, 0) }
        ManualZonePreset.INTERVALS -> {
            val z1 = share(ManualZoneDefaults.INTERVALS_Z1_PERCENT)
            val z2 = share(ManualZoneDefaults.INTERVALS_Z2_PERCENT)
            listOf(z1, z2, 0, total - z1 - z2, 0)
        }
    }
}

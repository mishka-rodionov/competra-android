package com.competra.domain.models.diary

/** Целевая интенсивность плановой тренировки: зона пульса или RPE. */
sealed interface TargetIntensity {

    /** Зона пульса 1–5 (как в `HeartRateZones`). */
    data class HeartRateZone(val zone: Int) : TargetIntensity {
        init {
            require(zone in ZONE_RANGE) { "zone $zone is out of $ZONE_RANGE" }
        }
    }

    /** Субъективная тяжесть 1–10. */
    data class Rpe(val value: Int) : TargetIntensity {
        init {
            require(value in RPE_RANGE) { "rpe $value is out of $RPE_RANGE" }
        }
    }

    companion object {
        /** Номера пульсовых зон. */
        val ZONE_RANGE = 1..5

        /** Шкала RPE. */
        val RPE_RANGE = 1..10

        /** Имя типа в API (`targetIntensityType`). */
        const val TYPE_HEART_RATE_ZONE = "HEART_RATE_ZONE"

        /** Имя типа в API (`targetIntensityType`). */
        const val TYPE_RPE = "RPE"

        /** Интенсивность из пары «тип, значение» API или Room; неизвестный тип или значение вне шкалы — `null`. */
        fun of(type: String?, value: Int?): TargetIntensity? = when {
            value == null -> null
            type == TYPE_HEART_RATE_ZONE && value in ZONE_RANGE -> HeartRateZone(value)
            type == TYPE_RPE && value in RPE_RANGE -> Rpe(value)
            else -> null
        }
    }
}

/** Тип для API и Room (`targetIntensityType`). */
val TargetIntensity.typeName: String
    get() = when (this) {
        is TargetIntensity.HeartRateZone -> TargetIntensity.TYPE_HEART_RATE_ZONE
        is TargetIntensity.Rpe -> TargetIntensity.TYPE_RPE
    }

/** Значение для API и Room (`targetIntensityValue`). */
val TargetIntensity.value: Int
    get() = when (this) {
        is TargetIntensity.HeartRateZone -> zone
        is TargetIntensity.Rpe -> value
    }

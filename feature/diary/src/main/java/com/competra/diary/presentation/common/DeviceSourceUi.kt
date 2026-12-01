package com.competra.diary.presentation.common

import com.competra.domain.diary.healthconnect.HealthConnectMapping
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutSourceLink

/**
 * Короткая подпись источника рядом с видом спорта в списке (спека `watch-sync.md`, раздел 4): «Garmin», «Polar»,
 * «Samsung Health»; `null` — тренировка не с часов.
 */
fun Workout.deviceSourceShortLabel(): String? =
    sourceApp?.takeIf { source?.isDevice == true }?.let { HealthConnectMapping.shortAppName(it) }

/** Тренировка с часов без RPE — значок «без RPE» в списке (решение 5 раздела 12). */
val Workout.needsDeviceRpe: Boolean get() = source?.isDevice == true && rpe == null

/**
 * Строка «Источник» в карточке: «Получено из Garmin Connect через Health Connect», «Импорт из файла», для тренировки,
 * куда дописаны часы, — «Дополнено из Polar Flow через Health Connect»; `null` — не показывать.
 */
fun Workout.sourceDetailText(links: List<WorkoutSourceLink>): String? {
    val app = sourceApp
    return when (source) {
        WorkoutSource.HEALTH_CONNECT -> "Получено из ${app ?: "приложения часов"} через Health Connect"
        WorkoutSource.POLAR -> "Получено из Polar Flow"
        WorkoutSource.FILE -> "Импорт из файла".let { base ->
            if (links.any { it.source == WorkoutSource.HEALTH_CONNECT } && app != null) "$base · есть в Health Connect ($app)" else base
        }
        else -> if (links.any { it.source == WorkoutSource.HEALTH_CONNECT }) {
            "Дополнено из ${app ?: "приложения часов"} через Health Connect"
        } else {
            null
        }
    }
}

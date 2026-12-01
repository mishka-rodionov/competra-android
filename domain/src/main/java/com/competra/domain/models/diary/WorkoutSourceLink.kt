package com.competra.domain.models.diary

/**
 * Внешний id тренировки у источника (таблица `workout_source_links`, спека `watch-sync.md`, разделы 6 и 10): у записи
 * Health Connect — `metadata.id`, у тренировки-старта — id участника соревнования. Одна тренировка на внешний id; у
 * объединённой тренировки связей несколько.
 */
data class WorkoutSourceLink(
    val source: WorkoutSource,
    val externalId: String
)

package com.competra.domain.models.diary.azimuth

/**
 * Настройки азимутной тренировки с экрана подготовки — передаются сервису записи.
 *
 * @property courseId Локальный id тренировочной дистанции.
 * @property mode Режим обратной связи.
 * @property corridorHalfWidthMeters Полуширина коридора, м.
 * @property cueChannel Канал сигналов.
 */
data class AzimuthSessionConfig(
    val courseId: Long,
    val mode: AzimuthMode,
    val corridorHalfWidthMeters: Int,
    val cueChannel: AzimuthCueChannel
)

package com.competra.ui

import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.azimuth.AzimuthSessionConfig
import kotlinx.coroutines.flow.SharedFlow

/**
 * Интерфейс для управления foreground-сервисом live-трекинга тренировки.
 * Используется из `:feature:diary` для старта/паузы/остановки без прямой зависимости
 * на Android-специфичные API (по образцу [CompetitionServiceController]).
 */
interface WorkoutTrackingController {
    val commands: SharedFlow<WorkoutTrackingCommand>
    suspend fun start(sportType: SportType)

    /**
     * Запуск азимутной тренировки по дистанции и настройкам [config]. Вид спорта всегда
     * [SportType.ORIENTEERING].
     */
    suspend fun startAzimuth(config: AzimuthSessionConfig)

    /** «Пропустить КП» в азимутной тренировке. */
    suspend fun skipControl()
    suspend fun pause()
    suspend fun resume()
    suspend fun stop(discard: Boolean = false)
}

sealed class WorkoutTrackingCommand {
    /** @property azimuth Настройки азимутной тренировки; null — обычная тренировка. */
    data class Start(val sportType: SportType, val azimuth: AzimuthSessionConfig? = null) : WorkoutTrackingCommand()
    data object SkipControl : WorkoutTrackingCommand()
    data object Pause : WorkoutTrackingCommand()
    data object Resume : WorkoutTrackingCommand()
    data class Stop(val discard: Boolean = false) : WorkoutTrackingCommand()
}

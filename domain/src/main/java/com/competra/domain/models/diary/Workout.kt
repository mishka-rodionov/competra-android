package com.competra.domain.models.diary

/**
 * Запись тренировочного дневника — общие для всех видов спорта поля.
 *
 * @property id Локальный идентификатор.
 * @property remoteId Идентификатор на сервере.
 * @property sportType Вид спорта.
 * @property status Запланирована или выполнена.
 * @property scheduledDate Дата, на которую запланирована тренировка (для [WorkoutStatus.PLANNED]).
 * @property startedAt Время начала выполненной тренировки.
 * @property durationSeconds Длительность тренировки в секундах.
 * @property distanceMeters Дистанция в метрах.
 * @property elevationGainMeters Набор высоты в метрах.
 * @property notes Произвольная заметка пользователя.
 * @property trackEncoded GPS-трек, закодированный [com.competra.domain.diary.TrackCodec] одной строкой.
 *   Общий для всех видов спорта (не в per-спорт Details). Null для тренировок без live-трекинга.
 * @property hrEncoded Пульс тренировки, закодированный [com.competra.domain.diary.HeartRateCodec].
 *   Null — тренировка без пульсометра.
 * @property avgHeartRate Средний пульс, уд/мин.
 * @property maxHeartRate Максимальный пульс, уд/мин.
 * @property isSynced Флаг синхронизации с сервером.
 * @property lastModified Время последнего локального изменения.
 * @property isDeleted Флаг пометки на удаление (soft-delete).
 * @property serverUpdatedAt Время последнего подтверждённого сервером изменения.
 * @property syncError Текст последней ошибки синхронизации.
 */
data class Workout(
    val id: Long = 0,
    val remoteId: Long? = null,
    val sportType: SportType,
    val status: WorkoutStatus,
    val scheduledDate: Long? = null,
    val startedAt: Long? = null,
    val durationSeconds: Int? = null,
    val distanceMeters: Int? = null,
    val elevationGainMeters: Int? = null,
    val notes: String? = null,
    val trackEncoded: String? = null,
    val hrEncoded: String? = null,
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

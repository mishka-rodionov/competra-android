package com.competra.domain.models.diary

import com.competra.domain.models.diary.azimuth.AzimuthMode

/**
 * Запись тренировочного дневника — общие для всех видов спорта поля.
 *
 * @property id Локальный идентификатор.
 * @property remoteId Идентификатор на сервере.
 * @property sportType Вид спорта.
 * @property status Выполнена или идёт сейчас ([WorkoutStatus.PLANNED] устарел — план теперь [PlannedSession]).
 * @property scheduledDate Дата, на которую запланирована тренировка (устаревший [WorkoutStatus.PLANNED]).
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
 * @property trainingKind Обычная или азимутная тренировка.
 * @property trainingCourseId Локальный id тренировочной дистанции азимутной тренировки.
 * @property azimuthMode Режим обратной связи азимутной тренировки.
 * @property corridorHalfWidthMeters Полуширина коридора азимутной тренировки, м.
 * @property medianGpsAccuracyMeters Медианная точность GPS за тренировку, м — для подстройки порогов азимута.
 * @property plannedSessionId Локальный id плановой тренировки, по которой выполнена эта; на сервер уходит
 *   серверный ([WorkoutWithDetails.plannedSessionRemoteId]). Одна плановая — не больше одной тренировки.
 * @property workoutType Тип тренировки; `null` — не указан.
 * @property rpe Субъективная тяжесть 1–10; `null` — не поставлена (тогда нагрузка sRPE не считается).
 * @property source Откуда тренировка; `null` — записана до этапа 3в.
 * @property externalId Внешний id основного источника: у тренировки-старта — id участника соревнования, у тренировки
 *   из Health Connect — id записи. Все внешние id — [WorkoutWithDetails.sourceLinks].
 * @property sourceApp Кто записал тренировку у источника: «Garmin Connect», «Polar Flow», «Samsung Health».
 * @property sourceCompetitionId Соревнование тренировки-старта — для ссылки «Результаты соревнования».
 * @property manualZoneSeconds Время по зонам, введённое вручную (этап 4е): пять секунд Z1..Z5; `null` — не введены.
 *   Учитывается только без пульса: есть [hrEncoded] — зоны по пульсу, ручные хранятся, но не считаются
 *   ([com.competra.domain.diary.zones.zoneTimeOf]).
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
    val trainingKind: TrainingKind = TrainingKind.REGULAR,
    val trainingCourseId: Long? = null,
    val azimuthMode: AzimuthMode? = null,
    val corridorHalfWidthMeters: Int? = null,
    val medianGpsAccuracyMeters: Double? = null,
    val plannedSessionId: Long? = null,
    val workoutType: WorkoutType? = null,
    val rpe: Int? = null,
    val source: WorkoutSource? = null,
    val externalId: String? = null,
    val sourceApp: String? = null,
    val sourceCompetitionId: String? = null,
    val manualZoneSeconds: List<Int>? = null,
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

/** Тренировка-старт из результатов соревнования Competra (создал или дополнил сервер). */
val Workout.isRaceFromCompetition: Boolean get() = source == WorkoutSource.COMPETITION

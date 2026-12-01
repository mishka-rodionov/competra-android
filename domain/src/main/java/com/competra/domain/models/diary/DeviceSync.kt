package com.competra.domain.models.diary

/** Доступность Health Connect на телефоне (`watch-sync.md`, раздел 5.1). */
enum class HealthConnectAvailability {
    /** Недоступен: Android 8 или флейвор без Health Connect (`huawei`) — блок на экране скрыт. */
    UNSUPPORTED,

    /** Нужно установить или обновить приложение Health Connect (Android 9–13). */
    NEEDS_INSTALL,

    /** Можно подключать. */
    AVAILABLE
}

/** Доступ к данным Health Connect, который выдал спортсмен (раздел 5.2). */
enum class HealthConnectAccess {
    /** Тренировки (`READ_EXERCISE`) — без него синхронизации нет. */
    EXERCISE,

    /** Маршрут (`READ_EXERCISE_ROUTES`). */
    ROUTES,

    /** Пульс (`READ_HEART_RATE`). */
    HEART_RATE,

    /** Дистанция и набор (`READ_DISTANCE`, `READ_ELEVATION_GAINED`). */
    DISTANCE,

    /** Каденс и мощность (необязательные). */
    CADENCE_POWER,

    /** Фоновое чтение (`READ_HEALTH_DATA_IN_BACKGROUND`). */
    BACKGROUND,

    /** История старше 30 дней (`READ_HEALTH_DATA_HISTORY`). */
    HISTORY
}

/** Категория ошибки синхронизации канала — `reason` события `diary_device_sync_failed` и `lastError` на сервере. */
enum class DeviceSyncError { NO_PERMISSION, ROUTE_CONSENT, TOKEN_REVOKED, NETWORK, PARSE_ERROR }

/**
 * Состояние Health Connect на этом телефоне (хранится в DataStore, на сервер уходит без токена — раздел 10.2).
 *
 * @property isConnected Спортсмен подключил Health Connect в «Часы и сервисы».
 * @property connectedAt Когда подключил, Unix ms.
 * @property lastSyncAt Последняя удачная синхронизация, Unix ms.
 * @property lastError Ошибка последней синхронизации; `null` — прошла.
 * @property skippedCount Пропущено записей при последней синхронизации (без длительности).
 * @property changesToken Токен изменений Health Connect (`getChangesToken`); `null` — следующее чтение полное, за 30 дней.
 * @property consentAt Согласие на данные с часов (раздел 8), Unix ms; `null` — не давалось.
 * @property isConsentSynced Согласие передано на сервер (`POST /api/user/device-sync-consent`).
 * @property historyLoadedAt Когда загружена история до года («Загрузить историю»).
 */
data class HealthConnectState(
    val isConnected: Boolean = false,
    val connectedAt: Long? = null,
    val lastSyncAt: Long? = null,
    val lastError: DeviceSyncError? = null,
    val skippedCount: Int = 0,
    val changesToken: String? = null,
    val consentAt: Long? = null,
    val isConsentSynced: Boolean = false,
    val historyLoadedAt: Long? = null
)

/**
 * Тренировка с часов, которая ждёт решения спортсмена: дубль тренировки телефона (`watch-sync.md`, решение 3). В
 * дневнике, нагрузке и на сервере её нет, пока не нажато «Объединить» или «Это разные».
 *
 * @property duplicateOfWorkoutId Локальный id тренировки телефона, в карточке которой — вопрос.
 */
data class DeviceWorkoutDraft(
    val device: DeviceWorkout,
    val duplicateOfWorkoutId: Long,
    val createdAt: Long
)

/**
 * Итог синхронизации Health Connect.
 *
 * @property createdIds Локальные id новых тренировок (для шторки «2 новые тренировки с часов»).
 * @property updatedCount Обновлено или дополнено тренировок.
 * @property draftsCount Отложено дублей тренировок телефона.
 * @property skippedCount Пропущено записей без длительности.
 * @property sourceAppKeys Ключи приложений новых тренировок (`garmin` / `polar` / `samsung` / `other`).
 * @property failure Почему синхронизация не прошла; `null` — прошла.
 */
data class HealthConnectSyncReport(
    val createdIds: List<Long> = emptyList(),
    val updatedCount: Int = 0,
    val draftsCount: Int = 0,
    val skippedCount: Int = 0,
    val sourceAppKeys: List<String> = emptyList(),
    val failure: DeviceSyncError? = null
)

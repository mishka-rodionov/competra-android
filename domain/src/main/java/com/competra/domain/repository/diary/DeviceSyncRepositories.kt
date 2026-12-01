package com.competra.domain.repository.diary

import com.competra.domain.diary.healthconnect.HcSessionData
import com.competra.domain.models.diary.DeviceSyncError
import com.competra.domain.models.diary.DeviceWorkoutDraft
import com.competra.domain.models.diary.HealthConnectAccess
import com.competra.domain.models.diary.HealthConnectAvailability
import com.competra.domain.models.diary.HealthConnectState
import com.competra.domain.models.diary.WorkoutSourceLink
import kotlinx.coroutines.flow.Flow

/** Изменения Health Connect по токену: новые и изменённые сессии и следующий токен; [isTokenExpired] — токен протух. */
data class HcChanges(val upserted: List<HcSessionData>, val nextToken: String?, val isTokenExpired: Boolean)

/**
 * Health Connect на телефоне (`:data:healthconnect`, спека `watch-sync.md`, раздел 5). Записи самой Competra не
 * возвращаются (раздел 5.3: «свои записи не читаем»).
 */
interface HealthConnectSource {

    /** Доступен ли Health Connect (флейвор, версия Android, установлен ли). */
    suspend fun availability(): HealthConnectAvailability

    /** Выданный доступ; без Health Connect — пусто. */
    suspend fun grantedAccess(): Set<HealthConnectAccess>

    /** Health Connect на телефоне умеет фоновое чтение (`FEATURE_READ_HEALTH_DATA_IN_BACKGROUND`). */
    suspend fun isBackgroundReadSupported(): Boolean

    /** Читать историю старше 30 дней Health Connect умеет (`FEATURE_READ_HEALTH_DATA_HISTORY`). */
    suspend fun isHistoryReadSupported(): Boolean

    /** Новый токен изменений сессий тренировок. */
    suspend fun changesToken(): String

    /** Сессии, начатые в `[fromMs, toMs)`, со всем, что к ним прочитано. */
    suspend fun readSessions(fromMs: Long, toMs: Long): List<HcSessionData>

    /** Изменения с [token] (все страницы). */
    suspend fun readChanges(token: String): HcChanges

    /** Одна сессия по id записи — после согласия на маршрут; `null` — записи нет. */
    suspend fun readSession(id: String): HcSessionData?

    /** Модель телефона для веба («Pixel 8»). */
    fun deviceLabel(): String
}

/** Состояние Health Connect этого телефона, новые тренировки для шторки и ждущие согласия маршруты (DataStore). */
interface HealthConnectStateRepository {

    fun observe(): Flow<HealthConnectState>

    suspend fun get(): HealthConnectState

    suspend fun update(transform: (HealthConnectState) -> HealthConnectState)

    /** Локальные id новых тренировок с часов, о которых ещё не спросили в шторке. */
    suspend fun newWorkoutIds(): Set<Long>

    suspend fun addNewWorkoutIds(ids: Collection<Long>)

    /** Шторка показана («Позже» или всё ответили) — до следующих новых тренировок не появится. */
    suspend fun clearNewWorkoutIds()

    /** Id записей Health Connect, чей маршрут ждёт согласия спортсмена («Есть маршрут — Загрузить»). */
    fun observeRouteConsentPending(): Flow<Set<String>>

    suspend fun addRouteConsentPending(externalIds: Collection<String>)

    suspend fun removeRouteConsentPending(externalId: String)

    /** Подсказка «Тренировки с часов можно получать автоматически» скрыта. */
    fun observeHintDismissed(): Flow<Boolean>

    suspend fun dismissHint()
}

/** Черновики тренировок с часов и надгробия удалённых записей (Room, `:data:local`). */
interface DeviceWorkoutLocalRepository {

    fun observeDrafts(): Flow<List<DeviceWorkoutDraft>>

    suspend fun getDrafts(): List<DeviceWorkoutDraft>

    suspend fun saveDraft(draft: DeviceWorkoutDraft)

    suspend fun deleteDraft(link: WorkoutSourceLink)

    /** Черновики, привязанные к удалённой тренировке телефона, убираются вместе с ней. */
    suspend fun deleteDraftsFor(workoutId: Long)

    /** Записи, которые спортсмен удалил (тренировки уже нет в Room) — не импортировать снова. */
    suspend fun getDismissedLinks(): Set<WorkoutSourceLink>

    suspend fun rememberDismissed(links: Collection<WorkoutSourceLink>)
}

/** «Часы и сервисы» на сервере (`watch-sync.md`, раздел 10.2). */
interface DeviceConnectionRemoteRepository {

    /** `POST /api/user/device-sync-consent`; ответ — время согласия на сервере. */
    suspend fun giveConsent(): Result<Long?>

    /** `DELETE /api/user/device-sync-consent` — отключает все каналы на сервере. */
    suspend fun revokeConsent(): Result<Unit>

    /** `PUT /api/diary/connections/health-connect`. */
    suspend fun reportHealthConnect(
        isError: Boolean,
        lastSyncAt: Long?,
        lastError: DeviceSyncError?,
        deviceLabel: String,
        skippedCount: Int
    ): Result<Unit>

    /** `DELETE /api/diary/connections/health-connect`. */
    suspend fun disconnectHealthConnect(): Result<Unit>
}

package com.competra.core.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.domain.diary.healthconnect.HcRoute
import com.competra.domain.diary.healthconnect.HealthConnectImporter
import com.competra.domain.models.diary.DeviceSyncError
import com.competra.domain.models.diary.HealthConnectAccess
import com.competra.domain.models.diary.HealthConnectSyncReport
import com.competra.domain.repository.diary.DeviceConnectionRemoteRepository
import com.competra.domain.repository.diary.HealthConnectSource
import com.competra.domain.repository.diary.HealthConnectStateRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/**
 * Health Connect в дневнике (спека `watch-sync.md`, раздел 5.3): подключение и отключение, синхронизация (при открытии
 * «Дневника», по кнопке и раз в час в фоне — [HealthConnectSyncWorker], только с фоновым разрешением), согласие и
 * состояние для веба на сервере, аналитика раздела 11. Один прогон за раз.
 */
class HealthConnectSyncRunner(
    private val context: Context,
    private val importer: HealthConnectImporter,
    private val source: HealthConnectSource,
    private val state: HealthConnectStateRepository,
    private val remote: DeviceConnectionRemoteRepository,
    private val analytics: AnalyticsTracker,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val mutex = Mutex()

    /** Согласие на данные с часов (экран согласия, раздел 8); на сервер уходит сразу или при следующей синхронизации. */
    suspend fun giveConsent() {
        state.update { it.copy(consentAt = it.consentAt ?: clock(), isConsentSynced = false) }
        syncConsent()
    }

    /** Подключить после выдачи разрешений: первое чтение за 30 дней. */
    suspend fun connect(): HealthConnectSyncReport {
        state.update { it.copy(
            isConnected = true,
            connectedAt = it.connectedAt ?: clock(),
            changesToken = null,
            lastError = null
        ) }
        analytics.trackEvent(AnalyticsEvent.DiaryDeviceConnected(PROVIDER))
        schedule()
        return sync()
    }

    /** Отключить: тренировки остаются, следующее подключение прочитает 30 дней с дедупликацией. */
    suspend fun disconnect() {
        state.update { it.copy(
            isConnected = false,
            connectedAt = null,
            changesToken = null,
            lastError = null,
            lastSyncAt = null
        ) }
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
        analytics.trackEvent(
            AnalyticsEvent.DiaryDeviceDisconnected(PROVIDER, AnalyticsEvent.DiaryDeviceDisconnectedBy.USER)
        )
        remote.disconnectHealthConnect().onFailure { Log.w(TAG, "Disconnect not reported: ${it.message}") }
    }

    /** Отозвать согласие — отключаются все каналы (раздел 8); полученные тренировки остаются. */
    suspend fun revokeConsent(): Result<Unit> {
        if (state.get().isConnected) disconnect()
        state.update { it.copy(consentAt = null, isConsentSynced = false) }
        return remote.revokeConsent()
    }

    /** Синхронизировать сейчас; [mode] — обычная или «Загрузить историю». */
    suspend fun sync(
        mode: HealthConnectImporter.Mode = HealthConnectImporter.Mode.INCREMENTAL
    ): HealthConnectSyncReport = mutex.withLock {
        val before = state.get()
        if (!before.isConnected) return@withLock HealthConnectSyncReport()
        val report = importer.sync(mode)
        // Разрешение на маршруты могли выдать в настройках Health Connect — ответа приложению тогда нет. Тренировки,
        // ждавшие согласия на маршрут, дочитываются при каждой синхронизации, как только маршруты доступны.
        val tracks = if (report.failure == null) reloadPendingRoutesLocked() else 0
        if (report.createdIds.isNotEmpty() || report.updatedCount > 0 || tracks > 0) WorkoutSyncBootstrap.enqueue(
                context
            )
        track(report, before.lastError)
        syncConsent()
        reportState()
        report
    }

    /** Маршрут, на который спортсмен дал согласие («Есть маршрут — Загрузить»), дописывается в тренировку. */
    suspend fun reloadRoute(externalId: String): Boolean = mutex.withLock {
        reloadRouteLocked(externalId).also { if (it) WorkoutSyncBootstrap.enqueue(context) }
    }

    /** Под [mutex]: перечитать сессию и дописать трек; маршрут так и не пришёл — запись остаётся в ожидании. */
    private suspend fun reloadRouteLocked(externalId: String): Boolean {
        val data = source.readSession(externalId) ?: run {
            // Записи больше нет в Health Connect — ждать нечего.
            state.removeRouteConsentPending(externalId)
            return false
        }
        if (data.session.route !is HcRoute.Points) return false
        state.removeRouteConsentPending(externalId)
        return importer.importSessions(listOf(data)).updatedCount > 0
    }

    /**
     * Дописать маршруты всех тренировок, которые ждали согласия, — после выдачи `READ_EXERCISE_ROUTES`. Возвращает,
     * сколько тренировок получили трек.
     */
    suspend fun reloadPendingRoutes(): Int = mutex.withLock {
        reloadPendingRoutesLocked().also { if (it > 0) WorkoutSyncBootstrap.enqueue(context) }
    }

    private suspend fun reloadPendingRoutesLocked(): Int {
        val pending = state.observeRouteConsentPending().first()
        if (pending.isEmpty() || HealthConnectAccess.ROUTES !in source.grantedAccess()) return 0
        return pending.count { reloadRouteLocked(it) }
    }

    /** Периодический фоновый синк — только при фоновом разрешении (раздел 5.2), иначе синк при открытии приложения. */
    suspend fun schedule() {
        val canRunInBackground = state.get().isConnected &&
            HealthConnectAccess.BACKGROUND in source.grantedAccess() && source.isBackgroundReadSupported()
        val workManager = WorkManager.getInstance(context)
        if (!canRunInBackground) {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<HealthConnectSyncWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private fun track(report: HealthConnectSyncReport, previousError: DeviceSyncError?) {
        val failure = report.failure
        if (failure != null) {
            // Одна и та же ошибка каждый час в фоне — одно событие.
            if (failure != previousError) analytics.trackEvent(
                    AnalyticsEvent.DiaryDeviceSyncFailed(PROVIDER, failure.toAnalytics())
                )
            return
        }
        if (report.createdIds.isEmpty()) return
        val app = report.sourceAppKeys.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        analytics.trackEvent(
            AnalyticsEvent.DiaryDeviceSyncFinished(
                provider = PROVIDER,
                workoutsCount = AnalyticsEvent.DiaryDeviceWorkoutsCount.of(report.createdIds.size),
                sourceApp = AnalyticsEvent.DiaryDeviceSourceApp.entries.firstOrNull { it.name.lowercase() == app }
                    ?: AnalyticsEvent.DiaryDeviceSourceApp.OTHER
            )
        )
    }

    private suspend fun syncConsent() {
        val current = state.get()
        if (current.consentAt == null || current.isConsentSynced) return
        remote.giveConsent()
            .onSuccess { state.update { it.copy(isConsentSynced = true) } }
            .onFailure { Log.w(TAG, "Consent not synced: ${it.message}") }
    }

    /** Состояние для веба; без согласия на сервере сервер ответит 403 — повторим в следующий раз. */
    private suspend fun reportState() {
        val current = state.get()
        if (!current.isConnected || !current.isConsentSynced) return
        remote.reportHealthConnect(
            isError = current.lastError != null,
            lastSyncAt = current.lastSyncAt,
            lastError = current.lastError,
            deviceLabel = source.deviceLabel(),
            skippedCount = current.skippedCount
        ).onFailure { Log.w(TAG, "State not reported: ${it.message}") }
    }

    private fun DeviceSyncError.toAnalytics(): AnalyticsEvent.DiaryDeviceSyncFailReason = when (this) {
        DeviceSyncError.NO_PERMISSION -> AnalyticsEvent.DiaryDeviceSyncFailReason.NO_PERMISSION
        DeviceSyncError.ROUTE_CONSENT -> AnalyticsEvent.DiaryDeviceSyncFailReason.ROUTE_CONSENT
        DeviceSyncError.TOKEN_REVOKED -> AnalyticsEvent.DiaryDeviceSyncFailReason.TOKEN_REVOKED
        DeviceSyncError.NETWORK -> AnalyticsEvent.DiaryDeviceSyncFailReason.NETWORK
        DeviceSyncError.PARSE_ERROR -> AnalyticsEvent.DiaryDeviceSyncFailReason.PARSE_ERROR
    }

    companion object {
        private const val TAG = "HealthConnectSync"
        private const val PERIODIC_WORK_NAME = "HealthConnectSyncWorker"
        private val PROVIDER = AnalyticsEvent.DiaryDeviceProvider.HEALTH_CONNECT
    }
}

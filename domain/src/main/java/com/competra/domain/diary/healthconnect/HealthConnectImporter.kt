package com.competra.domain.diary.healthconnect

import com.competra.domain.diary.fileimport.DeviceMergeDecision
import com.competra.domain.diary.fileimport.DeviceWorkoutMerge
import com.competra.domain.diary.fileimport.fillInto
import com.competra.domain.diary.fileimport.mergeFromOtherChannel
import com.competra.domain.diary.fileimport.toNewWorkout
import com.competra.domain.diary.fileimport.updateLinked
import com.competra.domain.models.diary.DeviceSyncError
import com.competra.domain.models.diary.DeviceWorkoutDraft
import com.competra.domain.models.diary.HealthConnectAccess
import com.competra.domain.models.diary.HealthConnectAvailability
import com.competra.domain.models.diary.HealthConnectSyncReport
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.repository.diary.DeviceWorkoutLocalRepository
import com.competra.domain.repository.diary.HealthConnectSource
import com.competra.domain.repository.diary.HealthConnectStateRepository
import com.competra.domain.repository.diary.WorkoutLocalRepository
import kotlinx.coroutines.CancellationException

/**
 * Синхронизация Health Connect → дневник (спека `watch-sync.md`, разделы 5.3 и 6): чтение сессий (первый раз — за
 * 30 дней, дальше — по токену изменений, протухший токен — снова за 30 дней), сборка тренировок
 * ([HealthConnectWorkoutBuilder]) и сопоставление с дневником ([DeviceWorkoutMerge]). Новые и изменённые тренировки
 * помечаются несинхронизированными — их выгрузит обычный синк тренировок. Удалённые у источника записи дневник не
 * трогают.
 */
class HealthConnectImporter(
    private val source: HealthConnectSource,
    private val workouts: WorkoutLocalRepository,
    private val devices: DeviceWorkoutLocalRepository,
    private val state: HealthConnectStateRepository,
    private val clock: () -> Long = System::currentTimeMillis
) {

    /** Что читать. */
    enum class Mode {
        /** По токену изменений (или за 30 дней, если токена нет). */
        INCREMENTAL,

        /** «Загрузить историю» — за год (нужен доступ [HealthConnectAccess.HISTORY]). */
        HISTORY
    }

    /** Синхронизировать; не подключённый Health Connect — ничего не делает. */
    suspend fun sync(mode: Mode = Mode.INCREMENTAL): HealthConnectSyncReport {
        val current = state.get()
        if (!current.isConnected) return HealthConnectSyncReport()
        if (source.availability() != HealthConnectAvailability.AVAILABLE) return fail(DeviceSyncError.NO_PERMISSION)
        val access = source.grantedAccess()
        if (HealthConnectAccess.EXERCISE !in access) return fail(DeviceSyncError.NO_PERMISSION)
        if (mode == Mode.HISTORY && HealthConnectAccess.HISTORY !in access) return fail(DeviceSyncError.NO_PERMISSION)

        val now = clock()
        val (sessions, token) = try {
            read(mode, current.changesToken, now)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return fail(DeviceSyncError.PARSE_ERROR)
        }
        val report = apply(sessions)
        state.update {
            it.copy(
                lastSyncAt = now,
                lastError = null,
                skippedCount = report.skippedCount,
                changesToken = token ?: it.changesToken,
                historyLoadedAt = if (mode == Mode.HISTORY) now else it.historyLoadedAt
            )
        }
        if (report.createdIds.isNotEmpty()) state.addNewWorkoutIds(report.createdIds)
        return report
    }

    /** Сессии и токен для следующего раза. Токен берётся до чтения — изменения во время чтения не потеряются. */
    private suspend fun read(mode: Mode, token: String?, now: Long): Pair<List<HcSessionData>, String?> {
        if (mode == Mode.HISTORY) {
            val next = source.changesToken()
            return source.readSessions(now - HISTORY_MS, now) to next
        }
        if (token != null) {
            val changes = source.readChanges(token)
            if (!changes.isTokenExpired) return changes.upserted to changes.nextToken
        }
        val next = source.changesToken()
        return source.readSessions(now - FIRST_READ_MS, now) to next
    }

    /**
     * Сопоставить уже прочитанные сессии без токена — например, сессию после согласия на её маршрут. Состояние
     * синхронизации не меняется, новые тренировки попадают в шторку.
     */
    suspend fun importSessions(sessions: List<HcSessionData>): HealthConnectSyncReport =
        apply(sessions).also { if (it.createdIds.isNotEmpty()) state.addNewWorkoutIds(it.createdIds) }

    /** Сопоставить сессии с дневником и сохранить. */
    private suspend fun apply(sessions: List<HcSessionData>): HealthConnectSyncReport {
        val existing = workouts.getAllIncludingDeleted().toMutableList()
        val dismissed = devices.getDismissedLinks()
        val drafts = devices.getDrafts().associateBy { it.device.link }
        val created = mutableListOf<Long>()
        val appKeys = mutableListOf<String>()
        val routePending = mutableListOf<String>()
        var updated = 0
        var drafted = 0
        var skipped = 0

        for (data in sessions.sortedBy { it.session.startMs }) {
            val device = when (val built = HealthConnectWorkoutBuilder.build(data)) {
                is HcBuildResult.Skipped -> {
                    skipped++
                    continue
                }
                is HcBuildResult.Built -> built.workout
            }
            // Уже ждёт решения в карточке — обновляем черновик.
            drafts[device.link]?.let { draft ->
                devices.saveDraft(draft.copy(device = device))
                continue
            }
            when (val decision = DeviceWorkoutMerge.decide(device, existing, dismissed)) {
                DeviceMergeDecision.Dismissed -> Unit
                DeviceMergeDecision.CreateNew -> {
                    val saved = workouts.saveWorkout(device.toNewWorkout()).getOrNull() ?: continue
                    existing += saved
                    created += saved.workout.id
                    appKeys += device.sourceAppKey
                    if (device.routeConsentRequired) routePending += device.link.externalId
                }
                is DeviceMergeDecision.UpdateLinked -> {
                    if (replace(existing, decision.existing, device.updateLinked(decision.existing))) updated++
                    if (device.routeConsentRequired && decision.existing.workout.trackEncoded == null) routePending += device.link.externalId
                }
                is DeviceMergeDecision.AutoFill -> {
                    if (replace(existing, decision.existing, device.fillInto(decision.existing))) updated++
                    if (device.routeConsentRequired && decision.existing.workout.trackEncoded == null) routePending += device.link.externalId
                }
                is DeviceMergeDecision.OtherChannel -> {
                    if (replace(
                            existing,
                            decision.existing,
                            device.mergeFromOtherChannel(decision.existing, decision.replaceData)
                        )) updated++
                }
                is DeviceMergeDecision.AskUser -> {
                    devices.saveDraft(
                        DeviceWorkoutDraft(
                            device = device,
                            duplicateOfWorkoutId = decision.existing.workout.id,
                            createdAt = clock()
                        )
                    )
                    drafted++
                }
            }
        }
        if (routePending.isNotEmpty()) state.addRouteConsentPending(routePending)
        return HealthConnectSyncReport(
            createdIds = created,
            updatedCount = updated,
            draftsCount = drafted,
            skippedCount = skipped,
            sourceAppKeys = appKeys
        )
    }

    /** Сохраняет [merged] вместо [old], если что-то изменилось; `true` — сохранено. */
    private suspend fun replace(
        existing: MutableList<WorkoutWithDetails>,
        old: WorkoutWithDetails,
        merged: WorkoutWithDetails
    ): Boolean {
        if (merged == old) return false
        workouts.updateWorkout(merged).getOrNull() ?: return false
        val index = existing.indexOf(old)
        if (index >= 0) existing[index] = merged
        return true
    }

    private suspend fun fail(error: DeviceSyncError): HealthConnectSyncReport {
        state.update { it.copy(lastError = error) }
        return HealthConnectSyncReport(failure = error)
    }

    private companion object {
        const val DAY_MS = 24L * 3600 * 1000

        /** Сколько отдаёт Health Connect без доступа к истории. */
        const val FIRST_READ_MS = 30L * DAY_MS

        /** «Загрузить историю» — до года. */
        const val HISTORY_MS = 365L * DAY_MS
    }
}

package com.competra.core.sync

import android.util.Log
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.repository.diary.DeviceWorkoutLocalRepository
import com.competra.domain.repository.diary.PlannedSessionLocalRepository
import com.competra.domain.repository.diary.TrainingCourseLocalRepository
import com.competra.domain.repository.diary.WorkoutLocalRepository
import com.competra.domain.repository.diary.WorkoutRemoteRepository
import java.io.IOException

/**
 * Оркестрирует выгрузку локальных изменений тренировочного дневника на сервер.
 *
 * В отличие от [SyncOrchestrator] (`:feature:center`), здесь нет конфликт-резолвинга —
 * тренировки всегда однопользовательские, поэтому сервер просто перезаписывает запись
 * (last-write-wins), а не бросает 409.
 *
 * Pipeline: тренировочные дистанции ([TrainingCourseSyncOrchestrator]) → сезоны и блоки ([SeasonSyncOrchestrator]) → шаблоны недели ([PlanTemplateSyncOrchestrator]) → плановые тренировки
 * ([PlannedSessionSyncOrchestrator]) → push unsynced → pull remote changes → soft-delete. Тренировка хранит
 * локальные id дистанции и плановой, на сервер уходят серверные — перевод в обе стороны здесь.
 *
 * Pull запрашивает тренировки вместе с надгробиями удалённых (`includeDeleted`): тренировка, удалённая
 * в вебе, стирается и на телефоне.
 *
 * @throws IOException пробрасывается transient-ошибка для перезапуска Worker'а через backoff.
 */
class WorkoutSyncOrchestrator(
    private val localRepository: WorkoutLocalRepository,
    private val remoteRepository: WorkoutRemoteRepository,
    private val courseSync: TrainingCourseSyncOrchestrator,
    private val courseLocalRepository: TrainingCourseLocalRepository,
    private val plannedSessionSync: PlannedSessionSyncOrchestrator,
    private val plannedSessionLocalRepository: PlannedSessionLocalRepository,
    private val seasonSync: SeasonSyncOrchestrator,
    private val templateSync: PlanTemplateSyncOrchestrator,
    private val deviceWorkouts: DeviceWorkoutLocalRepository
) {

    suspend fun syncAll() {
        var transientFailure = courseSync.sync()
        transientFailure = transientFailure or seasonSync.sync()
        transientFailure = transientFailure or templateSync.sync()
        transientFailure = transientFailure or plannedSessionSync.sync()
        transientFailure = transientFailure or pushUnsynced()
        transientFailure = transientFailure or pullRemote()
        transientFailure = transientFailure or syncDeletes()

        if (transientFailure) {
            throw IOException("Transient workout sync error")
        }
    }

    private suspend fun pushUnsynced(): Boolean {
        // Азимутная тренировка ждёт, пока её дистанция получит серверный id (иначе на сервере
        // тренировка останется без дистанции и веб не покажет разбор); дистанцию с постоянной
        // ошибкой синка не ждём.
        // Так же тренировка по плану ждёт серверный id своей плановой.
        val unsynced = localRepository.getUnsyncedWorkouts()
            .mapNotNull { it.withCourseRemoteIdOrNull()?.withPlanRemoteIdOrNull() }
        if (unsynced.isEmpty()) return false

        val result = remoteRepository.saveWorkouts(unsynced)
        return when (val error = result.exceptionOrNull()) {
            null -> {
                result.getOrThrow().forEach { saved ->
                    // Тренировка удалена на сервере (в вебе) — удаление побеждает.
                    if (saved.workout.isDeleted) localRepository.purgeWorkoutLocally(saved.workout.id)
                    else localRepository.updateWorkout(saved, markUnsynced = false)
                }
                false
            }
            is IOException -> {
                Log.w(TAG, "Transient push failure: ${error.message}")
                true
            }
            else -> {
                Log.w(TAG, "Permanent push error: ${error.message}")
                unsynced.forEach {
                    localRepository.updateWorkout(
                        it.copy(workout = it.workout.copy(syncError = error.message)),
                        markUnsynced = false
                    )
                }
                false
            }
        }
    }

    private suspend fun pullRemote(): Boolean {
        val result = remoteRepository.getWorkouts()
        return when (val error = result.exceptionOrNull()) {
            null -> {
                val remoteWorkouts = result.getOrThrow()
                // С локально удалёнными: иначе тренировка, удалённая на телефоне, но ещё не удалённая на
                // сервере, вставилась бы заново дублем до syncDeletes.
                val localByRemoteId = localRepository.getAllIncludingDeleted()
                    .filter { it.workout.remoteId != null }
                    .associateBy { it.workout.remoteId }

                remoteWorkouts.map { it.withCourseLocalId().withPlanLocalId() }.forEach { remote ->
                    val existingLocal = localByRemoteId[remote.workout.remoteId]
                    if (remote.workout.isDeleted) {
                        if (existingLocal != null) localRepository.purgeWorkoutLocally(existingLocal.workout.id)
                        // Тренировка с часов, удалённая в вебе или на другом телефоне, не вернётся из Health Connect.
                        deviceWorkouts.rememberDismissed(remote.sourceLinks.filter { it.source.isDevice })
                        return@forEach
                    }
                    // Удаление на телефоне ещё не выгружено — его отправит syncDeletes.
                    if (existingLocal?.workout?.isDeleted == true) return@forEach
                    // Несинхронизированную локальную правку (например, привязку к ещё не выгруженной плановой
                    // или RPE) не затираем — она уйдёт следующим push, как у дистанций и плановых.
                    if (existingLocal != null && !existingLocal.workout.isSynced) return@forEach
                    if (existingLocal != null) {
                        localRepository.updateWorkout(
                            remote.withLocalId(existingLocal.workout.id).keepingSourceOf(existingLocal),
                            markUnsynced = false
                        )
                    } else {
                        localRepository.saveWorkout(remote, markUnsynced = false)
                    }
                }
                false
            }
            is IOException -> {
                Log.w(TAG, "Transient pull failure: ${error.message}")
                true
            }
            else -> {
                Log.w(TAG, "Permanent pull error: ${error.message}")
                false
            }
        }
    }

    /**
     * Серверный id дистанции азимутной тренировки — для запроса; `null` — дистанция ещё не выгружена,
     * тренировку отправим следующим синком.
     */
    private suspend fun WorkoutWithDetails.withCourseRemoteIdOrNull(): WorkoutWithDetails? {
        val courseId = workout.trainingCourseId ?: return this
        val course = courseLocalRepository.getById(courseId) ?: return this
        if (course.remoteId == null && course.syncError == null && !course.isDeleted) return null
        return copy(trainingCourseRemoteId = course.remoteId)
    }

    /** Локальный id дистанции по серверному из ответа. */
    private suspend fun WorkoutWithDetails.withCourseLocalId(): WorkoutWithDetails {
        val remoteId = trainingCourseRemoteId ?: return this
        val localId = courseLocalRepository.getByRemoteId(remoteId)?.id ?: return this
        return copy(workout = workout.copy(trainingCourseId = localId))
    }

    /**
     * Серверный id плановой — для запроса; `null` — плановая ещё не выгружена, тренировку отправим следующим
     * синком. Плановую с постоянной ошибкой синка или удалённую не ждём.
     */
    private suspend fun WorkoutWithDetails.withPlanRemoteIdOrNull(): WorkoutWithDetails? {
        val planId = workout.plannedSessionId ?: return this
        val plan = plannedSessionLocalRepository.getById(planId) ?: return copy(plannedSessionRemoteId = null)
        if (plan.remoteId == null && plan.syncError == null && !plan.isDeleted) return null
        return copy(plannedSessionRemoteId = plan.remoteId.takeIf { !plan.isDeleted })
    }

    /** Локальный id плановой по серверному из ответа (pull идёт после синка плана, плановые уже в Room). */
    private suspend fun WorkoutWithDetails.withPlanLocalId(): WorkoutWithDetails {
        val remoteId = plannedSessionRemoteId ?: return copy(workout = workout.copy(plannedSessionId = null))
        val localId = plannedSessionLocalRepository.getByRemoteId(remoteId)?.id
        return copy(workout = workout.copy(plannedSessionId = localId))
    }

    /**
     * Источник, приложение-источник и внешний id, которых сервер не вернул (eSport до watch-sync И1 их не знает), берутся
     * из локальной записи — иначе тренировка с часов теряла бы подпись и связь с записью Health Connect.
     */
    private fun WorkoutWithDetails.keepingSourceOf(local: WorkoutWithDetails): WorkoutWithDetails = copy(
        workout = workout.copy(
            source = workout.source ?: local.workout.source,
            sourceApp = workout.sourceApp ?: local.workout.sourceApp,
            externalId = workout.externalId ?: local.workout.externalId
        )
    )

    private fun WorkoutWithDetails.withLocalId(localId: Long): WorkoutWithDetails = copy(
        workout = workout.copy(id = localId),
        runDetails = runDetails?.copy(workoutId = localId),
        bikeDetails = bikeDetails?.copy(workoutId = localId),
        skiDetails = skiDetails?.copy(workoutId = localId)
    )

    private suspend fun syncDeletes(): Boolean {
        val marked = localRepository.getWorkoutsMarkedForDeletion()
        var transient = false
        for (workout in marked) {
            val remoteId = workout.workout.remoteId
            if (remoteId == null) {
                localRepository.purgeWorkoutLocally(workout.workout.id)
                continue
            }
            val response = remoteRepository.deleteWorkoutRemotely(remoteId)
            transient = transient or when (val error = response.exceptionOrNull()) {
                null -> {
                    localRepository.purgeWorkoutLocally(workout.workout.id)
                    false
                }
                is IOException -> {
                    Log.w(TAG, "Transient delete failure for workout ${workout.workout.id}: ${error.message}")
                    true
                }
                else -> {
                    // 404/4xx: считаем за «уже удалено» и чистим локалку, чтобы не зацикливаться.
                    Log.w(TAG, "Permanent delete error for workout ${workout.workout.id}: ${error.message} — purging locally")
                    localRepository.purgeWorkoutLocally(workout.workout.id)
                    false
                }
            }
        }
        return transient
    }

    companion object {
        private const val TAG = "WorkoutSyncOrchestrator"
    }
}

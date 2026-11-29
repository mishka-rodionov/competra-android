package com.competra.core.sync

import android.util.Log
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.repository.diary.PlannedSessionLocalRepository
import com.competra.domain.repository.diary.PlannedSessionRemoteRepository
import com.competra.domain.repository.diary.TrainingCourseLocalRepository
import java.io.IOException

/**
 * Синк плановых тренировок — в том же воркере, что и тренировки: после дистанций азимута (плановой нужен
 * серверный id своей дистанции) и **до** тренировок (тренировке нужен серверный id своей плановой).
 *
 * По образцу [TrainingCourseSyncOrchestrator]: без конфликт-резолвинга (last-write-wins), удаление мягкое.
 * Push несинхронизированных (удалённые — DELETE, остальные — upsert) → pull всех, включая удалённые:
 * удалённая на сервере плановая стирается локально вместе со ссылками тренировок на неё.
 *
 * @return true — была transient-ошибка, воркер перезапустится через backoff.
 */
class PlannedSessionSyncOrchestrator(
    private val localRepository: PlannedSessionLocalRepository,
    private val remoteRepository: PlannedSessionRemoteRepository,
    private val courseLocalRepository: TrainingCourseLocalRepository
) {

    suspend fun sync(): Boolean {
        var transient = pushUnsynced()
        transient = transient or pullRemote()
        return transient
    }

    private suspend fun pushUnsynced(): Boolean {
        val unsynced = localRepository.getUnsynced()
        if (unsynced.isEmpty()) return false
        var transient = false

        for (session in unsynced.filter { it.isDeleted }) {
            val remoteId = session.remoteId
            if (remoteId == null) {
                localRepository.purge(session.id)
                continue
            }
            val error = remoteRepository.deleteSession(remoteId).exceptionOrNull()
            transient = transient or when (error) {
                null -> {
                    localRepository.purge(session.id)
                    false
                }
                is IOException -> true
                else -> {
                    // 404/4xx: считаем за «уже удалено», чтобы не зацикливаться.
                    Log.w(TAG, "Permanent delete error for planned session ${session.id}: ${error.message} — purging locally")
                    localRepository.purge(session.id)
                    false
                }
            }
        }

        // Плановая азимута ждёт, пока её дистанция получит серверный id (дистанцию с ошибкой синка не ждём).
        val toSave = unsynced.filterNot { it.isDeleted }.mapNotNull { it.withCourseRemoteIdOrNull() }
        if (toSave.isEmpty()) return transient
        val result = remoteRepository.saveSessions(toSave)
        return transient or when (val error = result.exceptionOrNull()) {
            null -> {
                result.getOrThrow().forEach { saved ->
                    // Плановая удалена на сервере (в вебе) — удаление побеждает.
                    if (saved.isDeleted) localRepository.purge(saved.id) else localRepository.save(saved, markUnsynced = false)
                }
                false
            }
            is IOException -> {
                Log.w(TAG, "Transient push failure: ${error.message}")
                true
            }
            else -> {
                Log.w(TAG, "Permanent push error: ${error.message}")
                toSave.forEach { localRepository.save(it.copy(syncError = error.message), markUnsynced = false) }
                false
            }
        }
    }

    private suspend fun pullRemote(): Boolean {
        val result = remoteRepository.getSessions()
        return when (val error = result.exceptionOrNull()) {
            null -> {
                val localByRemoteId = localRepository.getAll().filter { it.remoteId != null }.associateBy { it.remoteId }
                result.getOrThrow().forEach { remote ->
                    val local = localByRemoteId[remote.remoteId]
                    if (remote.isDeleted) {
                        if (local != null) localRepository.purge(local.id)
                        return@forEach
                    }
                    // Несинхронизированную локальную правку не затираем — она уйдёт следующим push.
                    if (local != null && !local.isSynced) return@forEach
                    localRepository.save(remote.withCourseLocalId().copy(id = local?.id ?: 0L), markUnsynced = false)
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

    /** Серверный id дистанции для запроса; `null` — дистанция ещё не выгружена, плановую отправим позже. */
    private suspend fun PlannedSession.withCourseRemoteIdOrNull(): PlannedSession? {
        val courseId = trainingCourseId ?: return this
        val course = courseLocalRepository.getById(courseId) ?: return copy(trainingCourseRemoteId = null)
        if (course.remoteId == null && course.syncError == null && !course.isDeleted) return null
        return copy(trainingCourseRemoteId = course.remoteId)
    }

    /** Локальный id дистанции по серверному из ответа. */
    private suspend fun PlannedSession.withCourseLocalId(): PlannedSession {
        val remoteId = trainingCourseRemoteId ?: return copy(trainingCourseId = null)
        return copy(trainingCourseId = courseLocalRepository.getByRemoteId(remoteId)?.id)
    }

    private companion object {
        const val TAG = "PlannedSessionSync"
    }
}

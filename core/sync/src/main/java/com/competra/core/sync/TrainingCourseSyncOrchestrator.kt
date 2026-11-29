package com.competra.core.sync

import android.util.Log
import com.competra.domain.repository.diary.TrainingCourseLocalRepository
import com.competra.domain.repository.diary.TrainingCourseRemoteRepository
import java.io.IOException

/**
 * Синк тренировочных дистанций азимутной тренировки — рядом с [WorkoutSyncOrchestrator] и в том же
 * воркере, **перед** тренировками: тренировке на сервер нужен серверный id её дистанции.
 *
 * Как и у тренировок, без конфликт-резолвинга (last-write-wins): push несинхронизированных
 * (включая мягко удалённые — для них DELETE) → pull. Удалённые дистанции локально не стираются:
 * по ним остаются разборы тренировок.
 *
 * @return true — была transient-ошибка, воркер перезапустится через backoff.
 */
class TrainingCourseSyncOrchestrator(
    private val localRepository: TrainingCourseLocalRepository,
    private val remoteRepository: TrainingCourseRemoteRepository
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

        // Удалённые: на сервер — DELETE, если дистанция туда уже попала.
        for (course in unsynced.filter { it.isDeleted }) {
            val remoteId = course.remoteId
            if (remoteId == null) {
                localRepository.save(course.copy(isSynced = true), markUnsynced = false)
                continue
            }
            val error = remoteRepository.deleteCourse(remoteId).exceptionOrNull()
            transient = transient or when (error) {
                null -> {
                    localRepository.save(course.copy(isSynced = true), markUnsynced = false)
                    false
                }
                is IOException -> true
                else -> {
                    Log.w(TAG, "Permanent delete error for course ${course.id}: ${error.message}")
                    localRepository.save(course.copy(isSynced = true, syncError = error.message), markUnsynced = false)
                    false
                }
            }
        }

        val toSave = unsynced.filterNot { it.isDeleted }
        if (toSave.isEmpty()) return transient
        val result = remoteRepository.saveCourses(toSave)
        return transient or when (val error = result.exceptionOrNull()) {
            null -> {
                result.getOrThrow().forEach { localRepository.save(it, markUnsynced = false) }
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
        val result = remoteRepository.getCourses()
        return when (val error = result.exceptionOrNull()) {
            null -> {
                val localByRemoteId = localRepository.getAll().filter { it.remoteId != null }.associateBy { it.remoteId }
                result.getOrThrow().forEach { remote ->
                    val local = localByRemoteId[remote.remoteId]
                    // Несинхронизированную локальную правку не затираем — она уйдёт следующим push.
                    if (local != null && !local.isSynced) return@forEach
                    localRepository.save(
                        remote.copy(id = local?.id ?: 0L, mapFilePath = local?.mapFilePath),
                        markUnsynced = false
                    )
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

    private companion object {
        const val TAG = "TrainingCourseSync"
    }
}

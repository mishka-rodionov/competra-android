package com.competra.core.sync

import android.util.Log
import com.competra.domain.repository.diary.PlanTemplateLocalRepository
import com.competra.domain.repository.diary.PlanTemplateRemoteRepository
import java.io.IOException

/**
 * Синк шаблонов недели (этап 3д) — после сезонов и блоков, до плановых. По образцу [PlannedSessionSyncOrchestrator]:
 * last-write-wins без 409, удаление мягкое; несинхронизированную локальную правку pull не затирает.
 *
 * @return true — была transient-ошибка.
 */
class PlanTemplateSyncOrchestrator(
    private val localRepository: PlanTemplateLocalRepository,
    private val remoteRepository: PlanTemplateRemoteRepository
) {

    suspend fun sync(): Boolean {
        var transient = push()
        transient = transient or pull()
        return transient
    }

    private suspend fun push(): Boolean {
        val unsynced = localRepository.getUnsynced()
        var transient = false
        for (template in unsynced.filter { it.isDeleted }) {
            val remoteId = template.remoteId
            if (remoteId == null) {
                localRepository.purge(template.id)
                continue
            }
            when (remoteRepository.deleteTemplate(remoteId).deleteOutcome()) {
                DeleteOutcome.RETRY -> transient = true
                DeleteOutcome.PURGE -> localRepository.purge(template.id)
            }
        }
        val toSave = unsynced.filterNot { it.isDeleted }
        if (toSave.isEmpty()) return transient
        val result = remoteRepository.saveTemplates(toSave)
        return transient or when (val error = result.diaryErrorOrNull()) {
            null -> {
                result.getOrThrow().forEach { saved ->
                    if (saved.isDeleted) localRepository.purge(saved.id) else localRepository.save(saved, markUnsynced = false)
                }
                false
            }
            is IOException -> true
            else -> {
                Log.w(TAG, "Permanent template push error: ${error.message}")
                toSave.forEach { localRepository.save(it.copy(syncError = error.message), markUnsynced = false) }
                false
            }
        }
    }

    private suspend fun pull(): Boolean {
        val result = remoteRepository.getTemplates()
        return when (val error = result.diaryErrorOrNull()) {
            null -> {
                val local = localRepository.getAll().filter { it.remoteId != null }.associateBy { it.remoteId }
                result.getOrThrow().forEach { remote ->
                    val existing = local[remote.remoteId]
                    if (remote.isDeleted) {
                        existing?.let { localRepository.purge(it.id) }
                        return@forEach
                    }
                    if (existing != null && !existing.isSynced) return@forEach
                    localRepository.save(remote.copy(id = existing?.id ?: 0L), markUnsynced = false)
                }
                false
            }
            is IOException -> true
            else -> {
                Log.w(TAG, "Permanent template pull error: ${error.message}")
                false
            }
        }
    }

    private companion object {
        const val TAG = "PlanTemplateSync"
    }
}

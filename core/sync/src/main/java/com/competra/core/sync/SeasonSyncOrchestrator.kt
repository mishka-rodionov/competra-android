package com.competra.core.sync

import android.util.Log
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.repository.diary.SeasonLocalRepository
import com.competra.domain.repository.diary.SeasonRemoteRepository
import java.io.IOException

/**
 * Синк сезонов и блоков плана (этап 3а) — в воркере тренировок, после дистанций азимута и **до** плановых
 * (порядок спеки: дистанции → сезоны → блоки → шаблоны → плановые → тренировки). Блоку нужен серверный id своего
 * сезона, поэтому сначала сезоны.
 *
 * По образцу [PlannedSessionSyncOrchestrator]: last-write-wins без 409, удаление мягкое; push несинхронизированных
 * (удалённые — DELETE) → pull всех, включая удалённые (удалённые на сервере стираются локально). Несинхронизированную
 * локальную правку pull не затирает.
 *
 * @return true — была transient-ошибка, воркер перезапустится через backoff.
 */
class SeasonSyncOrchestrator(
    private val localRepository: SeasonLocalRepository,
    private val remoteRepository: SeasonRemoteRepository
) {

    suspend fun sync(): Boolean {
        var transient = pushSeasons()
        transient = transient or pullSeasons()
        transient = transient or pushBlocks()
        transient = transient or pullBlocks()
        return transient
    }

    private suspend fun pushSeasons(): Boolean {
        val unsynced = localRepository.getUnsyncedSeasons()
        var transient = false
        for (season in unsynced.filter { it.isDeleted }) {
            val remoteId = season.remoteId ?: run { localRepository.purgeSeason(season.id); null } ?: continue
            transient = transient or deleteRemote(remoteRepository.deleteSeason(remoteId).exceptionOrNull()) {
                localRepository.purgeSeason(season.id)
            }
        }
        val toSave = unsynced.filterNot { it.isDeleted }
        if (toSave.isEmpty()) return transient
        val result = remoteRepository.saveSeasons(toSave)
        return transient or when (val error = result.exceptionOrNull()) {
            null -> {
                result.getOrThrow().forEach { saved ->
                    if (saved.isDeleted) localRepository.purgeSeason(saved.id) else localRepository.saveSeason(saved, markUnsynced = false)
                }
                false
            }
            is IOException -> true
            else -> {
                Log.w(TAG, "Permanent season push error: ${error.message}")
                toSave.forEach { localRepository.saveSeason(it.copy(syncError = error.message), markUnsynced = false) }
                false
            }
        }
    }

    private suspend fun pullSeasons(): Boolean {
        val result = remoteRepository.getSeasons()
        return when (val error = result.exceptionOrNull()) {
            null -> {
                val local = localRepository.getAllSeasons().filter { it.remoteId != null }.associateBy { it.remoteId }
                result.getOrThrow().forEach { remote ->
                    val existing = local[remote.remoteId]
                    if (remote.isDeleted) {
                        existing?.let { localRepository.purgeSeason(it.id) }
                        return@forEach
                    }
                    if (existing != null && !existing.isSynced) return@forEach
                    localRepository.saveSeason(remote.copy(id = existing?.id ?: 0L), markUnsynced = false)
                }
                false
            }
            is IOException -> true
            else -> {
                Log.w(TAG, "Permanent season pull error: ${error.message}")
                false
            }
        }
    }

    private suspend fun pushBlocks(): Boolean {
        val unsynced = localRepository.getUnsyncedBlocks()
        var transient = false
        for (block in unsynced.filter { it.isDeleted }) {
            val remoteId = block.remoteId ?: run { localRepository.purgeBlock(block.id); null } ?: continue
            transient = transient or deleteRemote(remoteRepository.deleteBlock(remoteId).exceptionOrNull()) {
                localRepository.purgeBlock(block.id)
            }
        }
        // Блок ждёт серверный id своего сезона (сезон с ошибкой синка не ждём).
        val toSave = unsynced.filterNot { it.isDeleted }.mapNotNull { it.withSeasonRemoteIdOrNull() }
        if (toSave.isEmpty()) return transient
        val result = remoteRepository.saveBlocks(toSave)
        return transient or when (val error = result.exceptionOrNull()) {
            null -> {
                result.getOrThrow().forEach { saved ->
                    if (saved.isDeleted) localRepository.purgeBlock(saved.id) else localRepository.saveBlock(saved, markUnsynced = false)
                }
                false
            }
            is IOException -> true
            else -> {
                Log.w(TAG, "Permanent block push error: ${error.message}")
                toSave.forEach { localRepository.saveBlock(it.copy(syncError = error.message), markUnsynced = false) }
                false
            }
        }
    }

    private suspend fun pullBlocks(): Boolean {
        val result = remoteRepository.getBlocks()
        return when (val error = result.exceptionOrNull()) {
            null -> {
                val local = localRepository.getAllBlocks().filter { it.remoteId != null }.associateBy { it.remoteId }
                result.getOrThrow().forEach { remote ->
                    val existing = local[remote.remoteId]
                    if (remote.isDeleted) {
                        existing?.let { localRepository.purgeBlock(it.id) }
                        return@forEach
                    }
                    if (existing != null && !existing.isSynced) return@forEach
                    val seasonId = remote.seasonRemoteId?.let { localRepository.getSeasonByRemoteId(it)?.id }
                    localRepository.saveBlock(
                        remote.copy(id = existing?.id ?: 0L, seasonId = seasonId),
                        markUnsynced = false
                    )
                }
                false
            }
            is IOException -> true
            else -> {
                Log.w(TAG, "Permanent block pull error: ${error.message}")
                false
            }
        }
    }

    private suspend fun TrainingBlock.withSeasonRemoteIdOrNull(): TrainingBlock? {
        val id = seasonId ?: return copy(seasonRemoteId = null)
        val season = localRepository.getSeason(id) ?: return copy(seasonRemoteId = null)
        if (season.remoteId == null && season.syncError == null && !season.isDeleted) return null
        return copy(seasonRemoteId = season.remoteId.takeIf { !season.isDeleted })
    }

    /** DELETE на сервере: успех и постоянная ошибка (404) — чистим локально, сеть — повтор позже. */
    private suspend fun deleteRemote(error: Throwable?, purge: suspend () -> Unit): Boolean = when (error) {
        null -> { purge(); false }
        is IOException -> true
        else -> { purge(); false }
    }

    private companion object {
        const val TAG = "SeasonSync"
    }
}

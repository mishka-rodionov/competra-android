package com.competra.diary.data.interactors

import android.content.Context
import com.competra.core.sync.WorkoutSyncBootstrap
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.repository.diary.PlannedSessionLocalRepository
import kotlinx.coroutines.flow.Flow

/**
 * Плановые тренировки дневника: правки идут в Room (isSynced=false), следом ставится синк дневника —
 * плановые синхронизируются тем же воркером, что и тренировки ([WorkoutSyncBootstrap]).
 */
class PlannedSessionInteractor(
    private val localRepository: PlannedSessionLocalRepository,
    private val context: Context
) {

    fun observeActive(): Flow<List<PlannedSession>> = localRepository.observeActive()

    suspend fun getActive(): List<PlannedSession> = localRepository.getActive()

    suspend fun getById(id: Long): PlannedSession? = localRepository.getById(id)

    suspend fun save(session: PlannedSession): Result<PlannedSession> =
        localRepository.save(session).onSuccess { WorkoutSyncBootstrap.enqueue(context) }

    /** Мягко удаляет плановую; привязанные тренировки остаются, ссылка обнуляется. */
    suspend fun delete(id: Long): Result<Unit> =
        localRepository.markDeleted(id).onSuccess { WorkoutSyncBootstrap.enqueue(context) }
}

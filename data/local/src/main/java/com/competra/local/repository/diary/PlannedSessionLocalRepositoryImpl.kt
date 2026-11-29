package com.competra.local.repository.diary

import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.repository.diary.PlannedSessionLocalRepository
import com.competra.local.dao.diary.PlannedSessionDao
import com.competra.local.dao.diary.WorkoutDao
import com.competra.local.mappers.toDomain
import com.competra.local.mappers.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Реализация [PlannedSessionLocalRepository] на Room. */
class PlannedSessionLocalRepositoryImpl(
    private val dao: PlannedSessionDao,
    private val workoutDao: WorkoutDao
) : PlannedSessionLocalRepository {

    override suspend fun save(session: PlannedSession, markUnsynced: Boolean): Result<PlannedSession> = runCatching {
        val toSave = if (markUnsynced) {
            session.copy(isSynced = false, lastModified = System.currentTimeMillis(), syncError = null)
        } else {
            session
        }
        val id = dao.insert(toSave.toEntity())
        dao.getById(id)?.toDomain() ?: error("Failed to fetch saved planned session with id = $id")
    }

    override suspend fun getById(id: Long): PlannedSession? = dao.getById(id)?.toDomain()

    override suspend fun getByRemoteId(remoteId: Long): PlannedSession? = dao.getByRemoteId(remoteId)?.toDomain()

    override fun observeActive(): Flow<List<PlannedSession>> =
        dao.observeActive().map { list -> list.mapNotNull { it.toDomain() } }

    override suspend fun getActive(): List<PlannedSession> = dao.getActive().mapNotNull { it.toDomain() }

    override suspend fun markDeleted(id: Long): Result<Unit> = runCatching<Unit> {
        val existing = dao.getById(id) ?: return@runCatching
        dao.insert(existing.copy(isDeleted = true, isSynced = false, lastModified = System.currentTimeMillis()))
        // Сервер при удалении плана обнуляет ссылки сам — локально обнуляем без пометки к выгрузке.
        dao.clearWorkoutLinks(id)
    }

    override suspend fun getUnsynced(): List<PlannedSession> = dao.getUnsynced().mapNotNull { it.toDomain() }

    override suspend fun getAll(): List<PlannedSession> = dao.getAll().mapNotNull { it.toDomain() }

    override suspend fun purge(id: Long) = dao.purge(id)
}

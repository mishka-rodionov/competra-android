package com.competra.remote.repository.diary

import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.repository.diary.PlannedSessionRemoteRepository
import com.competra.remote.datasource.diary.PlannedSessionRemoteDataSource
import com.competra.remote.request.mappers.toRequest
import com.competra.remote.response.mappers.toDomain

/** Реализация [PlannedSessionRemoteRepository] на Retrofit. */
class PlannedSessionRemoteRepositoryImpl(
    private val dataSource: PlannedSessionRemoteDataSource
) : PlannedSessionRemoteRepository {

    override suspend fun saveSessions(sessions: List<PlannedSession>): Result<List<PlannedSession>> =
        dataSource.saveSessions(sessions.map { it.toRequest() }).mapCatching { response ->
            // Ответ — в том же порядке: сохраняем локальный id и локальную дистанцию.
            sessions.zip(response.result!!) { local, server ->
                server.toDomain()?.copy(id = local.id, trainingCourseId = local.trainingCourseId.takeIf { server.trainingCourseId != null })
                    ?: local
            }
        }

    override suspend fun getSessions(): Result<List<PlannedSession>> =
        dataSource.getSessions().mapCatching { it.result!!.mapNotNull { session -> session.toDomain() } }

    override suspend fun deleteSession(remoteId: Long): Result<Unit> =
        dataSource.deleteSession(remoteId).mapCatching { }
}

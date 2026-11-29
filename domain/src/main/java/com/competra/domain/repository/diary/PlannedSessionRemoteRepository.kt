package com.competra.domain.repository.diary

import com.competra.domain.models.diary.PlannedSession

/** Удалённый репозиторий плановых тренировок (eSport `/diary/planned-sessions`). */
interface PlannedSessionRemoteRepository {

    /**
     * Batch upsert; ответ — в том же порядке, локальные id и дистанции сохранены. Серверный id дистанции
     * азимута берётся из [PlannedSession.trainingCourseRemoteId].
     */
    suspend fun saveSessions(sessions: List<PlannedSession>): Result<List<PlannedSession>>

    /** Все плановые пользователя, включая удалённые (`isDeleted`); дистанция — в [PlannedSession.trainingCourseRemoteId]. */
    suspend fun getSessions(): Result<List<PlannedSession>>

    /** Мягкое удаление на сервере. */
    suspend fun deleteSession(remoteId: Long): Result<Unit>
}

package com.competra.domain.repository.diary

import com.competra.domain.models.diary.PlannedSession
import kotlinx.coroutines.flow.Flow

/**
 * Локальный репозиторий плановых тренировок. Параметр `markUnsynced` — как у [WorkoutLocalRepository]:
 * true — путь UI, false — путь синка.
 */
interface PlannedSessionLocalRepository {

    /** Сохраняет плановую (новую или существующую по id), возвращает сохранённую. */
    suspend fun save(session: PlannedSession, markUnsynced: Boolean = true): Result<PlannedSession>

    /** Плановая по локальному id (и удалённая — пока не выгружено удаление). */
    suspend fun getById(id: Long): PlannedSession?

    /** Плановая по серверному id. */
    suspend fun getByRemoteId(remoteId: Long): PlannedSession?

    /** Неудалённые плановые — для календаря, списка и статистики. */
    fun observeActive(): Flow<List<PlannedSession>>

    /** Неудалённые плановые одним запросом. */
    suspend fun getActive(): List<PlannedSession>

    /**
     * Мягко удаляет плановую (синк выгрузит удаление) и отвязывает от неё тренировки — они остаются,
     * ссылка обнуляется (изменение тренировок локальное: сервер при удалении плана обнуляет ссылки сам).
     */
    suspend fun markDeleted(id: Long): Result<Unit>

    // ====== Синк ======

    /** Несинхронизированные, включая мягко удалённые. */
    suspend fun getUnsynced(): List<PlannedSession>

    /** Все, включая удалённые. */
    suspend fun getAll(): List<PlannedSession>

    /** Физически удаляет плановую и обнуляет ссылки тренировок на неё (после удаления на сервере). */
    suspend fun purge(id: Long)
}

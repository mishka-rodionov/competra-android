package com.competra.domain.repository.diary

import com.competra.domain.models.diary.azimuth.TrainingCourse
import kotlinx.coroutines.flow.Flow

/**
 * Локальный репозиторий тренировочных дистанций азимутной тренировки. Параметр `markUnsynced` —
 * как у [WorkoutLocalRepository]: true — путь UI, false — путь синка.
 */
interface TrainingCourseLocalRepository {

    /** Сохраняет дистанцию (новую или существующую по id), возвращает сохранённую. */
    suspend fun save(course: TrainingCourse, markUnsynced: Boolean = true): Result<TrainingCourse>

    /** Дистанция по локальному id (и удалённая — для разбора старой тренировки). */
    suspend fun getById(id: Long): TrainingCourse?

    /** Дистанция по серверному id. */
    suspend fun getByRemoteId(remoteId: Long): TrainingCourse?

    /** Неудалённые дистанции, новые сверху. */
    fun observeCourses(): Flow<List<TrainingCourse>>

    /** Мягко удаляет дистанцию (синк выгрузит удаление). */
    suspend fun markDeleted(id: Long): Result<Unit>

    /** Запоминает путь к скачанному растру карты (только локально, флаг синка не трогает). */
    suspend fun setMapFilePath(id: Long, path: String?)

    // ====== Синк ======

    suspend fun getUnsynced(): List<TrainingCourse>

    suspend fun getAll(): List<TrainingCourse>
}

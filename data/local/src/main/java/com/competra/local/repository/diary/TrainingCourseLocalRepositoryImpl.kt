package com.competra.local.repository.diary

import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.repository.diary.TrainingCourseLocalRepository
import com.competra.local.dao.diary.TrainingCourseDao
import com.competra.local.mappers.toDomain
import com.competra.local.mappers.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Реализация [TrainingCourseLocalRepository] на Room. Путь к скачанному растру карты при сохранении
 * из синка сохраняется: сервер о нём не знает.
 */
class TrainingCourseLocalRepositoryImpl(
    private val dao: TrainingCourseDao
) : TrainingCourseLocalRepository {

    override suspend fun save(course: TrainingCourse, markUnsynced: Boolean): Result<TrainingCourse> = runCatching {
        val existing = if (course.id != 0L) dao.getById(course.id) else null
        val toSave = course.copy(
            mapFilePath = course.mapFilePath ?: existing?.mapFilePath?.takeIf { existing.mapUrl == course.map?.url },
            isSynced = if (markUnsynced) false else course.isSynced,
            lastModified = if (markUnsynced) System.currentTimeMillis() else course.lastModified,
            syncError = if (markUnsynced) null else course.syncError
        )
        val id = dao.insert(toSave.toEntity())
        dao.getById(id)?.toDomain() ?: error("Failed to fetch saved training course with id = $id")
    }

    override suspend fun getById(id: Long): TrainingCourse? = dao.getById(id)?.toDomain()

    override suspend fun getByRemoteId(remoteId: Long): TrainingCourse? = dao.getByRemoteId(remoteId)?.toDomain()

    override fun observeCourses(): Flow<List<TrainingCourse>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    override suspend fun markDeleted(id: Long): Result<Unit> = runCatching<Unit> {
        val existing = dao.getById(id) ?: return@runCatching
        dao.insert(existing.copy(isDeleted = true, isSynced = false, lastModified = System.currentTimeMillis()))
    }

    override suspend fun setMapFilePath(id: Long, path: String?) = dao.setMapFilePath(id, path)

    override suspend fun getUnsynced(): List<TrainingCourse> = dao.getUnsynced().map { it.toDomain() }

    override suspend fun getAll(): List<TrainingCourse> = dao.getAll().map { it.toDomain() }
}

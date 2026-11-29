package com.competra.remote.repository.diary

import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.repository.diary.TrainingCourseRemoteRepository
import com.competra.remote.datasource.diary.TrainingCourseRemoteDataSource
import com.competra.remote.request.mappers.toRequest
import com.competra.remote.response.mappers.toDomain

/** Реализация [TrainingCourseRemoteRepository] на Retrofit. */
class TrainingCourseRemoteRepositoryImpl(
    private val dataSource: TrainingCourseRemoteDataSource
) : TrainingCourseRemoteRepository {

    override suspend fun saveCourses(courses: List<TrainingCourse>): Result<List<TrainingCourse>> =
        dataSource.saveCourses(courses.map { it.toRequest() }).mapCatching { response ->
            // Ответ — в том же порядке: сохраняем локальный id и путь к скачанному растру.
            courses.zip(response.result!!) { local, server ->
                server.toDomain().copy(id = local.id, mapFilePath = local.mapFilePath)
            }
        }

    override suspend fun getCourses(): Result<List<TrainingCourse>> =
        dataSource.getCourses().mapCatching { it.result!!.map { course -> course.toDomain() } }

    override suspend fun deleteCourse(remoteId: Long): Result<Unit> =
        dataSource.deleteCourse(remoteId).mapCatching { }
}

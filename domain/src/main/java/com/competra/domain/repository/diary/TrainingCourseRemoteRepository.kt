package com.competra.domain.repository.diary

import com.competra.domain.models.diary.azimuth.TrainingCourse

/** Удалённый репозиторий тренировочных дистанций (eSport `/diary/training-courses`). */
interface TrainingCourseRemoteRepository {

    /** Batch upsert; ответ — в том же порядке, локальные id сохранены. */
    suspend fun saveCourses(courses: List<TrainingCourse>): Result<List<TrainingCourse>>

    /** Все дистанции пользователя, включая удалённые (`isDeleted`). */
    suspend fun getCourses(): Result<List<TrainingCourse>>

    /** Мягкое удаление на сервере. */
    suspend fun deleteCourse(remoteId: Long): Result<Unit>
}

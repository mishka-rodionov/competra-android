package com.competra.diary.data.interactors

import android.content.Context
import com.competra.core.sync.WorkoutSyncBootstrap
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.repository.diary.TrainingCourseLocalRepository
import kotlinx.coroutines.flow.Flow

/**
 * Тренировочные дистанции азимутной тренировки: изменения идут в Room, следом ставится синк
 * дневника (дистанции синхронизируются тем же воркером, перед тренировками).
 */
class TrainingCourseInteractor(
    private val repository: TrainingCourseLocalRepository,
    private val context: Context
) {

    fun observeCourses(): Flow<List<TrainingCourse>> = repository.observeCourses()

    suspend fun getById(id: Long): TrainingCourse? = repository.getById(id)

    suspend fun save(course: TrainingCourse): Result<TrainingCourse> =
        repository.save(course).onSuccess { enqueueSync() }

    suspend fun delete(id: Long): Result<Unit> = repository.markDeleted(id).onSuccess { enqueueSync() }

    /** Ставит синк, если дистанция ещё не на сервере (например, создана из деталей соревнования). */
    fun syncIfNeeded(course: TrainingCourse) {
        if (!course.isSynced) enqueueSync()
    }

    private fun enqueueSync() = WorkoutSyncBootstrap.enqueue(context)
}

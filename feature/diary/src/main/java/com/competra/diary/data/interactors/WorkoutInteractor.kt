package com.competra.diary.data.interactors

import android.content.Context
import com.competra.core.sync.WorkoutSyncBootstrap
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.repository.diary.WorkoutLocalRepository

/**
 * Бизнес-логика тренировочного дневника. Мутации идут в локальную БД (isSynced=false),
 * а следом ставится [WorkoutSyncBootstrap] — чтобы выгрузка на сервер не ждала следующего
 * появления сети или перезапуска приложения. Enqueue безопасен офлайн: WorkManager сам
 * отложит выполнение до появления NetworkType.CONNECTED (см. `:core:sync`).
 */
class WorkoutInteractor(
    private val localRepository: WorkoutLocalRepository,
    private val context: Context
) {

    suspend fun saveWorkout(workout: WorkoutWithDetails): Result<WorkoutWithDetails> =
        localRepository.saveWorkout(workout).onSuccess { enqueueSync() }

    suspend fun updateWorkout(workout: WorkoutWithDetails): Result<Any> =
        localRepository.updateWorkout(workout).onSuccess { enqueueSync() }

    suspend fun getWorkouts(): Result<List<WorkoutWithDetails>> = localRepository.getWorkouts()

    /** Тренировки без трека и пульса — для календаря, списка и статистики. */
    suspend fun getWorkoutsLight(): Result<List<Workout>> = localRepository.getWorkoutsLight()

    /** Пульс выполненных тренировок периода `[fromMs, toMs)`: id → `hrEncoded`. */
    suspend fun getHeartRates(fromMs: Long, toMs: Long): Result<Map<Long, String>> = localRepository.getHeartRates(
        fromMs,
        toMs
    )

    suspend fun getWorkoutById(id: Long): Result<WorkoutWithDetails?> = localRepository.getWorkoutById(id)

    /**
     * Привязывает тренировку к плановой (null — отвязывает); ссылка переносится с другой тренировки. Тип
     * тренировки без своего наследуется от плана.
     */
    suspend fun linkToPlan(
        workoutId: Long,
        plannedSessionId: Long?,
        workoutTypeFromPlan: WorkoutType? = null
    ): Result<Unit> =
        localRepository.linkToPlan(workoutId, plannedSessionId, workoutTypeFromPlan).onSuccess { enqueueSync() }

    /** Ставит RPE 1–10 (null — снять). */
    suspend fun setRpe(workoutId: Long, rpe: Int?): Result<Unit> =
        localRepository.setRpe(workoutId, rpe).onSuccess { enqueueSync() }

    /** Ставит время по зонам вручную (пять секунд Z1..Z5, null — снять) — шторка RPE после сохранения (этап 4е). */
    suspend fun setManualZones(workoutId: Long, seconds: List<Int>?): Result<Unit> =
        localRepository.setManualZones(workoutId, seconds).onSuccess { enqueueSync() }

    suspend fun deleteWorkout(id: Long): Result<Unit> =
        localRepository.markWorkoutDeleted(id).onSuccess { enqueueSync() }

    private fun enqueueSync() {
        WorkoutSyncBootstrap.enqueue(context)
    }
}

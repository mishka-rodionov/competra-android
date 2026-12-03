package com.competra.domain.repository.diary

import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.WorkoutWithDetails

/**
 * Интерфейс локального репозитория тренировочного дневника.
 *
 * Параметр [markUnsynced] на мутирующих методах:
 * - true (дефолт) — путь UI/Interactor: при сохранении проставляются isSynced=false,
 *   lastModified=now, syncError=null. Worker позже выгрузит запись на сервер.
 * - false — путь Worker и server→local pull: запись пишется как есть.
 */
interface WorkoutLocalRepository {

    suspend fun saveWorkout(workout: WorkoutWithDetails, markUnsynced: Boolean = true): Result<WorkoutWithDetails>
    suspend fun updateWorkout(workout: WorkoutWithDetails, markUnsynced: Boolean = true): Result<Any>

    suspend fun getWorkouts(): Result<List<WorkoutWithDetails>>
    suspend fun getWorkoutById(id: Long): Result<WorkoutWithDetails?>

    /**
     * Тренировки без трека и пульса (`trackEncoded` и `hrEncoded` — null) — для календаря, списка по
     * неделям и итогов. Не удалённые, новые сверху. Для правки и сохранения бери полную запись
     * через [getWorkoutById].
     */
    suspend fun getWorkoutsLight(): Result<List<Workout>>

    /** Пульс выполненных тренировок, начатых в `[fromMs, toMs)`: id тренировки → `hrEncoded`. */
    suspend fun getHeartRates(fromMs: Long, toMs: Long): Result<Map<Long, String>>

    /** Незавершённая live-тренировка (status=IN_PROGRESS), если есть. Трекается не больше одной сразу. */
    suspend fun getInProgressWorkout(): Result<WorkoutWithDetails?>

    /** Помечает тренировку на удаление (soft-delete) до выгрузки DELETE на сервер. */
    suspend fun markWorkoutDeleted(id: Long): Result<Unit>

    /**
     * Привязывает тренировку к плановой [plannedSessionId] (или отвязывает — `null`). Одна плановая — не больше
     * одной тренировки: у другой тренировки с этой плановой ссылка обнуляется. Тип тренировки без своего
     * наследуется от плана ([workoutTypeFromPlan]). Обе тренировки уйдут на сервер следующим синком.
     */
    suspend fun linkToPlan(
        workoutId: Long,
        plannedSessionId: Long?,
        workoutTypeFromPlan: WorkoutType? = null
    ): Result<Unit>

    /** Ставит RPE (1–10, `null` — снять); тренировка уйдёт на сервер следующим синком. */
    suspend fun setRpe(workoutId: Long, rpe: Int?): Result<Unit>

    /**
     * Ставит время по зонам вручную ([seconds] — пять секунд Z1..Z5, `null` или все нули — снять, этап 4е); тренировка
     * уйдёт на сервер следующим синком.
     */
    suspend fun setManualZones(workoutId: Long, seconds: List<Int>?): Result<Unit>

    // ====== Запросы для WorkoutSyncWorker ======

    suspend fun getUnsyncedWorkouts(): List<WorkoutWithDetails>
    suspend fun getWorkoutsMarkedForDeletion(): List<WorkoutWithDetails>

    /** Физически удаляет тренировку из локальной БД (вызывается Worker'ом после успешного DELETE). */
    suspend fun purgeWorkoutLocally(id: Long)

    /**
     * Все тренировки, включая мягко удалённые, — для сопоставления с сервером при pull (удалённую на
     * сервере тренировку синк стирает и локально).
     */
    suspend fun getAllIncludingDeleted(): List<WorkoutWithDetails>
}

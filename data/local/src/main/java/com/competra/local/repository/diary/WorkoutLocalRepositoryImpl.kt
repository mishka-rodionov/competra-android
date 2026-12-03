package com.competra.local.repository.diary

import com.competra.domain.diary.zones.encodeManualZones
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.repository.diary.WorkoutLocalRepository
import com.competra.domain.models.diary.WorkoutSource
import com.competra.local.dao.diary.DeviceSyncDao
import com.competra.local.dao.diary.WorkoutDao
import com.competra.local.entities.diary.DismissedDeviceRecordEntity
import com.competra.local.mappers.toDomain
import com.competra.local.mappers.toEntity

/**
 * Реализация локального репозитория тренировочного дневника.
 *
 * Мутирующие методы принимают `markUnsynced: Boolean`. Если true (дефолт) — это вызов из
 * UI/Interactor, и перед записью в БД проставляются isSynced=false, lastModified=now,
 * syncError=null. Если false — это запись из WorkoutSyncWorker или server→local pull.
 */
class WorkoutLocalRepositoryImpl(
    private val workoutDao: WorkoutDao,
    private val deviceSyncDao: DeviceSyncDao
) : WorkoutLocalRepository {

    private fun WorkoutWithDetails.applyUnsynced(): WorkoutWithDetails =
        copy(workout = workout.copy(isSynced = false, lastModified = System.currentTimeMillis(), syncError = null))

    private suspend fun WorkoutWithDetails.persist(): Long {
        val workoutId = workoutDao.insertWorkout(workout.toEntity())

        workoutDao.deleteRunDetails(workoutId)
        workoutDao.deleteBikeDetails(workoutId)
        workoutDao.deleteSkiDetails(workoutId)
        workoutDao.deleteAzimuthLegs(workoutId)
        workoutDao.deleteLaps(workoutId)

        runDetails?.copy(workoutId = workoutId)?.toEntity()?.let { workoutDao.insertRunDetails(it) }
        bikeDetails?.copy(workoutId = workoutId)?.toEntity()?.let { workoutDao.insertBikeDetails(it) }
        skiDetails?.copy(workoutId = workoutId)?.toEntity()?.let { workoutDao.insertSkiDetails(it) }
        if (azimuthLegs.isNotEmpty()) workoutDao.insertAzimuthLegs(azimuthLegs.map { it.toEntity(workoutId) })
        if (laps.isNotEmpty()) workoutDao.insertLaps(laps.map { it.toEntity(workoutId) })
        // Пустой список — связи не трогаем: редактор и старые пути их не знают (`WorkoutWithDetails.sourceLinks`).
        if (sourceLinks.isNotEmpty()) deviceSyncDao.replaceLinks(workoutId, sourceLinks.map { it.toEntity(workoutId) })

        return workoutId
    }

    override suspend fun saveWorkout(workout: WorkoutWithDetails, markUnsynced: Boolean): Result<WorkoutWithDetails> =
        runCatching {
            val toSave = if (markUnsynced) workout.applyUnsynced() else workout
            val workoutId = toSave.persist()
            workoutDao.getById(workoutId)?.toDomain()
                ?: throw IllegalStateException("Failed to fetch saved workout with id = $workoutId")
        }

    override suspend fun updateWorkout(workout: WorkoutWithDetails, markUnsynced: Boolean): Result<Any> =
        runCatching {
            val toSave = if (markUnsynced) workout.applyUnsynced() else workout
            toSave.persist()
        }

    override suspend fun getWorkouts(): Result<List<WorkoutWithDetails>> = runCatching {
        workoutDao.getAll().map { it.toDomain() }
    }

    override suspend fun getWorkoutById(id: Long): Result<WorkoutWithDetails?> = runCatching {
        workoutDao.getById(id)?.toDomain()
    }

    override suspend fun getWorkoutsLight(): Result<List<Workout>> = runCatching {
        workoutDao.getAllLight().map { it.toDomain() }
    }

    override suspend fun getHeartRates(fromMs: Long, toMs: Long): Result<Map<Long, String>> = runCatching {
        workoutDao.getHeartRates(fromMs, toMs).associate { it.id to it.hrEncoded }
    }

    override suspend fun getInProgressWorkout(): Result<WorkoutWithDetails?> = runCatching {
        workoutDao.getInProgress()?.toDomain()
    }

    override suspend fun markWorkoutDeleted(id: Long): Result<Unit> = runCatching {
        val existing = workoutDao.getById(id)?.toDomain() ?: return@runCatching
        val marked = existing.copy(
            workout = existing.workout.copy(
                isDeleted = true,
                isSynced = false,
                lastModified = System.currentTimeMillis()
            )
        )
        marked.persist()
        Unit
    }

    override suspend fun linkToPlan(workoutId: Long, plannedSessionId: Long?, workoutTypeFromPlan: WorkoutType?): Result<Unit> =
        runCatching {
            workoutDao.linkToPlan(workoutId, plannedSessionId, workoutTypeFromPlan?.name, System.currentTimeMillis())
        }

    override suspend fun setRpe(workoutId: Long, rpe: Int?): Result<Unit> = runCatching {
        workoutDao.setRpe(workoutId, rpe?.takeIf { it in 1..10 }, System.currentTimeMillis())
    }

    override suspend fun setManualZones(workoutId: Long, seconds: List<Int>?): Result<Unit> = runCatching {
        workoutDao.setManualZones(workoutId, encodeManualZones(seconds), System.currentTimeMillis())
    }

    override suspend fun getAllIncludingDeleted(): List<WorkoutWithDetails> =
        workoutDao.getAllIncludingDeleted().map { it.toDomain() }

    override suspend fun getUnsyncedWorkouts(): List<WorkoutWithDetails> =
        workoutDao.getUnsynced().map { it.toDomain() }

    override suspend fun getWorkoutsMarkedForDeletion(): List<WorkoutWithDetails> =
        workoutDao.getMarkedForDeletion().map { it.toDomain() }

    /**
     * Удаляет тренировку и её связи. Записи с часов удалённой тренировки остаются надгробиями — следующее чтение Health
     * Connect их не импортирует (`watch-sync.md`, раздел 3); черновики-дубли этой тренировки убираются.
     */
    override suspend fun purgeWorkoutLocally(id: Long) {
        val now = System.currentTimeMillis()
        val dismissed = deviceSyncDao.getLinks(id)
            .filter { WorkoutSource.fromName(it.source)?.isDevice == true }
            .map { DismissedDeviceRecordEntity(source = it.source, externalId = it.externalId, dismissedAt = now) }
        if (dismissed.isNotEmpty()) deviceSyncDao.insertDismissed(dismissed)
        deviceSyncDao.deleteLinks(id)
        deviceSyncDao.deleteDraftsFor(id)
        workoutDao.deleteWorkout(id)
    }
}

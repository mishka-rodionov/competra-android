package com.competra.local.dao.diary

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.competra.local.entities.diary.AzimuthLegResultEntity
import com.competra.local.entities.diary.BikeDetailsEntity
import com.competra.local.entities.diary.RunDetailsEntity
import com.competra.local.entities.diary.SkiDetailsEntity
import com.competra.local.entities.diary.WorkoutEntity
import com.competra.local.entities.diary.WorkoutHeartRateRow
import com.competra.local.entities.diary.WorkoutWithDetailsEntity

@Dao
interface WorkoutDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Update
    suspend fun updateWorkout(workout: WorkoutEntity)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkout(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRunDetails(details: RunDetailsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBikeDetails(details: BikeDetailsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSkiDetails(details: SkiDetailsEntity)

    @Query("DELETE FROM run_details WHERE workoutId = :workoutId")
    suspend fun deleteRunDetails(workoutId: Long)

    @Query("DELETE FROM bike_details WHERE workoutId = :workoutId")
    suspend fun deleteBikeDetails(workoutId: Long)

    @Query("DELETE FROM ski_details WHERE workoutId = :workoutId")
    suspend fun deleteSkiDetails(workoutId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAzimuthLegs(legs: List<AzimuthLegResultEntity>)

    @Query("DELETE FROM azimuth_leg_results WHERE workoutId = :workoutId")
    suspend fun deleteAzimuthLegs(workoutId: Long)

    @Transaction
    @Query("SELECT * FROM workouts WHERE isDeleted = 0 ORDER BY COALESCE(startedAt, scheduledDate) DESC")
    suspend fun getAll(): List<WorkoutWithDetailsEntity>

    /**
     * Лёгкий список для календаря, списка по неделям и итогов: без `trackEncoded` и `hrEncoded`
     * (на сотнях тренировок это мегабайты) и без деталей вида спорта. Колонки трека и пульса
     * возвращаются как NULL — сохранять такую запись обратно нельзя, сначала [getById].
     */
    @Query(
        """
        SELECT id, remoteId, sportType, status, scheduledDate, startedAt, durationSeconds, distanceMeters,
            elevationGainMeters, notes, NULL AS trackEncoded, NULL AS hrEncoded, avgHeartRate, maxHeartRate,
            trainingKind, trainingCourseId, azimuthMode, corridorHalfWidthMeters, medianGpsAccuracyMeters,
            isSynced, lastModified, isDeleted, serverUpdatedAt, syncError
        FROM workouts WHERE isDeleted = 0 ORDER BY COALESCE(startedAt, scheduledDate) DESC
        """
    )
    suspend fun getAllLight(): List<WorkoutEntity>

    /** Пульс выполненных тренировок, начатых в `[fromMs, toMs)` — для времени в зонах за период. */
    @Query(
        """
        SELECT id, startedAt, hrEncoded FROM workouts
        WHERE isDeleted = 0 AND status = 'COMPLETED' AND hrEncoded IS NOT NULL
            AND startedAt >= :fromMs AND startedAt < :toMs
        """
    )
    suspend fun getHeartRates(fromMs: Long, toMs: Long): List<WorkoutHeartRateRow>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun getById(id: Long): WorkoutWithDetailsEntity?

    @Transaction
    @Query("SELECT * FROM workouts WHERE isSynced = 0 AND isDeleted = 0 AND status != 'IN_PROGRESS'")
    suspend fun getUnsynced(): List<WorkoutWithDetailsEntity>

    @Transaction
    @Query("SELECT * FROM workouts WHERE isSynced = 0 AND isDeleted = 1")
    suspend fun getMarkedForDeletion(): List<WorkoutWithDetailsEntity>

    /** Незавершённая live-тренировка, если есть — трекается не больше одной одновременно. */
    @Transaction
    @Query("SELECT * FROM workouts WHERE status = 'IN_PROGRESS' AND isDeleted = 0 LIMIT 1")
    suspend fun getInProgress(): WorkoutWithDetailsEntity?
}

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
import com.competra.local.entities.diary.WorkoutLapEntity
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLaps(laps: List<WorkoutLapEntity>)

    @Query("DELETE FROM workout_laps WHERE workoutId = :workoutId")
    suspend fun deleteLaps(workoutId: Long)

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
            plannedSessionId, workoutType, rpe, source, externalId, sourceCompetitionId, sourceApp, manualZoneSeconds,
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

    /** Все тренировки, включая мягко удалённые, — сопоставление с сервером при pull. */
    @Transaction
    @Query("SELECT * FROM workouts")
    suspend fun getAllIncludingDeleted(): List<WorkoutWithDetailsEntity>

    /** Другие тренировки, привязанные к плановой, — при привязке ссылка переносится. */
    @Query("SELECT id FROM workouts WHERE plannedSessionId = :plannedSessionId AND id != :exceptId")
    suspend fun getLinkedToPlan(plannedSessionId: Long, exceptId: Long): List<Long>

    /** Меняет ссылку на план (и тип, если задан) и помечает тренировку к выгрузке. */
    @Query(
        """
        UPDATE workouts SET plannedSessionId = :plannedSessionId, workoutType = COALESCE(workoutType, :workoutType),
            isSynced = 0, lastModified = :now, syncError = NULL
        WHERE id = :id
        """
    )
    suspend fun setPlannedSession(id: Long, plannedSessionId: Long?, workoutType: String?, now: Long)

    /** Ставит RPE и помечает тренировку к выгрузке. */
    @Query("UPDATE workouts SET rpe = :rpe, isSynced = 0, lastModified = :now, syncError = NULL WHERE id = :id")
    suspend fun setRpe(id: Long, rpe: Int?, now: Long)

    /** Ставит ручные зоны (JSON, null — снять) и помечает тренировку к выгрузке — шторка RPE после сохранения (этап 4е). */
    @Query(
        "UPDATE workouts SET manualZoneSeconds = :json, isSynced = 0, lastModified = :now, syncError = NULL WHERE id = :id"
    )
    suspend fun setManualZones(id: Long, json: String?, now: Long)

    /** Привязка к плану с переносом ссылки: у другой тренировки с этой плановой ссылка обнуляется. */
    @Transaction
    suspend fun linkToPlan(id: Long, plannedSessionId: Long?, workoutType: String?, now: Long) {
        if (plannedSessionId != null) {
            getLinkedToPlan(plannedSessionId, id).forEach { other -> setPlannedSession(other, null, null, now) }
        }
        setPlannedSession(id, plannedSessionId, workoutType, now)
    }

    /** Незавершённая live-тренировка, если есть — трекается не больше одной одновременно. */
    @Transaction
    @Query("SELECT * FROM workouts WHERE status = 'IN_PROGRESS' AND isDeleted = 0 LIMIT 1")
    suspend fun getInProgress(): WorkoutWithDetailsEntity?
}

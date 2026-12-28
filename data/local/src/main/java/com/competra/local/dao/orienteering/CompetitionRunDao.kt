package com.competra.local.dao.orienteering

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.competra.local.entities.orienteering.ChipAssignmentEntity
import com.competra.local.entities.orienteering.CompetitionRunEntity
import com.competra.local.entities.orienteering.RunGroupDistanceEntity
import kotlinx.coroutines.flow.Flow

/** Заходы соревнования и сетка «группа × заход → дистанция». */
@Dao
interface CompetitionRunDao {

    @Query("SELECT * FROM competition_runs WHERE competitionId = :competitionId AND isDeleted = 0 ORDER BY orderIndex")
    suspend fun getRuns(competitionId: String): List<CompetitionRunEntity>

    @Query("SELECT * FROM competition_runs WHERE competitionId = :competitionId AND isDeleted = 0 ORDER BY orderIndex")
    fun observeRuns(competitionId: String): Flow<List<CompetitionRunEntity>>

    @Query("SELECT * FROM competition_runs WHERE competitionId = :competitionId")
    suspend fun getAllRuns(competitionId: String): List<CompetitionRunEntity>

    @Query("SELECT * FROM run_group_distances WHERE competitionId = :competitionId")
    suspend fun getGrid(competitionId: String): List<RunGroupDistanceEntity>

    @Query("SELECT * FROM run_group_distances WHERE competitionId = :competitionId")
    fun observeGrid(competitionId: String): Flow<List<RunGroupDistanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRuns(runs: List<CompetitionRunEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrid(cells: List<RunGroupDistanceEntity>)

    @Query("DELETE FROM run_group_distances WHERE competitionId = :competitionId")
    suspend fun deleteGrid(competitionId: String)

    @Query("DELETE FROM competition_runs WHERE competitionId = :competitionId")
    suspend fun deleteRuns(competitionId: String)

    /** Соревнования, чьи заходы или сетка ждут выгрузки. */
    @Query("SELECT DISTINCT competitionId FROM competition_runs WHERE isSynced = 0")
    suspend fun getUnsyncedCompetitionIds(): List<String>

    @Query(
        "UPDATE competition_runs SET isSynced = 1, serverUpdatedAt = :serverUpdatedAt WHERE competitionId = :competitionId AND isDeleted = 0"
    )
    suspend fun markSynced(competitionId: String, serverUpdatedAt: Long?)

    @Query("DELETE FROM competition_runs WHERE competitionId = :competitionId AND isDeleted = 1")
    suspend fun purgeDeleted(competitionId: String)

    /**
     * Сохраняет заходы и сетку соревнования целиком (из мастера или с сервера). Заходы, которых нет
     * в [runs], при [keepDeleted] помечаются удалёнными (чтобы удаление ушло на сервер), иначе удаляются.
     */
    @Transaction
    suspend fun replaceAll(
        competitionId: String,
        runs: List<CompetitionRunEntity>,
        grid: List<RunGroupDistanceEntity>,
        keepDeleted: Boolean
    ) {
        val keepIds = runs.map { it.id }.toSet()
        val removed = getAllRuns(competitionId).filter { it.id !in keepIds && !it.isDeleted }
        deleteGrid(competitionId)
        if (keepDeleted) {
            upsertRuns(removed.map { it.copy(isDeleted = true, isSynced = false) })
        } else {
            removed.forEach { deleteRun(it.id) }
        }
        upsertRuns(runs)
        insertGrid(grid)
    }

    @Query("DELETE FROM competition_runs WHERE id = :id")
    suspend fun deleteRun(id: String)

    // --- Привязки чипов ---

    @Query("SELECT * FROM chip_assignments WHERE competitionId = :competitionId")
    suspend fun getAssignments(competitionId: String): List<ChipAssignmentEntity>

    @Query("SELECT * FROM chip_assignments WHERE competitionId = :competitionId")
    fun observeAssignments(competitionId: String): Flow<List<ChipAssignmentEntity>>

    @Query("SELECT * FROM chip_assignments WHERE isSynced = 0")
    suspend fun getUnsyncedAssignments(): List<ChipAssignmentEntity>

    @Query("SELECT * FROM chip_assignments WHERE id = :id")
    suspend fun getAssignment(id: String): ChipAssignmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssignments(assignments: List<ChipAssignmentEntity>)
}

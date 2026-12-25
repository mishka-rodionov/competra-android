package com.competra.local.entities.orienteering

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Заход соревнования ([com.competra.domain.models.orienteering.CompetitionRun]). Id — клиентский UUID,
 * одинаковый на сервере. Заходы и сетка выгружаются одним набором на соревнование: любое изменение
 * сетки помечает все заходы соревнования несинхронизированными ([isSynced] = false).
 */
@Entity(
    tableName = "competition_runs",
    foreignKeys = [
        ForeignKey(
            entity = OrienteeringCompetitionEntity::class,
            parentColumns = ["competitionId"],
            childColumns = ["competitionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["competitionId"])]
)
data class CompetitionRunEntity(
    @PrimaryKey
    val id: String,
    val competitionId: String,
    val orderIndex: Int,
    val title: String,
    @ColumnInfo(defaultValue = "1")
    val counted: Boolean = true,
    @ColumnInfo(defaultValue = "0")
    val isDeleted: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isSynced: Boolean = false,
    val serverUpdatedAt: Long? = null
)

/**
 * Клетка сетки «группа × заход → дистанция». Id группы и дистанции — локальные.
 */
@Entity(
    tableName = "run_group_distances",
    primaryKeys = ["runId", "groupId"],
    foreignKeys = [
        ForeignKey(
            entity = CompetitionRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["runId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["competitionId"])]
)
data class RunGroupDistanceEntity(
    val runId: String,
    val groupId: Long,
    val distanceId: Long,
    val competitionId: String
)

/**
 * Временная привязка чипа к участнику ([com.competra.domain.models.orienteering.ChipAssignment]).
 * Перечисления хранятся строками ([issuedWhere], [releaseReason]).
 */
@Entity(
    tableName = "chip_assignments",
    foreignKeys = [
        ForeignKey(
            entity = OrienteeringCompetitionEntity::class,
            parentColumns = ["competitionId"],
            childColumns = ["competitionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["competitionId", "chipNumber"])]
)
data class ChipAssignmentEntity(
    @PrimaryKey
    val id: String,
    val competitionId: String,
    val chipNumber: Long,
    val participantId: String,
    val runId: String? = null,
    val issuedAt: Long,
    val issuedWhere: String,
    val releasedAt: Long? = null,
    val releaseReason: String? = null,
    val resultId: String? = null,
    @ColumnInfo(defaultValue = "0")
    val isSynced: Boolean = false,
    val serverUpdatedAt: Long? = null
)

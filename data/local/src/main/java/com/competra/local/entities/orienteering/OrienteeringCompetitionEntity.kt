package com.competra.local.entities.orienteering

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.competra.domain.models.Competition
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.CompetitionDiscipline
import com.competra.domain.models.orienteering.MispunchPolicy
import com.competra.domain.models.orienteering.RunsAggregation
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.OvertimePolicy
import com.competra.domain.models.orienteering.PunchingSystem
import com.competra.domain.models.orienteering.StartTimeMode
import com.competra.domain.models.orienteering.TeamScoring
import com.competra.local.converters.CompetitionConverters

/**
 * Сущность соревнования по ориентированию для базы данных Room.
 * 
 * @property competitionId Глобально-уникальный клиентский UUID соревнования (PK, единый id на всех платформах)
 * @property competition Базовая информация о соревновании
 * @property direction Направление
 * @property punchingSystem Система отметки
 * @property startTimeMode Режим начала соревнования
 * @property countdownTimer Время отсчета перед стартом (в минутах)
 * @property startTime Фактическое время начала соревнования (timestamp)
 * @property controlTimeMinutes Контрольное время соревнования в минутах (умолчание для групп)
 * @property timeOvertimePolicy Что делать с превысившими КВ на дистанциях, где места по времени
 * (колонка `overtimePolicy` — до формата на дистанции была единственной политикой, MIGRATION_61_62)
 * @property scoreOvertimePolicy То же для дистанций с баллами
 * @property byChoiceMode Итог формата «по выбору»: по баллам или по минимуму КП
 * @property teamScoring Настройки командного зачёта; null — зачёта нет
 * @property isFinishRegistration Режим «Регистрация на финише»
 * @property discipline Дисциплина (CLASSIC / LABYRINTH)
 * @property runsAggregation Как складывается итог по заходам
 * @property mispunchPolicy Ошибка в отметке — снятие или штраф
 * @property mispunchPenaltySeconds Штраф за ошибку, секунд
 * @property chipReuse Переиспользование чипов
 * @property drawMode Режим проведённой жеребьёвки; null — не проводилась
 * @property drawCorridors Коридоры жеребьёвки по дистанциям
 * @property drawGap Зазор жеребьёвки по дистанциям (в стартовых интервалах)
 */
@Entity(
    tableName = "orienteering_competitions",
    indices = [Index(name = "idx_competitions_unsynced", value = ["isSynced"])]
)
@TypeConverters(CompetitionConverters::class)
data class OrienteeringCompetitionEntity(
    @PrimaryKey
    val competitionId: String,
    @Embedded
    val competition: Competition,
    val direction: OrienteeringDirection,
    val punchingSystem: PunchingSystem,
    val startTimeMode: StartTimeMode,
    val countdownTimer: Int? = null,
    val startTime: Long? = null,
    val startIntervalSeconds: Int? = null,
    val controlTimeMinutes: Int? = null,
    @ColumnInfo(name = "overtimePolicy", defaultValue = "IGNORE")
    val timeOvertimePolicy: OvertimePolicy = OvertimePolicy.IGNORE,
    @ColumnInfo(defaultValue = "SCORE_PENALTY")
    val scoreOvertimePolicy: OvertimePolicy = OvertimePolicy.SCORE_PENALTY,
    @ColumnInfo(defaultValue = "SCORE")
    val byChoiceMode: ByChoiceMode = ByChoiceMode.DEFAULT,
    val teamScoring: TeamScoring? = null,
    @ColumnInfo(defaultValue = "0")
    val isFinishRegistration: Boolean = false,
    @ColumnInfo(defaultValue = "CLASSIC")
    val discipline: CompetitionDiscipline = CompetitionDiscipline.DEFAULT,
    @ColumnInfo(defaultValue = "SUM")
    val runsAggregation: RunsAggregation = RunsAggregation.DEFAULT,
    @ColumnInfo(defaultValue = "DISQUALIFY")
    val mispunchPolicy: MispunchPolicy = MispunchPolicy.DEFAULT,
    val mispunchPenaltySeconds: Int? = null,
    @ColumnInfo(defaultValue = "0")
    val chipReuse: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isDrawConducted: Boolean = false,
    val drawMode: String? = null,
    val drawCorridors: Int? = null,
    val drawGap: Int? = null,
    // Хранит orient.updatedAt (таблица OrienteeringCompetitions), а НЕ comp.updatedAt.
    // Сервер при conflict-check сравнивает именно с orient.updatedAt: comp.updatedAt
    // обновляется автоматически планировщиком статусов и не отражает изменений ориентирования.
    @ColumnInfo(name = "orient_server_updated_at")
    val serverUpdatedAt: Long? = null
)

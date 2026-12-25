package com.competra.local.database

import com.competra.local.entities.diary.PlanTemplateEntity
import com.competra.local.dao.diary.PlanTemplateDao
import com.competra.local.entities.diary.SeasonEntity
import com.competra.local.entities.diary.TrainingBlockEntity
import com.competra.local.dao.diary.SeasonDao
import com.competra.local.dao.livetrack.LiveTrackDao
import com.competra.local.dao.livetrack.MyStartDao
import com.competra.local.entities.livetrack.LiveTrackPointEntity
import com.competra.local.entities.livetrack.MyStartEntity
import com.competra.local.entities.livetrack.LiveTrackSessionEntity
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.competra.local.converters.CompetitionConverters
import com.competra.local.converters.ControlPointConverters
import com.competra.local.converters.ResultConverters
import com.competra.local.converters.UserConverter
import com.competra.local.dao.OrienteeringCompetitionDao
import com.competra.local.dao.ParticipantGroupDao
import com.competra.local.dao.UserDao
import com.competra.local.dao.orienteering.OrienteeringParticipantDao
import com.competra.local.dao.orienteering.OrienteeringResultDao
import com.competra.local.dao.orienteering.DistanceDao
import com.competra.local.dao.orienteering.UnassignedChipReadDao
import com.competra.local.entities.orienteering.UnassignedChipReadEntity
import com.competra.local.entities.orienteering.CompetitionRunEntity
import com.competra.local.entities.orienteering.RunGroupDistanceEntity
import com.competra.local.entities.orienteering.ChipAssignmentEntity
import com.competra.local.dao.orienteering.CompetitionRunDao
import com.competra.local.dao.diary.WorkoutDao
import com.competra.local.entities.orienteering.DistanceEntity
import com.competra.local.entities.orienteering.OrganizerEntity
import com.competra.local.entities.orienteering.OrienteeringCompetitionEntity
import com.competra.local.entities.orienteering.OrienteeringParticipantEntity
import com.competra.local.entities.orienteering.OrienteeringResultEntity
import com.competra.local.entities.orienteering.ParticipantGroupEntity
import com.competra.local.entities.orienteering.StageEntity
import com.competra.local.entities.diary.AzimuthLegResultEntity
import com.competra.local.entities.diary.BikeDetailsEntity
import com.competra.local.entities.diary.TrainingCourseEntity
import com.competra.local.dao.diary.TrainingCourseDao
import com.competra.local.dao.diary.PlannedSessionDao
import com.competra.local.entities.diary.PlannedSessionEntity
import com.competra.local.entities.diary.RunDetailsEntity
import com.competra.local.entities.diary.SkiDetailsEntity
import com.competra.local.entities.diary.WorkoutEntity
import com.competra.local.entities.diary.WorkoutLapEntity
import com.competra.local.entities.diary.WorkoutSourceLinkEntity
import com.competra.local.entities.diary.DismissedDeviceRecordEntity
import com.competra.local.entities.diary.DeviceWorkoutDraftEntity
import com.competra.local.dao.diary.DeviceSyncDao
import com.competra.local.entities.user.UserEntity
import com.competra.local.dao.sensors.PairedSensorDao
import com.competra.local.entities.sensors.PairedSensorEntity

// v42: переход идентичности соревнования на единый клиентский UUID
// (competitions.id/competitionId: Long → String). Локальная схема пересоздаётся
// через fallbackToDestructiveMigration; данные подтянутся с сервера при следующем pull.
// v43: поле isTest у соревнования (тестовые скрыты из публичной ленты).
// v44: crop rect для аватара пользователя и обложки соревнования.
// v45: тренировочный дневник (workouts + run/bike/ski_details).
// v46: live GPS-трекинг — колонка trackEncoded в workouts.
// v47: формат "по выбору" (score-О) — лимит времени/штраф/порог у ParticipantGroup,
// totalScore/scorePenalty у OrienteeringResult.
// v48: опциональный клуб-организатор соревнования (organizingClubId).
// v49: номер стартового КП дистанции (startControlPoint) — для StartTimeMode.BY_START_STATION.
// v52: буфер онлайн-трекинга бегуна (live_track_runner_sessions / live_track_runner_points).
// v53: координаты старта и финиша дистанции — темп на первом/последнем перегоне.
// v59: сессия онлайн-трека создаётся телефоном (isRegistered, rejectMessage) + кэш my_starts.
// v60: «Регистрация на финише» — флаг соревнования, isStatusManual/readAt результата, очередь unassigned_chip_reads.
// v63: пульсометр в дневнике — пульс тренировки (hrEncoded + агрегаты), paired_sensors, ЧСС макс/покоя пользователя.
// v64: тренировка азимута — training_courses, azimuth_leg_results, поля азимутной тренировки у workouts.
// v70: круги тренировки workout_laps (импорт FIT / GPX / TCX, этап 4а).
// v73: спортивный лабиринт и переиспользование чипов (competition_runs, run_group_distances, chip_assignments).
private const val DB_VERSION = 73

/**
 * Основной класс базы данных приложения (Room).
 */
@Database(
    entities = [
        OrienteeringCompetitionEntity::class,
        ParticipantGroupEntity::class,
        OrienteeringParticipantEntity::class,
        UserEntity::class,
        OrienteeringResultEntity::class,
        DistanceEntity::class,
        OrganizerEntity::class,
        StageEntity::class,
        WorkoutEntity::class,
        RunDetailsEntity::class,
        BikeDetailsEntity::class,
        SkiDetailsEntity::class,
        LiveTrackSessionEntity::class,
        LiveTrackPointEntity::class,
        MyStartEntity::class,
        UnassignedChipReadEntity::class,
        PairedSensorEntity::class,
        TrainingCourseEntity::class,
        AzimuthLegResultEntity::class,
        PlannedSessionEntity::class,
        SeasonEntity::class,
        TrainingBlockEntity::class,
        PlanTemplateEntity::class,
        WorkoutLapEntity::class,
        WorkoutSourceLinkEntity::class,
        DismissedDeviceRecordEntity::class,
        DeviceWorkoutDraftEntity::class,
        CompetitionRunEntity::class,
        RunGroupDistanceEntity::class,
        ChipAssignmentEntity::class
    ],
    version = DB_VERSION,
    exportSchema = false
)
@TypeConverters(
    CompetitionConverters::class,
    UserConverter::class,
    ControlPointConverters::class,
    ResultConverters::class
)
abstract class CompetraDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun orienteeringCompetitionDao(): OrienteeringCompetitionDao
    abstract fun participantGroupsDao(): ParticipantGroupDao
    abstract fun orienteeringParticipantDao(): OrienteeringParticipantDao
    abstract fun orienteeringResultDao(): OrienteeringResultDao
    abstract fun distanceDao(): DistanceDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun liveTrackDao(): LiveTrackDao
    abstract fun myStartDao(): MyStartDao
    abstract fun unassignedChipReadDao(): UnassignedChipReadDao
    abstract fun pairedSensorDao(): PairedSensorDao
    abstract fun trainingCourseDao(): TrainingCourseDao
    abstract fun plannedSessionDao(): PlannedSessionDao

    abstract fun seasonDao(): SeasonDao

    abstract fun planTemplateDao(): PlanTemplateDao

    abstract fun deviceSyncDao(): DeviceSyncDao

    abstract fun competitionRunDao(): CompetitionRunDao
}

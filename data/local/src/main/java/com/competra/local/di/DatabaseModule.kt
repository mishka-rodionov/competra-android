package com.competra.local.di

import com.competra.local.dao.diary.PlanTemplateDao
import com.competra.local.dao.diary.SeasonDao
import com.competra.local.dao.OrienteeringCompetitionDao
import com.competra.local.dao.ParticipantGroupDao
import com.competra.local.dao.UserDao
import com.competra.local.dao.orienteering.DistanceDao
import com.competra.local.dao.orienteering.OrienteeringParticipantDao
import com.competra.local.dao.orienteering.OrienteeringResultDao
import com.competra.local.dao.orienteering.UnassignedChipReadDao
import com.competra.local.dao.orienteering.CompetitionRunDao
import com.competra.local.dao.diary.TrainingCourseDao
import com.competra.local.dao.diary.PlannedSessionDao
import com.competra.local.dao.diary.WorkoutDao
import com.competra.local.dao.livetrack.LiveTrackDao
import com.competra.local.dao.livetrack.MyStartDao
import com.competra.local.database.DatabaseHelper
import com.competra.local.dao.sensors.PairedSensorDao
import org.koin.core.module.dsl.singleOf
import com.competra.local.dao.diary.DeviceSyncDao
import org.koin.dsl.module

val databaseModule = module {
    singleOf(::DatabaseHelper)
    single<UserDao> { get<DatabaseHelper>().db.userDao() }
    single<OrienteeringCompetitionDao> { get<DatabaseHelper>().db.orienteeringCompetitionDao() }
    single<ParticipantGroupDao> { get<DatabaseHelper>().db.participantGroupsDao() }
    single<OrienteeringParticipantDao> { get<DatabaseHelper>().db.orienteeringParticipantDao() }
    single<OrienteeringResultDao> { get<DatabaseHelper>().db.orienteeringResultDao() }
    single<DistanceDao> { get<DatabaseHelper>().db.distanceDao() }
    single<WorkoutDao> { get<DatabaseHelper>().db.workoutDao() }
    single<LiveTrackDao> { get<DatabaseHelper>().db.liveTrackDao() }
    single<MyStartDao> { get<DatabaseHelper>().db.myStartDao() }
    single<UnassignedChipReadDao> { get<DatabaseHelper>().db.unassignedChipReadDao() }
    single<PairedSensorDao> { get<DatabaseHelper>().db.pairedSensorDao() }
    single<TrainingCourseDao> { get<DatabaseHelper>().db.trainingCourseDao() }
    single<PlannedSessionDao> { get<DatabaseHelper>().db.plannedSessionDao() }
    single<SeasonDao> { get<DatabaseHelper>().db.seasonDao() }
    single<PlanTemplateDao> { get<DatabaseHelper>().db.planTemplateDao() }
    single<DeviceSyncDao> { get<DatabaseHelper>().db.deviceSyncDao() }
    single<CompetitionRunDao> { get<DatabaseHelper>().db.competitionRunDao() }
}
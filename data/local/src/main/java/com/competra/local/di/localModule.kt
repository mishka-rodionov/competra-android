package com.competra.local.di

import com.competra.local.repository.diary.PlanTemplateLocalRepositoryImpl
import com.competra.domain.repository.diary.PlanTemplateLocalRepository
import com.competra.local.repository.diary.SeasonLocalRepositoryImpl
import com.competra.domain.repository.diary.SeasonLocalRepository
import com.competra.domain.repository.livetrack.LiveTrackLocalRepository
import com.competra.domain.repository.livetrack.MyStartsRepository
import com.competra.local.repository.livetrack.LiveTrackLocalRepositoryImpl
import com.competra.local.repository.livetrack.MyStartsRepositoryImpl
import com.competra.domain.repository.auth.TokenRepository
import com.competra.domain.repository.diary.TrainingCourseLocalRepository
import com.competra.domain.repository.diary.WorkoutLocalRepository
import com.competra.domain.repository.onboarding.OnboardingRepository
import com.competra.domain.repository.orienteering.OrienteeringCompetitionLocalRepository
import com.competra.domain.repository.push.PushPreferencesRepository
import com.competra.domain.repository.user.UserRepository
import com.competra.local.repository.OrienteeringCompetitionLocalRepositoryImpl
import com.competra.local.repository.UnassignedChipReadRepositoryImpl
import com.competra.local.repository.CompetitionRunLocalRepositoryImpl
import com.competra.domain.repository.orienteering.CompetitionRunLocalRepository
import com.competra.domain.repository.orienteering.UnassignedChipReadRepository
import com.competra.local.repository.auth.TokenRepositoryImpl
import com.competra.local.repository.diary.TrainingCourseLocalRepositoryImpl
import com.competra.local.repository.diary.PlannedSessionLocalRepositoryImpl
import com.competra.domain.repository.diary.PlannedSessionLocalRepository
import com.competra.local.repository.diary.WorkoutLocalRepositoryImpl
import com.competra.local.repository.onboarding.OnboardingRepositoryImpl
import com.competra.local.repository.push.PushPreferencesRepositoryImpl
import com.competra.local.repository.user.UserRepositoryImpl
import com.competra.domain.repository.sensors.PairedSensorRepository
import com.competra.local.repository.sensors.PairedSensorRepositoryImpl
import org.koin.core.module.dsl.singleOf
import com.competra.domain.repository.diary.DeviceWorkoutLocalRepository
import com.competra.local.repository.diary.DeviceWorkoutLocalRepositoryImpl
import org.koin.dsl.bind
import org.koin.dsl.module

val localModule = module {
    singleOf(::TokenRepositoryImpl) bind TokenRepository::class
    singleOf(::OrienteeringCompetitionLocalRepositoryImpl) bind OrienteeringCompetitionLocalRepository::class
    singleOf(::UserRepositoryImpl) bind UserRepository::class
    singleOf(::OnboardingRepositoryImpl) bind OnboardingRepository::class
    singleOf(::WorkoutLocalRepositoryImpl) bind WorkoutLocalRepository::class
    singleOf(::PushPreferencesRepositoryImpl) bind PushPreferencesRepository::class
    singleOf(::LiveTrackLocalRepositoryImpl) bind LiveTrackLocalRepository::class
    singleOf(::MyStartsRepositoryImpl) bind MyStartsRepository::class
    singleOf(::UnassignedChipReadRepositoryImpl) bind UnassignedChipReadRepository::class
    singleOf(::CompetitionRunLocalRepositoryImpl) bind CompetitionRunLocalRepository::class
    singleOf(::PairedSensorRepositoryImpl) bind PairedSensorRepository::class
    singleOf(::TrainingCourseLocalRepositoryImpl) bind TrainingCourseLocalRepository::class
    singleOf(::PlannedSessionLocalRepositoryImpl) bind PlannedSessionLocalRepository::class
    singleOf(::SeasonLocalRepositoryImpl) bind SeasonLocalRepository::class
    singleOf(::PlanTemplateLocalRepositoryImpl) bind PlanTemplateLocalRepository::class
    single<DeviceWorkoutLocalRepository> { DeviceWorkoutLocalRepositoryImpl(get()) }
}
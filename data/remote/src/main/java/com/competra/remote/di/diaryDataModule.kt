package com.competra.remote.di

import com.competra.remote.datasource.diary.PlanTemplateRemoteDataSource
import com.competra.remote.repository.diary.PlanTemplateRemoteRepositoryImpl
import com.competra.domain.repository.diary.PlanTemplateRemoteRepository
import com.competra.remote.datasource.diary.SeasonRemoteDataSource
import com.competra.remote.repository.diary.SeasonRemoteRepositoryImpl
import com.competra.domain.repository.diary.SeasonRemoteRepository
import com.competra.remote.datasource.diary.RaceResultRemoteDataSource
import com.competra.remote.repository.diary.RaceResultRemoteRepositoryImpl
import com.competra.domain.repository.diary.RaceResultRemoteRepository
import com.competra.domain.repository.diary.TrainingCourseRemoteRepository
import com.competra.domain.repository.diary.PlannedSessionRemoteRepository
import com.competra.remote.datasource.diary.PlannedSessionRemoteDataSource
import com.competra.remote.repository.diary.PlannedSessionRemoteRepositoryImpl
import com.competra.domain.repository.diary.WorkoutRemoteRepository
import com.competra.remote.datasource.diary.TrainingCourseRemoteDataSource
import com.competra.remote.repository.diary.TrainingCourseRemoteRepositoryImpl
import com.competra.remote.datasource.diary.WorkoutRemoteDataSource
import com.competra.remote.extension.singleRemoteDataSourceOf
import com.competra.remote.repository.diary.WorkoutRemoteRepositoryImpl
import org.koin.core.module.dsl.singleOf
import com.competra.remote.datasource.diary.DeviceConnectionRemoteDataSource
import com.competra.remote.repository.diary.DeviceConnectionRemoteRepositoryImpl
import com.competra.domain.repository.diary.DeviceConnectionRemoteRepository
import org.koin.dsl.bind
import org.koin.dsl.module

val diaryDataModule = module {
    singleRemoteDataSourceOf(WorkoutRemoteDataSource::class.java)
    singleOf(::WorkoutRemoteRepositoryImpl) bind WorkoutRemoteRepository::class
    singleRemoteDataSourceOf(TrainingCourseRemoteDataSource::class.java)
    singleOf(::TrainingCourseRemoteRepositoryImpl) bind TrainingCourseRemoteRepository::class
    singleRemoteDataSourceOf(PlannedSessionRemoteDataSource::class.java)
    singleOf(::PlannedSessionRemoteRepositoryImpl) bind PlannedSessionRemoteRepository::class
    singleRemoteDataSourceOf(RaceResultRemoteDataSource::class.java)
    singleOf(::RaceResultRemoteRepositoryImpl) bind RaceResultRemoteRepository::class
    singleRemoteDataSourceOf(SeasonRemoteDataSource::class.java)
    singleOf(::SeasonRemoteRepositoryImpl) bind SeasonRemoteRepository::class
    singleRemoteDataSourceOf(PlanTemplateRemoteDataSource::class.java)
    singleOf(::PlanTemplateRemoteRepositoryImpl) bind PlanTemplateRemoteRepository::class
    singleRemoteDataSourceOf(DeviceConnectionRemoteDataSource::class.java)
    singleOf(::DeviceConnectionRemoteRepositoryImpl) bind DeviceConnectionRemoteRepository::class
}

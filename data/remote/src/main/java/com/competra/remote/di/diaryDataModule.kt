package com.competra.remote.di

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
import org.koin.dsl.bind
import org.koin.dsl.module

val diaryDataModule = module {
    singleRemoteDataSourceOf(WorkoutRemoteDataSource::class.java)
    singleOf(::WorkoutRemoteRepositoryImpl) bind WorkoutRemoteRepository::class
    singleRemoteDataSourceOf(TrainingCourseRemoteDataSource::class.java)
    singleOf(::TrainingCourseRemoteRepositoryImpl) bind TrainingCourseRemoteRepository::class
    singleRemoteDataSourceOf(PlannedSessionRemoteDataSource::class.java)
    singleOf(::PlannedSessionRemoteRepositoryImpl) bind PlannedSessionRemoteRepository::class
}

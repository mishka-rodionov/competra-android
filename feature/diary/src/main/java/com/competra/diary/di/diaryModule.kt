package com.competra.diary.di

import com.competra.diary.data.interactors.PlanTemplateInteractor
import com.competra.diary.presentation.season.SeasonViewModel
import com.competra.diary.presentation.season.BlockEditorViewModel
import com.competra.diary.data.interactors.SeasonInteractor
import com.competra.diary.presentation.form.FormViewModel
import com.competra.diary.data.azimuth.AzimuthMapStorage
import com.competra.diary.data.interactors.TrainingCourseInteractor
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.diary.presentation.plan.PlannedSessionEditorViewModel
import com.competra.diary.data.list.DiaryViewPreferences
import com.competra.diary.presentation.azimuth.AzimuthAnalysisViewModel
import com.competra.diary.presentation.azimuth.AzimuthCourseEditorViewModel
import com.competra.diary.presentation.azimuth.AzimuthCoursesViewModel
import com.competra.diary.presentation.azimuth.AzimuthSessionViewModel
import com.competra.diary.presentation.azimuth.AzimuthSetupViewModel
import com.competra.diary.presentation.detail.WorkoutDetailViewModel
import com.competra.diary.presentation.editor.WorkoutEditorViewModel
import com.competra.diary.presentation.fileimport.WorkoutImportViewModel
import com.competra.diary.presentation.list.DiaryListViewModel
import com.competra.diary.presentation.picker.WorkoutTypePickerViewModel
import com.competra.diary.presentation.sensors.SensorsViewModel
import com.competra.diary.presentation.stats.StatsViewModel
import com.competra.diary.presentation.track.WorkoutTrackViewModel
import com.competra.diary.presentation.tracking.LiveTrackingViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import com.competra.diary.presentation.devices.DeviceConnectionsViewModel
import com.competra.diary.presentation.devices.DeviceConsentViewModel
import org.koin.dsl.module

val diaryModule = module {
    factoryOf(::WorkoutInteractor)
    factoryOf(::PlannedSessionInteractor)
    factoryOf(::SeasonInteractor)
    factoryOf(::PlanTemplateInteractor)
    viewModelOf(::PlannedSessionEditorViewModel)
    factoryOf(::DiaryViewPreferences)
    viewModelOf(::DiaryListViewModel)
    viewModelOf(::StatsViewModel)
    viewModelOf(::FormViewModel)
    viewModelOf(::SeasonViewModel)
    viewModelOf(::BlockEditorViewModel)
    viewModelOf(::WorkoutTypePickerViewModel)
    viewModelOf(::WorkoutEditorViewModel)
    viewModelOf(::WorkoutImportViewModel)
    viewModelOf(::WorkoutDetailViewModel)
    viewModelOf(::LiveTrackingViewModel)
    viewModelOf(::WorkoutTrackViewModel)
    viewModelOf(::SensorsViewModel)
    viewModelOf(::DeviceConnectionsViewModel)
    viewModelOf(::DeviceConsentViewModel)

    factoryOf(::TrainingCourseInteractor)
    factoryOf(::AzimuthMapStorage)
    viewModelOf(::AzimuthCoursesViewModel)
    viewModelOf(::AzimuthCourseEditorViewModel)
    viewModelOf(::AzimuthSetupViewModel)
    viewModelOf(::AzimuthSessionViewModel)
    viewModelOf(::AzimuthAnalysisViewModel)
}

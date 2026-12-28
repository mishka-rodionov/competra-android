package com.competra.diary.navigation

import com.competra.diary.presentation.season.SeasonScreen
import com.competra.diary.presentation.season.BlockEditorScreen
import com.competra.diary.presentation.form.FormScreen
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.competra.data.navigation.DiaryNavigation
import com.competra.diary.presentation.azimuth.AzimuthAnalysisScreen
import com.competra.diary.presentation.azimuth.AzimuthCourseEditorScreen
import com.competra.diary.presentation.azimuth.AzimuthCoursesScreen
import com.competra.diary.presentation.azimuth.AzimuthSessionScreen
import com.competra.diary.presentation.azimuth.AzimuthSetupScreen
import com.competra.diary.presentation.detail.WorkoutDetailScreen
import com.competra.diary.presentation.editor.WorkoutEditorScreen
import com.competra.diary.presentation.fileimport.WorkoutImportScreen
import com.competra.diary.presentation.list.DiaryListScreen
import com.competra.diary.presentation.picker.WorkoutTypePickerScreen
import com.competra.diary.presentation.plan.PlannedSessionEditorScreen
import com.competra.diary.presentation.sensors.SensorsScreen
import com.competra.diary.presentation.devices.DeviceConnectionsScreen
import com.competra.diary.presentation.devices.DeviceConsentScreen
import com.competra.diary.presentation.stats.StatsScreen
import com.competra.diary.presentation.track.WorkoutTrackScreen
import com.competra.diary.presentation.tracking.LiveTrackingScreen
import com.competra.domain.models.diary.SportType

/**
 * Граф навигации для раздела "Тренировочный дневник".
 */
fun NavGraphBuilder.diaryGraph() {
    composable<DiaryNavigation.DiaryRoute> { DiaryListScreen() }

    composable<DiaryNavigation.WorkoutEditorRoute> { backStackEntry ->
        val route: DiaryNavigation.WorkoutEditorRoute = backStackEntry.toRoute()
        WorkoutEditorScreen(
            workoutId = route.workoutId,
            date = route.date,
            status = route.status,
            plannedSessionId = route.plannedSessionId
        )
    }

    composable<DiaryNavigation.PlannedSessionEditorRoute> { backStackEntry ->
        val route: DiaryNavigation.PlannedSessionEditorRoute = backStackEntry.toRoute()
        PlannedSessionEditorScreen(
            plannedSessionId = route.plannedSessionId,
            date = route.date,
            fromCalendar = route.fromCalendar
        )
    }

    composable<DiaryNavigation.WorkoutDetailRoute> { backStackEntry ->
        val route: DiaryNavigation.WorkoutDetailRoute = backStackEntry.toRoute()
        WorkoutDetailScreen(workoutId = route.workoutId)
    }

    composable<DiaryNavigation.WorkoutTypePickerRoute> { WorkoutTypePickerScreen() }

    composable<DiaryNavigation.WorkoutImportRoute> { backStackEntry ->
        val route: DiaryNavigation.WorkoutImportRoute = backStackEntry.toRoute()
        WorkoutImportScreen(uri = route.uri)
    }

    composable<DiaryNavigation.LiveTrackingRoute> { backStackEntry ->
        val route: DiaryNavigation.LiveTrackingRoute = backStackEntry.toRoute()
        LiveTrackingScreen(
            sportType = SportType.fromName(route.sportType) ?: SportType.RUNNING,
            plannedSessionId = route.plannedSessionId
        )
    }

    composable<DiaryNavigation.WorkoutTrackRoute> { backStackEntry ->
        val route: DiaryNavigation.WorkoutTrackRoute = backStackEntry.toRoute()
        WorkoutTrackScreen(workoutId = route.workoutId)
    }

    composable<DiaryNavigation.SensorsRoute> { SensorsScreen() }
    composable<DiaryNavigation.DeviceConnectionsRoute> { DeviceConnectionsScreen() }
    composable<DiaryNavigation.DeviceConsentRoute> { DeviceConsentScreen() }

    composable<DiaryNavigation.StatsRoute> { StatsScreen() }
    composable<DiaryNavigation.FormRoute> { FormScreen() }
    composable<DiaryNavigation.SeasonRoute> { SeasonScreen() }
    composable<DiaryNavigation.BlockEditorRoute> { backStackEntry ->
        val route: DiaryNavigation.BlockEditorRoute = backStackEntry.toRoute()
        BlockEditorScreen(blockId = route.blockId, seasonId = route.seasonId, startDate = route.startDate)
    }

    // Тренировка азимута.
    composable<DiaryNavigation.AzimuthCoursesRoute> { backStackEntry ->
        val route: DiaryNavigation.AzimuthCoursesRoute = backStackEntry.toRoute()
        AzimuthCoursesScreen(plannedSessionId = route.plannedSessionId)
    }
    composable<DiaryNavigation.AzimuthCourseEditorRoute> { backStackEntry ->
        val route: DiaryNavigation.AzimuthCourseEditorRoute = backStackEntry.toRoute()
        AzimuthCourseEditorScreen(courseId = route.courseId)
    }
    composable<DiaryNavigation.AzimuthSetupRoute> { backStackEntry ->
        val route: DiaryNavigation.AzimuthSetupRoute = backStackEntry.toRoute()
        AzimuthSetupScreen(courseId = route.courseId, plannedSessionId = route.plannedSessionId)
    }
    composable<DiaryNavigation.AzimuthSessionRoute> { AzimuthSessionScreen() }
    composable<DiaryNavigation.AzimuthAnalysisRoute> { backStackEntry ->
        val route: DiaryNavigation.AzimuthAnalysisRoute = backStackEntry.toRoute()
        AzimuthAnalysisScreen(workoutId = route.workoutId)
    }
}

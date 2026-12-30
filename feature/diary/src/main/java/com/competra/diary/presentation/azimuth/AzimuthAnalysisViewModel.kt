package com.competra.diary.presentation.azimuth

import android.hardware.GeomagneticField
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.viewModelScope
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.designsystem.colors.MapColors
import com.competra.diary.data.azimuth.AzimuthAnalysisAction
import com.competra.diary.data.azimuth.AzimuthAnalysisState
import com.competra.diary.data.interactors.TrainingCourseInteractor
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.presentation.common.ColoredLine
import com.competra.diary.presentation.common.TRACK_CASING_COLOR
import com.competra.domain.diary.TrackCodec
import com.competra.domain.diary.TrackPoint
import com.competra.domain.diary.azimuth.AzimuthSummary
import com.competra.domain.diary.azimuth.AzimuthTrackAnalysis
import com.competra.domain.diary.azimuth.DeviationLevel
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Цвет уровня раскраски трека по отклонению (тот же, что в web `src/lib/azimuth.ts`). */
fun deviationLevelColor(level: DeviationLevel): Int = when (level) {
    DeviationLevel.INSIDE -> MapColors.deviationInside
    DeviationLevel.NEAR -> MapColors.deviationNear
    DeviationLevel.FAR -> MapColors.deviationFar
    DeviationLevel.NONE -> MapColors.noData
}.toArgb()

/** ViewModel разбора азимутной тренировки. */
class AzimuthAnalysisViewModel(
    private val workoutInteractor: WorkoutInteractor,
    private val courseInteractor: TrainingCourseInteractor,
    private val navigation: Navigation
) : BaseViewModel<AzimuthAnalysisState>(AzimuthAnalysisState()) {

    /** Загружает тренировку, дистанцию и пересчитывает профиль и раскраску из трека. */
    fun load(workoutId: Long) {
        viewModelScope.launch(Dispatchers.Default) {
            val workout = workoutInteractor.getWorkoutById(workoutId).getOrNull()
            val course = workout?.workout?.trainingCourseId?.let { courseInteractor.getById(it) }
            val legs = workout?.azimuthLegs.orEmpty()
            val startedAt = workout?.workout?.startedAt ?: 0L
            val corridor = workout?.workout?.corridorHalfWidthMeters ?: com.competra.domain.diary.azimuth.AzimuthDefaults.CORRIDOR_HALF_WIDTH_M
            val track = TrackCodec.decode(startedAt, workout?.workout?.trackEncoded)
            val smoothed = AzimuthTrackAnalysis.smooth(track)
            val profiles = if (course != null) AzimuthTrackAnalysis.profiles(
                    course.points,
                    legs,
                    smoothed,
                    startedAt
                ) else emptyList()
            val lines = if (smoothed.size > 1) {
                val chunks = AzimuthTrackAnalysis.coloring(smoothed, profiles, corridor)
                listOf(ColoredLine(smoothed.map { TrackPoint(it.lat, it.lon, it.timestampMs) }, TRACK_CASING_COLOR, 11f)) +
                    chunks.map { ColoredLine(it.points, deviationLevelColor(it.level), 7f) }
            } else {
                emptyList()
            }
            val declination = course?.points?.firstOrNull()?.let {
                GeomagneticField(
                    it.latitude.toFloat(),
                    it.longitude.toFloat(),
                    0f,
                    startedAt.takeIf { t -> t > 0 } ?: System.currentTimeMillis()
                )
                    .declination.toDouble()
            }
            updateState {
                copy(
                    workout = workout,
                    course = course,
                    summary = AzimuthSummary.of(legs),
                    profiles = profiles,
                    trackLines = lines,
                    declinationDeg = declination,
                    selectedLeg = profiles.firstOrNull()?.legIndex ?: legs.firstOrNull()?.legIndex,
                    isLoading = false
                )
            }
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            AzimuthAnalysisAction.Back -> viewModelScope.launch { navigation.back() }
            is AzimuthAnalysisAction.SelectLeg -> updateState { copy(selectedLeg = action.legIndex) }
            AzimuthAnalysisAction.RunAgain -> {
                val course = stateValue.course?.takeIf { !it.isDeleted } ?: return
                viewModelScope.launch { navigation.navigate(DiaryNavigation.AzimuthSetupRoute(course.id)) }
            }
        }
    }
}

package com.competra.diary.data.azimuth

import com.competra.domain.diary.TrackPoint
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.ui.AzimuthTrackingSnapshot
import com.competra.ui.BaseAction
import com.competra.ui.BaseState
import com.competra.ui.WorkoutTrackingStatus

/**
 * Экран бега азимутной тренировки. Карту и позицию во время бега не показываем — только на паузе.
 *
 * @property isMapVisible Карта открыта (только на паузе).
 */
data class AzimuthSessionState(
    val status: WorkoutTrackingStatus? = null,
    val elapsedSeconds: Int = 0,
    val azimuth: AzimuthTrackingSnapshot? = null,
    val points: List<TrackPoint> = emptyList(),
    val course: TrainingCourse? = null,
    val isStopDialogVisible: Boolean = false,
    val isMapVisible: Boolean = false,
    val isBlind: Boolean = false
) : BaseState

/** Действия экрана бега. */
sealed interface AzimuthSessionAction : BaseAction {
    data object SkipControl : AzimuthSessionAction
    data object Pause : AzimuthSessionAction
    data object Resume : AzimuthSessionAction
    data object ShowMap : AzimuthSessionAction
    data object HideMap : AzimuthSessionAction
    data object Finish : AzimuthSessionAction
    data object CancelFinish : AzimuthSessionAction
    data object ConfirmSave : AzimuthSessionAction
    data object ConfirmDiscard : AzimuthSessionAction
}

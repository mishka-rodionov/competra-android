package com.competra.diary.presentation.azimuth

import android.hardware.GeomagneticField
import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.core.tracking.LiveTrackRecorderState
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.azimuth.AzimuthMapStorage
import com.competra.diary.data.azimuth.AzimuthSetupAction
import com.competra.diary.data.azimuth.AzimuthSetupState
import com.competra.diary.data.azimuth.OfflineMapStatus
import com.competra.diary.data.azimuth.SetupLeg
import com.competra.diary.data.interactors.TrainingCourseInteractor
import com.competra.domain.diary.azimuth.AzimuthDefaults
import com.competra.domain.diary.azimuth.LegGeometry
import com.competra.domain.models.diary.azimuth.AzimuthCueChannel
import com.competra.domain.models.diary.azimuth.AzimuthSessionConfig
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.ui.AzimuthCuePreview
import com.competra.ui.BaseAction
import com.competra.ui.WorkoutTrackingController
import com.competra.ui.WorkoutTrackingRepository
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel подготовки к азимутной тренировке: перегоны для сверки с компасом, режим, коридор, канал
 * сигналов, «Проверить звук», растр карты в файлы приложения (работа без интернета) и запуск записи.
 * Запуск запрещён, пока идёт онлайн-трекинг на соревновании (фейр-плей).
 */
class AzimuthSetupViewModel(
    private val interactor: TrainingCourseInteractor,
    private val mapStorage: AzimuthMapStorage,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker,
    private val controller: WorkoutTrackingController,
    private val trackingRepository: WorkoutTrackingRepository,
    private val liveTrackRecorderState: LiveTrackRecorderState,
    private val cuePreview: AzimuthCuePreview
) : BaseViewModel<AzimuthSetupState>(AzimuthSetupState()) {

    private var courseId: Long? = null

    /** Плановая, с карточки которой начата тренировка; null — без плана. */
    private var plannedSessionId: Long? = null

    /** Загружает дистанцию (повторно — после правки точек); [planId] — тренировка начата с плановой. */
    fun load(id: Long, planId: Long? = null) {
        courseId = id
        plannedSessionId = planId
        viewModelScope.launch {
            val course = interactor.getById(id)
            if (course == null || course.points.size < 2) {
                updateState { copy(isMissing = true) }
                return@launch
            }
            interactor.syncIfNeeded(course)
            updateState {
                copy(
                    course = course,
                    legs = legsOf(course),
                    offlineMap = when {
                        course.map == null -> OfflineMapStatus.NO_MAP
                        mapStorage.isStored(course) -> OfflineMapStatus.STORED
                        else -> OfflineMapStatus.DOWNLOADING
                    },
                    headphonesConnected = cuePreview.areHeadphonesConnected()
                )
            }
            if (course.map != null && !mapStorage.isStored(course)) downloadMap(course)
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            AzimuthSetupAction.Back -> viewModelScope.launch { navigation.back() }
            is AzimuthSetupAction.SelectMode -> updateState { copy(mode = action.mode) }
            is AzimuthSetupAction.CorridorChanged -> updateState {
                copy(
                    corridorHalfWidthMeters = action.meters.coerceIn(
                        AzimuthDefaults.MIN_CORRIDOR_HALF_WIDTH_M,
                        AzimuthDefaults.MAX_CORRIDOR_HALF_WIDTH_M
                    )
                )
            }
            is AzimuthSetupAction.SelectChannel -> {
                updateState { copy(cueChannel = action.channel) }
                if (action.channel == AzimuthCueChannel.VOICE) checkVoice()
            }
            AzimuthSetupAction.TestCues -> {
                cuePreview.preview(stateValue.cueChannel)
                updateState { copy(headphonesConnected = cuePreview.areHeadphonesConnected()) }
                if (stateValue.cueChannel == AzimuthCueChannel.VOICE) checkVoice()
            }
            AzimuthSetupAction.RetryMap -> stateValue.course?.let { downloadMap(it) }
            AzimuthSetupAction.EditCourse -> {
                val id = courseId ?: return
                viewModelScope.launch { navigation.navigate(DiaryNavigation.AzimuthCourseEditorRoute(id)) }
            }
            AzimuthSetupAction.DismissBlocked -> updateState { copy(blockedMessage = null) }
            AzimuthSetupAction.Start -> start()
        }
    }

    private fun downloadMap(course: TrainingCourse) {
        updateState { copy(offlineMap = OfflineMapStatus.DOWNLOADING) }
        viewModelScope.launch {
            val path = mapStorage.ensureStored(course)
            updateState {
                copy(
                    offlineMap = if (path != null) OfflineMapStatus.STORED else OfflineMapStatus.FAILED,
                    course = this.course?.copy(mapFilePath = path ?: this.course.mapFilePath)
                )
            }
        }
    }

    /** Голос появляется не сразу: движок TTS поднимается пару секунд. */
    private fun checkVoice() {
        viewModelScope.launch {
            repeat(VOICE_CHECK_ATTEMPTS) {
                val available = cuePreview.isVoiceAvailable()
                updateState { copy(voiceAvailable = available) }
                if (available != null) return@launch
                delay(VOICE_CHECK_INTERVAL_MS)
            }
        }
    }

    private fun start() {
        val state = stateValue
        val course = state.course ?: return
        if (liveTrackRecorderState.snapshot.value.recordingSessionId != null) {
            updateState {
                copy(
                    blockedMessage = "Сейчас идёт онлайн-трекинг на соревновании. Тренировку азимута можно начать после того, как трек будет остановлен."
                )
            }
            return
        }
        if (trackingRepository.snapshot.value != null) {
            updateState { copy(
                blockedMessage = "Уже идёт другая тренировка. Завершите её, чтобы начать тренировку азимута."
            ) }
            return
        }
        val config = AzimuthSessionConfig(
            course.id,
            state.mode,
            state.corridorHalfWidthMeters,
            state.cueChannel,
            plannedSessionId
        )
        analytics.trackEvent(
            AnalyticsEvent.DiaryAzimuthStarted(
                mode = state.mode.toAnalytics(),
                corridorMeters = state.corridorHalfWidthMeters,
                legsCount = course.legsCount,
                cueChannel = state.cueChannel.toAnalytics()
            )
        )
        viewModelScope.launch {
            controller.startAzimuth(config)
            navigation.navigate(DiaryNavigation.AzimuthSessionRoute)
        }
    }

    private suspend fun legsOf(course: TrainingCourse): List<SetupLeg> = withContext(Dispatchers.Default) {
        val first = course.points.first()
        val declination = GeomagneticField(
            first.latitude.toFloat(),
            first.longitude.toFloat(),
            0f,
            System.currentTimeMillis()
        ).declination
        course.points.zipWithNext { a, b ->
            val geometry = LegGeometry.of(a, b)
            SetupLeg(
                fromLabel = a.label,
                toLabel = b.label,
                lengthMeters = geometry.lengthMeters,
                bearingDeg = geometry.bearingDeg,
                magneticBearingDeg = (geometry.bearingDeg - declination + 360.0) % 360.0
            )
        }
    }

    override fun onCleared() {
        cuePreview.release()
        super.onCleared()
    }

    private companion object {
        const val VOICE_CHECK_ATTEMPTS = 10
        const val VOICE_CHECK_INTERVAL_MS = 500L
    }
}

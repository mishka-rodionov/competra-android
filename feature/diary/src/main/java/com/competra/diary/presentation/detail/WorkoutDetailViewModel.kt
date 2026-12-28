package com.competra.diary.presentation.detail

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.data.navigation.ProfileNavigation
import com.competra.diary.presentation.common.currentHeartRateZones
import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.timeInZonesSec
import com.competra.domain.repository.user.UserRepository
import com.competra.diary.data.detail.WorkoutDetailAction
import com.competra.diary.data.detail.WorkoutDetailState
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.domain.diary.load.sessionRpe
import com.competra.domain.diary.load.trimp
import com.competra.domain.diary.plan.linkCandidates
import java.time.ZoneId
import com.competra.diary.presentation.editor.toAnalytics
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import com.competra.core.sync.HealthConnectSyncRunner
import com.competra.diary.data.detail.MergeChoice
import com.competra.domain.diary.TrackCodec
import com.competra.domain.diary.fileimport.DeviceWorkoutMerge
import com.competra.domain.diary.fileimport.mergeConfirmed
import com.competra.domain.diary.fileimport.toNewWorkout
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.repository.diary.DeviceWorkoutLocalRepository
import com.competra.domain.repository.diary.HealthConnectStateRepository

/** ViewModel карточки одной тренировки. */
class WorkoutDetailViewModel(
    private val interactor: WorkoutInteractor,
    private val planInteractor: PlannedSessionInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker,
    private val userRepository: UserRepository,
    private val deviceWorkouts: DeviceWorkoutLocalRepository,
    private val healthConnectState: HealthConnectStateRepository,
    private val healthConnectRunner: HealthConnectSyncRunner
) : BaseViewModel<WorkoutDetailState>(WorkoutDetailState()) {

    private var observedWorkoutId: Long? = null

    /** Загружает тренировку и считает разбор пульса по текущим зонам профиля. */
    fun load(workoutId: Long) {
        observeDeviceState(workoutId)
        viewModelScope.launch(Dispatchers.IO) {
            val workout = interactor.getWorkoutById(workoutId).getOrNull()
            val samples = workout?.workout?.let { HeartRateCodec.decode(it.startedAt ?: 0L, it.hrEncoded) }.orEmpty()
            val zones = if (samples.isEmpty()) null else userRepository.currentHeartRateZones()
            val plan = workout?.workout?.plannedSessionId?.let { planInteractor.getById(it) }?.takeIf { !it.isDeleted }
            updateState {
                copy(
                    workout = workout,
                    heartRateSamples = samples,
                    heartRateZones = zones,
                    timeInZonesSec = zones?.let { timeInZonesSec(samples, it) }.orEmpty(),
                    plan = plan,
                    sessionRpe = workout?.workout?.sessionRpe(),
                    trimp = workout?.workout?.trimp(zones)
                )
            }
            updateRouteConsent(healthConnectState.observeRouteConsentPending().first())
        }
    }

    /** Черновик-дубль с часов и маршрут, ждущий согласия (`watch-sync.md`, разделы 5.2 и 6). */
    private fun observeDeviceState(workoutId: Long) {
        if (observedWorkoutId == workoutId) return
        observedWorkoutId = workoutId
        deviceWorkouts.observeDrafts()
            .onEach { drafts -> updateState { copy(
                duplicateDraft = drafts.firstOrNull { it.duplicateOfWorkoutId == workoutId }
            ) } }
            .launchIn(viewModelScope)
        healthConnectState.observeRouteConsentPending()
            .onEach { updateRouteConsent(it) }
            .launchIn(viewModelScope)
    }

    private fun updateRouteConsent(pending: Set<String>) {
        val links = stateValue.workout?.sourceLinks.orEmpty()
        val id = links.firstOrNull { it.source == WorkoutSource.HEALTH_CONNECT && it.externalId in pending }?.externalId
        updateState { copy(routeConsentExternalId = id.takeIf { workout?.workout?.trackEncoded == null }) }
    }

    private fun openMerge() {
        val draft = stateValue.duplicateDraft ?: return
        val existing = stateValue.workout ?: return
        val phonePoints = existing.workout.trackEncoded?.let { TrackCodec.decode(existing.workout.startedAt ?: 0L, it).size } ?: 0
        updateState {
            copy(
                mergeDialog = MergeChoice(
                    deviceTrack = DeviceWorkoutMerge.deviceTrackHasMorePoints(draft.device, existing),
                    deviceHeartRate = DeviceWorkoutMerge.deviceHeartRateHasMoreSamples(draft.device, existing),
                    phoneTrackPoints = phonePoints,
                    phoneHeartRate = existing.workout.hrEncoded != null
                )
            )
        }
    }

    private fun confirmMerge() {
        val draft = stateValue.duplicateDraft ?: return
        val existing = stateValue.workout ?: return
        val choice = stateValue.mergeDialog ?: return
        updateState { copy(mergeDialog = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val merged = draft.device.mergeConfirmed(
                existing,
                takeDeviceTrack = choice.deviceTrack,
                takeDeviceHeartRate = choice.deviceHeartRate
            )
            interactor.updateWorkout(merged).onSuccess {
                deviceWorkouts.deleteDraft(draft.device.link)
                analytics.trackEvent(
                    AnalyticsEvent.DiaryDeviceWorkoutsMerged(AnalyticsEvent.DiaryDeviceProvider.HEALTH_CONNECT)
                )
            }
            load(existing.workout.id)
        }
    }

    private fun keepSeparate() {
        val draft = stateValue.duplicateDraft ?: return
        viewModelScope.launch(Dispatchers.IO) {
            interactor.saveWorkout(draft.device.toNewWorkout()).onSuccess { saved ->
                deviceWorkouts.deleteDraft(draft.device.link)
                healthConnectState.addNewWorkoutIds(listOf(saved.workout.id))
            }
        }
    }

    private fun onRouteConsent(granted: Boolean) {
        val externalId = stateValue.routeConsentExternalId ?: return
        val workoutId = stateValue.workout?.workout?.id ?: return
        if (!granted) return
        updateState { copy(isLoadingRoute = true) }
        viewModelScope.launch(Dispatchers.IO) {
            healthConnectRunner.reloadRoute(externalId)
            updateState { copy(isLoadingRoute = false) }
            load(workoutId)
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            WorkoutDetailAction.EditClick -> {
                val workoutId = stateValue.workout?.workout?.id ?: return
                viewModelScope.launch { navigation.navigate(DiaryNavigation.WorkoutEditorRoute(workoutId)) }
            }
            WorkoutDetailAction.DeleteClick -> updateState { copy(isDeleteDialogVisible = true) }
            WorkoutDetailAction.CancelDeleteClick -> updateState { copy(isDeleteDialogVisible = false) }
            WorkoutDetailAction.ConfirmDeleteClick -> {
                val workout = stateValue.workout?.workout ?: return
                updateState { copy(isDeleteDialogVisible = false) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.deleteWorkout(workout.id).onSuccess {
                        analytics.trackEvent(AnalyticsEvent.DiaryWorkoutDeleted(workout.sportType.toAnalytics()))
                    }
                    navigation.back()
                }
            }
            WorkoutDetailAction.BackClick -> viewModelScope.launch { navigation.back() }
            WorkoutDetailAction.ConfigureZonesClick ->
                viewModelScope.launch { navigation.navigate(ProfileNavigation.ProfileEditorRoute) }
            WorkoutDetailAction.AzimuthAnalysisClick -> {
                val workoutId = stateValue.workout?.workout?.id ?: return
                viewModelScope.launch { navigation.navigate(DiaryNavigation.AzimuthAnalysisRoute(workoutId)) }
            }
            WorkoutDetailAction.OpenPlanClick -> {
                val planId = stateValue.plan?.id ?: return
                viewModelScope.launch { navigation.navigate(
                    DiaryNavigation.PlannedSessionEditorRoute(plannedSessionId = planId)
                ) }
            }
            WorkoutDetailAction.UnlinkPlanClick -> {
                val workoutId = stateValue.workout?.workout?.id ?: return
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.linkToPlan(workoutId, null)
                    load(workoutId)
                }
            }
            WorkoutDetailAction.LinkPlanClick -> {
                val workout = stateValue.workout?.workout ?: return
                viewModelScope.launch(Dispatchers.IO) {
                    val candidates = linkCandidates(
                        workout,
                        planInteractor.getActive(),
                        interactor.getWorkoutsLight().getOrNull().orEmpty(),
                        ZoneId.systemDefault()
                    )
                    updateState { copy(linkCandidates = candidates) }
                }
            }
            WorkoutDetailAction.DismissLinkDialog -> updateState { copy(linkCandidates = null) }
            is WorkoutDetailAction.LinkToPlan -> {
                val workoutId = stateValue.workout?.workout?.id ?: return
                updateState { copy(linkCandidates = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.linkToPlan(workoutId, action.session.id, action.session.workoutType).onSuccess {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryWorkoutLinkedToPlan(AnalyticsEvent.DiaryPlanLinkSource.DETAIL)
                        )
                    }
                    load(workoutId)
                }
            }
            WorkoutDetailAction.RpeClick -> updateState { copy(isRpeSheetVisible = true) }
            WorkoutDetailAction.DismissRpe -> updateState { copy(isRpeSheetVisible = false) }
            is WorkoutDetailAction.SetRpe -> {
                val workoutId = stateValue.workout?.workout?.id ?: return
                updateState { copy(isRpeSheetVisible = false) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.setRpe(workoutId, action.rpe).onSuccess {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryWorkoutRpeSet(action.rpe, AnalyticsEvent.DiaryRpeSource.EDITOR)
                        )
                    }
                    load(workoutId)
                }
            }
            WorkoutDetailAction.MergeClick -> openMerge()
            is WorkoutDetailAction.ChangeMergeChoice -> updateState { copy(mergeDialog = action.choice) }
            WorkoutDetailAction.ConfirmMerge -> confirmMerge()
            WorkoutDetailAction.DismissMerge -> updateState { copy(mergeDialog = null) }
            WorkoutDetailAction.KeepSeparateClick -> keepSeparate()
            is WorkoutDetailAction.RouteConsentResult -> onRouteConsent(action.granted)
            WorkoutDetailAction.ViewTrackClick -> {
                val workoutId = stateValue.workout?.workout?.id ?: return
                viewModelScope.launch { navigation.navigate(DiaryNavigation.WorkoutTrackRoute(workoutId)) }
            }
        }
    }
}

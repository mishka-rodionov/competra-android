package com.competra.diary.presentation.devices

import androidx.lifecycle.viewModelScope
import com.competra.core.sync.HealthConnectSyncRunner
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.devices.DeviceConnectionsAction
import com.competra.diary.data.devices.DeviceConnectionsState
import com.competra.diary.data.devices.DeviceDialog
import com.competra.diary.data.devices.PermissionRequest
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.domain.diary.healthconnect.HealthConnectImporter
import com.competra.domain.models.diary.HealthConnectAccess
import com.competra.domain.models.diary.HealthConnectSyncReport
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.repository.diary.HealthConnectSource
import com.competra.domain.repository.diary.HealthConnectStateRepository
import com.competra.healthconnect.HealthConnectConfig
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * «Часы и сервисы» (спека `watch-sync.md`, раздел 4): подключение Health Connect через согласие и системный запрос
 * разрешений, синхронизация сейчас, «Загрузить историю», фоновая синхронизация, отключение, отзыв согласия и удаление
 * полученных с часов тренировок. События аналитики раздела 11 шлёт [HealthConnectSyncRunner].
 */
class DeviceConnectionsViewModel(
    private val source: HealthConnectSource,
    private val stateRepository: HealthConnectStateRepository,
    private val runner: HealthConnectSyncRunner,
    private val interactor: WorkoutInteractor,
    private val config: HealthConnectConfig,
    private val navigation: Navigation
) : BaseViewModel<DeviceConnectionsState>(DeviceConnectionsState(isFlavorWithoutHealthConnect = !config.isEnabled)) {

    /** Нажато «Подключить», а согласия не было — после возврата с экрана согласия сразу запрос разрешений. */
    private var connectAfterConsent = false

    init {
        stateRepository.observe()
            .onEach { hc ->
                updateState {
                    copy(
                        isConnected = hc.isConnected,
                        lastSyncAt = hc.lastSyncAt,
                        lastError = hc.lastError,
                        skippedCount = hc.skippedCount,
                        consentAt = hc.consentAt,
                        historyLoadedAt = hc.historyLoadedAt
                    )
                }
                if (connectAfterConsent && hc.consentAt != null) {
                    connectAfterConsent = false
                    updateState { copy(permissionRequest = PermissionRequest.CONNECT) }
                }
            }
            .launchIn(viewModelScope)
        refresh()
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            DeviceConnectionsAction.BackClick -> viewModelScope.launch { navigation.back() }
            DeviceConnectionsAction.Resumed -> onResumed()
            DeviceConnectionsAction.ConnectClick -> if (stateValue.consentAt == null) {
                connectAfterConsent = true
                viewModelScope.launch { navigation.navigate(DiaryNavigation.DeviceConsentRoute) }
            } else {
                updateState { copy(permissionRequest = PermissionRequest.CONNECT) }
            }
            DeviceConnectionsAction.PermissionsClick -> updateState { copy(
                permissionRequest = PermissionRequest.CONNECT
            ) }
            DeviceConnectionsAction.RoutesClick -> updateState { copy(permissionRequest = PermissionRequest.ROUTES) }
            DeviceConnectionsAction.ManagePermissionsClick -> updateState { copy(openSettings = true) }
            DeviceConnectionsAction.SettingsOpened -> updateState { copy(openSettings = false) }
            DeviceConnectionsAction.BackgroundClick -> updateState { copy(
                permissionRequest = PermissionRequest.BACKGROUND
            ) }
            is DeviceConnectionsAction.PermissionsResult -> onPermissionsResult(action.request)
            DeviceConnectionsAction.SyncNowClick -> sync(HealthConnectImporter.Mode.INCREMENTAL)
            DeviceConnectionsAction.LoadHistoryClick -> if (HealthConnectAccess.HISTORY in stateValue.access) {
                sync(HealthConnectImporter.Mode.HISTORY)
            } else {
                updateState { copy(permissionRequest = PermissionRequest.HISTORY) }
            }
            is DeviceConnectionsAction.ShowDialog -> updateState { copy(dialog = action.dialog) }
            DeviceConnectionsAction.ConfirmDialog -> confirmDialog()
        }
    }

    private fun onPermissionsResult(request: PermissionRequest) {
        updateState { copy(permissionRequest = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val access = source.grantedAccess()
            updateState { copy(access = access) }
            when (request) {
                PermissionRequest.CONNECT -> {
                    if (HealthConnectAccess.EXERCISE !in access) {
                        if (stateValue.isConnected) openSettings("включите «Тренировки»")
                        else updateState { copy(message = "Без доступа к тренировкам Health Connect не подключить") }
                        return@launch
                    }
                    if (stateValue.isConnected) {
                        runner.schedule()
                        refresh()
                        return@launch
                    }
                    updateState { copy(isSyncing = true, message = null) }
                    val report = runner.connect()
                    updateState { copy(isSyncing = false, message = report.message()) }
                    refresh()
                }
                PermissionRequest.ROUTES -> if (HealthConnectAccess.ROUTES in access) {
                    // Маршруты, ждавшие согласия, теперь читаются — дописываем их в тренировки.
                    updateState { copy(isSyncing = true, message = null) }
                    val tracks = runner.reloadPendingRoutes()
                    updateState { copy(
                        isSyncing = false,
                        message = if (tracks > 0) "Маршрут добавлен: ${tracks} ${workoutsWord(tracks)}" else null
                    ) }
                    refresh()
                } else {
                    openSettings("включите «Маршруты тренировок»")
                }
                PermissionRequest.BACKGROUND -> {
                    runner.schedule()
                    if (HealthConnectAccess.BACKGROUND !in access) openSettings("включите «Доступ в фоне»")
                    refresh()
                }
                PermissionRequest.HISTORY -> if (HealthConnectAccess.HISTORY in access) {
                    sync(HealthConnectImporter.Mode.HISTORY)
                } else {
                    openSettings("включите «Доступ к прошлым данным»")
                }
            }
        }
    }

    /** Health Connect не показал запрос — открыть его экран разрешений Competra с подсказкой, что включить. */
    private fun openSettings(hint: String) {
        updateState { copy(
            openSettings = true,
            message = "Health Connect не показал запрос — в его настройках для Competra $hint"
        ) }
    }

    private fun sync(mode: HealthConnectImporter.Mode) {
        if (stateValue.isSyncing || stateValue.isLoadingHistory) return
        val history = mode == HealthConnectImporter.Mode.HISTORY
        updateState { copy(isSyncing = !history, isLoadingHistory = history, message = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val report = runner.sync(mode)
            updateState { copy(isSyncing = false, isLoadingHistory = false, message = report.message()) }
            refresh()
        }
    }

    private fun confirmDialog() {
        val dialog = stateValue.dialog ?: return
        updateState { copy(dialog = null) }
        viewModelScope.launch(Dispatchers.IO) {
            when (dialog) {
                DeviceDialog.DISCONNECT -> runner.disconnect()
                DeviceDialog.REVOKE_CONSENT -> runner.revokeConsent()
                    .onFailure { updateState { copy(
                        message = "Согласие отозвано на телефоне; на сервере — при следующем подключении к сети"
                    ) } }
                DeviceDialog.DELETE_WORKOUTS -> {
                    val ids = deviceWorkoutIds()
                    ids.forEach { interactor.deleteWorkout(it) }
                    updateState { copy(message = "Удалено тренировок: ${ids.size}") }
                }
            }
            refresh()
        }
    }

    /** Тренировки, полученные с часов (источник Health Connect; дописанные в другие тренировки — не считаются). */
    private suspend fun deviceWorkoutIds(): List<Long> = interactor.getWorkoutsLight().getOrNull().orEmpty()
        .filter { it.source == WorkoutSource.HEALTH_CONNECT && !it.isDeleted }
        .map { it.id }

    /**
     * Возврат на экран — в том числе из настроек Health Connect, откуда результата не приходит: обновить разрешения и,
     * если маршруты стали доступны, дописать треки тренировкам, ждавшим согласия.
     */
    private fun onResumed() {
        val hadRoutes = HealthConnectAccess.ROUTES in stateValue.access
        refresh()
        if (hadRoutes || !stateValue.isConnected) return
        viewModelScope.launch(Dispatchers.IO) {
            if (HealthConnectAccess.ROUTES !in source.grantedAccess()) return@launch
            updateState { copy(isSyncing = true) }
            val tracks = runner.reloadPendingRoutes()
            updateState { copy(
                isSyncing = false,
                message = if (tracks > 0) "Маршрут добавлен: $tracks ${workoutsWord(tracks)}" else message
            ) }
            refresh()
        }
    }

    private fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            val availability = source.availability()
            val access = source.grantedAccess()
            val workouts = interactor.getWorkoutsLight().getOrNull().orEmpty().filter { it.source == WorkoutSource.HEALTH_CONNECT }
            val weekAgo = System.currentTimeMillis() - WEEK_MS
            updateState {
                copy(
                    availability = availability,
                    access = access,
                    isBackgroundSupported = source.isBackgroundReadSupported(),
                    isHistorySupported = source.isHistoryReadSupported(),
                    weekWorkoutsCount = workouts.count { (it.startedAt ?: 0L) >= weekAgo },
                    deviceWorkoutsCount = workouts.size
                )
            }
        }
    }

    private fun HealthConnectSyncReport.message(): String? = when {
        failure != null -> null
        createdIds.isEmpty() && updatedCount == 0 && draftsCount == 0 -> "Новых тренировок нет"
        else -> listOfNotNull(
            "Новых тренировок: ${createdIds.size}".takeIf { createdIds.isNotEmpty() },
            "обновлено: $updatedCount".takeIf { updatedCount > 0 },
            "похожих на записанные телефоном: $draftsCount — ответьте в карточке".takeIf { draftsCount > 0 }
        ).joinToString(", ")
    }

    private companion object {
        const val WEEK_MS = 7L * 24 * 3600 * 1000
    }
}

package com.competra.diary.presentation.sensors

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.core.sensors.SensorHub
import com.competra.core.sensors.SensorScanException
import com.competra.data.navigation.Navigation
import com.competra.diary.data.sensors.SensorsAction
import com.competra.diary.data.sensors.SensorsState
import com.competra.domain.models.sensors.DiscoveredSensor
import com.competra.domain.models.sensors.PairedSensor
import com.competra.domain.models.sensors.SensorState
import com.competra.domain.models.sensors.SensorType
import com.competra.domain.models.sensors.sensorManufacturerOf
import com.competra.domain.repository.sensors.PairedSensorRepository
import com.competra.ui.BaseAction
import com.competra.ui.WorkoutTrackingRepository
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ViewModel «Мой пульсометр»: поиск по Heart Rate Service (20 с), тестовое подключение с живым
 * пульсом, сохранение (один пульсометр — новый заменяет старый), удаление. Пока экран виден, держит
 * связь с сохранённым пульсометром и показывает его живой пульс (во время тренировки — пульс из неё).
 */
class SensorsViewModel(
    private val sensorHub: SensorHub,
    private val repository: PairedSensorRepository,
    private val trackingRepository: WorkoutTrackingRepository,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<SensorsState>(SensorsState()) {

    private var searchJob: Job? = null
    private var testJobs: List<Job> = emptyList()

    /** Экран виден (между onStart и onStop) — только тогда держим связь с пульсометром. */
    private val isScreenStarted = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            repository.observeSensor(
                SensorType.HEART_RATE
            ).collect { sensor -> updateState { copy(savedSensor = sensor) } }
        }
        observeLiveHeartRate()
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            SensorsAction.BackClick -> viewModelScope.launch { navigation.back() }
            SensorsAction.ScreenStarted -> isScreenStarted.value = true
            SensorsAction.ScreenStopped -> isScreenStarted.value = false
            SensorsAction.SearchClick, SensorsAction.BluetoothEnabled -> startSearch()
            SensorsAction.PermissionDenied -> {
                analytics.trackEvent(
                    AnalyticsEvent.DiarySensorPairFailed(AnalyticsEvent.DiarySensorPairFailReason.NO_PERMISSION)
                )
                updateState { copy(error = "Без разрешения Bluetooth пульсометр не найти", isBluetoothOff = false) }
            }
            is SensorsAction.SensorClick -> startTest(action.sensor)
            SensorsAction.CancelTestClick -> stopTest()
            SensorsAction.SaveClick -> viewModelScope.launch {
                if (repository.isHeartRateConsentGiven()) save() else updateState { copy(
                    isConsentDialogVisible = true
                ) }
            }
            SensorsAction.ConsentAcceptClick -> viewModelScope.launch {
                repository.markHeartRateConsentGiven()
                updateState { copy(isConsentDialogVisible = false) }
                save()
            }
            SensorsAction.ConsentDismiss -> updateState { copy(isConsentDialogVisible = false) }
            SensorsAction.RemoveClick -> updateState { copy(isRemoveDialogVisible = true) }
            SensorsAction.DismissRemoveDialog -> updateState { copy(isRemoveDialogVisible = false) }
            SensorsAction.ConfirmRemoveClick -> remove()
        }
    }

    private fun startSearch() {
        if (stateValue.isSearching) return
        stopTest()
        analytics.trackEvent(AnalyticsEvent.DiarySensorSearchStarted)
        updateState { copy(
            isSearching = true,
            searchFinished = false,
            discovered = emptyList(),
            error = null,
            isBluetoothOff = false
        ) }
        searchJob = viewModelScope.launch {
            try {
                sensorHub.scan(SensorType.HEART_RATE).collect { found -> updateState { copy(discovered = found) } }
                if (stateValue.discovered.isEmpty()) {
                    analytics.trackEvent(AnalyticsEvent.DiarySensorPairFailed(AnalyticsEvent.DiarySensorPairFailReason.NOT_FOUND))
                }
                updateState { copy(isSearching = false, searchFinished = true) }
            } catch (e: SensorScanException) {
                val reason = when (e.reason) {
                    SensorScanException.Reason.BLUETOOTH_OFF -> AnalyticsEvent.DiarySensorPairFailReason.BLUETOOTH_OFF
                    SensorScanException.Reason.NO_PERMISSION -> AnalyticsEvent.DiarySensorPairFailReason.NO_PERMISSION
                    SensorScanException.Reason.NO_BLE, SensorScanException.Reason.SCAN_FAILED ->
                        AnalyticsEvent.DiarySensorPairFailReason.NOT_FOUND
                }
                analytics.trackEvent(AnalyticsEvent.DiarySensorPairFailed(reason))
                updateState {
                    copy(
                        isSearching = false,
                        isBluetoothOff = e.reason == SensorScanException.Reason.BLUETOOTH_OFF,
                        error = when (e.reason) {
                            SensorScanException.Reason.BLUETOOTH_OFF -> "Bluetooth выключен"
                            SensorScanException.Reason.NO_PERMISSION -> "Без разрешения Bluetooth пульсометр не найти"
                            SensorScanException.Reason.NO_BLE -> "На телефоне нет Bluetooth LE"
                            SensorScanException.Reason.SCAN_FAILED -> "Поиск не запустился, попробуйте через полминуты"
                        }
                    )
                }
            }
        }
    }

    /** Тестовое подключение: живой пульс и проверка, что датчик отвечает, до сохранения. */
    private fun startTest(sensor: DiscoveredSensor) {
        searchJob?.cancel()
        stopTest()
        updateState {
            copy(
                isSearching = false,
                testingSensor = sensor,
                testState = SensorState.Connecting,
                testBpm = null,
                testManufacturer = null,
                testBattery = null,
                isTestFailed = false
            )
        }
        val paired = sensor.toPaired()
        testJobs = listOf(
            viewModelScope.launch {
                sensorHub.connect(paired).collect { state -> updateState { copy(testState = state) } }
            },
            viewModelScope.launch {
                sensorHub.heartRate.collect { sample -> updateState { copy(testBpm = sample.bpm) } }
            },
            viewModelScope.launch {
                sensorHub.deviceInfo.collect { info ->
                    info[sensor.address]?.let { updateState { copy(testManufacturer = it.manufacturer, testBattery = it.batteryPercent) } }
                }
            },
            viewModelScope.launch {
                val connected = withTimeoutOrNull(TEST_CONNECT_TIMEOUT_MS) {
                    state.first { it.testState is SensorState.Connected || it.testState is SensorState.NoContact }
                }
                if (connected == null) {
                    analytics.trackEvent(
                        AnalyticsEvent.DiarySensorPairFailed(AnalyticsEvent.DiarySensorPairFailReason.CONNECTION_FAILED)
                    )
                    stopTest()
                    updateState { copy(testingSensor = sensor, isTestFailed = true) }
                }
            }
        )
    }

    private fun stopTest() {
        testJobs.forEach { it.cancel() }
        testJobs = emptyList()
        updateState { copy(testingSensor = null, testState = null, testBpm = null, isTestFailed = false) }
    }

    private suspend fun save() {
        val s = stateValue
        val sensor = s.testingSensor ?: return
        val isReplacement = s.savedSensor?.let { it.address != sensor.address } == true
        repository.saveSensor(sensor.toPaired().copy(manufacturer = s.testManufacturer, batteryPercent = s.testBattery))
        analytics.trackEvent(
            AnalyticsEvent.DiarySensorPaired(
                sensorType = AnalyticsEvent.DiarySensorType.HEART_RATE,
                manufacturer = AnalyticsEvent.DiarySensorManufacturer.valueOf(
                    sensorManufacturerOf(s.testManufacturer, sensor.name).name
                ),
                isReplacement = isReplacement
            )
        )
        stopTest()
        updateState { copy(discovered = emptyList(), searchFinished = false) }
    }

    private fun remove() {
        val sensor = stateValue.savedSensor ?: return
        updateState { copy(isRemoveDialogVisible = false) }
        viewModelScope.launch {
            repository.removeSensor(sensor.address)
            analytics.trackEvent(AnalyticsEvent.DiarySensorRemoved(AnalyticsEvent.DiarySensorType.HEART_RATE))
        }
    }

    /**
     * Живой пульс сохранённого пульсометра. Связь держится, пока экран виден и не идут поиск или
     * тестовое подключение (ремень с занятым каналом может не найтись или не подключиться для теста).
     * Во время тренировки сервис уже держит связь — берём пульс из её снимка, второе подключение не
     * открываем.
     */
    private fun observeLiveHeartRate() {
        viewModelScope.launch {
            combine(
                isScreenStarted,
                state,
                trackingRepository.snapshot.map { it != null }.distinctUntilChanged()
            ) { started, s, isWorkoutActive ->
                val sensor = s.savedSensor
                when {
                    !started || sensor == null || s.isSearching || s.testingSensor != null -> LiveSource.Off
                    isWorkoutActive -> LiveSource.Workout
                    else -> LiveSource.Own(sensor)
                }
            }
                .distinctUntilChanged { old, new -> old.key == new.key }
                .collectLatest { source ->
                    updateState { copy(
                        liveState = null,
                        liveBpm = null,
                        liveBattery = null,
                        isLiveFromWorkout = source is LiveSource.Workout
                    ) }
                    when (source) {
                        LiveSource.Off -> Unit
                        LiveSource.Workout -> trackingRepository.snapshot.collect { snapshot ->
                            snapshot?.let { updateState { copy(
                                liveState = it.sensorState,
                                liveBpm = it.heartRateBpm
                            ) } }
                        }
                        is LiveSource.Own -> coroutineScope {
                            launch {
                                sensorHub.heartRate.collect { sample -> updateState { copy(liveBpm = sample.bpm) } }
                            }
                            launch {
                                sensorHub.deviceInfo.collect { info ->
                                    info[source.sensor.address]?.batteryPercent?.let { updateState { copy(
                                        liveBattery = it
                                    ) } }
                                }
                            }
                            sensorHub.connect(source.sensor).collect { sensorState ->
                                // Пока нет контакта или связи, старое число не показываем.
                                updateState {
                                    copy(
                                        liveState = sensorState,
                                        liveBpm = liveBpm.takeIf { sensorState is SensorState.Connected }
                                    )
                                }
                            }
                        }
                    }
                }
        }
    }

    /** Откуда брать живой пульс сохранённого пульсометра. */
    private sealed interface LiveSource {
        /** Ключ для сравнения: смена батареи в сохранённом датчике не должна переподключать. */
        val key: String

        /** Связи нет: экран скрыт, датчик не сохранён, идёт поиск или тест. */
        data object Off : LiveSource {
            override val key = "off"
        }

        /** Идёт тренировка — пульс из её снимка. */
        data object Workout : LiveSource {
            override val key = "workout"
        }

        /** Своё подключение к [sensor]. */
        data class Own(val sensor: PairedSensor) : LiveSource {
            override val key = "own:${sensor.address}"
        }
    }

    private fun DiscoveredSensor.toPaired() = PairedSensor(address = address, name = name, type = type)

    private companion object {
        const val TEST_CONNECT_TIMEOUT_MS = 20_000L
    }
}

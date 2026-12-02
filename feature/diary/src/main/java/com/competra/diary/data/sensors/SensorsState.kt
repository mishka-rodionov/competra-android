package com.competra.diary.data.sensors

import com.competra.domain.models.sensors.DiscoveredSensor
import com.competra.domain.models.sensors.PairedSensor
import com.competra.domain.models.sensors.SensorState
import com.competra.ui.BaseState

/**
 * Состояние экрана «Мой пульсометр».
 *
 * @property savedSensor Сохранённый пульсометр (один на пользователя).
 * @property isSearching Идёт поиск (кнопка поиска недоступна — Android ограничивает число запусков).
 * @property searchFinished Поиск завершился — для подписи «не найдено».
 * @property discovered Найденные пульсометры, сильный сигнал первым.
 * @property testingSensor Пульсометр, к которому идёт тестовое подключение.
 * @property testState Состояние тестового подключения.
 * @property testBpm Живой пульс при тестовом подключении.
 * @property testManufacturer Производитель, прочитанный при тестовом подключении.
 * @property testBattery Батарея, прочитанная при тестовом подключении.
 * @property isTestFailed Тестовое подключение не удалось.
 * @property error Ошибка поиска (Bluetooth выключен, нет разрешения).
 * @property isBluetoothOff Поиск не начался: Bluetooth выключен — показать кнопку «Включить».
 * @property isConsentDialogVisible Показ согласия на хранение пульса при первом сохранении.
 * @property isRemoveDialogVisible Подтверждение удаления пульсометра.
 * @property liveState Состояние связи с сохранённым пульсометром, пока экран открыт; `null` — связи нет
 *   (идёт поиск или тестовое подключение).
 * @property liveBpm Живой пульс с сохранённого пульсометра; `null` — пульса пока нет.
 * @property liveBattery Батарея сохранённого пульсометра, прочитанная сейчас.
 * @property isLiveFromWorkout Пульс берётся у идущей тренировки (она уже держит связь с датчиком).
 */
data class SensorsState(
    val savedSensor: PairedSensor? = null,
    val isSearching: Boolean = false,
    val searchFinished: Boolean = false,
    val discovered: List<DiscoveredSensor> = emptyList(),
    val testingSensor: DiscoveredSensor? = null,
    val testState: SensorState? = null,
    val testBpm: Int? = null,
    val testManufacturer: String? = null,
    val testBattery: Int? = null,
    val isTestFailed: Boolean = false,
    val error: String? = null,
    val isBluetoothOff: Boolean = false,
    val isConsentDialogVisible: Boolean = false,
    val isRemoveDialogVisible: Boolean = false,
    val liveState: SensorState? = null,
    val liveBpm: Int? = null,
    val liveBattery: Int? = null,
    val isLiveFromWorkout: Boolean = false
) : BaseState {

    /** Тестовое подключение установлено — можно сохранять. */
    val canSave: Boolean
        get() = testingSensor != null && (testState is SensorState.Connected || testState is SensorState.NoContact)
}

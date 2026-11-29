package com.competra.core.sensors

import com.competra.domain.models.sensors.DiscoveredSensor
import com.competra.domain.models.sensors.HeartRateSample
import com.competra.domain.models.sensors.PairedSensor
import com.competra.domain.models.sensors.SensorState
import com.competra.domain.models.sensors.SensorType
import com.competra.domain.models.sensors.SensorUnavailableReason
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** Сведения об устройстве, прочитанные при подключении. */
data class SensorDeviceInfo(
    val manufacturer: String? = null,
    val batteryPercent: Int? = null
)

/** Поиск датчика завершился ошибкой. */
class SensorScanException(val reason: Reason) : Exception("BLE scan failed: $reason") {
    /** Причина ошибки поиска. */
    enum class Reason { BLUETOOTH_OFF, NO_PERMISSION, NO_BLE, SCAN_FAILED }
}

/**
 * Общий вход к внешним BLE-датчикам. Сейчас — пульсометры (Heart Rate Service `0x180D`), другие
 * типы добавляются новыми [SensorType] без изменения потребителей.
 */
interface SensorHub {

    /** Пульс со всех подключённых пульсометров (только при контакте с кожей и в правдоподобном диапазоне). */
    val heartRate: SharedFlow<HeartRateSample>

    /** Производитель и батарея по адресу датчика — обновляются, пока он подключён. */
    val deviceInfo: StateFlow<Map<String, SensorDeviceInfo>>

    /** Почему датчики сейчас недоступны, или `null`, если Bluetooth готов. */
    fun unavailableReason(): SensorUnavailableReason?

    /**
     * Ищет датчики типа [type] не дольше [durationMs]; поток отдаёт накопленный список (сильный сигнал
     * первым) и завершается. Ошибки — [SensorScanException].
     */
    fun scan(type: SensorType, durationMs: Long = DEFAULT_SCAN_DURATION_MS): Flow<List<DiscoveredSensor>>

    /**
     * Подключается к датчику и держит связь, пока поток собирают: при обрыве — переподключение с
     * паузами 2 → 5 → 10 → 30 с, дальше каждые 30 с. Отмена сбора отключает датчик.
     */
    fun connect(sensor: PairedSensor): Flow<SensorState>

    companion object {
        /** Поиск не дольше 20 с: Android ограничивает число запусков поиска (5 за 30 с). */
        const val DEFAULT_SCAN_DURATION_MS = 20_000L
    }
}

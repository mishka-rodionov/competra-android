package com.competra.core.sensors.ble

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import com.competra.core.sensors.BluetoothPermissions
import com.competra.core.sensors.SensorDeviceInfo
import com.competra.core.sensors.SensorHub
import com.competra.core.sensors.SensorScanException
import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.models.sensors.DiscoveredSensor
import com.competra.domain.models.sensors.HeartRateSample
import com.competra.domain.models.sensors.PairedSensor
import com.competra.domain.models.sensors.SensorState
import com.competra.domain.models.sensors.SensorType
import com.competra.domain.models.sensors.SensorUnavailableReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive

/**
 * [SensorHub] поверх Android BLE: поиск [BleScanner], сессии [BleGattSession] и переподключение
 * с паузами [RECONNECT_DELAYS_SEC] (после последней — каждые 30 с), пока поток [connect] собирают.
 */
internal class BleSensorHub(private val context: Context) : SensorHub {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _heartRate = MutableSharedFlow<HeartRateSample>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val heartRate: SharedFlow<HeartRateSample> = _heartRate.asSharedFlow()

    private val _deviceInfo = MutableStateFlow<Map<String, SensorDeviceInfo>>(emptyMap())
    override val deviceInfo: StateFlow<Map<String, SensorDeviceInfo>> = _deviceInfo.asStateFlow()

    override fun unavailableReason(): SensorUnavailableReason? = when {
        !context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) -> SensorUnavailableReason.NO_BLE
        adapter == null -> SensorUnavailableReason.NO_BLE
        !BluetoothPermissions.canConnect(context) -> SensorUnavailableReason.NO_PERMISSION
        adapter?.isEnabled != true -> SensorUnavailableReason.BLUETOOTH_OFF
        else -> null
    }

    override fun scan(type: SensorType, durationMs: Long): Flow<List<DiscoveredSensor>> {
        val reason = unavailableReason()
        val currentAdapter = adapter
        return when {
            reason == SensorUnavailableReason.NO_BLE || currentAdapter == null ->
                flow { throw SensorScanException(SensorScanException.Reason.NO_BLE) }
            reason == SensorUnavailableReason.NO_PERMISSION || !BluetoothPermissions.canScan(context) ->
                flow { throw SensorScanException(SensorScanException.Reason.NO_PERMISSION) }
            reason == SensorUnavailableReason.BLUETOOTH_OFF ->
                flow { throw SensorScanException(SensorScanException.Reason.BLUETOOTH_OFF) }
            else -> BleScanner(currentAdapter).scan(type, durationMs)
        }
    }

    override fun connect(sensor: PairedSensor): Flow<SensorState> = channelFlow {
        var attempt = 0
        while (isActive) {
            val reason = unavailableReason()
            val currentAdapter = adapter
            if (reason != null || currentAdapter == null) {
                send(SensorState.Unavailable(reason ?: SensorUnavailableReason.NO_BLE))
                // Bluetooth могут включить или выдать разрешение — проверяем снова.
                delay(UNAVAILABLE_RECHECK_MS)
                continue
            }

            send(SensorState.Connecting)
            try {
                BleGattSession(context, currentAdapter, sensor.address).events().collect { event ->
                    when (event) {
                        GattEvent.Ready -> {
                            attempt = 0
                            send(SensorState.Connected(batteryOf(sensor.address)))
                        }
                        is GattEvent.Battery -> {
                            updateInfo(sensor.address) { it.copy(batteryPercent = event.percent) }
                            send(SensorState.Connected(event.percent))
                        }
                        is GattEvent.Manufacturer -> updateInfo(sensor.address) { it.copy(manufacturer = event.name) }
                        is GattEvent.Measurement -> {
                            val measurement = event.measurement
                            if (measurement.hasNoContact) {
                                send(SensorState.NoContact)
                            } else {
                                send(SensorState.Connected(batteryOf(sensor.address)))
                                if (HeartRateCodec.isValidBpm(measurement.bpm)) {
                                    _heartRate.emit(HeartRateSample(System.currentTimeMillis(), measurement.bpm))
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Обрыв или неудачное подключение — переподключаемся ниже.
            }

            val pauseSec = RECONNECT_DELAYS_SEC.getOrElse(attempt) { RECONNECT_DELAYS_SEC.last() }
            attempt++
            for (left in pauseSec downTo 1) {
                send(SensorState.Disconnected(left))
                delay(1_000)
            }
        }
    }.distinctUntilChanged()

    private fun batteryOf(address: String): Int? = _deviceInfo.value[address]?.batteryPercent

    private fun updateInfo(address: String, transform: (SensorDeviceInfo) -> SensorDeviceInfo) {
        _deviceInfo.update { current -> current + (address to transform(current[address] ?: SensorDeviceInfo())) }
    }

    private companion object {
        /** Паузы перед переподключением, секунды; дальше — последняя. */
        val RECONNECT_DELAYS_SEC = listOf(2, 5, 10, 30)
        const val UNAVAILABLE_RECHECK_MS = 5_000L
    }
}

package com.competra.core.sensors.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.ParcelUuid
import com.competra.core.sensors.SensorScanException
import com.competra.domain.models.sensors.DiscoveredSensor
import com.competra.domain.models.sensors.SensorType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

/** Поиск BLE-датчиков по сервису: `ScanFilter` по UUID, `SCAN_MODE_LOW_LATENCY`, ограничение по времени. */
internal class BleScanner(private val adapter: BluetoothAdapter) {

    /** Вызывающий проверяет разрешения ([com.competra.core.sensors.BluetoothPermissions.canScan]). */
    @SuppressLint("MissingPermission")
    fun scan(type: SensorType, durationMs: Long): Flow<List<DiscoveredSensor>> = callbackFlow {
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null || !adapter.isEnabled) {
            close(SensorScanException(SensorScanException.Reason.BLUETOOTH_OFF))
            return@callbackFlow
        }
        val found = LinkedHashMap<String, DiscoveredSensor>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val address = result.device.address ?: return
                val name = result.scanRecord?.deviceName
                    ?: runCatching { result.device.name }.getOrNull()
                    ?: found[address]?.name
                    ?: DEFAULT_NAME
                found[address] = DiscoveredSensor(address = address, name = name, type = type, rssi = result.rssi)
                trySend(found.values.sortedByDescending { it.rssi })
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
            }

            override fun onScanFailed(errorCode: Int) {
                close(SensorScanException(SensorScanException.Reason.SCAN_FAILED))
            }
        }
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(serviceUuid(type))).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(listOf(filter), settings, callback)
        } catch (e: SecurityException) {
            close(SensorScanException(SensorScanException.Reason.NO_PERMISSION))
            return@callbackFlow
        }
        trySend(emptyList())
        launch {
            delay(durationMs)
            channel.close()
        }
        awaitClose { runCatching { scanner.stopScan(callback) } }
    }

    private fun serviceUuid(type: SensorType) = when (type) {
        SensorType.HEART_RATE -> GattUuids.HEART_RATE_SERVICE
    }

    private companion object {
        const val DEFAULT_NAME = "Пульсометр"
    }
}

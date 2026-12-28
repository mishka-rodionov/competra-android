package com.competra.core.sensors.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import com.competra.core.sensors.HeartRateMeasurement
import com.competra.core.sensors.HeartRateMeasurementParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/** Событие одной GATT-сессии. */
internal sealed interface GattEvent {
    /** Сервисы найдены, уведомления пульса включены. */
    data object Ready : GattEvent
    data class Measurement(val measurement: HeartRateMeasurement) : GattEvent
    data class Battery(val percent: Int) : GattEvent
    data class Manufacturer(val name: String) : GattEvent
}

/** Связь с датчиком оборвалась или не установилась. */
internal class GattDisconnectedException(message: String) : Exception(message)

/**
 * Одна GATT-сессия с пульсометром: `connectGatt(autoConnect = false, TRANSPORT_LE)` → `discoverServices()`
 * → чтение производителя и батареи → запись CCCD → уведомления. Колбэки приходят на потоке Binder и
 * отдаются наружу через `callbackFlow`. Поток завершается [GattDisconnectedException] при обрыве;
 * отмена сбора отключает датчик. Объект `BluetoothGatt` после обрыва закрывается и не
 * переиспользуется (частая причина ошибки 133) — переподключение создаёт новую сессию.
 *
 * Android не выполняет параллельные GATT-чтения и записи, поэтому операции идут через очередь
 * ([Mutex]) строго по одной, каждая ждёт своего колбэка не дольше [OPERATION_TIMEOUT_MS].
 */
internal class BleGattSession(
    private val context: Context,
    private val adapter: BluetoothAdapter,
    private val address: String
) {

    private val queue = Mutex()

    /** Ожидающая колбэка операция: UUID характеристики/дескриптора и результат. */
    @Volatile
    private var pending: PendingOperation? = null

    private class PendingOperation(val uuid: UUID, val result: CompletableDeferred<ByteArray?>)

    /** Вызывающий проверяет разрешение `BLUETOOTH_CONNECT`. */
    @SuppressLint("MissingPermission")
    fun events(): Flow<GattEvent> = callbackFlow {
        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            close(GattDisconnectedException("Bad address"))
            return@callbackFlow
        }
        val connected = CompletableDeferred<Unit>()
        val servicesDiscovered = CompletableDeferred<Boolean>()

        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                    connected.complete(Unit)
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                    pending?.result?.complete(null)
                    close(GattDisconnectedException("Disconnected, status $status"))
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                servicesDiscovered.complete(status == BluetoothGatt.GATT_SUCCESS)
            }

            override fun onCharacteristicRead(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray,
                status: Int
            ) {
                completePending(characteristic.uuid, value.takeIf { status == BluetoothGatt.GATT_SUCCESS })
            }

            @Deprecated("До Android 13")
            override fun onCharacteristicRead(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
                @Suppress("DEPRECATION")
                completePending(
                    characteristic.uuid,
                    characteristic.value.takeIf { status == BluetoothGatt.GATT_SUCCESS }
                )
            }

            override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                completePending(descriptor.uuid, if (status == BluetoothGatt.GATT_SUCCESS) ByteArray(0) else null)
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                onNotification(characteristic.uuid, value)
            }

            @Deprecated("До Android 13")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
                @Suppress("DEPRECATION")
                onNotification(characteristic.uuid, characteristic.value ?: return)
            }

            private fun onNotification(uuid: UUID, value: ByteArray) {
                when (uuid) {
                    GattUuids.HEART_RATE_MEASUREMENT ->
                        HeartRateMeasurementParser.parse(value)?.let { trySend(GattEvent.Measurement(it)) }
                    GattUuids.BATTERY_LEVEL ->
                        value.firstOrNull()?.let { trySend(GattEvent.Battery(it.toInt() and 0xFF)) }
                }
            }
        }

        val gatt: BluetoothGatt? = try {
            device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: SecurityException) {
            null
        }
        if (gatt == null) {
            close(GattDisconnectedException("connectGatt failed"))
            return@callbackFlow
        }

        launch {
            try {
                withTimeout(CONNECT_TIMEOUT_MS) { connected.await() }
                if (!gatt.discoverServices()) throw GattDisconnectedException("discoverServices refused")
                val discovered = withTimeout(CONNECT_TIMEOUT_MS) { servicesDiscovered.await() }
                if (!discovered) throw GattDisconnectedException("Service discovery failed")

                val heartRate = gatt.getService(GattUuids.HEART_RATE_SERVICE)
                    ?.getCharacteristic(GattUuids.HEART_RATE_MEASUREMENT)
                    ?: throw GattDisconnectedException("No Heart Rate Measurement characteristic")

                gatt.characteristic(
                    GattUuids.DEVICE_INFORMATION_SERVICE,
                    GattUuids.MANUFACTURER_NAME
                )?.let { characteristic ->
                    read(gatt, characteristic)?.let { value ->
                        val name = String(value, Charsets.UTF_8).trim { it <= ' ' || it == '\u0000' }
                        if (name.isNotEmpty()) send(GattEvent.Manufacturer(name))
                    }
                }
                val battery = gatt.characteristic(GattUuids.BATTERY_SERVICE, GattUuids.BATTERY_LEVEL)
                battery?.let { characteristic ->
                    read(gatt, characteristic)?.firstOrNull()?.let { send(GattEvent.Battery(it.toInt() and 0xFF)) }
                }

                if (!enableNotifications(gatt, heartRate)) throw GattDisconnectedException("CCCD write failed")
                send(GattEvent.Ready)

                // Батарея по уведомлениям — только если датчик их поддерживает; без них хватит чтения при подключении.
                if (battery != null && battery.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) {
                    enableNotifications(gatt, battery)
                }
            } catch (e: GattDisconnectedException) {
                close(e)
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                close(GattDisconnectedException("Timeout"))
            } catch (e: SecurityException) {
                close(GattDisconnectedException("No permission"))
            }
        }

        awaitClose {
            pending?.result?.complete(null)
            runCatching { gatt.disconnect() }
            runCatching { gatt.close() }
        }
    }

    private fun BluetoothGatt.characteristic(service: UUID, characteristic: UUID): BluetoothGattCharacteristic? =
        getService(service)?.getCharacteristic(characteristic)

    private fun completePending(uuid: UUID, value: ByteArray?) {
        val operation = pending ?: return
        if (operation.uuid == uuid) operation.result.complete(value)
    }

    /** Одна операция очереди: [start] запускает GATT-вызов, результат — из колбэка по [uuid]. */
    private suspend fun enqueue(uuid: UUID, start: () -> Boolean): ByteArray? = queue.withLock {
        val operation = PendingOperation(uuid, CompletableDeferred())
        pending = operation
        try {
            if (!start()) return@withLock null
            withTimeoutOrNull(OPERATION_TIMEOUT_MS) { operation.result.await() }
        } finally {
            pending = null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun read(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic): ByteArray? =
        enqueue(characteristic.uuid) { gatt.readCharacteristic(characteristic) }

    /** Включает уведомления: локальная подписка + запись `ENABLE_NOTIFICATION_VALUE` в CCCD. */
    @SuppressLint("MissingPermission")
    private suspend fun enableNotifications(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic): Boolean {
        if (!gatt.setCharacteristicNotification(characteristic, true)) return false
        val descriptor = characteristic.getDescriptor(GattUuids.CLIENT_CHARACTERISTIC_CONFIG) ?: return false
        val value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        val result = enqueue(descriptor.uuid) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, value) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = value
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
        }
        return result != null
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000L
        const val OPERATION_TIMEOUT_MS = 5_000L
    }
}

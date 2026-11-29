package com.competra.core.sensors.ble

import java.util.UUID

/** 16-битные UUID Bluetooth SIG в базовом пространстве `0000xxxx-0000-1000-8000-00805f9b34fb`. */
internal object GattUuids {
    val HEART_RATE_SERVICE: UUID = uuid16(0x180D)
    val HEART_RATE_MEASUREMENT: UUID = uuid16(0x2A37)
    val BATTERY_SERVICE: UUID = uuid16(0x180F)
    val BATTERY_LEVEL: UUID = uuid16(0x2A19)
    val DEVICE_INFORMATION_SERVICE: UUID = uuid16(0x180A)
    val MANUFACTURER_NAME: UUID = uuid16(0x2A29)
    val CLIENT_CHARACTERISTIC_CONFIG: UUID = uuid16(0x2902)

    private fun uuid16(value: Int): UUID =
        UUID.fromString("0000%04x-0000-1000-8000-00805f9b34fb".format(value))
}

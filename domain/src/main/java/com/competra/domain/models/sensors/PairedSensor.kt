package com.competra.domain.models.sensors

/**
 * Сохранённый пользователем датчик. Хранится только на этом телефоне — адрес Bluetooth вне его
 * смысла не имеет, на сервер не синхронизируется.
 *
 * @property address MAC-адрес устройства (ключ).
 * @property name Имя из рекламы устройства, например «Polar H10 9A1B2C3D».
 * @property type Тип датчика.
 * @property manufacturer Производитель из Device Information (`0x2A29`), если датчик его отдаёт.
 * @property batteryPercent Последний известный уровень батареи, %.
 * @property pairedAt Время сохранения датчика, Unix ms.
 */
data class PairedSensor(
    val address: String,
    val name: String,
    val type: SensorType,
    val manufacturer: String? = null,
    val batteryPercent: Int? = null,
    val pairedAt: Long = System.currentTimeMillis()
)

/** Датчик, найденный поиском, но ещё не сохранённый. */
data class DiscoveredSensor(
    val address: String,
    val name: String,
    val type: SensorType,
    /** Уровень сигнала, дБм. */
    val rssi: Int
)

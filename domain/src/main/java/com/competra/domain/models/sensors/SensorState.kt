package com.competra.domain.models.sensors

/** Почему датчик недоступен. */
enum class SensorUnavailableReason {
    /** Bluetooth выключен. */
    BLUETOOTH_OFF,

    /** Нет разрешения на Bluetooth. */
    NO_PERMISSION,

    /** На телефоне нет Bluetooth LE. */
    NO_BLE
}

/** Состояние подключения к датчику. */
sealed interface SensorState {
    /** Идёт поиск датчика. */
    data object Searching : SensorState

    /** Идёт подключение (GATT, поиск сервисов, включение уведомлений). */
    data object Connecting : SensorState

    /** Подключён и присылает данные. */
    data class Connected(val batteryPercent: Int?) : SensorState

    /** Подключён, но нет контакта с кожей (ремень не надет или сухие электроды). */
    data object NoContact : SensorState

    /** Связь потеряна, следующая попытка через [retryInSec] секунд. */
    data class Disconnected(val retryInSec: Int) : SensorState

    /** Подключение невозможно. */
    data class Unavailable(val reason: SensorUnavailableReason) : SensorState
}

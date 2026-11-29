package com.competra.diary.presentation.common

import com.competra.domain.diary.HeartRateZones
import com.competra.domain.models.sensors.SensorState
import com.competra.domain.models.sensors.SensorUnavailableReason
import com.competra.domain.repository.user.UserRepository

/** Подпись состояния пульсометра для экрана тренировки и тестового подключения. */
fun sensorStateText(state: SensorState, bpm: Int?): String = when (state) {
    SensorState.Searching -> "Поиск…"
    SensorState.Connecting -> "Подключение…"
    is SensorState.Connected -> if (bpm == null) "Ожидание пульса…" else "$bpm"
    SensorState.NoContact -> "Нет контакта — смочите электроды"
    is SensorState.Disconnected -> "Нет связи, повтор через ${state.retryInSec} с"
    is SensorState.Unavailable -> when (state.reason) {
        SensorUnavailableReason.BLUETOOTH_OFF -> "Bluetooth выключен"
        SensorUnavailableReason.NO_PERMISSION -> "Нет разрешения Bluetooth"
        SensorUnavailableReason.NO_BLE -> "Bluetooth LE недоступен"
    }
}

/**
 * Пульсовые зоны по **текущему** профилю (не по значениям на момент тренировки): ЧСС макс / покоя,
 * без ЧСС макс — оценка по дате рождения. `null` — профиля нет или зоны не посчитать.
 */
suspend fun UserRepository.currentHeartRateZones(nowMs: Long = System.currentTimeMillis()): HeartRateZones? {
    val user = retrieveUser().getOrNull() ?: return null
    return HeartRateZones.from(user.maxHeartRate, user.restingHeartRate, user.birthDate, nowMs)
}

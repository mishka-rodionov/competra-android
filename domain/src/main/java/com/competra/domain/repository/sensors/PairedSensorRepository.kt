package com.competra.domain.repository.sensors

import com.competra.domain.models.sensors.PairedSensor
import com.competra.domain.models.sensors.SensorType
import kotlinx.coroutines.flow.Flow

/** Сохранённые на телефоне датчики. Один датчик на тип: новый заменяет прежний. */
interface PairedSensorRepository {

    /** Сохранённый датчик типа [type] или `null`. */
    fun observeSensor(type: SensorType): Flow<PairedSensor?>

    /** Сохранённый датчик типа [type] или `null`. */
    suspend fun getSensor(type: SensorType): PairedSensor?

    /** Сохраняет датчик, удаляя прежний того же типа. */
    suspend fun saveSensor(sensor: PairedSensor)

    /** Удаляет датчик. */
    suspend fun removeSensor(address: String)

    /** Обновляет последний известный уровень батареи. */
    suspend fun updateBattery(address: String, batteryPercent: Int)

    /** Пользователь согласился на хранение и синхронизацию пульса (раздел 5.1 спеки). */
    suspend fun isHeartRateConsentGiven(): Boolean

    /** Отмечает согласие на хранение и синхронизацию пульса. */
    suspend fun markHeartRateConsentGiven()
}

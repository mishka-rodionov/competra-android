package com.competra.local.repository.sensors

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.competra.domain.models.sensors.PairedSensor
import com.competra.domain.models.sensors.SensorType
import com.competra.domain.repository.sensors.PairedSensorRepository
import com.competra.local.dao.sensors.PairedSensorDao
import com.competra.local.entities.sensors.PairedSensorEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sensorsDataStore by preferencesDataStore(name = "sensors_prefs")

/** Сохранённые датчики в Room и флаг согласия на хранение пульса в DataStore. */
class PairedSensorRepositoryImpl(
    private val dao: PairedSensorDao,
    private val context: Context
) : PairedSensorRepository {

    private val consentKey = longPreferencesKey("heart_rate_consent_at")

    override fun observeSensor(type: SensorType): Flow<PairedSensor?> =
        dao.observeByType(type.name).map { it?.toDomain() }

    override suspend fun getSensor(type: SensorType): PairedSensor? = dao.getByType(type.name)?.toDomain()

    override suspend fun saveSensor(sensor: PairedSensor) = dao.replaceForType(sensor.toEntity())

    override suspend fun removeSensor(address: String) = dao.delete(address)

    override suspend fun updateBattery(address: String, batteryPercent: Int) = dao.updateBattery(
        address,
        batteryPercent
    )

    override suspend fun isHeartRateConsentGiven(): Boolean =
        context.sensorsDataStore.data.first()[consentKey] != null

    override suspend fun markHeartRateConsentGiven() {
        context.sensorsDataStore.edit { it[consentKey] = System.currentTimeMillis() }
    }
}

private fun PairedSensorEntity.toDomain(): PairedSensor? {
    val sensorType = runCatching { SensorType.valueOf(type) }.getOrNull() ?: return null
    return PairedSensor(
        address = address,
        name = name,
        type = sensorType,
        manufacturer = manufacturer,
        batteryPercent = batteryPercent,
        pairedAt = pairedAt
    )
}

private fun PairedSensor.toEntity() = PairedSensorEntity(
    address = address,
    type = type.name,
    name = name,
    manufacturer = manufacturer,
    batteryPercent = batteryPercent,
    pairedAt = pairedAt
)

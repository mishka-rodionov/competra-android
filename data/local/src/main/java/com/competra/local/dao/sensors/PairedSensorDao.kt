package com.competra.local.dao.sensors

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.competra.local.entities.sensors.PairedSensorEntity
import kotlinx.coroutines.flow.Flow

/** DAO сохранённых датчиков. */
@Dao
interface PairedSensorDao {

    @Query("SELECT * FROM paired_sensors WHERE type = :type ORDER BY pairedAt DESC LIMIT 1")
    fun observeByType(type: String): Flow<PairedSensorEntity?>

    @Query("SELECT * FROM paired_sensors WHERE type = :type ORDER BY pairedAt DESC LIMIT 1")
    suspend fun getByType(type: String): PairedSensorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sensor: PairedSensorEntity)

    @Query("DELETE FROM paired_sensors WHERE type = :type")
    suspend fun deleteByType(type: String)

    @Query("DELETE FROM paired_sensors WHERE address = :address")
    suspend fun delete(address: String)

    @Query("UPDATE paired_sensors SET batteryPercent = :batteryPercent WHERE address = :address")
    suspend fun updateBattery(address: String, batteryPercent: Int)

    /** Один датчик на тип: сохранение нового удаляет прежний того же типа. */
    @Transaction
    suspend fun replaceForType(sensor: PairedSensorEntity) {
        deleteByType(sensor.type)
        insert(sensor)
    }
}

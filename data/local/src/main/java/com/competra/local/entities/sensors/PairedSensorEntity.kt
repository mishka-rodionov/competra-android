package com.competra.local.entities.sensors

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Сохранённый на телефоне BLE-датчик (не синхронизируется). Список, а не одна запись, — чтобы
 * другие типы датчиков не требовали миграции; пульсометр сейчас один.
 */
@Entity(tableName = "paired_sensors")
data class PairedSensorEntity(
    @PrimaryKey
    val address: String,
    val type: String,
    val name: String,
    val manufacturer: String? = null,
    val batteryPercent: Int? = null,
    val pairedAt: Long
)

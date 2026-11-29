package com.competra.domain.models.sensors

/**
 * Тип внешнего BLE-датчика. Первый этап — только пульсометр; остальные типы (шагомер RSC,
 * велокаденс, мощность) добавляются сюда же, таблица `paired_sensors` уже хранит список.
 */
enum class SensorType {
    /** Пульсометр — стандартный Heart Rate Service `0x180D`. */
    HEART_RATE
}

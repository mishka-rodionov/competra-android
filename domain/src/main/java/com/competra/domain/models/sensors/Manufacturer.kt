package com.competra.domain.models.sensors

/** Производитель пульсометра для аналитики — без адреса и серийного номера. */
enum class SensorManufacturer { POLAR, GARMIN, WAHOO, COOSPO, MAGENE, OTHER }

/**
 * Производитель по строке Device Information и имени из рекламы («Polar H10 9A1B2C3D»,
 * «HRM-Pro:123456», «TICKR 1A2B»).
 */
fun sensorManufacturerOf(manufacturer: String?, name: String?): SensorManufacturer {
    val text = listOfNotNull(manufacturer, name).joinToString(" ").lowercase()
    return when {
        "polar" in text -> SensorManufacturer.POLAR
        "garmin" in text || "hrm" in text -> SensorManufacturer.GARMIN
        "wahoo" in text || "tickr" in text -> SensorManufacturer.WAHOO
        "coospo" in text -> SensorManufacturer.COOSPO
        "magene" in text -> SensorManufacturer.MAGENE
        else -> SensorManufacturer.OTHER
    }
}

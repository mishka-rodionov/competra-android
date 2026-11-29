package com.competra.core.sensors

/**
 * Разобранное уведомление Heart Rate Measurement (`0x2A37`).
 *
 * @property bpm Пульс, уд/мин.
 * @property isContactSupported Датчик умеет определять контакт с кожей (бит 2 флагов).
 * @property isContactDetected Контакт есть (бит 1 флагов); без поддержки определения — всегда false.
 * @property energyExpendedKj Затраченная энергия, кДж (бит 3), если датчик её передаёт.
 * @property rrIntervals RR-интервалы в единицах 1/1024 с (бит 4) — как в пакете.
 */
data class HeartRateMeasurement(
    val bpm: Int,
    val isContactSupported: Boolean,
    val isContactDetected: Boolean,
    val energyExpendedKj: Int?,
    val rrIntervals: List<Int>
) {
    /** Датчик сообщает, что контакта с кожей нет: ремень не надет или сухие электроды. */
    val hasNoContact: Boolean get() = isContactSupported && !isContactDetected

    /** RR-интервалы в миллисекундах. */
    val rrIntervalsMs: List<Double> get() = rrIntervals.map { it * 1000.0 / RR_UNITS_PER_SECOND }

    private companion object {
        const val RR_UNITS_PER_SECOND = 1024
    }
}

/**
 * Разбор Heart Rate Measurement по спецификации Bluetooth Heart Rate Service. Первый байт — флаги,
 * дальше поля по порядку, многобайтовые — little-endian:
 * - бит 0 — пульс `uint16` (иначе `uint8`);
 * - биты 1–2 — контакт с кожей: бит 2 — определение поддерживается, бит 1 — контакт есть;
 * - бит 3 — есть Energy Expended (`uint16`, кДж) — смещение обязательно сдвигается на 2 байта,
 *   иначе RR читаются со сдвигом;
 * - бит 4 — остаток пакета — RR-интервалы `uint16` в 1/1024 с.
 *
 * Чистый Kotlin без Android-зависимостей.
 */
object HeartRateMeasurementParser {

    private const val FLAG_UINT16 = 0x01
    private const val FLAG_CONTACT_DETECTED = 0x02
    private const val FLAG_CONTACT_SUPPORTED = 0x04
    private const val FLAG_ENERGY_EXPENDED = 0x08
    private const val FLAG_RR_INTERVALS = 0x10

    /** Разбирает пакет; `null` — пакет короче, чем требуют его флаги. */
    fun parse(data: ByteArray): HeartRateMeasurement? {
        if (data.isEmpty()) return null
        val flags = data.u8(0)
        var offset = 1

        val bpm: Int
        if (flags and FLAG_UINT16 != 0) {
            if (data.size < offset + 2) return null
            bpm = data.u16(offset)
            offset += 2
        } else {
            if (data.size < offset + 1) return null
            bpm = data.u8(offset)
            offset += 1
        }

        var energy: Int? = null
        if (flags and FLAG_ENERGY_EXPENDED != 0) {
            if (data.size < offset + 2) return null
            energy = data.u16(offset)
            offset += 2
        }

        val rr = mutableListOf<Int>()
        if (flags and FLAG_RR_INTERVALS != 0) {
            while (offset + 1 < data.size) {
                rr += data.u16(offset)
                offset += 2
            }
        }

        val contactSupported = flags and FLAG_CONTACT_SUPPORTED != 0
        return HeartRateMeasurement(
            bpm = bpm,
            isContactSupported = contactSupported,
            isContactDetected = contactSupported && flags and FLAG_CONTACT_DETECTED != 0,
            energyExpendedKj = energy,
            rrIntervals = rr
        )
    }

    private fun ByteArray.u8(index: Int): Int = this[index].toInt() and 0xFF

    private fun ByteArray.u16(index: Int): Int = u8(index) or (u8(index + 1) shl 8)
}

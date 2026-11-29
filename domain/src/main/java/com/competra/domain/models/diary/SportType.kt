package com.competra.domain.models.diary

/** Вид спорта, поддерживаемый тренировочным дневником. */
enum class SportType {
    RUNNING,
    CYCLING,
    SKIING,

    /**
     * Спортивное ориентирование: обычная тренировка с картой ([TrainingKind.REGULAR]) или
     * тренировка азимута ([TrainingKind.AZIMUTH]) — азимутная всегда записывается этим видом.
     */
    ORIENTEERING;

    companion object {
        /**
         * Вид спорта по имени из API или Room; `null` — значение, которого эта версия приложения не знает
         * (новый вид спорта, добавленный на сервере или в вебе). В отличие от `valueOf` не бросает
         * исключение: незнакомая тренировка пропускается, а не роняет синк и экран.
         */
        fun fromName(name: String?): SportType? = name?.let { value -> entries.firstOrNull { it.name == value } }
    }
}

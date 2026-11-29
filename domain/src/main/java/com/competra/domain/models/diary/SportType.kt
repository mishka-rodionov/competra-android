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
    ORIENTEERING
}

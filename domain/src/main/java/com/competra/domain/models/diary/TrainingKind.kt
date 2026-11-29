package com.competra.domain.models.diary

/** Вид тренировки дневника. */
enum class TrainingKind {
    /** Обычная тренировка. */
    REGULAR,

    /** Тренировка азимута по тренировочной дистанции (см. `docs/specs/azimuth-training.md`). */
    AZIMUTH
}

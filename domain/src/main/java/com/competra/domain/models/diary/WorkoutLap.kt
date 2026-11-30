package com.competra.domain.models.diary

/**
 * Отрезок тренировки — круг или шаг структуры (спека `training-plan-stages-3-4.md`, раздел 9.1, таблица
 * `workout_laps`). В этапе 4а круги приходят из импортированного файла (FIT `lap`, TCX `<Lap>`), в этапе 4б —
 * из шагов структуры и кнопки «Круг».
 *
 * @property lapIndex Номер отрезка с 0, по порядку.
 * @property stepIndex Индекс шага структуры плановой (этап 4б); `null` — отрезок не по шагу.
 * @property startOffsetSeconds Начало, секунды от `startedAt` тренировки (может быть меньше нуля у тренировки-старта,
 *   если часы включили раньше старта по чипу).
 * @property endOffsetSeconds Конец, секунды от `startedAt`.
 * @property distanceMeters Дистанция отрезка, м.
 * @property avgHeartRate Средний пульс, уд/мин.
 * @property avgPaceSecPerKm Средний темп, с/км — по времени в движении отрезка.
 * @property targetShare Доля времени в цели шага, 0–100 (этап 4б); `null` — цели нет.
 * @property isManual Круг отмечен кнопкой (а не автокруг по дистанции или времени).
 */
data class WorkoutLap(
    val lapIndex: Int,
    val stepIndex: Int? = null,
    val startOffsetSeconds: Int,
    val endOffsetSeconds: Int,
    val distanceMeters: Int? = null,
    val avgHeartRate: Int? = null,
    val avgPaceSecPerKm: Int? = null,
    val targetShare: Int? = null,
    val isManual: Boolean = false
) {
    /** Длительность отрезка, с. */
    val durationSeconds: Int get() = (endOffsetSeconds - startOffsetSeconds).coerceAtLeast(0)
}

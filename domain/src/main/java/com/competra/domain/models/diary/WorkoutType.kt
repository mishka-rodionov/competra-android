package com.competra.domain.models.diary

/**
 * Тип тренировки — что за работа (не путать с видом спорта [SportType] и с [TrainingKind]). Есть у плановой
 * ([PlannedSession.workoutType]) и у выполненной тренировки ([Workout.workoutType]); выполненная по плану
 * наследует тип плана. Те же значения в eSport и вебе.
 */
enum class WorkoutType {
    /** «Лёгкая». */
    EASY,

    /** «Длительная». */
    LONG,

    /** «Темповая». */
    TEMPO,

    /** «Интервалы». */
    INTERVALS,

    /** «Техника / карта». */
    TECHNIQUE,

    /** «Сила / ОФП». */
    STRENGTH,

    /** «Восстановление». */
    RECOVERY,

    /** «Старт». */
    RACE,

    /** «Другое». */
    OTHER;

    companion object {
        /** Тип по имени из API или Room; `null` — не указан или незнакомое значение. */
        fun fromName(name: String?): WorkoutType? = name?.let { value -> entries.firstOrNull { it.name == value } }
    }
}

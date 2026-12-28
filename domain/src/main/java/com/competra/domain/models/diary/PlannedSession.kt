package com.competra.domain.models.diary

import java.time.LocalDate

/**
 * Тренировка из плана: задание на день (спека `training-plan.md`, раздел 6.1). Отдельная запись, а не
 * статус тренировки: выполненная тренировка ссылается на плановую ([Workout.plannedSessionId]), план при
 * этом не меняется. Статус («Выполнена» / «Пропущена» / «Сегодня» / «Впереди») не хранится, а выводится —
 * [com.competra.domain.diary.plan.plannedSessionStatus].
 *
 * @property id Локальный идентификатор.
 * @property remoteId Идентификатор на сервере.
 * @property plannedDate День плана; в API и Room — строка `YYYY-MM-DD` (не Unix ms: план — это день,
 *   а не момент, и в ms он «уплывает» между часовыми поясами).
 * @property sportType Вид спорта.
 * @property workoutType Тип тренировки.
 * @property trainingKind Обычная запись трека или тренировка азимута.
 * @property title Коротко: «3×10′ Z4».
 * @property description Задание целиком.
 * @property targetDurationSeconds Целевая длительность, с.
 * @property targetDistanceMeters Целевая дистанция, м.
 * @property targetIntensity Целевая интенсивность: зона пульса или RPE.
 * @property trainingCourseId Локальный id тренировочной дистанции азимута, выбранной заранее.
 * @property trainingCourseRemoteId Серверный id этой дистанции — заполняет синк (в Room не хранится).
 * @property sortOrder Порядок в дне (утро / вечер).
 * @property racePriority Приоритет старта A / B / C — только у типа [WorkoutType.RACE].
 * @property sourceCompetitionId Соревнование Competra, из регистрации на которое сервер создал эту плановую;
 *   дату и вид спорта такой плановой редактор менять не даёт.
 * @property sourceDay День многодневного соревнования (0 — первый).
 * @property skipReason Причина пропуска («Пропущу…», этап 3г); статус — [com.competra.domain.diary.plan.PlannedSessionStatus.SKIPPED].
 * @property skipNote Заметка к пропуску.
 * @property isSynced Флаг синхронизации с сервером.
 * @property lastModified Время последнего локального изменения.
 * @property isDeleted Мягкое удаление до выгрузки DELETE на сервер.
 * @property serverUpdatedAt Время последнего подтверждённого сервером изменения.
 * @property syncError Текст последней ошибки синхронизации.
 */
data class PlannedSession(
    val id: Long = 0,
    val remoteId: Long? = null,
    val plannedDate: LocalDate,
    val sportType: SportType,
    val workoutType: WorkoutType,
    val trainingKind: TrainingKind = TrainingKind.REGULAR,
    val title: String? = null,
    val description: String? = null,
    val targetDurationSeconds: Int? = null,
    val targetDistanceMeters: Int? = null,
    val targetIntensity: TargetIntensity? = null,
    val trainingCourseId: Long? = null,
    val trainingCourseRemoteId: Long? = null,
    val sortOrder: Int = 0,
    val racePriority: RacePriority? = null,
    val sourceCompetitionId: String? = null,
    val sourceDay: Int? = null,
    val skipReason: SkipReason? = null,
    val skipNote: String? = null,
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

/** Плановая — старт из регистрации на соревнование Competra (создал сервер). */
val PlannedSession.isFromCompetition: Boolean get() = sourceCompetitionId != null

/** Причина пропуска плановой (этап 3г). */
enum class SkipReason {
    ILLNESS, INJURY, FATIGUE, WEATHER, WORK, FAMILY, OTHER;

    companion object {
        /** Причина по имени из API или Room; незнакомая — «Другое», `null` — пропуска нет (раздел 9.5 спеки). */
        fun fromName(
            name: String?
        ): SkipReason? = name?.let { value -> entries.firstOrNull { it.name == value } ?: OTHER }
    }
}

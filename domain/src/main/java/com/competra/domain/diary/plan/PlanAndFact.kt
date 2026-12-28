package com.competra.domain.diary.plan

import com.competra.domain.models.diary.SkipReason
import com.competra.domain.diary.stats.LocalDateRange
import com.competra.domain.diary.stats.isCountedInStats
import com.competra.domain.diary.stats.localDate
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import java.time.LocalDate
import java.time.ZoneId

/**
 * Статус плановой тренировки. Не хранится, а выводится (спека `training-plan.md`, раздел 2): есть
 * привязанная выполненная тренировка — [DONE]; день прошёл, привязки нет — [MISSED]; иначе [TODAY] или
 * [UPCOMING]. Расчёт продублирован в вебе (`src/lib/diaryPlan.ts`), общие примеры —
 * `src/test/resources/diary/load-fixtures.json`.
 */
enum class PlannedSessionStatus {
    /** «Выполнена». */
    DONE,

    /** «Пропущена». */
    MISSED,

    /** «Сегодня». */
    TODAY,

    /** «Впереди». */
    UPCOMING,

    /** «Пропущу» / «Пропущена: болезнь» — у плановой есть причина пропуска и нет привязанной тренировки (этап 3г). */
    SKIPPED
}

/** Статус плановой [session] при привязанной тренировке [linked] (или без неё) на день [today]. */
fun plannedSessionStatus(session: PlannedSession, linked: Workout?, today: LocalDate): PlannedSessionStatus = when {
    linked != null && linked.isCountedAsDone() -> PlannedSessionStatus.DONE
    session.skipReason != null -> PlannedSessionStatus.SKIPPED
    session.plannedDate.isBefore(today) -> PlannedSessionStatus.MISSED
    session.plannedDate == today -> PlannedSessionStatus.TODAY
    else -> PlannedSessionStatus.UPCOMING
}

/** Тренировка выполняет план: выполнена и не удалена (идущая live-тренировка ещё не выполняет). */
private fun Workout.isCountedAsDone(): Boolean = status == WorkoutStatus.COMPLETED && !isDeleted

/**
 * Выполненные тренировки по id плановой: плановая → привязанная к ней тренировка. Удалённые и идущие
 * не считаются. Если к одной плановой оказались привязаны две (до синка с сервером), берётся поздняя.
 */
fun linkedWorkouts(workouts: Iterable<Workout>): Map<Long, Workout> =
    workouts
        .filter { it.plannedSessionId != null && it.isCountedAsDone() }
        .sortedBy { it.startedAt ?: 0L }
        .associateBy { it.plannedSessionId!! }

/** Плановые по дням (не удалённые), в дне — по [PlannedSession.sortOrder]. */
fun plannedSessionsByDay(sessions: Iterable<PlannedSession>): Map<LocalDate, List<PlannedSession>> =
    sessions.filter { !it.isDeleted }
        .groupBy { it.plannedDate }
        .mapValues { (_, items) -> items.sortedWith(compareBy({ it.sortOrder }, { it.id })) }

/**
 * План и факт за отрезок дней (неделя календаря, списка, статистики): «План 6 ч · сделано 4 ч 40 мин
 * (78 %) · 4 из 5».
 *
 * @property plannedCount Плановых в отрезке.
 * @property doneCount Из них выполнено (есть привязанная тренировка).
 * @property plannedDurationSeconds Сумма целевых длительностей плановых (плановые без цели не входят).
 * @property doneDurationSeconds Длительность **всех** выполненных тренировок отрезка — и по плану, и сверх
 *   него: сравнивается фактический объём с плановым.
 * @property percent `doneDurationSeconds / plannedDurationSeconds` в процентах, округление половины вверх;
 *   `null` — в плане нет длительностей.
 */
data class PlanProgress(
    val plannedCount: Int,
    val doneCount: Int,
    val plannedDurationSeconds: Long,
    val doneDurationSeconds: Long,
    val percent: Int?,
    /** Пропущенные с причиной (и без привязанной тренировки) по причинам — «4 из 5 (1 — болезнь)». */
    val skippedByReason: Map<SkipReason, Int> = emptyMap()
) {
    /** В отрезке нет плановых — блок «План» не показывается. */
    val isEmpty: Boolean get() = plannedCount == 0
}

/** План и факт за [range]: плановые по [PlannedSession.plannedDate], тренировки — по дню в поясе [zone]. */
fun planProgress(
    sessions: Iterable<PlannedSession>,
    workouts: Iterable<Workout>,
    range: LocalDateRange,
    zone: ZoneId
): PlanProgress {
    val planned = sessions.filter { !it.isDeleted && it.plannedDate in range }
    val linked = linkedWorkouts(workouts)
    val plannedDuration = planned.sumOf { it.targetDurationSeconds?.toLong() ?: 0L }
    val doneDuration = workouts
        .filter { it.isCountedInStats() && it.localDate(zone)?.let { d -> d in range } == true }
        .sumOf { it.durationSeconds?.toLong() ?: 0L }
    return PlanProgress(
        plannedCount = planned.size,
        doneCount = planned.count { linked.containsKey(it.id) },
        plannedDurationSeconds = plannedDuration,
        doneDurationSeconds = doneDuration,
        percent = if (plannedDuration > 0) Math.round(doneDuration * 100.0 / plannedDuration).toInt() else null,
        skippedByReason = planned
            .filter { it.skipReason != null && !linked.containsKey(it.id) }
            .groupingBy { it.skipReason!! }
            .eachCount()
    )
}

/** Пропуски с причиной за отрезок по причинам — блок «Пропуски» в «Статистике». */
fun skipsIn(
    sessions: Iterable<PlannedSession>,
    workouts: Iterable<Workout>,
    range: LocalDateRange
): Map<SkipReason, Int> {
    val linked = linkedWorkouts(workouts)
    return sessions
        .filter { !it.isDeleted && it.plannedDate in range && it.skipReason != null && !linked.containsKey(it.id) }
        .groupingBy { it.skipReason!! }
        .eachCount()
}

/**
 * Плановые для вопроса после сохранения «Это тренировка по плану «…»?»: того же вида спорта, на день
 * тренировки, ещё не выполненные. Одна — вопрос «Да / Нет», несколько — список, ни одной — ничего.
 * У тренировки, уже привязанной к плану, вопроса нет.
 */
fun planPromptCandidates(
    workout: Workout,
    sessions: Iterable<PlannedSession>,
    workouts: Iterable<Workout>,
    zone: ZoneId
): List<PlannedSession> {
    if (workout.plannedSessionId != null) return emptyList()
    val day = workout.localDate(zone) ?: return emptyList()
    val linked = linkedWorkouts(workouts.filter { it.id != workout.id })
    return sessions
        .filter { !it.isDeleted && it.plannedDate == day && it.sportType == workout.sportType && !linked.containsKey(it.id) }
        .sortedWith(compareBy({ it.sortOrder }, { it.id }))
}

/**
 * Плановые для «Привязать к плану» в карточке тренировки: день тренировки ±1 день, любого вида спорта,
 * не выполненные другой тренировкой. Сначала того же дня и вида спорта.
 */
fun linkCandidates(
    workout: Workout,
    sessions: Iterable<PlannedSession>,
    workouts: Iterable<Workout>,
    zone: ZoneId
): List<PlannedSession> {
    val day = workout.localDate(zone) ?: return emptyList()
    val window = LocalDateRange(day.minusDays(1), day.plusDays(1))
    val linked = linkedWorkouts(workouts.filter { it.id != workout.id })
    return sessions
        .filter { !it.isDeleted && it.plannedDate in window && !linked.containsKey(it.id) && it.id != workout.plannedSessionId }
        .sortedWith(
            compareBy<PlannedSession>(
                { if (it.plannedDate == day) 0 else 1 },
                { if (it.sportType == workout.sportType) 0 else 1 },
                { it.plannedDate },
                { it.sortOrder },
                { it.id }
            )
        )
}

/** Плановые на сегодня и позже, ещё не выполненные — группа «Запланировано» в списке, ближайшие первыми. */
fun upcomingPlannedSessions(
    sessions: Iterable<PlannedSession>,
    workouts: Iterable<Workout>,
    today: LocalDate
): List<PlannedSession> {
    val linked = linkedWorkouts(workouts)
    return sessions
        .filter { !it.isDeleted && !it.plannedDate.isBefore(today) && !linked.containsKey(it.id) }
        .sortedWith(compareBy({ it.plannedDate }, { it.sortOrder }, { it.id }))
}

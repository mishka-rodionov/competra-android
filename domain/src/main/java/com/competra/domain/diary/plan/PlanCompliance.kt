package com.competra.domain.diary.plan

import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutType
import java.time.LocalDate

/*
 * Цвет выполнения плана (спека `training-plan-stages-3-4.md`, этап 4д, раздел 13.2). Только показ: API и Room не
 * меняются. Порт в вебе — `src/lib/planCompliance.ts`, общие примеры — `src/test/resources/diary/compliance-fixtures.json`.
 */

/** Пороги шкалы выполнения, %, включительно: 80–120 — зелёный, 50–150 — жёлтый, дальше — оранжевый. */
object PlanComplianceDefaults {
    /** Нижняя граница зелёного: ровно 80 % — зелёный. */
    const val GREEN_MIN_PERCENT: Int = 80

    /** Верхняя граница зелёного: ровно 120 % — зелёный. */
    const val GREEN_MAX_PERCENT: Int = 120

    /** Нижняя граница жёлтого: ровно 50 % — жёлтый, меньше — оранжевый. */
    const val YELLOW_MIN_PERCENT: Int = 50

    /** Верхняя граница жёлтого: ровно 150 % — жёлтый, больше — оранжевый. */
    const val YELLOW_MAX_PERCENT: Int = 150
}

/** Уровень выполнения плановой (или недели) — от него зависит цвет. */
enum class PlanComplianceLevel {
    /** Зелёный: 80–120 % цели. */
    GREEN,

    /** Жёлтый: 50–80 % или 120–150 % цели. */
    YELLOW,

    /** Оранжевый: меньше 50 % или больше 150 % цели. */
    ORANGE,

    /** Выполнена, но доли нет (у плановой нет цели или у тренировки нет нужного факта) — цвет вида спорта, как раньше. */
    NEUTRAL,

    /** Пропущена без причины: день прошёл, тренировки нет — красный контур. */
    MISSED,

    /** Пропущена с причиной (этап 3г) — серый контур. */
    SKIPPED
}

/**
 * Выполнение плановой.
 *
 * @property level Уровень (цвет).
 * @property ratio Доля `факт / план`; `null` — доля не считается (нет цели, пропуск).
 * @property percent [ratio] в процентах, округление половины вверх. Уровень берётся по нему, чтобы подпись «80 %» и
 *   цвет всегда совпадали (79,6 % показывается «80 %» и окрашивается зелёным).
 */
data class PlanCompliance(val level: PlanComplianceLevel, val ratio: Double? = null, val percent: Int? = null)

/** Уровень по проценту выполнения — для плановой и для итога недели. */
fun complianceLevel(percent: Int): PlanComplianceLevel = with(PlanComplianceDefaults) {
    when {
        percent in GREEN_MIN_PERCENT..GREEN_MAX_PERCENT -> PlanComplianceLevel.GREEN
        percent in YELLOW_MIN_PERCENT..YELLOW_MAX_PERCENT -> PlanComplianceLevel.YELLOW
        else -> PlanComplianceLevel.ORANGE
    }
}

/**
 * Выполнение плановой [planned] при привязанной тренировке [linkedWorkout] на день [today]; `null` — плановая не
 * окрашивается: впереди или сегодня без выполненной тренировки, или это старт (`RACE` — у старта нет «доли
 * выполнения»).
 *
 * Доля — `факт / план` по длительности, если задана [PlannedSession.targetDurationSeconds], иначе по дистанции,
 * если задана [PlannedSession.targetDistanceMeters]. Нет цели или у тренировки нет этого факта — [PlanComplianceLevel.NEUTRAL].
 */
fun complianceOf(planned: PlannedSession, linkedWorkout: Workout?, today: LocalDate): PlanCompliance? {
    if (planned.workoutType == WorkoutType.RACE) return null
    return when (plannedSessionStatus(planned, linkedWorkout, today)) {
        PlannedSessionStatus.DONE -> doneCompliance(planned, linkedWorkout!!)
        PlannedSessionStatus.MISSED -> PlanCompliance(PlanComplianceLevel.MISSED)
        PlannedSessionStatus.SKIPPED -> PlanCompliance(PlanComplianceLevel.SKIPPED)
        PlannedSessionStatus.TODAY, PlannedSessionStatus.UPCOMING -> null
    }
}

private fun doneCompliance(planned: PlannedSession, workout: Workout): PlanCompliance {
    val targetDuration = planned.targetDurationSeconds?.takeIf { it > 0 }
    val targetDistance = planned.targetDistanceMeters?.takeIf { it > 0 }
    val (fact, target) = when {
        targetDuration != null -> workout.durationSeconds to targetDuration
        targetDistance != null -> workout.distanceMeters to targetDistance
        else -> null to null
    }
    if (fact == null || target == null) return PlanCompliance(PlanComplianceLevel.NEUTRAL)
    val ratio = fact.toDouble() / target
    val percent = Math.round(fact * 100.0 / target).toInt()
    return PlanCompliance(complianceLevel(percent), ratio, percent)
}

/** Уровень итога недели (или периода) по [PlanProgress.percent]; `null` — в плане нет длительностей. */
fun PlanProgress.complianceLevel(): PlanComplianceLevel? = percent?.let { complianceLevel(it) }

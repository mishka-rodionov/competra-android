package com.competra.diary.presentation.common

import com.competra.domain.models.diary.SkipReason
import com.competra.domain.models.diary.RacePriority
import com.competra.domain.models.diary.isRaceFromCompetition
import com.competra.analytics.AnalyticsEvent
import com.competra.domain.diary.load.LoadSummary
import com.competra.domain.diary.plan.PlanProgress
import com.competra.domain.diary.plan.PlannedSessionStatus
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.TargetIntensity
import com.competra.domain.models.diary.TrainingKind
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutType

/*
 * Подписи плана и нагрузки (этап 2 `training-plan.md`). Те же тексты в вебе — `src/features/diary/diaryFormat.ts`.
 */

/** Название типа тренировки. */
fun WorkoutType.label(): String = when (this) {
    WorkoutType.EASY -> "Лёгкая"
    WorkoutType.LONG -> "Длительная"
    WorkoutType.TEMPO -> "Темповая"
    WorkoutType.INTERVALS -> "Интервалы"
    WorkoutType.TECHNIQUE -> "Техника / карта"
    WorkoutType.STRENGTH -> "Сила / ОФП"
    WorkoutType.RECOVERY -> "Восстановление"
    WorkoutType.RACE -> "Старт"
    WorkoutType.OTHER -> "Другое"
}

/** Тип тренировки для параметров аналитики. */
fun WorkoutType.toAnalytics(): AnalyticsEvent.DiaryWorkoutType = AnalyticsEvent.DiaryWorkoutType.valueOf(name)

/** Коротко: «Z2», «RPE 7». */
fun TargetIntensity.label(): String = when (this) {
    is TargetIntensity.HeartRateZone -> "Z$zone"
    is TargetIntensity.Rpe -> "RPE $value"
}

/** Подпись шкалы RPE 1–10 (Borg CR10, кратко). */
fun rpeLabel(value: Int): String = when (value) {
    1 -> "очень легко"
    2 -> "легко"
    3, 4 -> "умеренно"
    5, 6 -> "тяжеловато"
    7 -> "тяжело"
    8, 9 -> "очень тяжело"
    else -> "максимум"
}

/** Название плановой: «Интервалы 3×10′ Z4» — тип и короткий заголовок; у старта — «Старт · A · Иркутская весна». */
fun PlannedSession.titleText(): String {
    if (workoutType == WorkoutType.RACE) {
        return listOfNotNull(
            workoutType.label(),
            racePriority?.name,
            title?.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
    }
    return listOfNotNull(
        if (trainingKind == TrainingKind.AZIMUTH) "Азимут" else workoutType.label(),
        title?.takeIf { it.isNotBlank() }
    ).joinToString(" ")
}

/** Приоритет старта: «A — главный». */
fun RacePriority.label(): String = when (this) {
    RacePriority.A -> "A — главный"
    RacePriority.B -> "B — важный"
    RacePriority.C -> "C — тренировочный"
}

/** Что значит приоритет. */
fun RacePriority.hint(): String = when (this) {
    RacePriority.A -> "Главный старт сезона: к нему считается прогноз свежести"
    RacePriority.B -> "Важный старт"
    RacePriority.C -> "Тренировочный старт"
}

/** Строка результата тренировки-старта — первая строка заметки, её пишет сервер; `null` — не старт. */
fun Workout.raceResultLine(): String? =
    notes?.lineSequence()?.firstOrNull()?.takeIf { isRaceFromCompetition && it.isNotBlank() }

/** Ссылка на результаты соревнования тренировки-старта или плановой. */
fun competitionResultsUrl(competitionId: String): String = "https://competra.ru/competition/$competitionId"

/** Цели плановой: «60 мин · 10,0 км · Z2»; пусто — целей нет. */
fun PlannedSession.targetsText(): String = buildList {
    targetDurationSeconds?.let { add(formatTotalDuration(it.toLong())) }
    targetDistanceMeters?.let { add(formatDistanceKm(it.toLong())) }
    targetIntensity?.let { add(it.label()) }
}.joinToString(" · ")

/** Факт выполненной тренировки рядом с планом: «58 мин · 9,8 км · RPE 6». */
fun Workout.factText(): String = buildList {
    durationSeconds?.let { add(formatTotalDuration(it.toLong())) }
    distanceMeters?.takeIf { it > 0 }?.let { add(formatDistanceKm(it.toLong())) }
    rpe?.let { add("RPE $it") }
}.joinToString(" · ")

/** Статус плановой. */
fun PlannedSessionStatus.label(): String = when (this) {
    PlannedSessionStatus.DONE -> "Выполнена"
    PlannedSessionStatus.MISSED -> "Пропущена"
    PlannedSessionStatus.TODAY -> "Сегодня"
    PlannedSessionStatus.UPCOMING -> "Впереди"
    PlannedSessionStatus.SKIPPED -> "Пропущена"
}

/** Статус плановой с причиной пропуска: «Пропущу: болезнь» (сегодня и позже), «Пропущена: болезнь». */
fun PlannedSession.statusText(status: PlannedSessionStatus, today: java.time.LocalDate): String {
    val reason = skipReason
    if (status != PlannedSessionStatus.SKIPPED || reason == null) return status.label()
    return (if (plannedDate.isBefore(today)) "Пропущена: " else "Пропущу: ") + reason.label()
}

/** Причина пропуска строчными: «болезнь». */
fun SkipReason.label(): String = when (this) {
    SkipReason.ILLNESS -> "болезнь"
    SkipReason.INJURY -> "травма"
    SkipReason.FATIGUE -> "усталость"
    SkipReason.WEATHER -> "погода"
    SkipReason.WORK -> "работа"
    SkipReason.FAMILY -> "семья"
    SkipReason.OTHER -> "другое"
}

/** Пропуски по причинам: «1 — болезнь, 2 — работа». */
fun Map<SkipReason, Int>.skipsText(): String =
    SkipReason.entries.mapNotNull { reason -> this[reason]?.let { "$it — ${reason.label()}" } }.joinToString(", ")

/**
 * План и факт недели: «План 6 ч · сделано 4 ч 40 мин (78 %) · 4 из 5». Без длительностей в плане —
 * «План: выполнено 4 из 5». `null` — плановых нет.
 */
fun PlanProgress.summaryText(): String? {
    val parts = summaryParts() ?: return null
    return parts.before + parts.percent?.let { " ($it)" }.orEmpty() + parts.after
}

/** Части [summaryText] — общие с окрашенной строкой [summaryAnnotated] (этап 4д). */
internal fun PlanProgress.summaryParts(): PlanSummaryParts? {
    if (isEmpty) return null
    val skips = skippedByReason.takeIf { it.isNotEmpty() }?.let { " (${it.skipsText()})" }.orEmpty()
    val done = "$doneCount из $plannedCount$skips"
    if (plannedDurationSeconds <= 0) return PlanSummaryParts("План: выполнено $done", null, "")
    return PlanSummaryParts(
        before = "План ${formatTotalDuration(
            plannedDurationSeconds
        )} · сделано ${formatTotalDuration(doneDurationSeconds)}",
        percent = percent?.let { "$it %" },
        after = " · $done"
    )
}

/**
 * Нагрузка недели: «Нагрузка 988 · +12 % к прошлой · по 3 из 4 тренировок». Без оценок RPE —
 * «Нагрузка: поставьте RPE после тренировки»; без тренировок — `null`.
 */
fun LoadSummary.summaryText(change: Int?, previousLabel: String = "к прошлой"): String? {
    if (workoutsCount == 0) return null
    if (!hasSessionRpe) return "Нагрузка: поставьте RPE после тренировки"
    return buildList {
        add("Нагрузка $sessionRpe")
        change?.let { add("${if (it > 0) "+" else ""}$it % $previousLabel") }
        add(coverageText())
    }.joinToString(" · ")
}

/** Покрытие sRPE: «по 4 из 5 тренировок». */
fun LoadSummary.coverageText(): String = "по $workoutsWithRpe из ${workoutsCountText(workoutsCount)}"

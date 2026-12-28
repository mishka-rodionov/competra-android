package com.competra.domain.diary.plan

import com.competra.domain.models.diary.PlanTemplate
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.TemplateSession
import com.competra.domain.models.diary.isFromCompetition
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/*
 * Копирование недели и шаблоны недели (спека `training-plan-stages-3-4.md`, разделы 5.5–5.6). Клиентские операции
 * над плановыми — нового API нет, результат уходит обычными upsert'ами. Порт в вебе — `src/lib/weekPlanning.ts`.
 */

/** Как копировать неделю: заменить план недели назначения или добавить к нему. */
enum class WeekCopyMode { REPLACE, APPEND }

/**
 * Результат копирования или заполнения: новые плановые и плановые недели назначения, которые удаляются при
 * [WeekCopyMode.REPLACE] (старты из Competra и выполненные не удаляются).
 */
data class WeekPlanChange(val toCreate: List<PlannedSession>, val toDelete: List<PlannedSession>)

private fun weekOfMonday(monday: LocalDate) = monday..monday.plusDays(6)

/** Плановые недели с понедельником [monday], которые можно копировать и заменять: не удалённые и не старты Competra. */
fun copyableSessions(sessions: List<PlannedSession>, monday: LocalDate): List<PlannedSession> =
    sessions.filter { !it.isDeleted && !it.isFromCompetition && it.plannedDate in weekOfMonday(monday) }

/**
 * Копия недели [from] на неделю [to] (оба — понедельники): плановые со сдвигом даты на целое число недель, без
 * привязок, пропусков и связи с соревнованием (старты не копируются). [linkedPlanIds] — выполненные плановые
 * недели назначения, их замена не удаляет.
 */
fun copyWeek(
    sessions: List<PlannedSession>,
    from: LocalDate,
    to: LocalDate,
    mode: WeekCopyMode,
    linkedPlanIds: Set<Long> = emptySet()
): WeekPlanChange {
    val weeks = ChronoUnit.WEEKS.between(from, to)
    val created = copyableSessions(sessions, from).map { it.asNewCopy(it.plannedDate.plusWeeks(weeks)) }
    val deleted = if (mode == WeekCopyMode.REPLACE) copyableSessions(
            sessions,
            to
        ).filterNot { it.id in linkedPlanIds } else emptyList()
    return WeekPlanChange(created, deleted)
}

private fun PlannedSession.asNewCopy(date: LocalDate) = copy(
    id = 0,
    remoteId = null,
    plannedDate = date,
    sourceCompetitionId = null,
    sourceDay = null,
    skipReason = null,
    skipNote = null,
    isSynced = false,
    isDeleted = false,
    serverUpdatedAt = null,
    syncError = null,
    lastModified = System.currentTimeMillis()
)

/** Шаблон из недели с понедельником [monday]: плановые по дням недели (старты Competra не входят). */
fun templateFromWeek(title: String, sessions: List<PlannedSession>, monday: LocalDate): PlanTemplate = PlanTemplate(
    title = title,
    sessions = copyableSessions(sessions, monday)
        .sortedWith(compareBy({ it.plannedDate }, { it.sortOrder }))
        .map { s ->
            TemplateSession(
                dayOfWeek = s.plannedDate.dayOfWeek.value,
                sortOrder = s.sortOrder,
                sportType = s.sportType,
                workoutType = s.workoutType,
                title = s.title,
                description = s.description,
                targetDurationSeconds = s.targetDurationSeconds,
                targetDistanceMeters = s.targetDistanceMeters,
                targetIntensity = s.targetIntensity
            )
        }
)

/** Объём шаблона — сумма целевых длительностей, с. */
fun PlanTemplate.volumeSeconds(): Long = sessions.sumOf { (it.targetDurationSeconds ?: 0).toLong() }

/** Масштаб под целевой объём блока: `цель / объём шаблона`; без цели или объёма — 1. */
fun scaleFor(template: PlanTemplate, targetWeeklySeconds: Int?): Double {
    val volume = template.volumeSeconds()
    if (targetWeeklySeconds == null || targetWeeklySeconds <= 0 || volume <= 0) return 1.0
    return targetWeeklySeconds.toDouble() / volume
}

/** Длительность с масштабом, округлённая до 5 минут (не меньше 5 минут). */
fun scaledDuration(seconds: Int?, scale: Double): Int? {
    seconds ?: return null
    if (scale == 1.0) return seconds
    val fiveMinutes = 300
    return ((seconds * scale / fiveMinutes).roundToInt() * fiveMinutes).coerceAtLeast(fiveMinutes)
}

/** Плановые недели с понедельником [monday] из шаблона; длительности — с масштабом [scale]. */
fun sessionsFromTemplate(template: PlanTemplate, monday: LocalDate, scale: Double = 1.0): List<PlannedSession> =
    template.sessions.map { t ->
        PlannedSession(
            plannedDate = monday.plusDays((t.dayOfWeek - 1).toLong()),
            sportType = t.sportType,
            workoutType = t.workoutType,
            title = t.title,
            description = t.description,
            targetDurationSeconds = scaledDuration(t.targetDurationSeconds, scale),
            targetDistanceMeters = t.targetDistanceMeters,
            targetIntensity = t.targetIntensity,
            sortOrder = t.sortOrder
        )
    }

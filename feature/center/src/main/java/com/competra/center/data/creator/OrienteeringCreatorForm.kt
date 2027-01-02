package com.competra.center.data.creator

import com.competra.domain.models.orienteering.OrienteeringCompetition
import java.time.Instant
import java.time.ZoneId

private const val DAY_MS = 24L * 60 * 60 * 1000

/**
 * Шаги мастера с полями самого соревнования: введённое на них записывается по «Далее».
 * Дистанции и группы в список не входят — они сохраняются сразу при добавлении и правке.
 */
enum class CreatorFormStep { COMMON, REGISTRATION, ORGANIZER }

/** Значения, которые организатор вводит на шаге [step]. Новое поле шага нужно добавить и сюда. */
fun OrienteeringCreatorState.formFields(step: CreatorFormStep): List<Any?> = when (step) {
    CreatorFormStep.COMMON -> listOf(
        title, startDate, startTimeStr, timeZoneId, endDate, kindOfSport, description, address, coordinates,
        imageUrl, imageCropRect, competitionDirection, punchingSystem, startTimeMode, countdownTimer,
        startIntervalSeconds, controlTimeMinutes, timeOvertimePolicy, scoreOvertimePolicy, byChoiceMode,
        teamScoring, isFinishRegistration, discipline, chipReuse, mispunchPolicy, mispunchPenaltySeconds, isTest
    )

    CreatorFormStep.REGISTRATION -> listOf(
        registrationStart, registrationStartTimeStr, registrationStartOnCreate, registrationEnd,
        registrationEndTimeStr, registrationEndMode, maxParticipants, isFeeEnabled, feeAmount, feeCurrency,
        regulationUrl
    )

    CreatorFormStep.ORGANIZER -> listOf(
        mapUrl,
        organizerName,
        contactPhone,
        contactEmail,
        website,
        organizingClubId
    )
}

/** Запоминает текущие значения шагов [steps] как сохранённые: с ними сравнивает [hasUnsavedChanges]. */
fun OrienteeringCreatorState.withSavedForm(
    steps: List<CreatorFormStep> = CreatorFormStep.entries
): OrienteeringCreatorState = copy(savedForm = savedForm + steps.associateWith { formFields(it) })

/** Есть ли на шаге [step] правки, которые пропадут, если уйти без «Далее». */
fun OrienteeringCreatorState.hasUnsavedChanges(step: CreatorFormStep): Boolean =
    savedForm[step]?.let { it != formFields(step) } ?: false

/**
 * Можно ли сохранить шаг «Основное» и выйти. Ещё не созданное соревнование сохранять нельзя: черновиков
 * на сервере нет, и после синхронизации незаконченное соревнование открылось бы для регистрации.
 */
val OrienteeringCreatorState.canSaveCommonStep: Boolean
    get() = competitionId != null && title.isNotBlank() && address.isNotBlank()

/**
 * Возвращает поля шагов после [step] из сохранённого соревнования [stored]. У каждого шага мастера своя
 * форма, и при возврате назад она не знает, что введено дальше.
 *
 * Если на шаге «Основное» сдвинули старт, окончание регистрации «в момент старта» или «за сутки»
 * сдвигается вместе с ним. Если сменили часовой пояс, начало регистрации остаётся в те же часы и минуты
 * уже нового пояса — как и сам старт.
 */
fun OrienteeringCompetition.withLaterStepsOf(
    stored: OrienteeringCompetition,
    step: CreatorFormStep
): OrienteeringCompetition {
    val saved = stored.competition
    val withOrganizer = if (step == CreatorFormStep.ORGANIZER) {
        competition
    } else {
        competition.copy(
            mapUrl = saved.mapUrl,
            organizerName = saved.organizerName,
            contactPhone = saved.contactPhone,
            contactEmail = saved.contactEmail,
            website = saved.website,
            organizingClubId = saved.organizingClubId
        )
    }
    if (step != CreatorFormStep.COMMON) return copy(competition = withOrganizer)
    return copy(
        competition = withOrganizer.copy(
            registrationStart = saved.registrationStart?.inSameLocalTime(saved.timeZoneId, competition.timeZoneId),
            registrationEnd = saved.registrationEnd?.let { end ->
                val beforeStart = saved.startDate - end
                if (beforeStart == 0L || beforeStart == DAY_MS) competition.startDate - beforeStart else end
            },
            maxParticipants = saved.maxParticipants,
            feeAmount = saved.feeAmount,
            feeCurrency = saved.feeCurrency,
            regulationUrl = saved.regulationUrl
        )
    )
}

/** Тот же день и время на часах, но в поясе [to] вместо [from]; с неизвестным поясом момент не меняется. */
private fun Long.inSameLocalTime(from: String, to: String): Long {
    if (from == to) return this
    return runCatching {
        Instant.ofEpochMilli(this).atZone(ZoneId.of(from)).withZoneSameLocal(ZoneId.of(to)).toInstant().toEpochMilli()
    }.getOrDefault(this)
}

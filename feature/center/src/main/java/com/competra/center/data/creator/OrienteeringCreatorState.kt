package com.competra.center.data.creator

import android.net.Uri
import com.competra.domain.models.Competition
import com.competra.domain.models.Coordinates
import com.competra.domain.models.CropRect
import com.competra.domain.models.KindOfSport
import com.competra.domain.models.club.Club
import com.competra.domain.models.orienteering.*
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionStatus
import com.competra.domain.models.orienteering.ResultsStatus
import com.competra.ui.BaseState
import java.time.ZoneId

/**
 * Состояние процесса создания соревнования.
 * 
 * @property competitionId Идентификатор соревнования (локальный).
 * @property title Название.
 * @property startDate Дата начала.
 * @property startTimeStr Время начала (строка HH:mm).
 * @property endDate Дата окончания.
 * @property kindOfSport Вид спорта.
 * @property description Описание.
 * @property address Адрес.
 * @property coordinates Координаты.
 * @property registrationStart Начало регистрации.
 * @property registrationEnd Конец регистрации.
 * @property maxParticipants Лимит участников.
 * @property isFeeEnabled Флаг активности поля взноса.
 * @property feeAmount Сумма взноса.
 * @property feeCurrency Валюта взноса.
 * @property regulationUrl Ссылка на регламент.
 * @property mapUrl Ссылка на карту.
 * @property contactPhone Телефон.
 * @property contactEmail Почта.
 * @property website Сайт.
 * @property competitionDirection Направление.
 * @property punchingSystem Система отметки.
 * @property startTimeMode Режим старта.
 * @property countdownTimer Таймер.
 * @property isFinishRegistration Режим «Регистрация на финише» (участники заводятся при считывании чипа на финише).
 * @property editGroupIndex Индекс редактируемой группы.
 * @property isShowGroupCreateDialog Флаг отображения диалога создания группы.
 * @property editDistanceIndex Индекс редактируемой дистанции.
 * @property isShowDistanceCreateDialog Флаг отображения диалога создания дистанции.
 * @property errors Ошибки валидации.
 * @property distances Список дистанций.
 * @property participantGroups Список групп.
 * @property stages Список этапов (для многодневных соревнований).
 * @property isLoading Флаг загрузки.
 * @property error Сообщение об ошибке.
 */
data class OrienteeringCreatorState(
    val competitionId: String? = null,
    val title: String = "",
    /** По умолчанию — завтра в 10:00 (совпадает со [startTimeStr]), а не «сейчас» в произвольное время. */
    val startDate: Long = defaultStartDate(),
    val startTimeStr: String = "10:00",
    /** IANA-идентификатор часового пояса соревнования. По умолчанию — зона устройства. */
    val timeZoneId: String = ZoneId.systemDefault().id,
    val endDate: Long? = null,
    val kindOfSport: KindOfSport = KindOfSport.Orienteering,
    val description: String = "",
    val address: String = "",
    val coordinates: Coordinates = Coordinates(0.0, 0.0),
    /** true, если координаты были выбраны пользователем вручную через карту. */
    val isCoordinatesSetByUser: Boolean = false,
    
    val registrationStart: Long? = null,
    val registrationStartTimeStr: String = "10:00",
    val registrationStartOnCreate: Boolean = false,
    val registrationEnd: Long? = null,
    val registrationEndTimeStr: String = "23:59",
    val registrationEndMode: RegistrationEndMode = RegistrationEndMode.AT_COMPETITION_START,
    /**
     * true, если при загрузке регистрация оказалась досрочно закрыта организатором — тогда в форме
     * показывается вариант «Регистрация завершена», чтобы к нему можно было вернуться.
     */
    val isRegistrationClosedByOrganizer: Boolean = false,
    val maxParticipants: Int? = null,
    
    val isFeeEnabled: Boolean = false,
    val feeAmount: Double? = null,
    val feeCurrency: String = "RUB",
    val imageUrl: String? = null,
    val imageCropRect: CropRect? = null,
    /** Uri выбранной, но ещё не подтверждённой в кроппере обложки. */
    val pendingCoverCropUri: Uri? = null,
    val regulationUrl: String = "",

    val mapUrl: String = "",
    /** Организатор (ФИО) для страницы соревнования; по умолчанию — имя из профиля. */
    val organizerName: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val website: String = "",

    val competitionDirection: OrienteeringDirection = OrienteeringDirection.FORWARD,
    val punchingSystem: PunchingSystem = PunchingSystem.SPORTIDUINO,
    val startTimeMode: StartTimeMode = StartTimeMode.USER_SET,
    val countdownTimer: Int? = null,
    val startIntervalSeconds: Int? = null,
    /** Контрольное время соревнования в минутах (null — не задано); умолчание для групп. */
    val controlTimeMinutes: Int? = null,
    /** Что делать с превысившими КВ на дистанциях, где места по времени. */
    val timeOvertimePolicy: OvertimePolicy = OvertimePolicy.IGNORE,
    /** Что делать с превысившими КВ на дистанциях с баллами (score-О). */
    val scoreOvertimePolicy: OvertimePolicy = OvertimePolicy.SCORE_PENALTY,
    /** Итог формата «по выбору»: по баллам или по минимуму КП (только для BY_CHOICE). */
    val byChoiceMode: ByChoiceMode = ByChoiceMode.DEFAULT,
    /** Настройки командного зачёта; null — зачёта нет. */
    val teamScoring: TeamScoring? = null,
    /** Режим «Регистрация на финише»; старт при нём — только по стартовой станции. */
    val isFinishRegistration: Boolean = false,
    /** Дисциплина: «Классика» или «Лабиринт» (пресет: заходы, переиспользование чипов, штраф). */
    val discipline: CompetitionDiscipline = CompetitionDiscipline.CLASSIC,
    /** Переиспользовать чипы: чип выдаётся на старте и возвращается после считывания. */
    val chipReuse: Boolean = false,
    /** Что делать с ошибкой отметки (пропуск или КП не по порядку): снять или начислить штраф. */
    val mispunchPolicy: MispunchPolicy = MispunchPolicy.DISQUALIFY,
    /** Штраф в секундах за каждую ошибку при [MispunchPolicy.PENALTY]. */
    val mispunchPenaltySeconds: Int? = null,

    val editGroupIndex: Int = -1,
    val isShowGroupCreateDialog: Boolean = false,
    val editDistanceIndex: Int = -1,
    val isShowDistanceCreateDialog: Boolean = false,
    val errors: OrienteeringCreatorErrors = OrienteeringCreatorErrors(),
    
    val distances: List<Distance> = emptyList(),
    val participantGroups: List<ParticipantGroup> = emptyList(),
    val stages: List<Stage> = emptyList(),
    
    val isLoading: Boolean = false,
    val error: String? = null,

    /** Тестовое соревнование (только debug-сборка): скрыто из публичной ленты, видно лишь владельцу. */
    val isTest: Boolean = false,

    /** Опциональный клуб-организатор. Задать может FOUNDER/ADMIN клуба из [myClubs]. */
    val organizingClubId: String? = null,
    /** Клубы текущего пользователя с ролью FOUNDER/ADMIN — кандидаты для выбора клуба-организатора. */
    val myClubs: List<Club> = emptyList(),

    /** Показан диалог добавления стандартных групп. */
    val isShowStandardGroupsDialog: Boolean = false,
    /**
     * Одноразовое сообщение для снекбара (итог импорта XML, запрет удаления и т.п.);
     * экран показывает его и сбрасывает через [OrienteeringCreatorAction.MessageShown].
     */
    val message: String? = null,
    /**
     * Соревнование, загруженное для редактирования (null — создание нового). Из него берутся
     * поля, которые мастер не редактирует: статус, время старта, статус результатов. Без этого
     * правка уже запущенного соревнования (например, новая группа) возвращала его в DRAFT
     * и сбрасывала секундомер.
     */
    val loadedCompetition: OrienteeringCompetition? = null,
    /**
     * Сохранённые значения полей по шагам (см. [withSavedForm]); с ними сравниваются текущие, чтобы
     * предупредить о потере правок при «назад».
     */
    val savedForm: Map<CreatorFormStep, List<Any?>> = emptyMap()
) : BaseState {

    /** Координаты старта выбраны (на карте или пришли с сервера); 0,0 — значение «не задано». */
    val hasCoordinates: Boolean
        get() = isCoordinatesSetByUser || coordinates.latitude != 0.0 || coordinates.longitude != 0.0

    
    fun toOrienteeringCompetition(userId: String?): OrienteeringCompetition {
        return OrienteeringCompetition(
            competitionId = competitionId ?: java.util.UUID.randomUUID().toString(),
            competition = Competition(
                title = title,
                startDate = startDate,
                endDate = endDate,
                kindOfSport = kindOfSport,
                description = description,
                address = address,
                mainOrganizerId = userId,
                // Невыбранная точка 0,0 — это Гвинейский залив, а не «нет координат»: шлём null, как веб.
                coordinates = coordinates.takeIf { hasCoordinates },
                status = loadedCompetition?.competition?.status ?: CompetitionStatus.DRAFT,
                registrationStart = registrationStart,
                registrationEnd = registrationEnd,
                maxParticipants = maxParticipants,
                feeAmount = if (isFeeEnabled) feeAmount else null,
                feeCurrency = feeCurrency,
                imageUrl = imageUrl,
                imageCropRect = imageCropRect,
                regulationUrl = regulationUrl,
                mapUrl = mapUrl,
                contactPhone = contactPhone,
                contactEmail = contactEmail,
                website = website,
                resultsStatus = loadedCompetition?.competition?.resultsStatus ?: ResultsStatus.NOT_PUBLISHED,
                resultsUrl = loadedCompetition?.competition?.resultsUrl,
                timeZoneId = timeZoneId,
                isTest = isTest,
                organizingClubId = organizingClubId,
                organizerName = organizerName.trim().ifEmpty { null }
            ),
            direction = competitionDirection,
            punchingSystem = punchingSystem,
            startTimeMode = startTimeMode,
            countdownTimer = countdownTimer,
            startTime = loadedCompetition?.startTime,
            startIntervalSeconds = startIntervalSeconds,
            controlTimeMinutes = controlTimeMinutes,
            timeOvertimePolicy = timeOvertimePolicy,
            scoreOvertimePolicy = scoreOvertimePolicy,
            byChoiceMode = byChoiceMode,
            teamScoring = teamScoring,
            isFinishRegistration = isFinishRegistration,
            discipline = discipline,
            runsAggregation = loadedCompetition?.runsAggregation ?: RunsAggregation.DEFAULT,
            mispunchPolicy = mispunchPolicy,
            mispunchPenaltySeconds = mispunchPenaltySeconds.takeIf { mispunchPolicy == MispunchPolicy.PENALTY },
            chipReuse = chipReuse
        )
    }
}

/** Завтра в 10:00 по часовому поясу устройства — значение даты старта в новой форме. */
private fun defaultStartDate(): Long =
    java.time.LocalDate.now().plusDays(1).atTime(10, 0)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Выбрана дисциплина «Лабиринт»: дистанции задаются по заходам, а не у группы. */
val OrienteeringCreatorState.isLabyrinth: Boolean
    get() = discipline == CompetitionDiscipline.LABYRINTH

/** Формат соревнования по умолчанию, выбранный в мастере. */
val OrienteeringCreatorState.defaultFormat: CourseFormat
    get() = CourseFormat(competitionDirection, byChoiceMode)

/** Эффективные форматы соревнования: формат по умолчанию (для групп без дистанции) и форматы дистанций. */
private val OrienteeringCreatorState.courseFormats: List<CourseFormat>
    get() = listOf(defaultFormat) + distances.filterNot { it.isDeleted }.map { it.effectiveFormat(defaultFormat) }

/** Есть ли дистанции (или формат по умолчанию), где места считаются по баллам. */
val OrienteeringCreatorState.hasScoreCourses: Boolean
    get() = courseFormats.any { it.ranksByScore }

/** Есть ли дистанции (или формат по умолчанию), где места считаются по времени. */
val OrienteeringCreatorState.hasTimeCourses: Boolean
    get() = courseFormats.any { !it.ranksByScore }

/** У какой-то дистанции формат отличается от формата соревнования — для аналитики и подписей. */
val OrienteeringCreatorState.isMixedFormat: Boolean
    get() = distances.filterNot { it.isDeleted }.isMixedFormat(defaultFormat)

/**
 * Группы, которым нужно своё КВ, а его нет: дистанция с баллами со штрафом очками при пустом КВ
 * соревнования (см. withoutRequiredControlTime). С ними мастер не завершается.
 */
val OrienteeringCreatorState.groupsWithoutControlTime: List<ParticipantGroup>
    get() = participantGroups.withoutRequiredControlTime(
        distances = distances.filterNot { it.isDeleted },
        competitionFormat = defaultFormat,
        scoreOvertimePolicy = scoreOvertimePolicy,
        competitionControlTimeMinutes = controlTimeMinutes
    )

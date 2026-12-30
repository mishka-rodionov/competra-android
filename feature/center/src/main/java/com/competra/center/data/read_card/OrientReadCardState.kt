package com.competra.center.data.read_card

import com.competra.analytics.AnalyticsEvent
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.ControlPoint
import com.competra.domain.models.orienteering.CompetitionRun
import com.competra.domain.models.orienteering.KnownParticipant
import com.competra.domain.models.orienteering.UnassignedChipRead
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.domain.models.orienteering.OvertimePolicy
import com.competra.domain.models.orienteering.SplitTime
import com.competra.domain.models.orienteering.StartTimeMode
import com.competra.ui.BaseState

data class OrientReadCardState(
    /** Название соревнования для шапки. */
    val competitionTitle: String = "",
    val participant: OrienteeringParticipant? = null,
    val participantResult: OrienteeringResult? = null,
    val rawSplits: List<SplitTime>? = null,
    val isCompetitionFinished: Boolean = false,
    /**
     * Формат (FORWARD/BY_CHOICE/MARKING) дистанции текущего участника — определяет алгоритм проверки
     * отметок и вид карточки. До считывания — формат соревнования по умолчанию; при считывании
     * берётся у дистанции группы участника (см. CourseFormat).
     */
    val competitionDirection: OrienteeringDirection = OrienteeringDirection.FORWARD,
    /** Итог формата «по выбору» дистанции текущего участника: по баллам (score-О) или по минимуму КП. */
    val byChoiceMode: ByChoiceMode = ByChoiceMode.DEFAULT,
    /**
     * Режим определения времени старта соревнования. При [StartTimeMode.BY_START_STATION]
     * реальное время старта участника берётся из отметки на стартовом КП его чипа
     * (см. [com.competra.center.presentation.read_card.OrientReadCardViewModel]), а не из
     * [OrienteeringParticipant.startTime], назначенного заранее.
     */
    val startTimeMode: StartTimeMode = StartTimeMode.STRICT,
    /** КВ соревнования в минутах — умолчание для групп без своего значения. */
    val competitionControlTimeMinutes: Int? = null,
    /** Политика КВ соревнования для дистанций, где места по времени. */
    val timeOvertimePolicy: OvertimePolicy = OvertimePolicy.IGNORE,
    /** Политика КВ соревнования для дистанций с баллами. */
    val scoreOvertimePolicy: OvertimePolicy = OvertimePolicy.SCORE_PENALTY,
    val editingSplitIndex: Int? = null,
    val groupRank: Int? = null,
    val groupTotalFinished: Int = 0,
    /** Порядковый список номеров КП дистанции участника (из настроек дистанции). */
    val expectedCpNumbers: List<Int> = emptyList(),
    /**
     * Те же КП, что и [expectedCpNumbers], но полными объектами — с координатами, если дистанция
     * импортирована из геопривязанной карты (IOF XML). Нужны для расчёта темпа на перегоне.
     */
    val expectedControlPoints: List<ControlPoint> = emptyList(),
    /**
     * Номер стартового КП дистанции (см. [com.competra.domain.models.orienteering.Distance.startControlPoint]),
     * если задан. В [expectedControlPoints] не входит — он не часть проверяемой организатором
     * последовательности отметок, только источник реального времени старта при
     * [StartTimeMode.BY_START_STATION]. Нужен экрану отдельно, чтобы не подсвечивать отметку
     * старт-станции как «лишнюю».
     */
    val startControlPoint: Int? = null,
    /**
     * Точка старта дистанции с координатами (см. [com.competra.domain.models.orienteering.startPoint]) —
     * начало первого перегона для расчёта темпа. `null`, если координаты старта неизвестны.
     */
    val startPoint: ControlPoint? = null,
    /** true — DSQ-результат показан организатору, ожидает явного сохранения. */
    val isPendingSave: Boolean = false,
    /**
     * Причина текущего статуса результата (например, почему участник дисквалифицирован),
     * из [com.competra.center.data.read_card.CheckResult.message]. Показывается организатору
     * на экране сканирования — без неё DSQ с нулевым временем выглядит необъяснимым сбоем.
     */
    val statusMessage: String? = null,
    /**
     * Подсказка о последнем скане, по которому результат не посчитан: чип не найден среди
     * участников, приложена мастер-карта, на чипе нет отметок. Сбрасывается следующим сканом.
     */
    val scanNotice: String? = null,
    /**
     * КП последнего считанного чипа, у отметок которых время позже момента чтения: часы этих
     * станций не синхронизированы, сплиты и результат по ним неверны. Сбрасывается следующим сканом.
     */
    val unsyncedStationCps: List<Int> = emptyList(),
    /**
     * Группы с участниками, но без дистанции. Чип участника такой группы не считается: проверять
     * отметки не с чем, и результат по пустому списку КП выглядел бы правдоподобно, но был бы ложным.
     */
    val groupsWithoutDistance: List<String> = emptyList(),
    /**
     * Режим «Регистрация на финише»: незнакомый чип попадает в очередь [unassignedReads] и открывает
     * карточку участника, а группа без дистанции считается по времени, без проверки КП.
     */
    val isFinishRegistration: Boolean = false,
    /** Код стартовой станции по умолчанию системы отметки — если у дистанции старт не задан. */
    val defaultStartStationCode: Int? = null,
    /** Код финишной станции по умолчанию системы отметки — если у дистанции финиш не задан. */
    val defaultFinishStationCode: Int? = null,
    /** Код финишной станции для текущего результата (дистанции или по умолчанию). */
    val finishControlPoint: Int? = null,
    /** Неразобранные считывания (только в режиме «Регистрация на финише»), свежие сверху. */
    val unassignedReads: List<UnassignedChipRead> = emptyList(),
    /** Показан список неразобранных считываний. */
    val isUnassignedListShown: Boolean = false,
    /** Считывание, которое сейчас привязывается к участнику (открыта карточка); null — закрыта. */
    val assigningRead: UnassignedChipRead? = null,
    /** Откуда открыта карточка — для аналитики. */
    val assignSource: AnalyticsEvent.FinishReadSource = AnalyticsEvent.FinishReadSource.ON_READ,
    /** Группы соревнования для карточки участника. */
    val assignGroups: List<ParticipantGroup> = emptyList(),
    /** Участники без результата — к ним можно привязать считывание. */
    val assignCandidates: List<OrienteeringParticipant> = emptyList(),
    /** Группа, только что созданная из карточки, — карточка выбирает её. */
    val createdGroupId: Long? = null,
    /** Люди из прошлых соревнований организатора — подсказки ФИО в карточке. */
    val participantHistory: List<KnownParticipant> = emptyList(),
    /** Группы, подходящие по отметкам считывания из открытой карточки (см. matchingGroupIdsByPunches). */
    val assignMatchingGroupIds: Set<Long> = emptySet(),
    /** Подходящие по отметкам группы (названия) по номеру чипа — для списка неразобранных. */
    val unassignedMatchingGroups: Map<Int, List<String>> = emptyMap(),
    /** Открыта карточка «Изменить участника» (ФИО, команда, группа) для участника на экране. */
    val isEditParticipantShown: Boolean = false,
    /** Открыт диалог «Отвязать чип». */
    val isUnlinkChipShown: Boolean = false,
    /**
     * Показано предупреждение о выходе с несохранённым результатом ([isPendingSave]): «Назад»
     * закрыл бы экран, и организатор мог бы решить, что чип уже сохранён.
     */
    val isLeaveConfirmShown: Boolean = false,

    // --- Лабиринт и переиспользование чипов (docs/specs/labyrinth.md, chip-reuse.md) ---

    /** Заходы соревнования по порядку; пусто — без заходов. */
    val runs: List<CompetitionRun> = emptyList(),
    /** Заход, в который считается результат участника на экране. */
    val activeRunId: String? = null,
    /** Заход выбран организатором вручную (иначе — по привязке чипа или первый без результата). */
    val selectedRunId: String? = null,
    /** Режим переиспользования чипов: участник ищется по активной привязке чипа. */
    val chipReuse: Boolean = false,
    /** На чипе были отметки предыдущего участника — они отброшены. */
    val isChipNotCleared: Boolean = false,
) : BaseState

/** Очередь неразобранных считываний: «Регистрация на финише» или переиспользование чипов. */
val OrientReadCardState.isUnassignedQueueEnabled: Boolean
    get() = isFinishRegistration || chipReuse

/** Заход на экране. */
val OrientReadCardState.activeRun: CompetitionRun?
    get() = runs.firstOrNull { it.id == activeRunId }

/**
 * Отметка финишной станции после старта в сплитах текущего результата — по ней результат можно
 * «Засчитать» вручную. `null` — отметки нет (тогда доступно «Засчитать по времени считывания»).
 */
val OrientReadCardState.finishPunch: SplitTime?
    get() {
        val code = finishControlPoint ?: return null
        val start = participantResult?.startTime?.takeIf { it > 0L } ?: return null
        return rawSplits?.firstOrNull { it.controlPoint == code && it.timestamp > start }
    }

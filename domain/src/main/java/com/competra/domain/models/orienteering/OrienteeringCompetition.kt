package com.competra.domain.models.orienteering

import com.competra.domain.models.Competition

/**
 * Представляет модель соревнований по спортивному ориентированию
 *
 * @property competitionId Глобально-уникальный клиентский UUID соревнования (единый id на всех платформах)
 * @property competition Базовая информация о соревновании
 * @property direction Направление (заданный порядок, по выбору и т.д.)
 * @property punchingSystem Система отметки
 * @property startTimeMode Режим определения времени старта.
 * Строгий - конкретное время,
 * пользовательское - время отсчета до старта,
 * старт по отметке - время старта участника определяется по его отметке на стартовой станции
 * @property countdownTimer Время отсчета перед стартом (в минутах), если [startTimeMode] равен [StartTimeMode.USER_SET]
 * @property startTime Фактическое время старта соревнования (timestamp)
 * @property controlTimeMinutes Контрольное время соревнования в минутах — умолчание для групп
 * без своего КВ (группа переопределяет его через ParticipantGroup.timeLimitMinutes)
 * @property timeOvertimePolicy Что делать с результатами, превысившими КВ, на дистанциях, где места
 * считаются по времени ([OvertimePolicy.IGNORE] / [OvertimePolicy.DISQUALIFY])
 * @property scoreOvertimePolicy То же для дистанций с баллами (score-О), по умолчанию — штраф очками
 * (см. [overtimePolicyFor])
 * @property direction Направление по умолчанию; дистанция может задать своё ([Distance.direction], см. [CourseFormat])
 * @property byChoiceMode Итог формата «по выбору» по умолчанию: по баллам или по минимуму КП (только для [OrienteeringDirection.BY_CHOICE])
 * @property teamScoring Настройки командного зачёта; `null` — зачёта нет
 * @property isFinishRegistration Режим «Регистрация на финише»: участники заводятся организатором при
 * считывании незнакомого чипа на финише; старт — только по стартовой станции
 * @property discipline Дисциплина: классика или спортивный лабиринт (docs/specs/labyrinth.md)
 * @property runsAggregation Как складывается итог по заходам (только сумма)
 * @property mispunchPolicy Ошибка в отметке — снятие или штраф ([mispunchPenaltySeconds] секунд за каждую)
 * @property chipReuse Переиспользование чипов: чип выдаётся на время забега (docs/specs/chip-reuse.md)
 * @property isDrawConducted Проведена ли жеребьёвка
 * @property drawSettings Режим и параметры проведённой жеребьёвки; `null` — не проводилась
 * или проведена до появления этого поля (тогда правила дозаявки выводятся из протокола)
 */
data class OrienteeringCompetition(
    val competitionId: String,
    val competition: Competition,
    val direction: OrienteeringDirection,
    val punchingSystem: PunchingSystem,
    val startTimeMode: StartTimeMode,
    val countdownTimer: Int? = null,
    val startTime: Long? = null,
    val startIntervalSeconds: Int? = null,
    val controlTimeMinutes: Int? = null,
    val timeOvertimePolicy: OvertimePolicy = OvertimePolicy.IGNORE,
    val scoreOvertimePolicy: OvertimePolicy = OvertimePolicy.SCORE_PENALTY,
    val byChoiceMode: ByChoiceMode = ByChoiceMode.DEFAULT,
    val teamScoring: TeamScoring? = null,
    val isFinishRegistration: Boolean = false,
    val discipline: CompetitionDiscipline = CompetitionDiscipline.DEFAULT,
    val runsAggregation: RunsAggregation = RunsAggregation.DEFAULT,
    val mispunchPolicy: MispunchPolicy = MispunchPolicy.DEFAULT,
    val mispunchPenaltySeconds: Int? = null,
    val chipReuse: Boolean = false,
    val isDrawConducted: Boolean = false,
    val drawSettings: DrawSettings? = null,
    val serverUpdatedAt: Long? = null
)

package com.competra.remote.request.orienteering

import com.google.gson.annotations.SerializedName
import com.competra.remote.request.competition.CompetitionRequest

/**
 * Запрос для создания/обновления соревнования по ориентированию на сервере.
 * 
 * @property competitionId Уникальный идентификатор
 * @property competition Базовая информация
 * @property direction Направление
 * @property punchingSystem Система отметки
 * @property startTimeMode Режим начала соревнования
 * @property countdownTimer Время отсчета перед стартом (в минутах)
 * @property startTime Фактическое время старта соревнования (timestamp, мс). null у ещё не
 * стартовавшего соревнования; сервер хранит его, чтобы секундомер старта переживал
 * переустановку приложения и перезапуск процесса.
 */
data class OrienteeringCompetitionRequest(
    @SerializedName("competitionId")
    val competitionId: String,

    @SerializedName("competition")
    val competition: CompetitionRequest,

    @SerializedName("direction")
    val direction: String,

    @SerializedName("punchingSystem")
    val punchingSystem: String,

    @SerializedName("startTimeMode")
    val startTimeMode: String,

    @SerializedName("countdownTimer")
    val countdownTimer: Int? = null,

    @SerializedName("startTime")
    val startTime: Long? = null,

    @SerializedName("startIntervalSeconds")
    val startIntervalSeconds: Int? = null,

    @SerializedName("controlTimeMinutes")
    val controlTimeMinutes: Int? = null,

    @SerializedName("overtimePolicy")
    val overtimePolicy: String? = null,
    /** Политика КВ для дистанций по времени (IGNORE / DISQUALIFY). */
    @SerializedName("timeOvertimePolicy")
    val timeOvertimePolicy: String? = null,
    /** Политика КВ для дистанций с баллами (IGNORE / DISQUALIFY / SCORE_PENALTY). */
    @SerializedName("scoreOvertimePolicy")
    val scoreOvertimePolicy: String? = null,

    /** Итог формата «по выбору»: SCORE / MIN_CONTROLS ([com.competra.domain.models.orienteering.ByChoiceMode]). */
    @SerializedName("byChoiceMode")
    val byChoiceMode: String? = null,

    /** Командный зачёт ([TeamScoringRequest]). */
    @SerializedName("teamScoring")
    val teamScoring: TeamScoringRequest? = null,

    /** Режим «Регистрация на финише»; null — сервер оставляет сохранённый. */
    @SerializedName("isFinishRegistration")
    val isFinishRegistration: Boolean? = null,

    /** Дисциплина CLASSIC / LABYRINTH; null — сервер оставляет сохранённую. */
    @SerializedName("discipline")
    val discipline: String? = null,

    /** Итог по заходам (SUM). */
    @SerializedName("runsAggregation")
    val runsAggregation: String? = null,

    /** Ошибка в отметке: DISQUALIFY / PENALTY. */
    @SerializedName("mispunchPolicy")
    val mispunchPolicy: String? = null,

    /** Штраф за ошибку, секунд (при PENALTY). */
    @SerializedName("mispunchPenaltySeconds")
    val mispunchPenaltySeconds: Int? = null,

    /** Переиспользование чипов. */
    @SerializedName("chipReuse")
    val chipReuse: Boolean? = null,

    /** Режим проведённой жеребьёвки; null — сервер оставляет сохранённый. */
    @SerializedName("drawMode")
    val drawMode: String? = null,

    @SerializedName("drawCorridors")
    val drawCorridors: Int? = null,

    @SerializedName("drawGap")
    val drawGap: Int? = null,

    @SerializedName("serverUpdatedAt")
    val serverUpdatedAt: Long? = null
)

package com.competra.domain.models.diary

/**
 * Приоритет старта в плане (спека `training-plan-stages-3-4.md`, раздел 5.3): A — главный старт сезона
 * (подводка, прогноз свежести), B — важный, C — тренировочный. Есть только у плановой типа [WorkoutType.RACE].
 */
enum class RacePriority {
    A, B, C;

    companion object {
        /** Приоритет по имени из API или Room; незнакомое — `null`. */
        fun fromName(name: String?): RacePriority? = name?.let { value -> entries.firstOrNull { it.name == value } }
    }
}

/**
 * Откуда тренировка в дневнике: записана телефоном, введена вручную, импортирована из файла, создана сервером из
 * результатов соревнования ([COMPETITION] ставит только сервер), получена с часов через Health Connect
 * ([HEALTH_CONNECT], спека `watch-sync.md`, этап И1) или из облака Polar ([POLAR], этап И2, ставит сервер).
 */
enum class WorkoutSource {
    APP, MANUAL, FILE, COMPETITION, HEALTH_CONNECT, POLAR;

    /** Тренировка пришла с часов — через Health Connect или облако производителя. */
    val isDevice: Boolean get() = this == HEALTH_CONNECT || this == POLAR

    companion object {
        /** Источник по имени из API или Room; незнакомое — `null`. */
        fun fromName(name: String?): WorkoutSource? = name?.let { value -> entries.firstOrNull { it.name == value } }
    }
}

/**
 * Результат пользователя на соревновании Competra (`GET diary/race-results`) — для карточки плановой «Старт» до
 * синка тренировки-старта.
 *
 * @property competitionId Соревнование.
 * @property competitionTitle Название соревнования.
 * @property date День старта `YYYY-MM-DD` в поясе соревнования.
 * @property participantId Участник пользователя.
 * @property groupName Группа.
 * @property status FINISHED / OVERTIME / DNF / DSQ / DNS; `null` — результата нет.
 * @property rank Место; `null` — нет места.
 * @property rankedCount Сколько участников группы получили место.
 * @property timeSeconds Время с учётом штрафа, с.
 * @property gapSeconds Отставание от победителя, с.
 * @property resultLine Готовая строка «3 место из 27 · 42:15 · +3:40 · М21».
 * @property resultUrl Страница результатов.
 */
data class RaceResult(
    val competitionId: String,
    val competitionTitle: String,
    val date: String,
    val participantId: String,
    val groupName: String,
    val status: String?,
    val rank: Int?,
    val rankedCount: Int,
    val timeSeconds: Long?,
    val gapSeconds: Long?,
    val resultLine: String,
    val resultUrl: String
)

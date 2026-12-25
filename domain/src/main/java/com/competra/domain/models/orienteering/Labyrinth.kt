package com.competra.domain.models.orienteering

/**
 * Дисциплина соревнования (docs/specs/labyrinth.md). Решает только интерфейс и пресеты: наличие
 * заходов определяется списком [CompetitionRun], а не дисциплиной.
 */
enum class CompetitionDiscipline {
    /** Классическое ориентирование — как до появления заходов. */
    CLASSIC,

    /** Спортивный лабиринт: заходы, переиспользование чипов, старт по станции, штраф за ошибку. */
    LABYRINTH;

    companion object {
        val DEFAULT = CLASSIC

        /** Значение из API/БД; неизвестное — [DEFAULT]. */
        fun fromString(raw: String?): CompetitionDiscipline = entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

/** Как из результатов зачётных заходов складывается итог. Первая версия — только сумма. */
enum class RunsAggregation {
    /** Итог — сумма (время + штраф) по зачётным заходам. */
    SUM;

    companion object {
        val DEFAULT = SUM

        fun fromString(raw: String?): RunsAggregation = entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

/** Что делать с ошибкой в отметке — КП дистанции, не взятым в правильном порядке. */
enum class MispunchPolicy {
    /** Пропуск или неверный порядок КП → снятие (DSQ), как в классике. */
    DISQUALIFY,

    /** Каждая ошибка — штраф секундами, статус остаётся FINISHED. */
    PENALTY;

    companion object {
        val DEFAULT = DISQUALIFY

        fun fromString(raw: String?): MispunchPolicy = entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

/** Штраф за ошибку в пресете «Лабиринт», секунд. */
const val LABYRINTH_DEFAULT_PENALTY_SECONDS = 30

/**
 * Заход соревнования (docs/specs/labyrinth.md). Общая сущность: та же модель позже подойдёт для
 * многодневок и квалификации с финалом.
 *
 * @property id Клиентский UUID — одинаковый локально и на сервере.
 * @property orderIndex Порядок: 1, 2, 3…
 * @property title «Заход 1», «Память», «Финал».
 * @property counted Идёт ли в итог (разминочный или показательный — false).
 */
data class CompetitionRun(
    val id: String,
    val competitionId: String,
    val orderIndex: Int,
    val title: String,
    val counted: Boolean = true
)

/**
 * Клетка сетки «группа × заход → дистанция». Отсутствующая пара — группа в заходе не бежит.
 * Локально id группы и дистанции — локальные (перевод в серверные — при синхронизации).
 */
data class RunGroupDistance(
    val runId: String,
    val groupId: Long,
    val distanceId: Long
)

/**
 * Заходы соревнования вместе с сеткой. Пустой [runs] — соревнование без заходов, всё как раньше.
 */
data class CompetitionRuns(
    val runs: List<CompetitionRun> = emptyList(),
    val grid: List<RunGroupDistance> = emptyList()
) {
    /** Есть заходы — результат на заход, итог вычисляется. */
    val hasRuns: Boolean get() = runs.isNotEmpty()

    /** Заходы по порядку. */
    val ordered: List<CompetitionRun> get() = runs.sortedBy { it.orderIndex }

    /** Дистанция группы в заходе; null — группа в этом заходе не бежит. */
    fun distanceIdFor(runId: String, groupId: Long): Long? =
        grid.firstOrNull { it.runId == runId && it.groupId == groupId }?.distanceId

    /** Заходы, в которых бежит группа, по порядку. */
    fun runsOfGroup(groupId: Long): List<CompetitionRun> {
        val ids = grid.filter { it.groupId == groupId }.map { it.runId }.toSet()
        return ordered.filter { it.id in ids }
    }

    /** Зачётные заходы группы — по ним считается итог. */
    fun countedRunIdsOfGroup(groupId: Long): List<String> = runsOfGroup(groupId).filter { it.counted }.map { it.id }

    fun run(id: String?): CompetitionRun? = runs.firstOrNull { it.id == id }

    /**
     * Заход для считывания чипа участника, когда он не выбран и не пришёл с привязкой чипа:
     * первый по порядку заход, где у группы есть дистанция, а у участника нет результата.
     * Все пройдены — последний заход группы (дальше сработает диалог «Заменить результат?»).
     *
     * @param runIdsWithResult заходы, в которых у участника уже есть результат.
     */
    fun nextRunFor(groupId: Long, runIdsWithResult: Set<String>): CompetitionRun? {
        val groupRuns = runsOfGroup(groupId)
        return groupRuns.firstOrNull { it.id !in runIdsWithResult } ?: groupRuns.lastOrNull()
    }
}

/** Заголовки заходов по умолчанию: «Заход 1»… */
fun defaultRunTitle(orderIndex: Int): String = "Заход $orderIndex"

/** Сколько заходов создаётся у нового лабиринта по умолчанию. */
const val LABYRINTH_DEFAULT_RUNS = 2

/**
 * Заходы нового лабиринта: [runsCount] зачётных заходов «Заход 1»… и быстрое заполнение сетки
 * «одна дистанция захода на все группы» — заход k получает k-ю дистанцию по порядку (по кругу).
 * Без дистанций сетка пустая: организатор заполнит её на шаге «Заходы».
 *
 * @param newId генератор id захода (UUID на клиенте); параметр — для тестов.
 */
fun defaultLabyrinthRuns(
    competitionId: String,
    groupIds: List<Long>,
    distanceIds: List<Long>,
    runsCount: Int = LABYRINTH_DEFAULT_RUNS,
    newId: () -> String = { java.util.UUID.randomUUID().toString() }
): CompetitionRuns {
    val runs = (1..runsCount).map { i ->
        CompetitionRun(id = newId(), competitionId = competitionId, orderIndex = i, title = defaultRunTitle(i))
    }
    val grid = if (distanceIds.isEmpty()) emptyList() else runs.flatMapIndexed { index, run ->
        val distanceId = distanceIds[index % distanceIds.size]
        groupIds.map { RunGroupDistance(runId = run.id, groupId = it, distanceId = distanceId) }
    }
    return CompetitionRuns(runs, grid)
}

/** Быстрое заполнение: в заходе [runId] всем [groupIds] назначается [distanceId] (null — убрать всех из захода). */
fun CompetitionRuns.withRunDistanceForAll(runId: String, groupIds: List<Long>, distanceId: Long?): CompetitionRuns {
    val rest = grid.filterNot { it.runId == runId }
    val cells = if (distanceId == null) emptyList() else groupIds.map { RunGroupDistance(runId, it, distanceId) }
    return copy(grid = rest + cells)
}

/** Клетка сетки: группа [groupId] в заходе [runId] бежит [distanceId] (null — не бежит). */
fun CompetitionRuns.withCell(runId: String, groupId: Long, distanceId: Long?): CompetitionRuns {
    val rest = grid.filterNot { it.runId == runId && it.groupId == groupId }
    return copy(grid = if (distanceId == null) rest else rest + RunGroupDistance(runId, groupId, distanceId))
}

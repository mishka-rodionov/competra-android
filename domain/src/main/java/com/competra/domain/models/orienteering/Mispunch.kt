package com.competra.domain.models.orienteering

/**
 * Проверка отметок заданного направления со штрафом за ошибки ([MispunchPolicy.PENALTY],
 * docs/specs/labyrinth.md, «Результат захода»).
 *
 * Ошибка — КП дистанции, не взятый в правильном порядке: последовательный проход ищет каждый КП
 * после предыдущего взятого; не нашёлся — ошибка, поиск следующего продолжается с того же места.
 * Лишние отметки чужих КП и повторные отметки своего ошибками не считаются (решение 04.12.2026).
 * Финишный пункт ([finishNumber]) обязателен: без него время не посчитать.
 *
 * @param expectedNumbers номера КП дистанции по порядку, финиш — последним.
 * @param actual отметки после старта.
 * @return взятые по порядку отметки и номера КП с ошибкой; [MispunchCheck.hasFinish] = false — нет финиша.
 */
fun forwardMispunches(expectedNumbers: List<Int>, actual: List<SplitTime>, finishNumber: Int?): MispunchCheck {
    var searchIndex = 0
    val valid = mutableListOf<SplitTime>()
    val missed = mutableListOf<Int>()
    var hasFinish = finishNumber == null
    expectedNumbers.forEach { cp ->
        val found = (searchIndex until actual.size).firstOrNull { actual[it].controlPoint == cp }
        if (found != null) {
            valid += actual[found]
            searchIndex = found + 1
            if (cp == finishNumber) hasFinish = true
        } else if (cp != finishNumber) {
            missed += cp
        }
    }
    return MispunchCheck(validSplits = valid, missedControlPoints = missed, hasFinish = hasFinish)
}

/**
 * Итог [forwardMispunches].
 *
 * @property missedControlPoints КП, не взятые в правильном порядке — по одной ошибке на каждый.
 */
data class MispunchCheck(
    val validSplits: List<SplitTime>,
    val missedControlPoints: List<Int>,
    val hasFinish: Boolean
) {
    val mispunches: Int get() = missedControlPoints.size
}

/** Штраф в секундах: [mispunches] × [penaltySeconds] (null или ≤ 0 — без штрафа). */
fun mispunchPenaltySeconds(mispunches: Int, penaltySeconds: Int?): Long =
    mispunches.toLong() * (penaltySeconds?.takeIf { it > 0 } ?: 0)

/** Текст для экрана считывания: «Ошибок: 2, штраф +1:00». */
fun mispunchSummary(mispunches: Int, penaltySeconds: Long): String {
    val minutes = penaltySeconds / 60
    val seconds = penaltySeconds % 60
    return "Ошибок: $mispunches, штраф +%d:%02d".format(minutes, seconds)
}

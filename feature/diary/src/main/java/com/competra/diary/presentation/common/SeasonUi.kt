package com.competra.diary.presentation.common

import androidx.compose.ui.graphics.Color
import com.competra.domain.diary.season.BlockProgress
import com.competra.domain.models.diary.TrainingPhase

/*
 * Подписи сезона и блоков (этап 3а). Те же тексты в вебе — `src/features/diary/seasonFormat.ts`.
 */

/** Название фазы. */
fun TrainingPhase.label(): String = when (this) {
    TrainingPhase.BASE -> "Базовый"
    TrainingPhase.BUILD -> "Развивающий"
    TrainingPhase.PEAK -> "Подводящий"
    TrainingPhase.RACE -> "Соревновательный"
    TrainingPhase.RECOVERY -> "Восстановительный"
    TrainingPhase.TRANSITION -> "Переходный"
}

/** Цвет фазы в полосе годового графика. */
fun TrainingPhase.color(): Color = when (this) {
    TrainingPhase.BASE -> Color(0xFF2F9E44)
    TrainingPhase.BUILD -> Color(0xFFF08C00)
    TrainingPhase.PEAK -> Color(0xFFE03131)
    TrainingPhase.RACE -> Color(0xFF9C36B5)
    TrainingPhase.RECOVERY -> Color(0xFF1C7ED6)
    TrainingPhase.TRANSITION -> Color(0xFF868E96)
}

/** Заготовки распределения по зонам Z1..Z5 для редактора блока. */
enum class ZoneSharePreset(val label: String, val shares: List<Int>?) {
    NONE("Не задано", null),
    POLARIZED("80/20", listOf(45, 35, 5, 10, 5)),
    PYRAMID("Пирамида", listOf(55, 30, 10, 4, 1)),
    CUSTOM("Своё", null);

    companion object {
        /** Заготовка по сохранённым долям: совпала — она, иначе «Своё»; нет долей — «Не задано». */
        fun of(shares: List<Int>?): ZoneSharePreset = when (shares) {
            null -> NONE
            POLARIZED.shares -> POLARIZED
            PYRAMID.shares -> PYRAMID
            else -> CUSTOM
        }
    }
}

/** «Развивающий, 3 из 4 недель: 18 ч 40 мин из 20 ч (93 %)»; без цели — «…: 18 ч 40 мин». */
fun BlockProgress.summaryText(phase: TrainingPhase): String {
    val weeks = "${phase.label()}, $weeksPassed из $weeksCount ${weeksWord(weeksCount)}"
    val done = formatTotalDuration(doneSeconds)
    val target = targetSeconds?.takeIf { it > 0 } ?: return "$weeks: $done"
    return "$weeks: $done из ${formatTotalDuration(target)}${percent?.let { " ($it %)" }.orEmpty()}"
}

private fun weeksWord(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11 -> "недели"
    else -> "недель"
}

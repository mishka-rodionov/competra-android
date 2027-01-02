package com.competra.designsystem.components

import androidx.compose.runtime.Immutable

/** Как засчитана отметка — от этого зависит подсветка строки. */
enum class DSSplitMark {
    /** Засчитана. */
    NORMAL,

    /** Отметка на стартовой станции. */
    START,

    /** Сделана до старта, в результат не входит. */
    PRE_START,

    /** КП взят не в том порядке. */
    OUT_OF_ORDER,

    /** Лишняя или повторная, не учитывается. */
    EXTRA,

    /** КП дистанции, которого нет на чипе. */
    MISSED
}

/**
 * Строка таблицы сплитов. Время и темп уже отформатированы.
 *
 * @property controlPoint Номер КП.
 * @property leg Время перегона; у пропущенного КП не показывается.
 * @property total Время от старта; у пропущенного КП не показывается.
 * @property punchOrder Какой по счёту отметка сделана на самом деле.
 * @property courseOrder Место КП по дистанции или очки — см. [DSSplitsTable].
 * @property pace Темп на перегоне без единицы: «5:12».
 */
@Immutable
data class DSSplitRow(
    val controlPoint: String,
    val leg: String = "",
    val total: String = "",
    val punchOrder: String = "",
    val courseOrder: String = "",
    val pace: String? = null,
    val mark: DSSplitMark = DSSplitMark.NORMAL
)

/** Что стоит в колонке [DSSplitRow.courseOrder] полной таблицы. */
enum class DSSplitsCourseColumn {
    /** Место КП по дистанции. */
    ORDER,

    /** Очки за КП. */
    SCORE,

    /** Колонка без заголовка: метка обязательного КП. */
    MARK
}

package com.competra.center.presentation.read_card

/**
 * Что писать в колонке «место по дистанции».
 *
 * @property start Подпись отметки на стартовой станции.
 * @property preStart Подпись отметки, сделанной до старта.
 * @property byChoiceMarker Для формата «по выбору» — очки КП или метка обязательного; null — обычная дистанция.
 */
internal class SplitCourseLabels(
    val start: String,
    val preStart: String,
    val byChoiceMarker: ((cpNumber: Int) -> String)? = null
)

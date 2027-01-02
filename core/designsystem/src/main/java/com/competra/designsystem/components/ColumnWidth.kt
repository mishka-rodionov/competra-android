package com.competra.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp

/**
 * Ширина колонки таблицы, в которую любой из [texts] помещается одной строкой, — с учётом системного размера
 * шрифта. Числа должны быть набраны цифрами одинаковой ширины (`tabularNumbers()`): тогда из сотен значений
 * измерить нужно лишь несколько разных по форме.
 *
 * @param texts Все значения колонки вместе с заголовком, если он набран тем же стилем.
 * @param style Стиль, которым набраны значения.
 */
@Composable
fun rememberColumnWidth(texts: Collection<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val shapes = remember(texts) { texts.numberShapes() }
    return remember(shapes, style, density, measurer) {
        val widest = shapes.maxOfOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } ?: 0
        with(density) { widest.toDp() }
    }
}

/** Значения, различимые по ширине: «12:34» и «56:07» занимают одинаковое место, «1:02:03» — больше. */
internal fun Collection<String>.numberShapes(): Set<String> = mapTo(mutableSetOf()) { text ->
    text.map { if (it.isDigit()) '0' else it }.joinToString(separator = "")
}

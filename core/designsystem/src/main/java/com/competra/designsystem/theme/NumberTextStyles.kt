package com.competra.designsystem.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Возможность шрифта OpenType: цифры одинаковой ширины. */
private const val TABULAR_FIGURES = "tnum"

/**
 * Тот же стиль с цифрами одинаковой ширины. Для времени, секундомера, сплитов, мест и очков: столбик чисел стоит
 * ровно, а бегущее время не дёргается.
 */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = TABULAR_FIGURES)

/**
 * Крупное акцентное число: отсчёт до старта, секундомер, пульс. Жирное, цифры одинаковой ширины, без разрядки.
 * Размер — от исходного стиля или [fontSize].
 */
fun TextStyle.accentNumber(fontSize: TextUnit = this.fontSize): TextStyle = tabularNumbers().copy(
    fontSize = fontSize,
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.sp
)

package com.competra.designsystem.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Модификатор для каждого `ModalBottomSheet`: шторка не заходит под статус-бар.
 *
 * Без него высота шторки зависит от её положения: Material 3 добавляет отступ сверху, когда она
 * заезжает под статус-бар. Если содержимое почти во весь экран, после рывка вверх отступ меняет высоту,
 * высота — точку покоя, и шторка качается вверх-вниз без остановки.
 */
@Composable
fun Modifier.belowStatusBar(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))

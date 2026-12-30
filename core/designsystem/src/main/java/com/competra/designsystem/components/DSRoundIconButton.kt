package com.competra.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens

/**
 * Иконка-кнопка на круглой подложке для карточек и списков. Кружок может быть небольшим, но место под нажатие
 * всегда 48 dp: не задавайте кнопке `Modifier.size` — он сожмёт и область нажатия.
 *
 * @param icon Иконка действия.
 * @param contentDescription Что делает кнопка — для экранного диктора, из `core/resources`.
 * @param onClick Нажатие.
 * @param containerColor Цвет кружка.
 * @param contentColor Цвет иконки.
 * @param containerSize Диаметр видимого кружка, не больше 40 dp. Иконка — вполовину меньше, но не мельче 16 dp.
 */
@Suppress("LongParameterList") // Цвета и размер по умолчанию подходят большинству мест.
@Composable
fun DSRoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    containerSize: Dp = Dimens.SIZE_DOUBLE_QUARTER.dp
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(containerSize)
                .background(containerColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size((containerSize / 2).coerceAtLeast(Dimens.SIZE_BASE.dp))
            )
        }
    }
}

package com.competra.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.DSPreviewColumn
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens

/**
 * Чип статуса или метка. Не нажимается. Смысл всегда в тексте, цвет его только подкрепляет.
 *
 * @param text Подпись.
 * @param color Цвет статуса; у [DSStatusChipStyle.SOLID] и [DSStatusChipStyle.LABEL] — цвет фона.
 * @param contentColor Цвет текста. По умолчанию — парный к [color] из темы; если [color] не роль темы, задайте явно.
 */
@Composable
fun DSStatusChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    style: DSStatusChipStyle = DSStatusChipStyle.TONAL,
    contentColor: Color = if (style == DSStatusChipStyle.TONAL) color else contentColorFor(color)
) {
    val isTonal = style == DSStatusChipStyle.TONAL
    val padding = if (style == DSStatusChipStyle.SOLID) {
        PaddingValues(horizontal = Dimens.SIZE_TEN.dp, vertical = Dimens.SIZE_SIX.dp)
    } else {
        PaddingValues(horizontal = Dimens.SIZE_HALF.dp, vertical = Dimens.SIZE_QUARTER.dp)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(if (isTonal) color.copy(alpha = TONAL_ALPHA) else color, MaterialTheme.shapes.large)
            .padding(padding)
    ) {
        if (isTonal) {
            Box(modifier = Modifier.size(Dimens.SIZE_HALF.dp).background(color, CircleShape))
            Spacer(modifier = Modifier.width(Dimens.SIZE_QUARTER.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (style == DSStatusChipStyle.SOLID) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor
        )
    }
}

private const val TONAL_ALPHA = 0.14f

@DSPreviews
@Composable
private fun DSStatusChipPreview() {
    DSPreviewColumn {
        val scheme = MaterialTheme.colorScheme
        DSStatusChip("Регистрация открыта", scheme.primary, style = DSStatusChipStyle.SOLID)
        DSStatusChip("Регистрация закрыта", scheme.tertiary)
        DSStatusChip("Спортивное ориентирование", scheme.primaryContainer, style = DSStatusChipStyle.LABEL)
        DSStatusChip("нужно КВ", scheme.errorContainer, style = DSStatusChipStyle.LABEL)
    }
}

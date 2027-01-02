package com.competra.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.DSPreviewColumn
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.designsystem.theme.tabularNumbers

/**
 * Стартовый номер, место или короткий статус («DSQ») в кружке. Длинный номер и крупный шрифт растягивают кружок
 * в капсулу: номер никогда не обрезается — «101» не должно читаться как «10».
 *
 * @param text Номер; прочерк, если его нет.
 * @param minSize Диаметр кружка для короткого номера.
 */
@Suppress("LongParameterList") // Обязателен только текст.
@Composable
fun DSNumberBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    minSize: Dp = Dimens.SIZE_DOUBLE_QUARTER.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium
) {
    Box(
        modifier = modifier
            .sizeIn(minWidth = minSize, minHeight = minSize)
            .background(containerColor, CircleShape)
            .padding(Dimens.SIZE_QUARTER.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = textStyle.tabularNumbers(),
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@DSPreviews
@Composable
private fun DSNumberBadgePreview() {
    DSPreviewColumn {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
            listOf("—", "7", "101", "1024", "DSQ").forEach { DSNumberBadge(text = it) }
        }
    }
}

package com.competra.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.DSPreviewColumn
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens

/**
 * Карточка во всю ширину со скруглением 16 dp.
 *
 * @param style Вид.
 * @param onClick Нажатие на всю карточку; null — карточка не нажимается.
 * @param contentPadding Внутренние отступы; `PaddingValues()` — для строк, которые доходят до краёв.
 * @param elevation Тень, если она отличается от принятой для [style].
 */
@Suppress("LongParameterList") // Обязательно только содержимое.
@Composable
fun DSCard(
    modifier: Modifier = Modifier,
    style: DSCardStyle = DSCardStyle.DEFAULT,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(Dimens.SIZE_BASE.dp),
    elevation: Dp = style.elevation,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val colors = when (style) {
        DSCardStyle.ACCENT -> CardDefaults.cardColors(
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer
        )
        else -> CardDefaults.cardColors(containerColor = scheme.surface, contentColor = scheme.onSurface)
    }
    val border = BorderStroke(Dimens.STROKE_THIN.dp, scheme.outlineVariant)
        .takeIf { style == DSCardStyle.OUTLINED }
    val shape = MaterialTheme.shapes.large
    val cardElevation = CardDefaults.cardElevation(defaultElevation = elevation)
    val body: @Composable ColumnScope.() -> Unit = {
        Column(modifier = Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
    if (onClick == null) {
        Card(modifier.fillMaxWidth(), shape, colors, cardElevation, border, body)
    } else {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = colors,
            elevation = cardElevation,
            border = border,
            content = body
        )
    }
}

@DSPreviews
@Composable
private fun DSCardPreview() {
    DSPreviewColumn {
        DSCard { Text("Обычная карточка") }
        DSCard(style = DSCardStyle.OUTLINED) { Text("Контурная карточка") }
        DSCard(style = DSCardStyle.ACCENT) { Text("Акцентная карточка") }
    }
}

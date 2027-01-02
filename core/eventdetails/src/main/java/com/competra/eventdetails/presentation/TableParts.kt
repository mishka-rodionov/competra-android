package com.competra.eventdetails.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.rememberColumnWidth
import com.competra.designsystem.theme.Dimens
import com.competra.designsystem.theme.tabularNumbers

/** Строка таблицы с одинаковым промежутком между колонками. */
@Composable
internal fun TableRow(
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TABLE_COLUMN_GAP),
        verticalAlignment = verticalAlignment,
        content = content
    )
}

/** Заголовок колонки. */
@Composable
internal fun HeaderCell(textRes: Int, modifier: Modifier = Modifier, textAlign: TextAlign = TextAlign.Start) {
    Text(
        text = stringResource(textRes),
        style = headerStyle(),
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

/** Число одной строкой: колонка под него уже рассчитана, перенос по цифрам исказил бы значение. */
@Suppress("LongParameterList") // Те же необязательные параметры, что у Text.
@Composable
internal fun NumberCell(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null
) {
    Text(
        text = text,
        style = style,
        color = color,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

/** Ширина колонки с заголовком [title] и значениями [values]. */
@Composable
internal fun tableColumnWidth(title: Int, values: List<String>, style: TextStyle): Dp =
    maxOf(rememberColumnWidth(listOf(stringResource(title)), headerStyle()), rememberColumnWidth(values, style))

/** Меньше этой ширины фамилии рвутся по буквам — соседние колонки пора убрать под них. */
@Composable
internal fun minNameWidth(style: TextStyle): Dp = rememberColumnWidth(listOf(LONG_NAME_SAMPLE), style)

/** Стиль заголовков таблиц. */
@Composable
internal fun headerStyle(): TextStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)

/** Стиль второстепенных чисел в таблицах. */
@Composable
internal fun detailStyle(): TextStyle = MaterialTheme.typography.bodySmall.tabularNumbers()

/** Промежуток между колонками. */
internal val TABLE_COLUMN_GAP = Dimens.SIZE_HALF.dp
private const val LONG_NAME_SAMPLE = "Константинова"

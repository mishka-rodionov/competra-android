package com.competra.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.DSPreviewColumn
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.resources.R

/**
 * Строка перехода внутрь раздела: иконка, название, пояснение и шеврон.
 *
 * Несколько пунктов подряд — строки внутри одной [DSCard] без внутренних отступов, между ними [DSRowDivider].
 * Одиночный переход — [DSNavigationCard].
 *
 * @param text Название раздела.
 * @param onClick Переход.
 * @param icon Иконка раздела; null — без неё.
 * @param subtitle Пояснение или состояние раздела.
 * @param isHighlighted Раздел требует внимания: пояснение выделено.
 */
@Suppress("LongParameterList") // Обязательны только название и переход.
@Composable
fun DSNavigationRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    isHighlighted: Boolean = false
) {
    NavigationRowContent(
        text = text,
        icon = icon,
        subtitle = subtitle,
        isHighlighted = isHighlighted,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick)
    )
}

/** Одиночная [DSNavigationRow] отдельной карточкой. */
@Suppress("LongParameterList") // Те же параметры, что у строки, и вид карточки.
@Composable
fun DSNavigationCard(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    isHighlighted: Boolean = false,
    style: DSCardStyle = DSCardStyle.DEFAULT
) {
    DSCard(modifier = modifier, style = style, onClick = onClick, contentPadding = PaddingValues()) {
        NavigationRowContent(text = text, icon = icon, subtitle = subtitle, isHighlighted = isHighlighted)
    }
}

/** Разделитель между строками внутри карточки. */
@Composable
fun DSRowDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = Dimens.SIZE_BASE.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun NavigationRowContent(
    text: String,
    icon: ImageVector?,
    subtitle: String?,
    isHighlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(Dimens.SIZE_BASE.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(Dimens.SIZE_BASE_HALF.dp)
            )
            Spacer(modifier = Modifier.width(Dimens.SIZE_BASE.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = text, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isHighlighted) scheme.primary else scheme.onSurfaceVariant,
                    fontWeight = if (isHighlighted) FontWeight.Medium else null
                )
            }
        }
        Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
        Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_chevron_forward_24px),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(Dimens.SIZE_BASER.dp)
        )
    }
}

private val ROW_MIN_HEIGHT = 56.dp

@DSPreviews
@Composable
private fun DSNavigationRowPreview() {
    DSPreviewColumn {
        DSCard(contentPadding = PaddingValues()) {
            DSNavigationRow(
                text = "Предстоящие старты",
                onClick = {},
                icon = ImageVector.vectorResource(R.drawable.ic_date_range_24px)
            )
            DSRowDivider()
            DSNavigationRow(
                text = "Результаты в протоколах",
                onClick = {},
                icon = ImageVector.vectorResource(R.drawable.ic_trophy_24px),
                subtitle = "Найдены похожие на ваши: 2",
                isHighlighted = true
            )
        }
        DSNavigationCard(
            text = "Станции и чипы",
            onClick = {},
            icon = ImageVector.vectorResource(R.drawable.ic_build_24px),
            subtitle = "Проверка, очистка и запись чипов, настройка станций",
            style = DSCardStyle.OUTLINED
        )
    }
}

package com.competra.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.DSPreviewColumn
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.resources.R

/**
 * Пустое состояние экрана или списка: чего здесь нет и что сделать, чтобы появилось.
 *
 * @param title Чего нет — коротко.
 * @param icon Иконка по таблице смыслов из DESIGN.md.
 * @param subtitle Пояснение.
 * @param action Кнопка следующего шага, обычно [DSButton].
 */
@Composable
fun DSEmptyState(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    ScreenState(title, icon, MaterialTheme.colorScheme.onSurfaceVariant, modifier, subtitle, action)
}

/**
 * Данные не загрузились, показать нечего. Если список уже на экране, вместо этого — [DSErrorRow].
 *
 * @param title Что не получилось.
 * @param onRetry Повторить загрузку.
 * @param subtitle Что проверить.
 */
@Composable
fun DSErrorState(
    title: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    ScreenState(
        title = title,
        icon = ImageVector.vectorResource(R.drawable.ic_info_24px),
        iconTint = MaterialTheme.colorScheme.error,
        modifier = modifier,
        subtitle = subtitle
    ) {
        DSButton(text = stringResource(R.string.action_retry), size = DSButtonSize.COMPACT, onClick = onRetry)
    }
}

/** Ошибка строкой внутри списка: не загрузилась следующая страница. */
@Composable
fun DSErrorRow(text: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SIZE_BASE.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false)
        )
        DSButton(
            text = stringResource(R.string.action_retry),
            style = DSButtonStyle.TEXT,
            size = DSButtonSize.COMPACT,
            onClick = onRetry
        )
    }
}

@Suppress("LongParameterList") // Общая вёрстка пустого состояния и ошибки, наружу не видна.
@Composable
private fun ScreenState(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier,
    subtitle: String?,
    action: (@Composable () -> Unit)?
) {
    Column(
        modifier = modifier.padding(Dimens.SIZE_DOUBLE.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(STATE_ICON_SIZE),
            tint = iconTint
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        if (action != null) {
            Spacer(modifier = Modifier.height(Dimens.SIZE_BASE_HALF.dp))
            action()
        }
    }
}

private val STATE_ICON_SIZE = 64.dp

@DSPreviews
@Composable
private fun DSScreenStatePreview() {
    DSPreviewColumn {
        DSEmptyState(
            title = "Ничего не найдено",
            icon = ImageVector.vectorResource(R.drawable.ic_info_24px),
            subtitle = "По выбранным фильтрам соревнований нет",
            action = {
                DSButton("Сбросить фильтры", style = DSButtonStyle.SECONDARY, size = DSButtonSize.COMPACT)
            }
        )
        DSErrorState(
            title = "Не удалось загрузить соревнования",
            subtitle = "Проверьте подключение к интернету и попробуйте снова",
            onRetry = {}
        )
        DSErrorRow(text = "Не удалось загрузить соревнования", onRetry = {})
    }
}

package com.competra.designsystem.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.DSPreviewColumn
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.resources.R

/** Назначение кнопки: чем важнее действие, тем заметнее вид. */
enum class DSButtonStyle {
    /** Главное действие экрана, одно на экран. */
    PRIMARY,

    /** Второстепенное действие рядом с главным, «Отмена». */
    SECONDARY,

    /** Подтверждение необратимого действия: «Удалить», «Завершить». */
    DANGER,

    /** Вход в необратимое действие, которое ещё спросит подтверждение: «Выйти», «Удалить аккаунт». */
    DANGER_OUTLINED,

    /** Действие внутри строки или карточки, которое не должно спорить с остальными. */
    TEXT
}

/** Размер кнопки. Высота — наименьшая: при крупном шрифте кнопка растёт, а не обрезает текст. */
enum class DSButtonSize(internal val minHeight: Dp, internal val contentPadding: PaddingValues) {
    /** Отдельная кнопка экрана, обычно во всю ширину. */
    REGULAR(56.dp, PaddingValues(horizontal = Dimens.SIZE_BASE.dp, vertical = Dimens.SIZE_HALF.dp)),

    /** Кнопка внутри карточки, строки или пустого состояния. */
    COMPACT(48.dp, PaddingValues(horizontal = Dimens.SIZE_BASE.dp, vertical = Dimens.SIZE_QUARTER.dp))
}

/**
 * Кнопка приложения. Не задавайте ей `Modifier.height`: высота берётся из [size] и растёт вместе со шрифтом.
 *
 * @param text Подпись.
 * @param isEnabled Доступна ли кнопка.
 * @param isLoading Действие выполняется: вместо подписи индикатор, нажатия не срабатывают.
 * @param iconLeft Иконка перед подписью, 0 — без иконки.
 * @param iconRight Иконка после подписи, 0 — без иконки.
 * @param style Назначение кнопки.
 * @param size Размер.
 */
@Suppress("LongParameterList") // Всё, кроме подписи и нажатия, имеет значения по умолчанию.
@Composable
fun DSButton(
    text: CharSequence,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    isLoading: Boolean = false,
    @DrawableRes iconLeft: Int = 0,
    @DrawableRes iconRight: Int = 0,
    style: DSButtonStyle = DSButtonStyle.PRIMARY,
    size: DSButtonSize = DSButtonSize.REGULAR,
    onClick: () -> Unit = {},
) {
    Button(
        modifier = modifier.heightIn(min = size.minHeight),
        enabled = isEnabled,
        onClick = onClick.takeIf { !isLoading } ?: {},
        shape = MaterialTheme.shapes.medium,
        contentPadding = if (style == DSButtonStyle.TEXT) TEXT_BUTTON_PADDING else size.contentPadding,
        colors = style.buttonColors(),
        border = style.border(isEnabled),
    ) {
        if (isLoading) {
            ButtonProgress()
        } else {
            ButtonIcon(iconLeft)
            if (iconLeft != 0) Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
            Text(
                text = text.toString(),
                style = size.textStyle(),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (iconRight != 0) Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
            ButtonIcon(iconRight)
        }
    }
}

/** У кнопки без фона и рамки отступы меньше: их не видно, а место рядом с текстом они занимают. */
private val TEXT_BUTTON_PADDING = PaddingValues(horizontal = Dimens.SIZE_HALFER.dp, vertical = Dimens.SIZE_HALF.dp)

@Composable
private fun ButtonProgress() {
    val description = stringResource(R.string.cd_loading)
    CircularProgressIndicator(
        modifier = Modifier
            .size(Dimens.SIZE_BASER.dp)
            .semantics { contentDescription = description },
        strokeWidth = 2.dp,
        color = LocalContentColor.current,
        trackColor = Color.Transparent,
    )
}

@Composable
private fun ButtonIcon(@DrawableRes icon: Int) {
    if (icon == 0) return
    Icon(
        imageVector = ImageVector.vectorResource(icon),
        contentDescription = null,
        modifier = Modifier.size(Dimens.SIZE_BASER.dp)
    )
}

@Composable
private fun DSButtonSize.textStyle(): TextStyle = when (this) {
    DSButtonSize.REGULAR -> MaterialTheme.typography.titleMedium
    DSButtonSize.COMPACT -> MaterialTheme.typography.labelLarge
}

@Composable
private fun DSButtonStyle.buttonColors(): ButtonColors {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        DSButtonStyle.PRIMARY -> ButtonDefaults.buttonColors()
        DSButtonStyle.SECONDARY -> ButtonDefaults.outlinedButtonColors(contentColor = scheme.primary)
        DSButtonStyle.DANGER -> ButtonDefaults.buttonColors(
            containerColor = scheme.error,
            contentColor = scheme.onError
        )
        DSButtonStyle.DANGER_OUTLINED -> ButtonDefaults.outlinedButtonColors(contentColor = scheme.error)
        DSButtonStyle.TEXT -> ButtonDefaults.textButtonColors(contentColor = scheme.primary)
    }
}

@Composable
private fun DSButtonStyle.border(isEnabled: Boolean): BorderStroke? {
    val scheme = MaterialTheme.colorScheme
    val color = when (this) {
        DSButtonStyle.SECONDARY -> scheme.outline
        DSButtonStyle.DANGER_OUTLINED -> scheme.error
        else -> return null
    }
    return BorderStroke(Dimens.STROKE_THIN.dp, if (isEnabled) color else scheme.outlineVariant)
}

@DSPreviews
@Composable
private fun DSButtonPreview() {
    DSPreviewColumn {
        val wide = Modifier.fillMaxWidth()
        DSButton(text = "Создать новое событие", modifier = wide, iconLeft = R.drawable.ic_add_24px)
        DSButton(text = "Отмена", modifier = wide, style = DSButtonStyle.SECONDARY)
        DSButton(text = "Удалить", modifier = wide, style = DSButtonStyle.DANGER)
        DSButton(text = "Выйти", modifier = wide, style = DSButtonStyle.DANGER_OUTLINED)
        DSButton(text = "Подробнее", modifier = wide, style = DSButtonStyle.TEXT)
        DSButton(text = "Сохранить", modifier = wide, isLoading = true)
        DSButton(text = "Недоступна", modifier = wide, isEnabled = false)
        DSButton(text = "Сбросить фильтры", style = DSButtonStyle.SECONDARY, size = DSButtonSize.COMPACT)
    }
}

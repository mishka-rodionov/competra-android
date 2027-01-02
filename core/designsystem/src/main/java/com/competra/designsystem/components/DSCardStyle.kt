package com.competra.designsystem.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens

/** Вид карточки. */
enum class DSCardStyle(internal val elevation: Dp) {
    /** Обычная: белая, с лёгкой тенью. */
    DEFAULT(Dimens.ELEVATION_CARD.dp),

    /** Контурная: второстепенный блок рядом с обычными. */
    OUTLINED(0.dp),

    /** Акцентная: одно важное сообщение на экране, например «Сегодня старт». */
    ACCENT(0.dp)
}

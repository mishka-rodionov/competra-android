package com.competra.designsystem.theme

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.LesDarkColorScheme
import com.competra.designsystem.colors.LesLightColorScheme

/**
 * Обязательный набор Preview: светлая и тёмная темы и крупный системный шрифт. Содержимое оборачивай в
 * [DSPreviewTheme] — иначе Preview возьмёт стандартные цвета Material, а не палитру «Лес».
 */
@Preview(name = "Светлая тема", widthDp = PREVIEW_WIDTH_DP)
@Preview(name = "Тёмная тема", widthDp = PREVIEW_WIDTH_DP, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Крупный шрифт", widthDp = PREVIEW_WIDTH_DP, fontScale = 1.5f)
annotation class DSPreviews

/** Тема «Лес» для Preview: светлая или тёмная — по настройке самого Preview. В приложении — `CompetraTheme`. */
@Composable
fun DSPreviewTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) LesDarkColorScheme else LesLightColorScheme,
        shapes = shapes
    ) {
        Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
}

/** Столбик вариантов компонента с отступами — для Preview внутри дизайн-системы. */
@Composable
internal fun DSPreviewColumn(content: @Composable ColumnScope.() -> Unit) {
    DSPreviewTheme {
        Column(
            modifier = Modifier.padding(Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp),
            content = content
        )
    }
}

/** Ширина небольшого телефона: на ней проверяем, что всё помещается. */
private const val PREVIEW_WIDTH_DP = 360

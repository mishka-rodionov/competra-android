// HEX палитры — это и есть именованные значения.
@file:Suppress("MagicNumber")

package com.competra.designsystem.colors

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Фирменная палитра «Лес» (см. core/designsystem/DESIGN.md).
 * Хвойный зелёный + терракота + кремовый фон. Единый источник правды для android и web.
 *
 * Заданы все роли, которые берут стандартные компоненты Material 3: незаданная роль подставила бы сиреневатый цвет
 * Material. Карточка без явного цвета — `surfaceContainerHighest`, диалог — `surfaceContainerHigh`, меню и нижняя
 * панель — `surfaceContainer`, нижний лист — `surfaceContainerLow`, снекбар — `inverseSurface`.
 *
 * Контраст пар «текст — фон» закреплён тестом `ThemeContrastTest`.
 */

val LesLightColorScheme = lightColorScheme(
    primary = Color(0xFF2E5D43),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB6E5C9),
    onPrimaryContainer = Color(0xFF0A2417),
    secondary = Color(0xFFAD5431),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFCDBC8),
    onSecondaryContainer = Color(0xFF3A1A0C),
    tertiary = Color(0xFF616E51),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE8EFDD),
    onTertiaryContainer = Color(0xFF1B2412),
    background = Color(0xFFF4F1E8),
    onBackground = Color(0xFF21302A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF21302A),
    surfaceVariant = Color(0xFFE5E2D6),
    onSurfaceVariant = Color(0xFF4C5A50),
    outline = Color(0xFF7E877C),
    outlineVariant = Color(0xFFC9CEC3),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFADCD6),
    onErrorContainer = Color(0xFF4A100B),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDDD9CC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF9F4),
    surfaceContainer = Color(0xFFF8F6EF),
    surfaceContainerHigh = Color(0xFFF6F3EB),
    surfaceContainerHighest = Color(0xFFEEEADF),
    inverseSurface = Color(0xFF36453D),
    inverseOnSurface = Color(0xFFEDF2EA),
    inversePrimary = Color(0xFF7FCFA0),
)

val LesDarkColorScheme = darkColorScheme(
    primary = Color(0xFF7FCFA0),
    onPrimary = Color(0xFF06311D),
    primaryContainer = Color(0xFF1E4A34),
    onPrimaryContainer = Color(0xFF9CEBC0),
    secondary = Color(0xFFE8A07C),
    onSecondary = Color(0xFF4A2210),
    secondaryContainer = Color(0xFF693924),
    onSecondaryContainer = Color(0xFFFCDBC8),
    tertiary = Color(0xFFAEBE96),
    onTertiary = Color(0xFF2B3420),
    tertiaryContainer = Color(0xFF3A452D),
    onTertiaryContainer = Color(0xFFDCE7CB),
    background = Color(0xFF121A15),
    onBackground = Color(0xFFE1E6DD),
    surface = Color(0xFF1B271F),
    onSurface = Color(0xFFE1E6DD),
    surfaceVariant = Color(0xFF3F4A42),
    onSurfaceVariant = Color(0xFFBFCABE),
    outline = Color(0xFF899389),
    outlineVariant = Color(0xFF3F4A42),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF7A2A22),
    onErrorContainer = Color(0xFFFADCD6),
    surfaceBright = Color(0xFF37463C),
    surfaceDim = Color(0xFF121A15),
    surfaceContainerLowest = Color(0xFF0E1511),
    surfaceContainerLow = Color(0xFF18221B),
    surfaceContainer = Color(0xFF1D2921),
    surfaceContainerHigh = Color(0xFF243128),
    surfaceContainerHighest = Color(0xFF2C3A30),
    inverseSurface = Color(0xFFE1E6DD),
    inverseOnSurface = Color(0xFF2C3A30),
    inversePrimary = Color(0xFF2E5D43),
)

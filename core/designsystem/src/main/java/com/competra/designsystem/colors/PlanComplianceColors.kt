package com.competra.designsystem.colors

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Цвета шкалы выполнения плана (дневник, этап 4д): зелёный / жёлтый / оранжевый по доле выполнения, красный контур —
 * пропущена без причины, серый — с причиной. Подобраны под палитру «Лес» (DESIGN.md, раздел 1): в светлой теме текст
 * цветом шкалы даёт ≥ 4,5:1 на `surface`, `background`, `surfaceVariant` и карточке, в тёмной — ≥ 4,5:1 там же;
 * полоски — ≥ 3:1 и на `primaryContainer` (выбранный день календаря). Те же HEX в вебе — `--les-compliance-*`
 * в `src/index.css`. Цвет никогда не единственный носитель смысла: рядом всегда процент или подпись.
 *
 * @property green 80–120 % цели.
 * @property yellow 50–80 % или 120–150 %.
 * @property orange Меньше 50 % или больше 150 %.
 * @property missed Контур пропущенной без причины.
 * @property skipped Контур пропущенной с причиной (`outline` палитры).
 */
data class PlanComplianceColors(
    val green: Color,
    val yellow: Color,
    val orange: Color,
    val missed: Color,
    val skipped: Color
)

/** Светлая тема. */
val PlanComplianceLightColors = PlanComplianceColors(
    green = Color(0xFF256B2B),
    yellow = Color(0xFF7A5800),
    orange = Color(0xFFB23C0A),
    missed = Color(0xFFB71C1C),
    skipped = Color(0xFF7E877C)
)

/** Тёмная тема. */
val PlanComplianceDarkColors = PlanComplianceColors(
    green = Color(0xFF81C784),
    yellow = Color(0xFFE6C25A),
    orange = Color(0xFFFF9E6B),
    missed = Color(0xFFFF8A80),
    skipped = Color(0xFF899389)
)

/** Цвета шкалы для текущей темы: тёмная — по яркости фона [MaterialTheme], как бы ни была выбрана тема. */
@Composable
@ReadOnlyComposable
fun planComplianceColors(): PlanComplianceColors =
    if (isDarkColorScheme()) PlanComplianceDarkColors else PlanComplianceLightColors

/** Тёмная ли текущая тема — по яркости фона [MaterialTheme], а не по системной настройке. */
@Composable
@ReadOnlyComposable
internal fun isDarkColorScheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

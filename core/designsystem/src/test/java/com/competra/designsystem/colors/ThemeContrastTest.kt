package com.competra.designsystem.colors

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Контраст по WCAG: текст — не ниже 4,5:1, линии, полоски и метки графиков — не ниже 3:1, в обеих темах.
 * Меняешь цвет — подбирай оттенок, а не порог. Новая пара «текст — фон» на экране → добавь её сюда.
 */
class ThemeContrastTest {

    private class Theme(
        val name: String,
        val scheme: ColorScheme,
        val semantic: SemanticColors,
        val compliance: PlanComplianceColors,
        val chart: ChartColors
    )

    private class Pair(val label: String, val content: Color, val container: Color)

    private val themes = listOf(
        Theme("светлая", LesLightColorScheme, SemanticLightColors, PlanComplianceLightColors, ChartLightColors),
        Theme("тёмная", LesDarkColorScheme, SemanticDarkColors, PlanComplianceDarkColors, ChartDarkColors)
    )

    /** Фоны, на которых лежит обычный текст: экран, карточки, листы, меню, диалоги. */
    private fun plainBackgrounds(s: ColorScheme) = mapOf(
        "background" to s.background,
        "surface" to s.surface,
        "surfaceContainerLowest" to s.surfaceContainerLowest,
        "surfaceContainerLow" to s.surfaceContainerLow,
        "surfaceContainer" to s.surfaceContainer,
        "surfaceContainerHigh" to s.surfaceContainerHigh,
        "surfaceContainerHighest" to s.surfaceContainerHighest
    )

    @Test
    fun `text roles are readable on every plain background`() = checkText { theme ->
        val s = theme.scheme
        val texts = mapOf(
            "onSurface" to s.onSurface,
            "onBackground" to s.onBackground,
            "onSurfaceVariant" to s.onSurfaceVariant,
            "primary" to s.primary,
            "tertiary" to s.tertiary,
            "error" to s.error
        )
        // Терракоту (secondary) и оливу (tertiary) текстом на surfaceVariant не пишем — см. DESIGN.md.
        texts.flatMap { (text, color) ->
            val backgrounds = plainBackgrounds(s) +
                if (text == "tertiary") emptyMap() else mapOf("surfaceVariant" to s.surfaceVariant)
            backgrounds.map { (background, container) -> Pair("$text на $background", color, container) }
        }
    }

    @Test
    fun `content roles are readable on their containers`() = checkText { theme ->
        val s = theme.scheme
        listOf(
            Pair("onPrimary на primary", s.onPrimary, s.primary),
            Pair("onSecondary на secondary", s.onSecondary, s.secondary),
            Pair("onTertiary на tertiary", s.onTertiary, s.tertiary),
            Pair("onError на error", s.onError, s.error),
            Pair("onPrimaryContainer на primaryContainer", s.onPrimaryContainer, s.primaryContainer),
            Pair("onSecondaryContainer на secondaryContainer", s.onSecondaryContainer, s.secondaryContainer),
            Pair("onTertiaryContainer на tertiaryContainer", s.onTertiaryContainer, s.tertiaryContainer),
            Pair("onErrorContainer на errorContainer", s.onErrorContainer, s.errorContainer),
            Pair("inverseOnSurface на inverseSurface", s.inverseOnSurface, s.inverseSurface),
            Pair("inversePrimary на inverseSurface", s.inversePrimary, s.inverseSurface),
            Pair("primary на primaryContainer", s.primary, s.primaryContainer),
            Pair("tertiary на tertiaryContainer", s.tertiary, s.tertiaryContainer),
            Pair("error на errorContainer", s.error, s.errorContainer)
        )
    }

    /** Терракота текстом — только время перегона в сплитах: таблица лежит на surface или background. */
    @Test
    fun `split time is readable in splits tables`() = checkText { theme ->
        val s = theme.scheme
        listOf(
            Pair("secondary на surface", s.secondary, s.surface),
            Pair("secondary на background", s.secondary, s.background),
            Pair(
                "secondary на строке стартовой отметки",
                s.secondary,
                s.primary.copy(alpha = START_PUNCH_ROW_ALPHA).compositeOver(s.surface)
            )
        )
    }

    @Test
    fun `competition status is readable on its tint`() = checkText { theme ->
        val s = theme.scheme
        mapOf(
            "onSurfaceVariant" to s.onSurfaceVariant,
            "primary" to s.primary,
            "tertiary" to s.tertiary,
            "finishedStatus" to theme.semantic.finishedStatus
        ).map { (name, color) ->
            Pair("статус $name", color, color.copy(alpha = STATUS_TINT_ALPHA).compositeOver(s.surface))
        }
    }

    @Test
    fun `semantic colors are readable on screen and on their containers`() = checkText { theme ->
        val s = theme.scheme
        val c = theme.semantic
        val withContainers = listOf(
            Triple("firstPlace", c.firstPlace, c.firstPlaceContainer),
            Triple("warning", c.warning, c.warningContainer),
            Triple("extraPunch", c.extraPunch, c.extraPunchContainer),
            Triple("missedPunch", c.missedPunch, c.missedPunchContainer),
            Triple("success", c.success, c.successContainer),
            Triple("scan", c.scan, c.scanContainer)
        ).flatMap { (name, color, container) ->
            listOf(
                Pair("$name на своём фоне", color, container),
                Pair("$name на surface", color, s.surface),
                Pair("$name на background", color, s.background),
                Pair("onSurface на фоне $name", s.onSurface, container),
                Pair("onSurfaceVariant на фоне $name", s.onSurfaceVariant, container),
                Pair("primary на фоне $name", s.primary, container)
            )
        }
        withContainers + listOf(
            Pair("onMedal на золоте", c.onMedal, c.goldMedal),
            Pair("onMedal на серебре", c.onMedal, c.silverMedal),
            Pair("onMedal на бронзе", c.onMedal, c.bronzeMedal),
            Pair("onLive на live", c.onLive, c.live)
        )
    }

    @Test
    fun `plan compliance text is readable`() = checkText { theme ->
        val s = theme.scheme
        val c = theme.compliance
        listOf("green" to c.green, "yellow" to c.yellow, "orange" to c.orange).flatMap { (name, color) ->
            listOf(s.surface, s.background, s.surfaceVariant, s.surfaceContainerLow)
                .map { Pair("выполнение плана $name", color, it) }
        }
    }

    @Test
    fun `heart rate number is readable on its card`() = checkText { theme ->
        theme.chart.heartRateZoneTexts.mapIndexed { zone, color ->
            Pair("пульс зоны $zone", color, theme.scheme.surface)
        }
    }

    @Test
    fun `chart colors are visible`() = check(MIN_GRAPHIC_CONTRAST) { theme ->
        val s = theme.scheme
        chartColorsOf(theme.chart).flatMap { (name, color) ->
            listOf("background" to s.background, "surface" to s.surface, "surfaceContainerLow" to s.surfaceContainerLow)
                .map { (background, container) -> Pair("$name на $background", color, container) }
        }
    }

    @Test
    fun `every color set has as many colors in both themes`() {
        assertTrue(ChartLightColors.series.size == ChartDarkColors.series.size)
        listOf(ChartLightColors, ChartDarkColors).forEach {
            assertTrue(it.heartRateZones.size == MapColors.heartRateZones.size)
            assertTrue(it.heartRateZoneTexts.size == MapColors.heartRateZones.size)
        }
    }

    private fun chartColorsOf(c: ChartColors): List<kotlin.Pair<String, Color>> =
        c.series.mapIndexed { i, color -> "линия $i" to color } +
            c.heartRateZones.mapIndexed { i, color -> "зона пульса $i" to color } +
            with(c.sports) {
                listOf(running, cycling, skiing, orienteering, strength, walking, other)
                    .mapIndexed { i, color -> "вид спорта $i" to color }
            } +
            with(c.phases) {
                listOf(base, build, peak, race, recovery, transition).mapIndexed { i, color -> "фаза $i" to color }
            } +
            with(c.form) {
                listOf(
                    fitness, fatigue, freshnessPositive, freshnessNegative,
                    highFatigue, building, maintaining, fresh, detraining
                ).mapIndexed { i, color -> "форма $i" to color }
            } +
            listOf(
                "главный старт" to c.mainRace,
                "другой старт" to c.otherRace,
                "болезнь" to c.illness,
                "цель недели" to c.weekTarget,
                "контрольное время" to c.timeLimit,
                "нет данных" to c.noData
            )

    private fun checkText(pairs: (Theme) -> List<Pair>) = check(MIN_TEXT_CONTRAST, pairs)

    /** Проверяет все пары обеих тем и показывает сразу все нарушения. */
    private fun check(minimum: Float, pairs: (Theme) -> List<Pair>) {
        val failures = themes.flatMap { theme ->
            pairs(theme).mapNotNull { pair ->
                val ratio = contrast(pair.content, pair.container)
                "${theme.name}: ${pair.label} — %.2f".format(ratio).takeIf { ratio < minimum }
            }
        }
        assertTrue("Контраст ниже $minimum:1\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + LUMINANCE_OFFSET) / (dark + LUMINANCE_OFFSET)
    }

    private companion object {
        const val MIN_TEXT_CONTRAST = 4.5f
        const val MIN_GRAPHIC_CONTRAST = 3f
        const val LUMINANCE_OFFSET = 0.05f

        /** Подложка статуса в карточке события (`EventsScreen`, `StatusChip`). */
        const val STATUS_TINT_ALPHA = 0.14f

        /** Подложка строки стартовой отметки в сплитах (`OrientReadCardScreen`). */
        const val START_PUNCH_ROW_ALPHA = 0.08f
    }
}

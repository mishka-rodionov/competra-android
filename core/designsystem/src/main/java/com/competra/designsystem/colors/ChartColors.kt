// HEX палитры — это и есть именованные значения.
@file:Suppress("MagicNumber")

package com.competra.designsystem.colors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Цвета данных: линии и столбики графиков, зоны пульса, виды спорта, фазы сезона. К палитре интерфейса не относятся.
 *
 * Линии, полоски и метки — ≥ 3:1 к фону экрана, `surface` и карточке; в светлой теме оттенок сдвинут только там, где
 * исходный был ниже порога. Текстом эти цвета не пишем: для пульса есть [heartRateZoneTexts] с ≥ 4,5:1. Рядом с цветом
 * всегда подпись. Проверяет `ThemeContrastTest`. Те же HEX в вебе — `--les-chart-*` в `src/index.css`.
 *
 * Линии на карте сюда не входят: карта светлая в обеих темах, её цвета — [MapColors].
 *
 * @property series Линии участников, по кругу.
 * @property heartRateZones Зоны пульса: 0 — ниже первой зоны, 1..5 — зоны.
 * @property heartRateZoneTexts Те же зоны для числа пульса и иконки рядом с ним.
 * @property sports Виды спорта.
 * @property phases Фазы сезона.
 * @property form График формы.
 * @property mainRace Флажок главного старта (приоритет A).
 * @property otherRace Флажок остальных стартов.
 * @property illness Отметка недели с пропусками по болезни.
 * @property weekTarget Черта цели недели поверх столбика.
 * @property timeLimit Линия контрольного времени.
 * @property noData Нет данных или не учитывается: поиск КП, участник без цвета.
 */
data class ChartColors(
    val series: List<Color>,
    val heartRateZones: List<Color>,
    val heartRateZoneTexts: List<Color>,
    val sports: SportColors,
    val phases: PhaseColors,
    val form: FormColors,
    val mainRace: Color,
    val otherRace: Color,
    val illness: Color,
    val weekTarget: Color,
    val timeLimit: Color,
    val noData: Color
)

/** Цвета видов спорта: метки календаря, столбики, список «По видам спорта». */
data class SportColors(
    val running: Color,
    val cycling: Color,
    val skiing: Color,
    val orienteering: Color,
    val strength: Color,
    val walking: Color,
    val other: Color
)

/** Цвета фаз сезона. */
data class PhaseColors(
    val base: Color,
    val build: Color,
    val peak: Color,
    val race: Color,
    val recovery: Color,
    val transition: Color
)

/**
 * Цвета формы.
 *
 * @property fitness Фитнес (CTL).
 * @property fatigue Усталость (ATL).
 * @property freshnessPositive Столбик свежести (TSB) выше нуля.
 * @property freshnessNegative Столбик свежести ниже нуля.
 * @property highFatigue Зона «высокая усталость».
 * @property building Зона «развивающая нагрузка».
 * @property maintaining Зона «поддержание».
 * @property fresh Зона «свежесть».
 * @property detraining Зона «потеря формы».
 */
data class FormColors(
    val fitness: Color,
    val fatigue: Color,
    val freshnessPositive: Color,
    val freshnessNegative: Color,
    val highFatigue: Color,
    val building: Color,
    val maintaining: Color,
    val fresh: Color,
    val detraining: Color
)

/** Светлая тема. */
val ChartLightColors = ChartColors(
    series = listOf(
        Color(0xFF108EF2),
        Color(0xFFE91E63),
        Color(0xFF449D48),
        Color(0xFFC97800),
        Color(0xFF9C27B0),
        Color(0xFF0099AC),
        Color(0xFF9A8700),
        Color(0xFF795548),
        Color(0xFF607D8B),
        Color(0xFF3F51B5),
        Color(0xFF699832),
        Color(0xFFFF480F)
    ),
    heartRateZones = listOf(
        Color(0xFF898C84),
        Color(0xFF778F9C),
        Color(0xFF1E88E5),
        Color(0xFF429D46),
        Color(0xFFD07400),
        Color(0xFFE53935)
    ),
    heartRateZoneTexts = listOf(
        Color(0xFF5E6358),
        Color(0xFF5B717C),
        Color(0xFF1670BF),
        Color(0xFF347C37),
        Color(0xFFA45C00),
        Color(0xFFD7201C)
    ),
    sports = SportColors(
        running = Color(0xFFE96107),
        cycling = Color(0xFF1971C2),
        skiing = Color(0xFF0C8599),
        orienteering = Color(0xFF2F9E44),
        strength = Color(0xFF9C36B5),
        walking = Color(0xFF5E9B0E),
        other = Color(0xFF848C94)
    ),
    phases = PhaseColors(
        base = Color(0xFF2F9E44),
        build = Color(0xFFCB7600),
        peak = Color(0xFFE03131),
        race = Color(0xFF9C36B5),
        recovery = Color(0xFF1C7ED6),
        transition = Color(0xFF848C94)
    ),
    form = FormColors(
        fitness = Color(0xFF1C7ED6),
        fatigue = Color(0xFFE8590C),
        freshnessPositive = Color(0xFF2F9E44),
        freshnessNegative = Color(0xFFE03131),
        highFatigue = Color(0xFFE03131),
        building = Color(0xFF2F9E44),
        maintaining = Color(0xFF848C94),
        fresh = Color(0xFF1C7ED6),
        detraining = Color(0xFFBF7C00)
    ),
    mainRace = Color(0xFFE03131),
    otherRace = Color(0xFF848C94),
    illness = Color(0xFFE03131),
    weekTarget = Color(0xFF21302A),
    timeLimit = Color(0xFFE65100),
    noData = Color(0xFF8B8B8B)
)

/** Тёмная тема. */
val ChartDarkColors = ChartColors(
    series = listOf(
        Color(0xFF2196F3),
        Color(0xFFEB3472),
        Color(0xFF4CAF50),
        Color(0xFFFF9800),
        Color(0xFFC34BD7),
        Color(0xFF00BCD4),
        Color(0xFFFFC107),
        Color(0xFFA37564),
        Color(0xFF658493),
        Color(0xFF6B7ACB),
        Color(0xFF8BC34A),
        Color(0xFFFF5722)
    ),
    heartRateZones = listOf(
        Color(0xFFCFD8DC),
        Color(0xFF90A4AE),
        Color(0xFF1E88E5),
        Color(0xFF43A047),
        Color(0xFFFB8C00),
        Color(0xFFE64440)
    ),
    heartRateZoneTexts = listOf(
        Color(0xFFCFD8DC),
        Color(0xFF90A4AE),
        Color(0xFF298EE6),
        Color(0xFF43A047),
        Color(0xFFFB8C00),
        Color(0xFFEA5B58)
    ),
    sports = SportColors(
        running = Color(0xFFF76707),
        cycling = Color(0xFF1D82DF),
        skiing = Color(0xFF0D8CA1),
        orienteering = Color(0xFF2F9E44),
        strength = Color(0xFFB658CD),
        walking = Color(0xFF66A80F),
        other = Color(0xFF868E96)
    ),
    phases = PhaseColors(
        base = Color(0xFF2F9E44),
        build = Color(0xFFF08C00),
        peak = Color(0xFFE44848),
        race = Color(0xFFB658CD),
        recovery = Color(0xFF1D82DD),
        transition = Color(0xFF868E96)
    ),
    form = FormColors(
        fitness = Color(0xFF1D82DD),
        fatigue = Color(0xFFE8590C),
        freshnessPositive = Color(0xFF2F9E44),
        freshnessNegative = Color(0xFFE44848),
        highFatigue = Color(0xFFE44848),
        building = Color(0xFF2F9E44),
        maintaining = Color(0xFF868E96),
        fresh = Color(0xFF1D82DD),
        detraining = Color(0xFFF59F00)
    ),
    mainRace = Color(0xFFE44848),
    otherRace = Color(0xFF868E96),
    illness = Color(0xFFE44848),
    weekTarget = Color(0xFFE1E6DD),
    timeLimit = Color(0xFFE65100),
    noData = Color(0xFF9E9E9E)
)

/** Цвета данных для текущей темы. */
@Composable
@ReadOnlyComposable
fun chartColors(): ChartColors = if (isDarkColorScheme()) ChartDarkColors else ChartLightColors

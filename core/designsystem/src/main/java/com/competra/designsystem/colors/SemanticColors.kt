// HEX палитры — это и есть именованные значения.
@file:Suppress("MagicNumber")

package com.competra.designsystem.colors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Цвета по смыслу, которых нет среди ролей Material 3. Дополняют палитру «Лес» (DESIGN.md, раздел 1).
 *
 * Цвет без суффикса — для текста, иконок и рамок: даёт ≥ 4,5:1 на `surface`, `background` и на своём `…Container`.
 * `…Container` — фон строки, плашки или карточки, непрозрачный: контраст не зависит от того, что под ним.
 * Проверяет `ThemeContrastTest`.
 *
 * @property firstPlace Первое место в результатах.
 * @property firstPlaceContainer Кружок первого места.
 * @property goldMedal Кружок первого места в рейтинге.
 * @property silverMedal Кружок второго места в рейтинге.
 * @property bronzeMedal Кружок третьего места в рейтинге.
 * @property onMedal Число на кружке медали.
 * @property warning Предупреждение: требует внимания, но не ошибка (КП не по порядку, отметки на чипе перед стартом).
 * @property warningContainer Фон предупреждения.
 * @property extraPunch Лишняя или повторная отметка, которая не учитывается.
 * @property extraPunchContainer Фон строки с лишней отметкой.
 * @property missedPunch Пропущенный КП.
 * @property missedPunchContainer Фон строки с пропуском.
 * @property success Операция удалась: чип чист, номер записан, бегун в коридоре.
 * @property successContainer Фон успеха.
 * @property live Плашка LIVE.
 * @property onLive Надпись на плашке LIVE.
 * @property scan Кнопка «Сканировать» на пульте соревнования.
 * @property scanContainer Фон кнопки «Сканировать».
 * @property finishedStatus Статус «Завершено» и «В архиве»: тихий серый.
 */
data class SemanticColors(
    val firstPlace: Color,
    val firstPlaceContainer: Color,
    val goldMedal: Color,
    val silverMedal: Color,
    val bronzeMedal: Color,
    val onMedal: Color,
    val warning: Color,
    val warningContainer: Color,
    val extraPunch: Color,
    val extraPunchContainer: Color,
    val missedPunch: Color,
    val missedPunchContainer: Color,
    val success: Color,
    val successContainer: Color,
    val live: Color,
    val onLive: Color,
    val scan: Color,
    val scanContainer: Color,
    val finishedStatus: Color
)

/** Светлая тема. */
val SemanticLightColors = SemanticColors(
    firstPlace = Color(0xFF8E6708),
    firstPlaceContainer = Color(0xFFFFF7CC),
    goldMedal = Color(0xFFE0B00A),
    silverMedal = Color(0xFFA9B0B8),
    bronzeMedal = Color(0xFFC5824A),
    onMedal = Color(0xFF2A2A2A),
    warning = Color(0xFFBB4200),
    warningContainer = Color(0xFFFFE8C7),
    extraPunch = Color(0xFF846B00),
    extraPunchContainer = Color(0xFFFFFACE),
    missedPunch = Color(0xFFB3261E),
    missedPunchContainer = Color(0xFFFCE8E5),
    success = Color(0xFF2E7C32),
    successContainer = Color(0xFFE4F3E5),
    live = Color(0xFFE32C27),
    onLive = Color(0xFFFFFFFF),
    scan = Color(0xFF0A70C1),
    scanContainer = Color(0xFFE9F4FE),
    finishedStatus = Color(0xFF646C63)
)

/** Тёмная тема. */
val SemanticDarkColors = SemanticColors(
    firstPlace = Color(0xFFD79D0D),
    firstPlaceContainer = Color(0xFF3B401B),
    goldMedal = Color(0xFFE0B00A),
    silverMedal = Color(0xFFA9B0B8),
    bronzeMedal = Color(0xFFC5824A),
    onMedal = Color(0xFF2A2A2A),
    warning = Color(0xFFFF7C35),
    warningContainer = Color(0xFF3F391A),
    extraPunch = Color(0xFFCDA600),
    extraPunchContainer = Color(0xFF3B4223),
    missedPunch = Color(0xFFF2B8B5),
    missedPunchContainer = Color(0xFF4B2A25),
    success = Color(0xFF42B348),
    successContainer = Color(0xFF223B26),
    live = Color(0xFFE32C27),
    onLive = Color(0xFFFFFFFF),
    scan = Color(0xFF299AF3),
    scanContainer = Color(0xFF1C3234),
    finishedStatus = Color(0xFF97A097)
)

/** Цвета по смыслу для текущей темы. */
@Composable
@ReadOnlyComposable
fun semanticColors(): SemanticColors = if (isDarkColorScheme()) SemanticDarkColors else SemanticLightColors

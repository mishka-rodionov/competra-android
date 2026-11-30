package com.competra.diary.presentation.common

import androidx.compose.ui.graphics.Color
import com.competra.domain.diary.form.FormDay
import com.competra.domain.diary.form.FreshnessZone
import com.competra.domain.diary.form.freshnessRatio
import com.competra.domain.diary.form.freshnessZone
import com.competra.domain.diary.form.roundHalfUp

/*
 * Подписи формы (этап 3б, раздел 4.4 спеки). Те же тексты в вебе — `src/features/diary/formFormat.ts`.
 */

/** Подпись зоны свежести. */
fun FreshnessZone.label(): String = when (this) {
    FreshnessZone.HIGH_FATIGUE -> "Высокая усталость"
    FreshnessZone.BUILDING -> "Развивающая нагрузка"
    FreshnessZone.MAINTAINING -> "Поддержание"
    FreshnessZone.FRESH -> "Свежесть — готов к старту"
    FreshnessZone.DETRAINING -> "Потеря формы"
}

/** Коротко, для карточки: «развивающая». */
fun FreshnessZone.shortLabel(): String = when (this) {
    FreshnessZone.HIGH_FATIGUE -> "высокая усталость"
    FreshnessZone.BUILDING -> "развивающая"
    FreshnessZone.MAINTAINING -> "поддержание"
    FreshnessZone.FRESH -> "свежесть"
    FreshnessZone.DETRAINING -> "потеря формы"
}

/** Цвет зоны: красный, зелёный, серый, синий, жёлтый. */
fun FreshnessZone.color(): Color = when (this) {
    FreshnessZone.HIGH_FATIGUE -> Color(0xFFE03131)
    FreshnessZone.BUILDING -> Color(0xFF2F9E44)
    FreshnessZone.MAINTAINING -> Color(0xFF868E96)
    FreshnessZone.FRESH -> Color(0xFF1C7ED6)
    FreshnessZone.DETRAINING -> Color(0xFFF59F00)
}

/** Свежесть со знаком: «−12 %», «+18 %»; `null` — фитнеса ещё нет. */
fun FormDay.freshnessText(): String? = freshnessRatio(this)?.let { ratio ->
    val value = roundHalfUp(ratio)
    when {
        value > 0 -> "+$value %"
        value < 0 -> "−${-value} %"
        else -> "0 %"
    }
}

/** Карточка на главной «Дневника»: «Форма 412 · свежесть −12 % (развивающая)». */
fun FormDay.cardText(): String {
    val fitness = "Форма ${roundHalfUp(ctl)}"
    val freshness = freshnessText() ?: return fitness
    val zone = freshnessZone(this)?.let { " (${it.shortLabel()})" }.orEmpty()
    return "$fitness · свежесть $freshness$zone"
}

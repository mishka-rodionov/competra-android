package com.competra.diary.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.competra.designsystem.colors.SportColors
import com.competra.domain.models.diary.SportType
import com.competra.resources.R

/** Название вида спорта для списка, карточки, редактора и GPX. */
fun SportType.label(): String = when (this) {
    SportType.RUNNING -> "Бег"
    SportType.CYCLING -> "Велоспорт"
    SportType.SKIING -> "Лыжи"
    SportType.ORIENTEERING -> "Спортивное ориентирование"
    SportType.STRENGTH -> "Сила / ОФП"
    SportType.WALKING_HIKING -> "Ходьба / поход"
    SportType.OTHER -> "Другое"
}

/** Короткое название — для подписей графиков и меток календаря. */
fun SportType.shortLabel(): String = when (this) {
    SportType.ORIENTEERING -> "Ориентирование"
    SportType.STRENGTH -> "Сила"
    SportType.WALKING_HIKING -> "Ходьба"
    else -> label()
}

/**
 * Цвет вида спорта — метки календаря, столбики и список «По видам спорта». Те же цвета в вебе
 * (`--les-chart-sport-*` в `competra-web-ts/src/index.css`).
 */
fun SportType.color(colors: SportColors): Color = when (this) {
    SportType.RUNNING -> colors.running
    SportType.CYCLING -> colors.cycling
    SportType.SKIING -> colors.skiing
    SportType.ORIENTEERING -> colors.orienteering
    SportType.STRENGTH -> colors.strength
    SportType.WALKING_HIKING -> colors.walking
    SportType.OTHER -> colors.other
}

/** Значок вида спорта (плитки выбора тренировки). */
@DrawableRes
fun SportType.iconRes(): Int = when (this) {
    SportType.RUNNING -> R.drawable.ic_sport_running_24px
    SportType.CYCLING -> R.drawable.ic_sport_cycling_24px
    SportType.SKIING -> R.drawable.ic_sport_skiing_24px
    SportType.ORIENTEERING -> R.drawable.ic_sport_orienteering_24px
    SportType.STRENGTH -> R.drawable.ic_sport_strength_24px
    SportType.WALKING_HIKING -> R.drawable.ic_sport_hiking_24px
    SportType.OTHER -> R.drawable.ic_sport_other_24px
}

/**
 * У ориентирования, как у бега, записывается каденс ([com.competra.domain.models.diary.RunDetails]):
 * это тот же бег по пересечённой местности.
 */
fun SportType.hasRunDetails(): Boolean = this == SportType.RUNNING || this == SportType.ORIENTEERING

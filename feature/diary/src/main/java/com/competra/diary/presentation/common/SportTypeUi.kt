package com.competra.diary.presentation.common

import androidx.annotation.DrawableRes
import com.competra.domain.models.diary.SportType
import com.competra.resources.R

/** Название вида спорта для списка, карточки, редактора и GPX. */
fun SportType.label(): String = when (this) {
    SportType.RUNNING -> "Бег"
    SportType.CYCLING -> "Велоспорт"
    SportType.SKIING -> "Лыжи"
    SportType.ORIENTEERING -> "Спортивное ориентирование"
}

/** Значок вида спорта (плитки выбора тренировки). */
@DrawableRes
fun SportType.iconRes(): Int = when (this) {
    SportType.RUNNING -> R.drawable.ic_sport_running_24px
    SportType.CYCLING -> R.drawable.ic_sport_cycling_24px
    SportType.SKIING -> R.drawable.ic_sport_skiing_24px
    SportType.ORIENTEERING -> R.drawable.ic_sport_orienteering_24px
}

/**
 * У ориентирования, как у бега, записывается каденс ([com.competra.domain.models.diary.RunDetails]):
 * это тот же бег по пересечённой местности.
 */
fun SportType.hasRunDetails(): Boolean = this == SportType.RUNNING || this == SportType.ORIENTEERING

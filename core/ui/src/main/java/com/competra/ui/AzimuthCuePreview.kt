package com.competra.ui

import com.competra.domain.models.diary.azimuth.AzimuthCueChannel

/**
 * «Проверить звук» на подготовке азимутной тренировки: проигрывает сигналы «левее» и «правее»
 * выбранным каналом. Реализация — в `:app` рядом с сервисом записи (там же синтез сигналов).
 */
interface AzimuthCuePreview {

    /** Проигрывает пример сигналов канала [channel]. */
    fun preview(channel: AzimuthCueChannel)

    /** Доступен ли голос (TTS с русским языком) на телефоне; null — ещё не известно. */
    fun isVoiceAvailable(): Boolean?

    /** Подключены ли наушники (без них сторону передаёт только высота тона). */
    fun areHeadphonesConnected(): Boolean

    /** Освобождает ресурсы примера. */
    fun release()
}

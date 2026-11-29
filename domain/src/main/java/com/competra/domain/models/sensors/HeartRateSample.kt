package com.competra.domain.models.sensors

/**
 * Отсчёт пульса.
 *
 * @property timestampMs Часы телефона в момент получения уведомления, Unix ms — та же шкала, что
 *   у точек трека. У уведомлений Heart Rate Measurement своей метки времени нет.
 * @property bpm Пульс, уд/мин.
 */
data class HeartRateSample(
    val timestampMs: Long,
    val bpm: Int
)

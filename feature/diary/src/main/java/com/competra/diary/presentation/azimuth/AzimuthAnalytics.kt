package com.competra.diary.presentation.azimuth

import com.competra.analytics.AnalyticsEvent
import com.competra.domain.models.diary.azimuth.AzimuthCueChannel
import com.competra.domain.models.diary.azimuth.AzimuthMode
import com.competra.domain.models.diary.azimuth.TrainingCourseSource

/** Режим азимутной тренировки для аналитики. */
fun AzimuthMode.toAnalytics(): AnalyticsEvent.DiaryAzimuthMode = when (this) {
    AzimuthMode.BLIND -> AnalyticsEvent.DiaryAzimuthMode.BLIND
    AzimuthMode.CORRIDOR -> AnalyticsEvent.DiaryAzimuthMode.CORRIDOR
    AzimuthMode.COACH -> AnalyticsEvent.DiaryAzimuthMode.COACH
}

/** Канал сигналов для аналитики. */
fun AzimuthCueChannel.toAnalytics(): AnalyticsEvent.DiaryAzimuthCueChannel = when (this) {
    AzimuthCueChannel.SOUND -> AnalyticsEvent.DiaryAzimuthCueChannel.SOUND
    AzimuthCueChannel.VIBRATION -> AnalyticsEvent.DiaryAzimuthCueChannel.VIBRATION
    AzimuthCueChannel.VOICE -> AnalyticsEvent.DiaryAzimuthCueChannel.VOICE
}

/** Источник тренировочной дистанции для аналитики. */
fun TrainingCourseSource.toAnalytics(): AnalyticsEvent.DiaryAzimuthCourseSource = when (this) {
    TrainingCourseSource.COMPETITION_DISTANCE -> AnalyticsEvent.DiaryAzimuthCourseSource.COMPETITION_DISTANCE
    TrainingCourseSource.MANUAL -> AnalyticsEvent.DiaryAzimuthCourseSource.MANUAL
    TrainingCourseSource.WEB_IMPORT -> AnalyticsEvent.DiaryAzimuthCourseSource.WEB_IMPORT
    TrainingCourseSource.IOF_IMPORT -> AnalyticsEvent.DiaryAzimuthCourseSource.IOF_IMPORT
}

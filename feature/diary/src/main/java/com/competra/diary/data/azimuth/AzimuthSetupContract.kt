package com.competra.diary.data.azimuth

import com.competra.domain.diary.azimuth.AzimuthDefaults
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.azimuth.AzimuthCueChannel
import com.competra.domain.models.diary.azimuth.AzimuthMode
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.ui.BaseAction
import com.competra.ui.BaseState

/**
 * Перегон на экране подготовки.
 *
 * @property bearingDeg Азимут от севера (географический).
 * @property magneticBearingDeg Магнитный азимут — то, что покажет компас.
 */
data class SetupLeg(
    val fromLabel: String,
    val toLabel: String,
    val lengthMeters: Double,
    val bearingDeg: Double,
    val magneticBearingDeg: Double
)

/** Состояние растра карты для работы без интернета. */
enum class OfflineMapStatus { NO_MAP, DOWNLOADING, STORED, FAILED }

/**
 * Подготовка к азимутной тренировке.
 *
 * @property blockedMessage Почему запуск запрещён (онлайн-трекинг на соревновании, уже идёт тренировка).
 */
data class AzimuthSetupState(
    val course: TrainingCourse? = null,
    val legs: List<SetupLeg> = emptyList(),
    val sportType: SportType = SportType.RUNNING,
    val mode: AzimuthMode = AzimuthMode.CORRIDOR,
    val corridorHalfWidthMeters: Int = AzimuthDefaults.CORRIDOR_HALF_WIDTH_M,
    val cueChannel: AzimuthCueChannel = AzimuthCueChannel.SOUND,
    val offlineMap: OfflineMapStatus = OfflineMapStatus.NO_MAP,
    val headphonesConnected: Boolean = false,
    val voiceAvailable: Boolean? = null,
    val blockedMessage: String? = null,
    val isMissing: Boolean = false
) : BaseState

/** Действия экрана подготовки. */
sealed interface AzimuthSetupAction : BaseAction {
    data object Back : AzimuthSetupAction
    data class SelectSport(val sportType: SportType) : AzimuthSetupAction
    data class SelectMode(val mode: AzimuthMode) : AzimuthSetupAction
    data class CorridorChanged(val meters: Int) : AzimuthSetupAction
    data class SelectChannel(val channel: AzimuthCueChannel) : AzimuthSetupAction

    /** «Проверить звук». */
    data object TestCues : AzimuthSetupAction

    /** Повторить загрузку карты. */
    data object RetryMap : AzimuthSetupAction

    /** Правка точек дистанции. */
    data object EditCourse : AzimuthSetupAction
    data object DismissBlocked : AzimuthSetupAction

    /** «Начать». */
    data object Start : AzimuthSetupAction
}

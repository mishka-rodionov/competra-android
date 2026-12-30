package com.competra.diary.presentation.common

import com.competra.designsystem.colors.MapColors
import com.competra.domain.diary.HEART_RATE_COLOR_STEPS
import com.competra.domain.diary.HeartRateTrackColoring
import com.competra.domain.diary.TrackPoint
import com.competra.domain.models.livetrack.LiveTrackStatus
import com.competra.domain.models.livetrack.SPEED_COLOR_STEPS
import com.competra.domain.models.livetrack.TrackSpeedProfile
import com.competra.domain.models.livetrack.ViewerTrack
import com.competra.domain.models.livetrack.ViewerTrackPoint
import com.competra.domain.models.livetrack.speedProfile
import androidx.compose.ui.graphics.toArgb

/** Раскраска трека тренировки. */
enum class TrackColorMode { SPEED, HEART_RATE }

/** Отрезок линии трека одного цвета (ARGB). */
data class ColoredLine(val points: List<TrackPoint>, val color: Int, val width: Float)

/** Подложка под цветной линией: светлые ступени иначе теряются на карте (как в треках соревнований). */
val TRACK_CASING_COLOR: Int = MapColors.trackCasing.toArgb()

/** Нет пульса рядом с точкой — серый. */
private val NO_DATA_COLOR: Int = MapColors.noData.toArgb()

/** Ступень скорости: от красного (0) через жёлтый к зелёному — как в треках соревнований. */
fun speedLevelColor(level: Int): Int =
    android.graphics.Color.HSVToColor(floatArrayOf(120f * level / (SPEED_COLOR_STEPS - 1), 0.9f, 0.9f))

/** Ступень шкалы пульса без зон: от зелёного (низкий) к красному (высокий). */
fun heartRateLevelColor(level: Int): Int =
    android.graphics.Color.HSVToColor(
        floatArrayOf(120f * (1f - level.toFloat() / (HEART_RATE_COLOR_STEPS - 1)), 0.9f, 0.9f)
    )

/**
 * Скорость по треку тренировки — тот же расчёт, что у треков соревнований ([speedProfile]):
 * сглаживание окном 20 с, шкала от 5-го до 95-го перцентиля, паузы дольше 30 с — разрывы.
 */
fun workoutSpeedProfile(points: List<TrackPoint>): TrackSpeedProfile? {
    if (points.size < 2) return null
    val track = ViewerTrack(
        sessionId = "workout",
        participantId = "workout",
        displayName = "",
        groupName = null,
        startNumber = null,
        status = LiveTrackStatus.FINISHED,
        closeReason = null,
        startedAt = points.first().timestampMs,
        lastPointAt = points.last().timestampMs,
        points = points.map { ViewerTrackPoint(t = it.timestampMs, lat = it.lat, lon = it.lon) }
    )
    return track.speedProfile()
}

/** Линии трека по скорости: тёмная подложка и поверх — куски цвета своей ступени. */
fun speedLines(points: List<TrackPoint>, profile: TrackSpeedProfile): List<ColoredLine> =
    listOf(ColoredLine(points, TRACK_CASING_COLOR, 11f)) + profile.chunks.map { chunk ->
        ColoredLine(chunk.points.map { TrackPoint(it.lat, it.lon, it.t) }, speedLevelColor(chunk.level), 7f)
    }

/** Линии трека по пульсу: цвет зоны (или ступени шкалы без зон), серый — где пульса нет. */
fun heartRateLines(points: List<TrackPoint>, coloring: HeartRateTrackColoring): List<ColoredLine> =
    listOf(ColoredLine(points, TRACK_CASING_COLOR, 11f)) + coloring.chunks.map { chunk ->
        val level = chunk.level
        val color = when {
            level == null -> NO_DATA_COLOR
            coloring.byZones -> MapColors.heartRateZones[level].toArgb()
            else -> heartRateLevelColor(level)
        }
        ColoredLine(chunk.points, color, 7f)
    }

// HEX палитры — это и есть именованные значения.
@file:Suppress("MagicNumber")

package com.competra.designsystem.colors

import androidx.compose.ui.graphics.Color

/**
 * Цвета линий и значков на карте и легенд к ним. Одни на обе темы: карта под ними всегда светлая. Те же HEX в вебе.
 */
object MapColors {

    /** Треки участников, по кругу: контрастные на топокарте и не похожие на пурпурные КП. */
    val tracks: List<Color> = listOf(
        Color(0xFFE53935),
        Color(0xFF1E88E5),
        Color(0xFF43A047),
        Color(0xFFFB8C00),
        Color(0xFF00ACC1),
        Color(0xFF6D4C41),
        Color(0xFF3949AB),
        Color(0xFF7CB342),
        Color(0xFF00897B),
        Color(0xFFF4511E)
    )

    /** Трек без раскраски и выделенный перегон — как у osmdroid Polyline по умолчанию. */
    val plainTrack: Color = Color(0xFF2962FF)

    /** Подложка под цветной линией: светлые ступени иначе теряются на карте. */
    val trackCasing: Color = Color(0x99000000)

    /** Нет данных: пульс не записан, связи с участником нет, идёт поиск КП. */
    val noData: Color = Color(0xFF9E9E9E)

    /** КП и линия дистанции на карте онлайн-треков. */
    val controlPoint: Color = Color(0xFFC000C0)

    /** Дистанция азимутной тренировки. */
    val azimuthCourse: Color = Color(0xFFC2185B)

    /** Отклонение от линии азимута: в коридоре. */
    val deviationInside: Color = Color(0xFF2E7D32)

    /** Отклонение до двух ширин коридора. */
    val deviationNear: Color = Color(0xFFF9A825)

    /** Отклонение больше двух ширин коридора. */
    val deviationFar: Color = Color(0xFFC62828)

    /** Перекрестие выбора точки. */
    val crosshair: Color = Color(0xFFFF0000)

    /** Зоны пульса на треке: 0 — ниже первой зоны, 1..5 — зоны. */
    val heartRateZones: List<Color> = listOf(
        Color(0xFFCFD8DC),
        Color(0xFF90A4AE),
        Color(0xFF1E88E5),
        Color(0xFF43A047),
        Color(0xFFFB8C00),
        Color(0xFFE53935)
    )
}

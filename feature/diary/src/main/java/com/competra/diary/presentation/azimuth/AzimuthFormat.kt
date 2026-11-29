package com.competra.diary.presentation.azimuth

import com.competra.domain.models.diary.azimuth.AzimuthCueChannel
import com.competra.domain.models.diary.azimuth.AzimuthMode
import kotlin.math.abs
import kotlin.math.roundToInt

/** «справа 12 м» / «слева 12 м» / «0 м» по отклонению со знаком (`+` — справа). */
fun deviationText(meters: Int?): String = when {
    meters == null -> "—"
    meters > 0 -> "справа $meters м"
    meters < 0 -> "слева ${abs(meters)} м"
    else -> "0 м"
}

/** Угловая ошибка: «3,8° вправо». */
fun angleText(deg: Double?): String = when {
    deg == null -> "—"
    deg > 0.0 -> "%.1f° вправо".format(deg)
    deg < 0.0 -> "%.1f° влево".format(-deg)
    else -> "0°"
}

/** Длина перегона: «420 м» / «1,25 км». */
fun lengthText(meters: Double): String =
    if (meters < 1000) "${meters.roundToInt()} м" else "%.2f км".format(meters / 1000.0)

/** Азимут для сверки с компасом: «123°». */
fun bearingText(deg: Double): String = "${deg.roundToInt() % 360}°"

/** Название режима. */
fun AzimuthMode.label(): String = when (this) {
    AzimuthMode.BLIND -> "Слепой"
    AzimuthMode.CORRIDOR -> "Коридор"
    AzimuthMode.COACH -> "Тренер"
}

/** Описание режима для экрана подготовки. */
fun AzimuthMode.description(): String = when (this) {
    AzimuthMode.BLIND -> "Во время бега тишина — только сигналы у КП. Всё увидите в разборе."
    AzimuthMode.CORRIDOR -> "Сигнал, только когда вы вышли из коридора, — с той стороны, куда поправиться."
    AzimuthMode.COACH -> "Проверка направления сразу после ухода с КП, предупреждение до выхода из коридора, сигнал чаще с ростом отклонения."
}

/** Название канала сигналов. */
fun AzimuthCueChannel.label(): String = when (this) {
    AzimuthCueChannel.SOUND -> "Звук"
    AzimuthCueChannel.VIBRATION -> "Вибрация"
    AzimuthCueChannel.VOICE -> "Голос"
}

/** «1:05:30» / «05:30». */
fun clockText(totalSeconds: Int): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

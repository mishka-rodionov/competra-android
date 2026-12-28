package com.competra.utils

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Смещение пояса соревнования [eventZone] в момент [timestamp], если часы там идут иначе, чем на
 * телефоне. null — время совпадает, и уточнять пояс не нужно: сравниваются смещения, а не названия,
 * поэтому «Москва» и «Минск» считаются одинаковыми.
 *
 * @param timestamp Момент времени (мс), который показывается пользователю.
 * @param eventZone Часовой пояс соревнования.
 * @param deviceZone Часовой пояс телефона.
 */
fun foreignZoneOffset(
    timestamp: Long,
    eventZone: ZoneId,
    deviceZone: ZoneId = ZoneId.systemDefault()
): ZoneOffset? {
    val moment = Instant.ofEpochMilli(timestamp)
    val eventOffset = eventZone.rules.getOffset(moment)
    return eventOffset.takeIf { it != deviceZone.rules.getOffset(moment) }
}

/** Смещение в виде «UTC+3», «UTC+5:30», «UTC». */
fun ZoneOffset.toUtcLabel(): String {
    if (totalSeconds == 0) return "UTC"
    val sign = if (totalSeconds > 0) "+" else "-"
    val totalMinutes = kotlin.math.abs(totalSeconds) / SECONDS_IN_MINUTE
    val hours = totalMinutes / MINUTES_IN_HOUR
    val minutes = totalMinutes % MINUTES_IN_HOUR
    return "UTC$sign$hours" + if (minutes == 0) "" else ":%02d".format(minutes)
}

private const val SECONDS_IN_MINUTE = 60
private const val MINUTES_IN_HOUR = 60

package com.competra.center.data.start_signals

import com.competra.domain.models.orienteering.OrienteeringParticipant

/**
 * Стартовый слот — участники с одинаковым временем старта (жеребьёвка по дистанциям).
 *
 * Содержит только то, что нужно сигналам и баннеру: правка других полей участника (чип, комментарий,
 * флаги синхронизации) не меняет слот и не перезапускает отсчёт.
 *
 * @property startTime Время старта слота (timestamp, мс).
 * @property starters Стартующие в этот момент.
 */
data class StartSignalSlot(
    val startTime: Long,
    val starters: List<Starter>
) {
    /** Краткие данные одного стартующего участника. */
    data class Starter(
        val startNumber: String,
        val lastName: String,
        val firstName: String
    )
}

/** Группирует участников по времени старта в слоты по порядку; участники без времени не учитываются. */
fun List<OrienteeringParticipant>.toStartSignalSlots(): List<StartSignalSlot> = this
    .filter { it.startTime > 0 }
    .groupBy { it.startTime }
    .toSortedMap()
    .map { (startTime, group) ->
        StartSignalSlot(
            startTime = startTime,
            starters = group.map { StartSignalSlot.Starter(it.startNumber, it.lastName, it.firstName) }
        )
    }

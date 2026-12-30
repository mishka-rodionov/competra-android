package com.competra.center.data.draw

import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.ui.BaseState

data class DrawState(
    /** Название соревнования для шапки. */
    val competitionTitle: String = "",
    /** Участники с назначенными номерами и временем; пусто — жеребьёвки ещё не было. */
    val participants: List<OrienteeringParticipant> = emptyList(),
    /** Прошлая жеребьёвка ещё читается из БД — рано писать, что её не было. */
    val isLoading: Boolean = true,
    /** Группы с участниками, но без дистанции: пока они есть, жеребьёвка по дистанциям недоступна. */
    val groupsWithoutDistance: List<String> = emptyList(),
    /** Жеребьёвка, которая перезапишет уже проведённую и ждёт подтверждения; null — вопроса нет. */
    val pendingRedraw: DrawAction.Start? = null
) : BaseState

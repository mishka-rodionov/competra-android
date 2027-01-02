package com.competra.center.data.splits

import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.ui.BaseState

/**
 * Состояние экрана «Сплиты участника».
 *
 * @property runTitle Название захода; null — соревнование без заходов.
 * @property course Дистанция участника; null — группе не назначена или ещё не загружена с сервера.
 */
data class ParticipantSplitsState(
    val competitionTitle: String = "",
    val runTitle: String? = null,
    val participant: OrienteeringParticipant? = null,
    val result: OrienteeringResult? = null,
    val course: ParticipantCourse? = null
) : BaseState

package com.competra.center.data.read_card

import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.SplitTime

data class CheckResult(
    val status: ResultStatus,
    val message: String? = null,
    val validSplits: List<SplitTime> = emptyList(),
    val totalScore: Int? = null,
    val scorePenalty: Int = 0,
    /** Ошибок в отметке при политике «штраф» ([com.competra.domain.models.orienteering.MispunchPolicy.PENALTY]). */
    val mispunches: Int = 0,
    /** Штраф за ошибки, секунд — идёт в [com.competra.domain.models.orienteering.OrienteeringResult.penaltyTime]. */
    val penaltySeconds: Long = 0
)

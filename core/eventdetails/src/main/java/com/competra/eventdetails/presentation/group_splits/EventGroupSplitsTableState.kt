package com.competra.eventdetails.presentation.group_splits

import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.SplitsTable
import com.competra.ui.BaseState

data class EventGroupSplitsTableState(
    val groupTitle: String = "",
    val competitionTitle: String = "",
    val table: SplitsTable? = null,
    val direction: OrienteeringDirection = OrienteeringDirection.FORWARD,
    val byChoiceMode: ByChoiceMode = ByChoiceMode.DEFAULT,
    val isLoading: Boolean = true,
) : BaseState

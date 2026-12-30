package com.competra.center.di

import com.competra.center.data.interactors.OrienteeringCompetitionInteractor
import com.competra.center.presentation.draw.DrawViewModel
import com.competra.center.presentation.event_control.orienteering.OrienteeringEventControlViewModel
import com.competra.center.presentation.get_chip.GetOrienteeringChipViewModel
import com.competra.center.presentation.chip_issue.ChipIssueViewModel
import com.competra.center.presentation.chip_issue.IssuedChipsViewModel
import com.competra.center.presentation.runs.CompetitionRunsViewModel
import com.competra.center.presentation.group_splits.GroupSplitsTableViewModel
import com.competra.center.presentation.race_graph.RaceGraphViewModel
import com.competra.center.presentation.score_graph.ScoreGraphViewModel
import com.competra.center.presentation.main.CenterViewModel
import com.competra.center.presentation.orientiring_competition_create.OrienteeringCreatorViewModel
import com.competra.center.presentation.participant_list.ParticipantListViewModel
import com.competra.center.presentation.read_card.OrientReadCardViewModel
import com.competra.center.presentation.results.OrienteeringCompetitionResultsViewModel
import com.competra.center.presentation.splits.ParticipantSplitsViewModel
import com.competra.center.presentation.start_grid.StartGridViewModel
import com.competra.center.presentation.station_tools.StationToolsViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val centerModule = module {
    viewModelOf(::CenterViewModel)
    viewModelOf(::OrienteeringCreatorViewModel)
    // Не viewModelOf: у конструктора есть параметр по умолчанию (часы), который Koin искал бы в графе
    viewModel {
        OrienteeringEventControlViewModel(
            navigation = get(),
            orienteeringCompetitionInteractor = get(),
            serviceController = get(),
            startTimeRepository = get(),
            networkErrorRepository = get(),
            loadingRepository = get(),
            analytics = get(),
            participantLinkRepository = get(),
            networkAvailabilityRepository = get(),
            unassignedChipReadRepository = get()
        )
    }
    viewModelOf(::OrientReadCardViewModel)
    viewModelOf(::ParticipantListViewModel)
    viewModelOf(::DrawViewModel)
    viewModelOf(::OrienteeringCompetitionResultsViewModel)
    viewModelOf(::GetOrienteeringChipViewModel)
    viewModelOf(::ChipIssueViewModel)
    viewModelOf(::IssuedChipsViewModel)
    viewModelOf(::CompetitionRunsViewModel)
    viewModelOf(::ParticipantSplitsViewModel)
    viewModelOf(::GroupSplitsTableViewModel)
    viewModelOf(::RaceGraphViewModel)
    viewModelOf(::ScoreGraphViewModel)
    viewModelOf(::StartGridViewModel)
    viewModelOf(::StationToolsViewModel)
    factoryOf(::OrienteeringCompetitionInteractor)
}
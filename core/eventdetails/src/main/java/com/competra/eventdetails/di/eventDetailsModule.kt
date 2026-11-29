package com.competra.eventdetails.di

import com.competra.eventdetails.presentation.live_tracks.LiveTrackMapViewModel
import com.competra.eventdetails.presentation.live_tracks.LiveTracksViewModel
import com.competra.eventdetails.presentation.live_track_runner.LiveTrackRunnerViewModel
import com.competra.eventdetails.presentation.details.EventDetailsViewModel
import com.competra.eventdetails.presentation.group_splits.EventGroupSplitsTableViewModel
import com.competra.eventdetails.presentation.link_requests.CompetitionLinkRequestsViewModel
import com.competra.eventdetails.presentation.live_results.LiveResultsViewModel
import com.competra.eventdetails.presentation.participant_group.EventParticipantGroupViewModel
import com.competra.eventdetails.presentation.race_graph.EventRaceGraphViewModel
import com.competra.eventdetails.presentation.score_graph.EventScoreGraphViewModel
import com.competra.eventdetails.presentation.result_links.ResultLinksViewModel
import com.competra.eventdetails.presentation.results.EventResultsViewModel
import com.competra.eventdetails.presentation.train.TrainOnDistanceLauncher
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val eventDetailsModule = module {
    factoryOf(::TrainOnDistanceLauncher)
    viewModelOf(::EventDetailsViewModel)
    viewModelOf(::EventParticipantGroupViewModel)
    viewModelOf(::EventResultsViewModel)
    viewModelOf(::EventGroupSplitsTableViewModel)
    viewModelOf(::EventRaceGraphViewModel)
    viewModelOf(::EventScoreGraphViewModel)
    viewModelOf(::LiveResultsViewModel)
    viewModelOf(::LiveTrackRunnerViewModel)
    viewModelOf(::LiveTracksViewModel)
    viewModelOf(::LiveTrackMapViewModel)
    viewModelOf(::ResultLinksViewModel)
    viewModelOf(::CompetitionLinkRequestsViewModel)
}

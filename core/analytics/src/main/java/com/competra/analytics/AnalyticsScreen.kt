package com.competra.analytics

/**
 * Каталог экранов приложения для трекинга `screen_view`.
 *
 * Используем enum, а не строковые литералы в местах вызова, чтобы изменения
 * словаря шли через единый файл и компилятор проверял корректность.
 */
enum class AnalyticsScreen(val screenName: String) {
    // Events
    EventsList("events_list"),
    EventDetails("event_details"),
    EventParticipantGroup("event_participant_group"),
    EventResults("event_results"),
    EventLiveResults("event_live_results"),
    EventGroupSplitsTable("event_group_splits_table"),
    EventRaceGraph("event_race_graph"),
    EventLiveTrackRunner("event_live_track_runner"),
    EventLiveTracks("event_live_tracks"),
    EventLiveTrackMap("event_live_track_map"),
    /** Организатор: заявки на привязку вручную внесённых результатов к аккаунтам. */
    EventLinkRequests("event_link_requests"),

    // Center
    CenterHome("center_home"),
    CenterKindOfSport("center_kind_of_sport"),
    CreateCompetitionCommon("create_competition_common"),
    CreateCompetitionRegistration("create_competition_registration"),
    CreateCompetitionOrganizator("create_competition_organizator"),
    CreateCompetitionDistance("create_competition_distance"),
    CreateCompetitionGroups("create_competition_groups"),
    MapPicker("map_picker"),
    EventControl("event_control"),
    NfcReadCard("nfc_read_card"),
    ParticipantList("participant_list"),
    ParticipantDraw("participant_draw"),
    StartGrid("start_grid"),
    CenterResults("center_results"),
    ParticipantSplits("participant_splits"),
    GroupSplitsTable("group_splits_table"),
    RaceGraph("race_graph"),
    GetChip("get_chip"),
    NfcStationTools("nfc_station_tools"),
    /** Выдача чипов на старте (переиспользование чипов). */
    ChipIssue("chip_issue"),
    /** «Выданные чипы» — активные привязки. */
    IssuedChips("issued_chips"),
    /** Заходы лабиринта и сетка «группа × заход» (шаг мастера и управление). */
    CompetitionRuns("competition_runs"),

    // Profile
    ProfileHome("profile_home"),
    ProfileEditor("profile_editor"),
    AboutApp("about_app"),
    Auth("auth"),
    AuthCode("auth_code"),
    Registration("registration"),
    UserRegistrations("user_registrations"),
    ProfilePushPreferences("profile_push_preferences"),
    /** «Инструкции» — список гидов организатора на competra.ru. */
    ProfileGuides("profile_guides"),
    /** «Мои результаты в протоколах» — совпадает с веб-экраном `/profile/result-links`. */
    ProfileResultLinks("profile_result_links"),

    // Diary
    DiaryList("diary_list"),
    /** Календарь дневника — переключатель внутри `DiaryRoute`, шлётся при переключении, а не по маршруту. */
    DiaryCalendar("diary_calendar"),
    /** «Статистика» дневника. */
    DiaryStats("diary_stats"),
    DiaryForm("diary_form"),
    DiarySeason("diary_season"),
    DiaryBlockEditor("diary_block_editor"),
    DiaryWorkoutEditor("diary_workout_editor"),
    /** Импорт тренировки из файла FIT / GPX / TCX: выбор файла и экран проверки (этап 4а). */
    DiaryImport("diary_import"),
    /** Редактор плановой тренировки (план и факт, этап 2 `training-plan.md`). */
    DiaryPlannedSessionEditor("diary_planned_session_editor"),
    DiaryWorkoutDetail("diary_workout_detail"),
    /** «Какая тренировка?» — плитки видов спорта перед стартом записи. */
    DiaryWorkoutTypePicker("diary_workout_type_picker"),
    DiaryLiveTracking("diary_live_tracking"),
    DiaryWorkoutTrack("diary_workout_track"),
    /** «Мой пульсометр» — поиск и сохранение BLE-пульсометра. */
    DiarySensors("diary_sensors"),
    DiaryDeviceConnections("diary_device_connections"),
    DiaryDeviceConsent("diary_device_consent"),
    /** Тренировка азимута: выбор дистанции. */
    DiaryAzimuthCourses("diary_azimuth_courses"),
    /** Тренировка азимута: расстановка точек на карте. */
    DiaryAzimuthCourseEditor("diary_azimuth_course_editor"),
    /** Тренировка азимута: подготовка. */
    DiaryAzimuthSetup("diary_azimuth_setup"),
    /** Тренировка азимута: экран бега. */
    DiaryAzimuthSession("diary_azimuth_session"),
    /** Тренировка азимута: разбор. */
    DiaryAzimuthAnalysis("diary_azimuth_analysis"),

    // Clubs
    ClubsList("clubs_list"),
    ClubDetail("club_detail"),
    ClubCreate("club_create"),
    ClubJoinRequests("club_join_requests"),
    ClubMyJoinRequests("club_my_join_requests"),
    ClubTeamDetail("club_team_detail"),

    // Rating
    RatingsSearch("ratings_search"),
    RatingList("rating_list"),
    RatingCreate("rating_create"),
    RatingDetail("rating_detail"),
    RatingAddCompetition("rating_add_competition"),
    RatingGroupMapping("rating_group_mapping");

    companion object {
        /**
         * Сопоставляет route Compose Navigation (fully-qualified имя класса
         * sealed-route) с экраном из словаря.
         *
         * Compose Navigation 2.8 для type-safe маршрутов в `destination.route`
         * подставляет имя класса с параметрами, поэтому используем `contains`.
         */
        fun fromRoute(route: String?): AnalyticsScreen? {
            if (route.isNullOrBlank()) return null
            return when {
                route.contains("EventsRoute") -> EventsList
                route.contains("EventDetailsRoute") -> EventDetails
                route.contains("EventParticipantGroupRoute") -> EventParticipantGroup
                route.contains("EventResultsRoute") -> EventResults
                route.contains("LiveResultsRoute") -> EventLiveResults
                route.contains("EventSplitsTableRoute") -> EventGroupSplitsTable
                route.contains("EventRaceGraphRoute") -> EventRaceGraph
                route.contains("LiveTrackRunnerRoute") -> EventLiveTrackRunner
                route.contains("LiveTracksRoute") -> EventLiveTracks
                route.contains("LiveTrackMapRoute") -> EventLiveTrackMap
                route.contains("CompetitionLinkRequestsRoute") -> EventLinkRequests
                route.contains("ResultLinksRoute") -> ProfileResultLinks

                route.contains("CenterRoute") -> CenterHome
                route.contains("KindOfSportRoute") -> CenterKindOfSport
                route.contains("CommonCompetitionFieldRoute") -> CreateCompetitionCommon
                route.contains("RegistrationCompetitionFieldRoute") -> CreateCompetitionRegistration
                route.contains("OrganizatorCompetitionFieldRoute") -> CreateCompetitionOrganizator
                route.contains("CreateDistanceRoute") -> CreateCompetitionDistance
                route.contains("CreateParticipantGroupRoute") -> CreateCompetitionGroups
                route.contains("MapPickerRoute") -> MapPicker
                route.contains("OrienteeringEventControlRoute") -> EventControl
                route.contains("OrientReadCardRoute") -> NfcReadCard
                route.contains("ParticipantList") -> ParticipantList
                route.contains("StartGridRoute") -> StartGrid
                route.contains("DrawParticipants") -> ParticipantDraw
                route.contains("ParticipantResults") -> CenterResults
                route.contains("ParticipantSplitsRoute") -> ParticipantSplits
                route.contains("GroupSplitsTableRoute") -> GroupSplitsTable
                route.contains("GroupRaceGraphRoute") -> RaceGraph
                route.contains("GetOrienteeringChipRoute") -> GetChip
                route.contains("StationToolsRoute") -> NfcStationTools
                route.contains("ChipIssueRoute") -> ChipIssue
                route.contains("IssuedChipsRoute") -> IssuedChips
                route.contains("CompetitionRunsRoute") -> CompetitionRuns

                route.contains("MainProfileRoute") -> ProfileHome
                route.contains("ProfileEditorRoute") -> ProfileEditor
                route.contains("AboutAppRoute") -> AboutApp
                route.contains("AuthCodeRoute") -> AuthCode
                route.contains("AuthRoute") -> Auth
                route.contains("RegistrationRoute") -> Registration
                route.contains("UserRegistrationsRoute") -> UserRegistrations
                route.contains("PushPreferencesRoute") -> ProfilePushPreferences
                route.contains("GuidesRoute") -> ProfileGuides

                route.contains("WorkoutImportRoute") -> DiaryImport
                route.contains("PlannedSessionEditorRoute") -> DiaryPlannedSessionEditor
                route.contains("WorkoutEditorRoute") -> DiaryWorkoutEditor
                route.contains("WorkoutDetailRoute") -> DiaryWorkoutDetail
                route.contains("WorkoutTypePickerRoute") -> DiaryWorkoutTypePicker
                route.contains("LiveTrackingRoute") -> DiaryLiveTracking
                route.contains("WorkoutTrackRoute") -> DiaryWorkoutTrack
                route.contains("SensorsRoute") -> DiarySensors
                route.contains("DeviceConnectionsRoute") -> DiaryDeviceConnections
                route.contains("DeviceConsentRoute") -> DiaryDeviceConsent
                route.contains("AzimuthCoursesRoute") -> DiaryAzimuthCourses
                route.contains("AzimuthCourseEditorRoute") -> DiaryAzimuthCourseEditor
                route.contains("AzimuthSetupRoute") -> DiaryAzimuthSetup
                route.contains("AzimuthSessionRoute") -> DiaryAzimuthSession
                route.contains("AzimuthAnalysisRoute") -> DiaryAzimuthAnalysis
                route.contains("DiaryNavigation.StatsRoute") -> DiaryStats
                route.contains("DiaryNavigation.FormRoute") -> DiaryForm
                route.contains("BlockEditorRoute") -> DiaryBlockEditor
                route.contains("DiaryNavigation.SeasonRoute") -> DiarySeason
                route.contains("DiaryRoute") -> DiaryList

                route.contains("ClubsListRoute") -> ClubsList
                route.contains("ClubDetailRoute") -> ClubDetail
                route.contains("CreateClubRoute") -> ClubCreate
                route.contains("ClubJoinRequestsRoute") -> ClubJoinRequests
                route.contains("MyJoinRequestsRoute") -> ClubMyJoinRequests
                route.contains("TeamDetailRoute") -> ClubTeamDetail

                route.contains("RatingsSearchRoute") -> RatingsSearch
                route.contains("RatingListRoute") -> RatingList
                route.contains("CreateRatingRoute") -> RatingCreate
                route.contains("RatingDetailRoute") -> RatingDetail
                route.contains("AddCompetitionRoute") -> RatingAddCompetition
                route.contains("GroupMappingRoute") -> RatingGroupMapping

                else -> null
            }
        }
    }
}

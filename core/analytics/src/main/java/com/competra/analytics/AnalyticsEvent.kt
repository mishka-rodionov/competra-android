package com.competra.analytics

/**
 * Типобезопасный словарь продуктовых событий приложения.
 *
 * Каждый кейс — отдельное событие со своим именем и параметрами.
 * Имя события в AppMetrica совпадает с `eventName`, параметры передаются
 * картой `params` (snake_case-ключи).
 */
sealed class AnalyticsEvent(
    val eventName: String,
    val params: Map<String, Any?> = emptyMap(),
) {

    // region Auth / Registration

    /** Пользователь запросил отправку кода авторизации (param: домен email). */
    class AuthLoginRequested(emailDomain: String) :
        AnalyticsEvent("auth_login_requested", mapOf("email_domain" to emailDomain))

    /** Пользователь отправил полученный код на проверку. */
    data object AuthCodeSubmitted : AnalyticsEvent("auth_code_submitted")

    /** Успешная авторизация. */
    data object AuthLoginSuccess : AnalyticsEvent("auth_login_success")

    /** Нажато «Войти» на вкладке «Центр» (раздел организатора без входа в аккаунт). */
    data object CenterLoginClicked : AnalyticsEvent("center_login_clicked")

    enum class AuthFailureReason { INVALID_CODE, NETWORK, SERVER, UNKNOWN }

    /** Авторизация завершилась ошибкой. */
    class AuthLoginFailed(reason: AuthFailureReason) :
        AnalyticsEvent("auth_login_failed", mapOf("reason" to reason.name.lowercase()))

    /** Пользователь отправил форму регистрации. */
    data object RegistrationSubmitted : AnalyticsEvent("registration_submitted")

    /** Регистрация завершилась успехом. */
    data object RegistrationSuccess : AnalyticsEvent("registration_success")

    /** Пользователь вышел из аккаунта. */
    data object Logout : AnalyticsEvent("logout")

    // endregion

    // region Events (просмотр / участие)

    enum class EventSource { LIST, PUSH, DEEPLINK }

    /** Открыта карточка соревнования. */
    class EventOpened(eventId: String, source: EventSource) : AnalyticsEvent(
        "event_opened",
        mapOf("event_id" to eventId, "source" to source.name.lowercase()),
    )

    /** Применён фильтр в списке соревнований. */
    class EventFilterApplied(filters: Map<String, Any?>) :
        AnalyticsEvent("event_filter_applied", filters)

    /** Нажата кнопка «зарегистрироваться» в карточке соревнования. */
    class EventRegisterClicked(eventId: String) :
        AnalyticsEvent("event_register_clicked", mapOf("event_id" to eventId))

    /** Откуда взялась подпись команды при регистрации на соревнование. */
    enum class RegistrationTeamSource {
        /** Клубная команда пользователя. */
        CLUB_TEAM,

        /** Клуб пользователя без команды. */
        CLUB,

        /** Подпись из протокола соревнования. */
        PROTOCOL,

        /** Свободный текст. */
        CUSTOM,

        /** Команда не указана. */
        NONE
    }

    /** Пользователь успешно зарегистрировался на соревнование. */
    class EventRegistered(eventId: String, teamSource: RegistrationTeamSource) : AnalyticsEvent(
        "event_registered",
        mapOf("event_id" to eventId, "team_source" to teamSource.name.lowercase()),
    )

    /** Пользователь отменил свою регистрацию на соревнование (после подтверждения и ответа сервера). */
    class EventRegistrationCancelled(eventId: String) :
        AnalyticsEvent("event_registration_cancelled", mapOf("event_id" to eventId))

    /** Открыт экран live-результатов. */
    class EventLiveResultsOpened(eventId: String) :
        AnalyticsEvent("event_live_results_opened", mapOf("event_id" to eventId))

    // endregion

    // region Live track (онлайн-трекинг бегуна)

    /** Откуда бегун включил онлайн-трек. */
    enum class LiveTrackStartSource { DETAILS, TODAY_CARD }

    /**
     * Бегун включил онлайн-трекинг (или продолжил уже идущую запись — [isResumed]); [offline] —
     * в момент включения не было сети, трек уйдёт на сервер позже.
     */
    class LiveTrackStarted(
        competitionId: String,
        isResumed: Boolean,
        source: LiveTrackStartSource,
        offline: Boolean
    ) : AnalyticsEvent(
        "live_track_started",
        mapOf(
            "competition_id" to competitionId,
            "is_resumed" to isResumed,
            "source" to source.name.lowercase(),
            "offline" to offline
        ),
    )

    /** Сервер не принял трек, записанный на телефоне (не зарегистрирован, трек старше 48 ч…). */
    class LiveTrackRejected(competitionId: String, httpCode: Int) : AnalyticsEvent(
        "live_track_rejected",
        mapOf("competition_id" to competitionId, "http_code" to httpCode),
    )

    /** Зритель открыл онлайн-треки соревнования (кнопка на деталях события). */
    class EventLiveTracksOpened(eventId: String) :
        AnalyticsEvent("event_live_tracks_opened", mapOf("event_id" to eventId))

    /** В каком режиме открыта карта треков: пока идут участники или архив после финиша. */
    enum class LiveTrackMapMode { LIVE, ARCHIVE }

    /** Зритель открыл карту треков дистанции. */
    class LiveTrackMapOpened(competitionId: String, distanceId: Long, mode: LiveTrackMapMode) : AnalyticsEvent(
        "live_track_map_opened",
        mapOf("competition_id" to competitionId, "distance_id" to distanceId, "mode" to mode.name.lowercase()),
    )

    /** Почему закончилась запись трека. */
    enum class LiveTrackStopReason { MANUAL, RESULT_SAVED, CONTROL_TIME, INACTIVITY, SESSION_LOST }

    /** Запись онлайн-трека закончилась (бегун остановил, сервер закрыл по результату/таймауту). */
    class LiveTrackStopped(competitionId: String, reason: LiveTrackStopReason, durationMin: Int) : AnalyticsEvent(
        "live_track_stopped",
        mapOf("competition_id" to competitionId, "reason" to reason.name.lowercase(), "duration_min" to durationMin),
    )

    // endregion

    // region Create competition (центр)

    /** Начато создание соревнования. */
    class CreateCompetitionStarted(kindOfSport: String) :
        AnalyticsEvent("create_competition_started", mapOf("kind_of_sport" to kindOfSport))

    enum class CreateCompetitionStep { COMMON, REGISTRATION, ORGANIZATOR, DISTANCE, GROUPS }

    /** Завершён очередной шаг мастера создания. */
    class CreateCompetitionStepCompleted(step: CreateCompetitionStep) : AnalyticsEvent(
        "create_competition_step_completed",
        mapOf("step" to step.name.lowercase()),
    )

    /** В мастере создания импортированы дистанции из IOF XML (Mapper). */
    class CreateCompetitionCoursesImported(coursesCount: Int) : AnalyticsEvent(
        "create_competition_courses_imported",
        mapOf("courses_count" to coursesCount),
    )

    /** В мастере создания добавлены группы из стандартного набора. */
    class CreateCompetitionStandardGroupsAdded(groupsCount: Int) : AnalyticsEvent(
        "create_competition_standard_groups_added",
        mapOf("groups_count" to groupsCount),
    )

    /**
     * Мастер создания соревнования прошёл до конца.
     * [format] — forward / marking / by_choice_score / by_choice_min_controls;
     * [teamScoring] — none / groups / both (командный зачёт только в группах или ещё и общие).
     */
    class CreateCompetitionFinished(
        competitionId: String,
        kindOfSport: String,
        format: String,
        teamScoring: String,
        isFinishRegistration: Boolean,
        mixedFormat: Boolean,
        discipline: String = "classic",
        runsCount: Int = 0,
        chipReuse: Boolean = false,
        mispunchPolicy: String = "disqualify",
    ) : AnalyticsEvent(
        "create_competition_finished",
        mapOf(
            "competition_id" to competitionId,
            "kind_of_sport" to kindOfSport,
            "format" to format,
            "team_scoring" to teamScoring,
            "is_finish_registration" to isFinishRegistration,
            "mixed_format" to mixedFormat,
            "discipline" to discipline,
            "runs_count" to runsCount,
            "chip_reuse" to chipReuse,
            "mispunch_policy" to mispunchPolicy,
        ),
    )

    /** Пользователь подтвердил удаление соревнования. */
    class CompetitionDeleted(competitionId: String) :
        AnalyticsEvent("competition_deleted", mapOf("competition_id" to competitionId))

    /** Организатор подтвердил досрочное завершение регистрации на соревнование. */
    class RegistrationCloseClicked(competitionId: String) :
        AnalyticsEvent("registration_close_clicked", mapOf("competition_id" to competitionId))

    /** Открыт экран «Стартовая решётка» (помощь судье на старте). */
    class CenterStartGridOpened(competitionId: String) :
        AnalyticsEvent("center_start_grid_opened", mapOf("competition_id" to competitionId))

    // endregion

    // region NFC / чипы

    enum class NfcCardType { MIFARE_CLASSIC, MIFARE_ULTRALIGHT, PARTICIPANT, MASTER, UNKNOWN }

    /** Зафиксирована попытка чтения NFC-чипа. */
    class NfcChipReadAttempted(cardType: NfcCardType) : AnalyticsEvent(
        "nfc_chip_read_attempted",
        mapOf("card_type" to cardType.name.lowercase()),
    )

    /** Успешное чтение чипа. */
    data object NfcChipReadSuccess : AnalyticsEvent("nfc_chip_read_success")

    /** Чтение чипа завершилось ошибкой. */
    class NfcChipReadFailed(reason: String) :
        AnalyticsEvent("nfc_chip_read_failed", mapOf("reason" to reason))

    /** Чип привязан к участнику. */
    data object NfcChipAssigned : AnalyticsEvent("nfc_chip_assigned")

    /**
     * Чип считан на экране «Станции и чипы» (вне соревнования) — на вкладке «Считать» или
     * приложен без подготовленной записи на других вкладках.
     *
     * @param isClean для чипа участника — нет ни одной отметки; для мастер-карты — `null`.
     */
    class NfcChipInspected(cardType: NfcCardType, isClean: Boolean?) : AnalyticsEvent(
        "nfc_chip_inspected",
        buildMap {
            put("card_type", cardType.name.lowercase())
            if (isClean != null) put("is_clean", isClean)
        },
    )

    /** Операция записи чипа участника на экране «Станции и чипы». */
    enum class NfcChipWriteOperation { CLEAR, WRITE_NUMBER }

    /**
     * Чип участника успешно очищен или на него записан номер (экран «Станции и чипы»).
     *
     * @param batch запись в пакетном режиме («подряд»).
     */
    class NfcChipWritten(operation: NfcChipWriteOperation, batch: Boolean) : AnalyticsEvent(
        "nfc_chip_written",
        mapOf("operation" to operation.name.lowercase(), "batch" to batch),
    )

    /** Способ добавления участника; HISTORY — выбран из подсказок по прошлым соревнованиям организатора. */
    enum class ParticipantAddMethod { MANUAL, HISTORY, NFC, IMPORT }

    /**
     * Добавлен участник в соревнование.
     * @param outOfCompetition участник сразу добавлен вне конкурса (ВК).
     */
    class ParticipantAdded(method: ParticipantAddMethod, outOfCompetition: Boolean = false) :
        AnalyticsEvent(
            "participant_added",
            mapOf("method" to method.name.lowercase(), "out_of_competition" to outOfCompetition)
        )

    /** Откуда организатор поменял отметку «Вне конкурса». */
    enum class OutOfCompetitionSource { PARTICIPANT_LIST, FINISH_READ }

    /** Организатор поставил или снял отметку «Вне конкурса» у существующего участника. */
    class ParticipantOutOfCompetitionChanged(enabled: Boolean, source: OutOfCompetitionSource) :
        AnalyticsEvent(
            "participant_out_of_competition_changed",
            mapOf("enabled" to enabled, "source" to source.name.lowercase())
        )

    /** К кому привязано считывание незнакомого чипа в режиме «Регистрация на финише». */
    enum class FinishReadTarget { NEW_PARTICIPANT, EXISTING_PARTICIPANT }

    /** Откуда разобрано считывание: сразу после считывания или из очереди неразобранных. */
    enum class FinishReadSource { ON_READ, QUEUE }

    /** Считывание незнакомого чипа привязано к участнику (режим «Регистрация на финише»). */
    class FinishReadAssigned(target: FinishReadTarget, source: FinishReadSource) : AnalyticsEvent(
        "finish_read_assigned",
        mapOf("target" to target.name.lowercase(), "source" to source.name.lowercase())
    )

    /** Статус, выставляемый организатором вручную. */
    enum class ManualResultStatus { FINISHED, DSQ }

    /** Организатор вручную снял или засчитал результат (режим «Регистрация на финише»). */
    class ResultStatusChangedManually(status: ManualResultStatus) :
        AnalyticsEvent("result_status_changed_manually", mapOf("status" to status.name.lowercase()))

    /** Организатор исправил участника на экране считывания (режим «Регистрация на финише»). */
    class FinishParticipantEdited(groupChanged: Boolean) :
        AnalyticsEvent("finish_participant_edited", mapOf("group_changed" to groupChanged))

    /** Организатор отвязал чип от участника — считывание вернулось в неразобранные. */
    class FinishChipUnlinked(participantDeleted: Boolean) :
        AnalyticsEvent("finish_chip_unlinked", mapOf("participant_deleted" to participantDeleted))

    // --- Переиспользование чипов и лабиринт (docs/specs/chip-reuse.md, labyrinth.md) ---

    /** Где чип привязан к участнику. */
    enum class ChipIssueWhere { START, FINISH, MANUAL }

    /**
     * Чип выдан участнику (режим переиспользования чипов). Номер чипа и ФИО не передаём.
     *
     * @param reassigned чип был у другого участника — его привязка закрыта.
     */
    class ChipIssued(where: ChipIssueWhere, reassigned: Boolean) : AnalyticsEvent(
        "chip_issued",
        mapOf("where" to where.name.lowercase(), "reassigned" to reassigned)
    )

    /** Почему чип освобождён. */
    enum class ChipReleaseReason { READ, MANUAL }

    /** Чип освобождён: результат сохранён или организатор нажал «Освободить». */
    class ChipReleased(reason: ChipReleaseReason) :
        AnalyticsEvent("chip_released", mapOf("reason" to reason.name.lowercase()))

    /** Чип считан повторно: новых отметок нет, показан уже сохранённый результат. */
    data object ChipRereadDetected : AnalyticsEvent("chip_reread_detected")

    /** Где обнаружен неочищенный чип. */
    enum class ChipCheckWhere { START, FINISH }

    /** На чипе остались отметки предыдущего участника. */
    class ChipNotClearedWarning(where: ChipCheckWhere) :
        AnalyticsEvent("chip_not_cleared_warning", mapOf("where" to where.name.lowercase()))

    /** Откуда переключили заход лабиринта. */
    enum class RunSwitchSource { READ, ISSUE }

    /** Организатор вручную переключил заход на экране считывания или выдачи чипов. */
    class LabyrinthRunSwitched(source: RunSwitchSource) :
        AnalyticsEvent("labyrinth_run_switched", mapOf("source" to source.name.lowercase()))

    /** Организатор добавил в группу сразу несколько людей из прошлых соревнований. */
    class ParticipantsBulkAdded(participantsCount: Int) :
        AnalyticsEvent("participants_bulk_added", mapOf("participants_count" to participantsCount))

    /** Организатор отметил участника как «Не стартовал» (DNS) — после старта вместо удаления. */
    class ParticipantDnsMarked(competitionId: String) :
        AnalyticsEvent("participant_dns_marked", mapOf("competition_id" to competitionId))

    /** Режим проведённой жеребьёвки. */
    enum class DrawMode { GENERAL, GROUP, DISTANCE }

    /**
     * Выполнена жеребьёвка.
     *
     * @param participantsCount число распределённых участников.
     * @param mode режим жеребьёвки.
     * @param corridors число стартовых коридоров (только для [DrawMode.DISTANCE], иначе `null`).
     * @param gap минимальный зазор между стартами одной дистанции в интервалах
     *   (только для [DrawMode.DISTANCE], иначе `null`).
     * @param isRedraw жеребьёвка проведена заново поверх прежней.
     */
    class ParticipantDrawn(
        participantsCount: Int,
        mode: DrawMode,
        isRedraw: Boolean,
        corridors: Int? = null,
        gap: Int? = null,
    ) : AnalyticsEvent(
        "participant_drawn",
        mapOf(
            "participants_count" to participantsCount,
            "mode" to mode.name.lowercase(),
            "is_redraw" to isRedraw,
            "corridors" to corridors,
            "gap" to gap,
        ),
    )

    // endregion

    // region Results

    /** Просмотр результатов соревнования. */
    class ResultsViewed(eventId: String) :
        AnalyticsEvent("results_viewed", mapOf("event_id" to eventId))

    /** Время отметки на КП отредактировано вручную при считывании чипа. */
    data object SplitEditSaved : AnalyticsEvent("split_edit_saved")

    /** Отметка на КП удалена вручную при считывании чипа. */
    data object SplitDeleted : AnalyticsEvent("split_deleted")

    /** Открыта таблица сплитов всей группы. */
    class GroupSplitsTableOpened(groupId: Long, competitionId: String) : AnalyticsEvent(
        "group_splits_table_opened",
        mapOf("group_id" to groupId, "competition_id" to competitionId),
    )

    /** Открыт график отставания от лидера (race graph) по группе. */
    class RaceGraphOpened(groupId: Long, competitionId: String) : AnalyticsEvent(
        "race_graph_opened",
        mapOf("group_id" to groupId, "competition_id" to competitionId),
    )

    /** Открыт командный зачёт в результатах (переключатель «Командный»). */
    class TeamStandingsOpened(competitionId: String) :
        AnalyticsEvent("team_standings_opened", mapOf("competition_id" to competitionId))

    /** Открыт график набора очков во времени (score graph, BY_CHOICE) по группе. */
    class ScoreGraphOpened(groupId: Long, competitionId: String) : AnalyticsEvent(
        "score_graph_opened",
        mapOf("group_id" to groupId, "competition_id" to competitionId),
    )

    /** Организатор подтвердил публикацию результатов участникам (resultsStatus → OFFICIAL). */
    class ResultsPublishClicked(competitionId: String) :
        AnalyticsEvent("results_publish_clicked", mapOf("competition_id" to competitionId))

    // endregion

    // region Profile

    /** Открыт редактор профиля. */
    data object ProfileEditStarted : AnalyticsEvent("profile_edit_started")

    /** Сохранены изменения в профиле. */
    data object ProfileEditSaved : AnalyticsEvent("profile_edit_saved")

    /**
     * В профиле сохранены ЧСС макс / покоя (изменилось хотя бы одно значение). Сами значения пульса
     * не передаются — это данные о здоровье.
     */
    class ProfileHeartRateSaved(hasMaxHeartRate: Boolean, hasRestingHeartRate: Boolean) : AnalyticsEvent(
        "profile_heart_rate_saved",
        mapOf("has_max_heart_rate" to hasMaxHeartRate, "has_resting_heart_rate" to hasRestingHeartRate),
    )

    enum class PushCategory { RESULTS_PUBLISHED, COMPETITION_START, DAY_BEFORE_REMINDER }

    /** Пользователь переключил тумблер категории push-уведомлений в профиле. */
    class ProfilePushCategoryToggled(category: PushCategory, enabled: Boolean) : AnalyticsEvent(
        "profile_push_category_toggled",
        mapOf("category" to category.name.lowercase(), "enabled" to enabled),
    )

    /** Пользователь подтвердил удаление аккаунта. */
    data object AccountDeletionRequested : AnalyticsEvent("account_deletion_requested")

    /** Аккаунт успешно удалён на сервере. */
    data object AccountDeletionSucceeded : AnalyticsEvent("account_deletion_succeeded")

    /** Сервер отклонил удаление аккаунта (например, пользователь — организатор соревнований). */
    class AccountDeletionFailed(reason: String) :
        AnalyticsEvent("account_deletion_failed", mapOf("reason" to reason))

    // endregion

    // region Onboarding

    enum class OnboardingSource { FIRST_LAUNCH, SETTINGS }

    /** Показан онбординг. */
    class OnboardingStarted(source: OnboardingSource) : AnalyticsEvent(
        "onboarding_started",
        mapOf("source" to source.name.lowercase()),
    )

    /** Онбординг пропущен пользователем. */
    class OnboardingSkipped(slideIndex: Int) :
        AnalyticsEvent("onboarding_skipped", mapOf("slide_index" to slideIndex))

    /** Онбординг пройден до конца. */
    data object OnboardingCompleted : AnalyticsEvent("onboarding_completed")

    // endregion

    // region Diary (тренировочный дневник)

    enum class DiarySportType { RUNNING, CYCLING, SKIING, ORIENTEERING, STRENGTH, WALKING_HIKING, OTHER }
    enum class DiaryWorkoutStatus { PLANNED, COMPLETED }
    enum class DiaryTrainingKind { REGULAR, AZIMUTH }

    /**
     * На экране «Какая тренировка?» выбрана тренировка: плитка вида спорта, а для ориентирования —
     * вариант в шторке («Обычная» / «Тренировка азимута»).
     */
    class DiaryWorkoutTypeSelected(sportType: DiarySportType, trainingKind: DiaryTrainingKind) : AnalyticsEvent(
        "diary_workout_type_selected",
        mapOf(
            "sport_type" to sportType.name.lowercase(),
            "training_kind" to trainingKind.name.lowercase(),
        ),
    )

    /**
     * Сохранена тренировка (создание или редактирование, ручной ввод или планирование).
     *
     * @param isNew true — создание новой записи, false — редактирование существующей.
     * @param hasHeartRate В тренировке есть пульс с пульсометра.
     */
    class DiaryWorkoutSaved(
        sportType: DiarySportType,
        status: DiaryWorkoutStatus,
        isNew: Boolean,
        hasHeartRate: Boolean = false,
    ) : AnalyticsEvent(
        "diary_workout_saved",
        mapOf(
            "sport_type" to sportType.name.lowercase(),
            "status" to status.name.lowercase(),
            "is_new" to isNew,
            "has_heart_rate" to hasHeartRate,
        ),
    )

    /** Тренировка удалена из дневника. */
    class DiaryWorkoutDeleted(sportType: DiarySportType) :
        AnalyticsEvent("diary_workout_deleted", mapOf("sport_type" to sportType.name.lowercase()))

    // ====== План и факт (training-plan.md, этап 2). Тексты заданий и пульс не передаются. ======

    /** Тип тренировки (`WorkoutType`). */
    enum class DiaryWorkoutType { EASY, LONG, TEMPO, INTERVALS, TECHNIQUE, STRENGTH, RECOVERY, RACE, OTHER }

    /** Откуда открыт редактор плановой: «Запланировать на этот день» в календаре или кнопка в списке / карточке. */
    enum class DiaryPlannedSessionSource { CALENDAR_DAY, EDITOR }

    /** Сохранена плановая тренировка. */
    class DiaryPlannedSessionSaved(
        sportType: DiarySportType,
        workoutType: DiaryWorkoutType,
        isNew: Boolean,
        hasTargetIntensity: Boolean,
        source: DiaryPlannedSessionSource,
    ) : AnalyticsEvent(
        "diary_planned_session_saved",
        mapOf(
            "sport_type" to sportType.name.lowercase(),
            "workout_type" to workoutType.name.lowercase(),
            "is_new" to isNew,
            "has_target_intensity" to hasTargetIntensity,
            "source" to source.name.lowercase(),
        ),
    )

    /** «Начать» на карточке плановой. */
    class DiaryPlannedSessionStarted(sportType: DiarySportType, workoutType: DiaryWorkoutType) : AnalyticsEvent(
        "diary_planned_session_started",
        mapOf("sport_type" to sportType.name.lowercase(), "workout_type" to workoutType.name.lowercase()),
    )

    /** Как тренировка привязана к плану; IMPORT — вопрос «Это тренировка по плану?» на экране проверки импорта файла. */
    enum class DiaryPlanLinkSource { STARTED_FROM_PLAN, SAVE_PROMPT, DETAIL, IMPORT }

    /** Тренировка привязана к плановой. */
    class DiaryWorkoutLinkedToPlan(source: DiaryPlanLinkSource) :
        AnalyticsEvent("diary_workout_linked_to_plan", mapOf("source" to source.name.lowercase()))

    /** Где поставлен RPE: шторка после live-тренировки, поле в редакторе / карточке или экран проверки импорта файла. */
    enum class DiaryRpeSource { AFTER_SAVE, EDITOR, IMPORT }

    /** Поставлен RPE (субъективная оценка 1–10, не данные о здоровье). */
    class DiaryWorkoutRpeSet(rpe: Int, source: DiaryRpeSource) :
        AnalyticsEvent("diary_workout_rpe_set", mapOf("rpe" to rpe, "source" to source.name.lowercase()))

    /**
     * Показана шторка RPE для тренировки-старта, которую сервер создал из результатов соревнования (этап 3в).
     * Сама оценка уходит обычным [DiaryWorkoutRpeSet] с `source = after_save`.
     */
    data object DiaryRaceWorkoutRpePrompted : AnalyticsEvent("diary_race_workout_rpe_prompted")

    /** Формат импортированного файла тренировки (этап 4а). */
    enum class DiaryImportFormat { FIT, GPX, TCX }

    /** Производитель или сервис из файла тренировки; OTHER — указан, но незнакомый. */
    enum class DiaryImportSourceApp { GARMIN, POLAR, SUUNTO, COROS, WAHOO, STRAVA, OTHER }

    /**
     * Сохранена тренировка из файла FIT / GPX / TCX (этап 4а): новая или заменой трека и пульса у дубля. Трек, пульс
     * и время в параметры не передаются.
     *
     * @param sourceApp Производитель из файла; `null` — в файле не указан (параметр не передаётся).
     * @param isDuplicateReplace «Заменить трек и пульс из файла» у найденного дубля.
     */
    class DiaryWorkoutImported(
        format: DiaryImportFormat,
        sourceApp: DiaryImportSourceApp?,
        isDuplicateReplace: Boolean,
        hasHeartRate: Boolean,
    ) : AnalyticsEvent(
        "diary_workout_imported",
        buildMap {
            put("format", format.name.lowercase())
            sourceApp?.let { put("source_app", it.name.lowercase()) }
            put("is_duplicate_replace", isDuplicateReplace)
            put("has_heart_rate", hasHeartRate)
        },
    )

    // ====== «Часы и сервисы» (спека watch-sync.md, раздел 11) ======

    /** Канал получения тренировок с часов. */
    enum class DiaryDeviceProvider { HEALTH_CONNECT, POLAR }

    /** Кто отключил канал: спортсмен или производитель (отозвал доступ). */
    enum class DiaryDeviceDisconnectedBy { USER, PROVIDER }

    /** Сколько новых тренировок принесла синхронизация: 1 / 2–5 / > 5. */
    enum class DiaryDeviceWorkoutsCount(val value: String) {
        ONE("1"), FEW("2-5"), MANY(">5");

        companion object {
            /** Корзина по числу тренировок (≥ 1). */
            fun of(count: Int): DiaryDeviceWorkoutsCount = when {
                count <= 1 -> ONE
                count <= 5 -> FEW
                else -> MANY
            }
        }
    }

    /** Приложение-источник тренировок с часов. */
    enum class DiaryDeviceSourceApp { GARMIN, POLAR, SAMSUNG, OTHER }

    /** Почему синхронизация канала не прошла. */
    enum class DiaryDeviceSyncFailReason { NO_PERMISSION, ROUTE_CONSENT, TOKEN_REVOKED, NETWORK, PARSE_ERROR }

    /** Канал подключён. */
    class DiaryDeviceConnected(provider: DiaryDeviceProvider) :
        AnalyticsEvent("diary_device_connected", mapOf("provider" to provider.name.lowercase()))

    /** Канал отключён. */
    class DiaryDeviceDisconnected(provider: DiaryDeviceProvider, by: DiaryDeviceDisconnectedBy) : AnalyticsEvent(
        "diary_device_disconnected",
        mapOf("provider" to provider.name.lowercase(), "by" to by.name.lowercase()),
    )

    /** Синхронизация канала прошла и принесла новые тренировки. Значения пульса, координаты и содержимое не передаются. */
    class DiaryDeviceSyncFinished(
        provider: DiaryDeviceProvider,
        workoutsCount: DiaryDeviceWorkoutsCount,
        sourceApp: DiaryDeviceSourceApp,
    ) : AnalyticsEvent(
        "diary_device_sync_finished",
        mapOf(
            "provider" to provider.name.lowercase(),
            "workouts_count" to workoutsCount.value,
            "source_app" to sourceApp.name.lowercase(),
        ),
    )

    /** Синхронизация канала не прошла (один раз на смену причины, не на каждую фоновую попытку). */
    class DiaryDeviceSyncFailed(provider: DiaryDeviceProvider, reason: DiaryDeviceSyncFailReason) : AnalyticsEvent(
        "diary_device_sync_failed",
        mapOf("provider" to provider.name.lowercase(), "reason" to reason.name.lowercase()),
    )

    /** «Объединить» в карточке тренировки телефона с тренировкой с часов. */
    class DiaryDeviceWorkoutsMerged(provider: DiaryDeviceProvider) :
        AnalyticsEvent("diary_device_workouts_merged", mapOf("provider" to provider.name.lowercase()))

    /** Длина истории тренировок при открытии «Формы»: < 42 дней, 42–180, > 180. */
    enum class DiaryFormHistory(val value: String) { SHORT("<42"), MEDIUM("42-180"), LONG(">180") }

    /** Открыта «Форма» (этап 3б). Значения формы не передаются — только корзина длины истории. */
    class DiaryFormOpened(history: DiaryFormHistory) :
        AnalyticsEvent("diary_form_opened", mapOf("history_days" to history.value))

    /** Сохранён сезон (этап 3а). */
    class DiarySeasonSaved(isNew: Boolean) : AnalyticsEvent("diary_season_saved", mapOf("is_new" to isNew))

    /** Фаза блока плана для параметров. */
    enum class DiaryTrainingPhase { BASE, BUILD, PEAK, RACE, RECOVERY, TRANSITION }

    /** Сохранён блок плана (этап 3а). Название и заметки не передаются. */
    class DiaryBlockSaved(
        phase: DiaryTrainingPhase,
        weeksCount: Int,
        hasTargetVolume: Boolean,
        hasZoneTarget: Boolean,
        isNew: Boolean,
    ) : AnalyticsEvent(
        "diary_block_saved",
        mapOf(
            "phase" to phase.name.lowercase(),
            "weeks_count" to weeksCount,
            "has_target_volume" to hasTargetVolume,
            "has_zone_target" to hasZoneTarget,
            "is_new" to isNew,
        )
    )

    /** Причина пропуска плановой. */
    enum class DiarySkipReason { ILLNESS, INJURY, FATIGUE, WEATHER, WORK, FAMILY, OTHER }

    /** «Пропущу» на плановой (этап 3г). Заметка не передаётся. */
    class DiaryPlannedSessionSkipped(reason: DiarySkipReason) :
        AnalyticsEvent("diary_planned_session_skipped", mapOf("reason" to reason.name.lowercase()))

    /** Как скопирована неделя или применён шаблон: заменить план недели или добавить к нему. */
    enum class DiaryWeekCopyMode { REPLACE, APPEND }

    /** Скопирована неделя плана (этап 3д). */
    class DiaryWeekCopied(mode: DiaryWeekCopyMode, sessionsCount: Int) :
        AnalyticsEvent("diary_week_copied", mapOf("mode" to mode.name.lowercase(), "sessions_count" to sessionsCount))

    /** Куда применён шаблон недели. */
    enum class DiaryTemplateTarget { WEEK, BLOCK }

    /** Применён шаблон недели — к неделе или ко всем неделям блока (этап 3д). */
    class DiaryTemplateApplied(target: DiaryTemplateTarget, sessionsCount: Int) :
        AnalyticsEvent(
            "diary_template_applied",
            mapOf("target" to target.name.lowercase(), "sessions_count" to sessionsCount)
        )

    /** Вид «Дневника»: список по неделям или месячный календарь. */
    enum class DiaryViewMode { LIST, CALENDAR }

    /** Длина периода «Статистики». */
    enum class DiaryStatsPeriod { WEEK, MONTH, YEAR }

    /** Переключено «Список | Календарь» в «Дневнике». */
    class DiaryViewModeChanged(mode: DiaryViewMode) :
        AnalyticsEvent("diary_view_mode_changed", mapOf("mode" to mode.name.lowercase()))

    /** В «Статистике» выбран период «Неделя | Месяц | Год» (листание стрелками событие не шлёт). */
    class DiaryStatsPeriodChanged(period: DiaryStatsPeriod) :
        AnalyticsEvent("diary_stats_period_changed", mapOf("period" to period.name.lowercase()))

    enum class DiarySensorType { HEART_RATE }
    enum class DiarySensorManufacturer { POLAR, GARMIN, WAHOO, COOSPO, MAGENE, OTHER }
    enum class DiarySensorPairFailReason { BLUETOOTH_OFF, NO_PERMISSION, NOT_FOUND, CONNECTION_FAILED }

    // Адрес, серийный номер датчика и значения пульса в параметры не передаются.

    /** Нажато «Найти пульсометр» / «Заменить». */
    data object DiarySensorSearchStarted : AnalyticsEvent("diary_sensor_search_started")

    /** Датчик сохранён в «Мой пульсометр». */
    class DiarySensorPaired(
        sensorType: DiarySensorType,
        manufacturer: DiarySensorManufacturer,
        isReplacement: Boolean,
    ) : AnalyticsEvent(
        "diary_sensor_paired",
        mapOf(
            "sensor_type" to sensorType.name.lowercase(),
            "manufacturer" to manufacturer.name.lowercase(),
            "is_replacement" to isReplacement,
        ),
    )

    /** Поиск или тестовое подключение не удались. */
    class DiarySensorPairFailed(reason: DiarySensorPairFailReason) :
        AnalyticsEvent("diary_sensor_pair_failed", mapOf("reason" to reason.name.lowercase()))

    /** Датчик удалён. */
    class DiarySensorRemoved(sensorType: DiarySensorType) :
        AnalyticsEvent("diary_sensor_removed", mapOf("sensor_type" to sensorType.name.lowercase()))

    /** Один раз в конце тренировки, если связь с датчиком рвалась. */
    class DiarySensorDisconnected(disconnectsCount: Int) :
        AnalyticsEvent("diary_sensor_disconnected", mapOf("disconnects_count" to disconnectsCount))

    // Тренировка азимута. Координаты, промахи и отклонения в параметры не передаются
    // (точные координаты — PII, см. docs/skills/analytics-events.md).

    enum class DiaryAzimuthCourseSource { COMPETITION_DISTANCE, MANUAL, WEB_IMPORT, IOF_IMPORT }
    enum class DiaryAzimuthMode { BLIND, CORRIDOR, COACH }
    enum class DiaryAzimuthCueChannel { SOUND, VIBRATION, VOICE }

    /** Сохранена тренировочная дистанция. */
    class DiaryAzimuthCourseCreated(source: DiaryAzimuthCourseSource, pointsCount: Int, hasMap: Boolean) :
        AnalyticsEvent(
            "diary_azimuth_course_created",
            mapOf("source" to source.name.lowercase(), "points_count" to pointsCount, "has_map" to hasMap),
        )

    /** Нажато «Начать» на подготовке азимутной тренировки. */
    class DiaryAzimuthStarted(
        mode: DiaryAzimuthMode,
        corridorMeters: Int,
        legsCount: Int,
        cueChannel: DiaryAzimuthCueChannel
    ) :
        AnalyticsEvent(
            "diary_azimuth_started",
            mapOf(
                "mode" to mode.name.lowercase(),
                "corridor_m" to corridorMeters,
                "legs_count" to legsCount,
                "cue_channel" to cueChannel.name.lowercase(),
            ),
        )

    /** Азимутная тренировка завершена и сохранена (вручную или после финиша). */
    class DiaryAzimuthFinished(
        mode: DiaryAzimuthMode,
        legsTotal: Int,
        legsCompleted: Int,
        legsSkipped: Int,
        hasPoorGps: Boolean
    ) :
        AnalyticsEvent(
            "diary_azimuth_finished",
            mapOf(
                "mode" to mode.name.lowercase(),
                "legs_total" to legsTotal,
                "legs_completed" to legsCompleted,
                "legs_skipped" to legsSkipped,
                "has_poor_gps" to hasPoorGps,
            ),
        )

    // endregion

    // region Clubs

    /** Создан новый клуб. */
    class ClubCreated(clubId: String) :
        AnalyticsEvent("club_created", mapOf("club_id" to clubId))

    /** Изменены настройки клуба (название/описание/приём заявок). */
    class ClubUpdated(clubId: String) :
        AnalyticsEvent("club_updated", mapOf("club_id" to clubId))

    /** Клуб удалён (только FOUNDER). */
    class ClubDeleted(clubId: String) :
        AnalyticsEvent("club_deleted", mapOf("club_id" to clubId))

    /** Нажата подсказка «такой клуб есть в Competra» под полем команды при регистрации на соревнование. */
    class ClubJoinHintClicked(clubId: String) :
        AnalyticsEvent("club_join_hint_clicked", mapOf("club_id" to clubId))

    /** Подана заявка на вступление в клуб. */
    class ClubJoinRequested(clubId: String) :
        AnalyticsEvent("club_join_requested", mapOf("club_id" to clubId))

    /** Заявка на вступление рассмотрена FOUNDER/ADMIN. */
    class ClubJoinRequestReviewed(clubId: String, approved: Boolean) : AnalyticsEvent(
        "club_join_request_reviewed",
        mapOf("club_id" to clubId, "approved" to approved),
    )

    /** Участник покинул клуб или был удалён (FOUNDER/ADMIN). */
    class ClubMemberRemoved(clubId: String, isSelf: Boolean) : AnalyticsEvent(
        "club_member_removed",
        mapOf("club_id" to clubId, "is_self" to isSelf),
    )

    /** Изменена роль участника клуба (включая передачу роли Founder). */
    class ClubMemberRoleChanged(clubId: String, newRole: String) : AnalyticsEvent(
        "club_member_role_changed",
        mapOf("club_id" to clubId, "new_role" to newRole.lowercase()),
    )

    /** Создана команда внутри клуба. */
    class ClubTeamCreated(clubId: String) :
        AnalyticsEvent("club_team_created", mapOf("club_id" to clubId))

    /** Команда удалена. */
    class ClubTeamDeleted(teamId: String) :
        AnalyticsEvent("club_team_deleted", mapOf("team_id" to teamId))

    // endregion

    // region Rating

    /** Создан новый рейтинг соревнований для клуба. */
    class RatingCreated(ratingId: String, clubId: String) : AnalyticsEvent(
        "rating_created",
        mapOf("rating_id" to ratingId, "club_id" to clubId),
    )

    /** Соревнование добавлено в состав рейтинга. */
    class RatingCompetitionAdded(ratingId: String, competitionId: String) : AnalyticsEvent(
        "rating_competition_added",
        mapOf("rating_id" to ratingId, "competition_id" to competitionId),
    )

    /** Маппинг групп соревнования на канонические группы рейтинга подтверждён/сохранён. */
    class RatingGroupMappingConfirmed(ratingId: String, competitionId: String) : AnalyticsEvent(
        "rating_group_mapping_confirmed",
        mapOf("rating_id" to ratingId, "competition_id" to competitionId),
    )

    /** Рейтинг удалён (FOUNDER/ADMIN клуба-владельца). */
    class RatingDeleted(ratingId: String) :
        AnalyticsEvent("rating_deleted", mapOf("rating_id" to ratingId))

    // endregion

    // region Привязка вручную внесённых результатов к аккаунту (те же имена, что в веб-клиенте)

    /** Откуда взят участник для заявки на привязку. */
    enum class ResultLinkSource { SUGGESTION, MANUAL }

    /** Кто отвязал участника от аккаунта. */
    enum class ResultUnlinkedBy { SELF, ORGANIZER }

    /** Открыт экран «Мои результаты в протоколах» — сколько подсказок по имени нашлось. */
    class ResultLinkSuggestionsViewed(count: Int) :
        AnalyticsEvent("result_link_suggestions_viewed", mapOf("count" to count))

    /** Отправлена заявка на привязку — одно событие на соревнование. */
    class ResultLinkRequested(competitionId: String, source: ResultLinkSource, count: Int) : AnalyticsEvent(
        "result_link_requested",
        mapOf("competition_id" to competitionId, "source" to source.name.lowercase(), "count" to count),
    )

    /** Пользователь отозвал свою заявку на привязку. */
    class ResultLinkRequestCancelled(competitionId: String) :
        AnalyticsEvent("result_link_request_cancelled", mapOf("competition_id" to competitionId))

    /** Организатор одобрил или отклонил заявку на привязку. */
    class ResultLinkRequestReviewed(competitionId: String, approved: Boolean) : AnalyticsEvent(
        "result_link_request_reviewed",
        mapOf("competition_id" to competitionId, "approved" to approved),
    )

    /** Участник отвязан от аккаунта. */
    class ResultUnlinked(competitionId: String, by: ResultUnlinkedBy) : AnalyticsEvent(
        "result_unlinked",
        mapOf("competition_id" to competitionId, "by" to by.name.lowercase()),
    )

    // endregion
}

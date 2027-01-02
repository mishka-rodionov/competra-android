package com.competra.center.presentation.orientiring_competition_create

import android.content.Context
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.center.data.creator.CreatorFormStep
import com.competra.center.data.creator.OrienteeringCreatorAction
import com.competra.center.data.creator.OrienteeringCreatorState
import com.competra.center.data.creator.TestCompetitionFixtures
import com.competra.center.data.interactors.OrienteeringCompetitionInteractor
import com.competra.data.navigation.CenterNavigation
import com.competra.data.navigation.Navigation
import com.competra.domain.models.Coordinates
import com.competra.domain.models.CropRect
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionDiscipline
import com.competra.domain.models.orienteering.IofCourseXmlParser
import com.competra.domain.models.orienteering.LABYRINTH_DEFAULT_PENALTY_SECONDS
import com.competra.domain.models.orienteering.MispunchPolicy
import com.competra.domain.models.orienteering.defaultLabyrinthRuns
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.orienteering.StandardGroups
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.OvertimePolicy
import com.competra.domain.models.orienteering.PunchingSystem
import com.competra.domain.models.orienteering.TeamScoring
import com.competra.domain.models.orienteering.TeamScoringMethod
import com.competra.domain.models.orienteering.ranksByScore
import com.competra.domain.models.orienteering.forTimeCourses
import com.competra.center.data.creator.hasScoreCourses
import com.competra.center.data.creator.groupsWithoutControlTime
import com.competra.center.data.creator.isMixedFormat
import com.competra.center.data.creator.isLabyrinth
import com.competra.center.data.creator.withLaterStepsOf
import com.competra.center.data.creator.withSavedForm
import com.competra.domain.models.orienteering.NO_DISTANCE_ID
import com.competra.domain.models.orienteering.RegistrationEndMode
import com.competra.domain.models.orienteering.StartTimeMode
import com.competra.domain.models.toNetworkErrorEvent
import com.competra.domain.models.user.User
import com.competra.domain.repository.LoadingRepository
import com.competra.domain.repository.NetworkErrorRepository
import com.competra.domain.repository.UploadRepository
import com.competra.domain.repository.clubs.ClubRepository
import com.competra.domain.repository.user.UserRepository
import com.competra.resources.ResourceProvider
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import com.competra.utils.DateTimeFormat
import com.competra.utils.ImageCompressor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * ViewModel для управления процессом пошагового создания соревнования.
 * 
 * Обеспечивает сохранение данных на каждом этапе и навигацию между экранами мастера.
 */
class OrienteeringCreatorViewModel(
    val navigation: Navigation,
    private val resourceProvider: ResourceProvider,
    private val orienteeringCompetitionInteractor: OrienteeringCompetitionInteractor,
    private val userRepository: UserRepository,
    private val networkErrorRepository: NetworkErrorRepository,
    private val uploadRepository: UploadRepository,
    private val context: Context,
    private val loadingRepository: LoadingRepository,
    private val analytics: AnalyticsTracker,
    private val clubRepository: ClubRepository,
) : BaseViewModel<OrienteeringCreatorState>(OrienteeringCreatorState().withSavedForm()) {

    var user: User? = null

    init {
        viewModelScope.launch {
            user = userRepository.retrieveUser().getOrNull()
            prefillFromProfile()
        }
    }

    /**
     * Новое соревнование: подставляет организатора, телефон и email из профиля, не перетирая
     * уже введённое. У существующего соревнования эти поля приходят из [initialize].
     */
    private fun prefillFromProfile() {
        val profile = user ?: return
        if (stateValue.competitionId != null) return
        val fullName = listOfNotNull(profile.lastName, profile.firstName, profile.middleName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        updateState {
            copy(
                organizerName = organizerName.ifBlank { fullName },
                contactPhone = contactPhone.ifBlank { profile.phoneNumber.orEmpty() },
                contactEmail = contactEmail.ifBlank { profile.email }
                // Подставленное из профиля правкой организатора не считается.
            ).withSavedForm(listOf(CreatorFormStep.ORGANIZER))
        }
    }

    fun loadMyClubs() {
        viewModelScope.launch {
            clubRepository.listMine().onSuccess { clubs ->
                updateState { copy(myClubs = clubs) }
            }
        }
    }

    fun updateOrganizingClubId(clubId: String?) = updateState { copy(organizingClubId = clubId) }


    override fun onAction(action: BaseAction) {
        when (action) {
            OrienteeringCreatorAction.ShowDistanceCreateDialog -> updateState {
                copy(
                    isShowDistanceCreateDialog = true,
                    editDistanceIndex = -1
                )
            }

            OrienteeringCreatorAction.HideDistanceCreateDialog -> updateState {
                copy(
                    isShowDistanceCreateDialog = false
                )
            }

            is OrienteeringCreatorAction.CreateDistance -> {
                val updatedDistances = stateValue.distances.toMutableList()
                if (action.index == -1) {
                    updatedDistances.add(action.distance)
                    viewModelScope.launch {
                        orienteeringCompetitionInteractor.saveDistance(action.distance, silent = true)
                            .onFailure { error ->
                                Log.e("OrienteeringCreatorVM", "saveDistance failed", error)
                                handleFailure(error)
                            }
                    }
                } else {
                    updatedDistances[action.index] = action.distance
                    viewModelScope.launch {
                        orienteeringCompetitionInteractor.updateDistanceAndRanks(action.distance, silent = true)
                            .onFailure { error ->
                                Log.e("OrienteeringCreatorVM", "updateDistance failed", error)
                                handleFailure(error)
                            }
                    }
                }
                updateState {
                    copy(
                        distances = updatedDistances,
                        isShowDistanceCreateDialog = false
                    ).withValidOvertimePolicy()
                }
            }

            /**
             * Обработка экшена показа диалога создания группы участников.
             * Устанавливает флаг isShowGroupCreateDialog в true.
             */
            OrienteeringCreatorAction.ShowGroupCreateDialog -> updateState {
                copy(
                    isShowGroupCreateDialog = true,
                    editGroupIndex = -1
                )
            }

            /**
             * Скрытие диалога создания группы.
             */
            OrienteeringCreatorAction.HideGroupCreateDialog -> updateState {
                copy(
                    isShowGroupCreateDialog = false
                )
            }

            /**
             * Обработка создания/добавления новой группы участников.
             * Добавляет группу в список и закрывает диалог.
             */
            is OrienteeringCreatorAction.CreateParticipantGroup -> {
                if (action.index == -1) {
                    val updatedGroups = stateValue.participantGroups.toMutableList().apply { add(
                        action.participantGroup
                    ) }
                    updateState { copy(participantGroups = updatedGroups, isShowGroupCreateDialog = false) }
                    viewModelScope.launch {
                        orienteeringCompetitionInteractor.localSaveParticipantGroups(
                            participantGroups = listOf(action.participantGroup),
                            silent = true
                        )
                        // Перезагружаем группы из БД, чтобы получить реальный groupId
                        // вместо 0L, который приходит из диалога для новых групп.
                        // Без этого updateParticipantsGroups в finishCreation вставит группу повторно.
                        stateValue.competitionId?.let { compId ->
                            orienteeringCompetitionInteractor.getCompetitionWithDetails(compId)
                                .getOrNull()
                                ?.groupsWithParticipants
                                ?.map { it.group }
                                ?.let { freshGroups -> updateState { copy(participantGroups = freshGroups) } }
                        }
                    }
                } else {
                    val updatedGroups = stateValue.participantGroups.toMutableList().apply { set(
                        action.index,
                        action.participantGroup
                    ) }
                    updateState { copy(participantGroups = updatedGroups, isShowGroupCreateDialog = false) }
                    viewModelScope.launch {
                        orienteeringCompetitionInteractor.updateParticipantGroup(action.participantGroup, silent = true)
                    }
                }
            }

            is OrienteeringCreatorAction.UpdateCompetitionDate -> {
                updateStartDate(action.competitionDate)
            }

            is OrienteeringCreatorAction.UpdateCompetitionTime -> {
                val combined = DateTimeFormat.updateTimeInTimestamp(
                    stateValue.startDate,
                    action.competitionTime,
                    competitionZone()
                )
                updateState { copy(
                    startTimeStr = action.competitionTime,
                    startDate = combined ?: stateValue.startDate
                ) }
            }

            is OrienteeringCreatorAction.UpdateTimeZone -> handleTimeZoneChange(action.zoneId)

            is OrienteeringCreatorAction.UpdateRegistrationStartDate -> {
                val combined = DateTimeFormat.updateTimeInTimestamp(action.date, stateValue.registrationStartTimeStr, competitionZone()) ?: action.date
                updateState {
                    copy(
                        registrationStart = combined,
                        errors = errors.copy(
                            isEmptyRegistrationStart = false,
                            isRegistrationStartAfterCompetition = false
                        )
                    )
                }
            }

            is OrienteeringCreatorAction.UpdateRegistrationStartTime -> {
                val combined = DateTimeFormat.updateTimeInTimestamp(
                    stateValue.registrationStart,
                    action.time,
                    competitionZone()
                )
                updateState {
                    copy(
                        registrationStartTimeStr = action.time,
                        registrationStart = combined ?: stateValue.registrationStart,
                        errors = errors.copy(isRegistrationStartAfterCompetition = false)
                    )
                }
            }

            is OrienteeringCreatorAction.UpdateRegistrationStartOnCreate -> updateState {
                copy(
                    registrationStartOnCreate = action.enabled,
                    errors = errors.copy(isEmptyRegistrationStart = false, isRegistrationStartAfterCompetition = false)
                )
            }

            is OrienteeringCreatorAction.UpdateRegistrationEndDate -> {
                val combined = DateTimeFormat.updateTimeInTimestamp(action.date, stateValue.registrationEndTimeStr, competitionZone()) ?: action.date
                updateState { copy(registrationEnd = combined, errors = errors.copy(isEmptyRegistrationEnd = false)) }
            }

            is OrienteeringCreatorAction.UpdateRegistrationEndTime -> {
                val combined = DateTimeFormat.updateTimeInTimestamp(
                    stateValue.registrationEnd,
                    action.time,
                    competitionZone()
                )
                updateState { copy(
                    registrationEndTimeStr = action.time,
                    registrationEnd = combined ?: stateValue.registrationEnd
                ) }
            }

            is OrienteeringCreatorAction.UpdateRegistrationEndMode -> updateState {
                copy(
                    registrationEndMode = action.mode,
                    errors = errors.copy(isEmptyRegistrationEnd = false)
                )
            }

            is OrienteeringCreatorAction.UpdateCompetitionDirection -> updateState {
                copy(competitionDirection = action.direction).withValidOvertimePolicy()
            }

            is OrienteeringCreatorAction.UpdateByChoiceMode -> updateState {
                copy(byChoiceMode = action.mode).withValidOvertimePolicy()
            }

            is OrienteeringCreatorAction.UpdateTeamScoring -> updateState {
                copy(teamScoring = action.teamScoring).withValidOvertimePolicy()
            }

            is OrienteeringCreatorAction.UpdateFinishRegistration -> updateState {
                // Участники стартуют сами, без протокола: время старта даёт только стартовая станция,
                // а она требует электронной системы отметки.
                if (action.enabled) {
                    copy(
                        isFinishRegistration = true,
                        startTimeMode = StartTimeMode.BY_START_STATION,
                        punchingSystem = punchingSystem.takeIf { it.defaultStartStationCode != null }
                            ?: PunchingSystem.SPORTIDUINO
                    )
                } else {
                    copy(isFinishRegistration = false)
                }
            }

            is OrienteeringCreatorAction.UpdateDiscipline -> updateState {
                // Пресет «Лабиринт» (labyrinth.md): участник стартует сам по станции, чипов мало —
                // они переиспользуются, ошибка отметки стоит 30 с штрафа, а не снятия. Организатор
                // может поменять любой пункт пресета. Обратно на «Классику» пресет не откатываем.
                if (action.discipline == CompetitionDiscipline.LABYRINTH) {
                    copy(
                        discipline = CompetitionDiscipline.LABYRINTH,
                        competitionDirection = OrienteeringDirection.FORWARD,
                        startTimeMode = StartTimeMode.BY_START_STATION,
                        punchingSystem = punchingSystem.takeIf { it.defaultStartStationCode != null }
                            ?: PunchingSystem.SPORTIDUINO,
                        chipReuse = true,
                        mispunchPolicy = MispunchPolicy.PENALTY,
                        mispunchPenaltySeconds = mispunchPenaltySeconds ?: LABYRINTH_DEFAULT_PENALTY_SECONDS
                    ).withValidOvertimePolicy()
                } else {
                    copy(discipline = action.discipline)
                }
            }

            is OrienteeringCreatorAction.UpdateChipReuse -> updateState { copy(chipReuse = action.enabled) }

            is OrienteeringCreatorAction.UpdateMispunchPolicy -> updateState {
                copy(
                    mispunchPolicy = action.policy,
                    mispunchPenaltySeconds = if (action.policy == MispunchPolicy.PENALTY) {
                        mispunchPenaltySeconds ?: LABYRINTH_DEFAULT_PENALTY_SECONDS
                    } else {
                        mispunchPenaltySeconds
                    }
                )
            }

            is OrienteeringCreatorAction.UpdateMispunchPenalty -> updateState {
                copy(mispunchPenaltySeconds = action.seconds?.coerceIn(0, 3600))
            }

            is OrienteeringCreatorAction.UpdateStartTimeMode -> updateState {
                // При переходе на "по стартовой станции" механическая/бумажная отметка (PENCIL/PUNCH)
                // теряет смысл — стартовая станция требует электронной системы. Если организатор уже
                // выбрал такую систему (PunchingSystemSelector отрисовывается раньше StartTimeModeSelector
                // на экране), сбрасываем на дефолтную электронную, чтобы не остался невалидный выбор.
                val punching = if (
                    action.startTimeMode == StartTimeMode.BY_START_STATION &&
                    punchingSystem !in setOf(PunchingSystem.SPORTIDUINO, PunchingSystem.SPORTIDENT, PunchingSystem.SFR)
                ) {
                    PunchingSystem.SPORTIDUINO
                } else {
                    punchingSystem
                }
                copy(startTimeMode = action.startTimeMode, punchingSystem = punching)
            }

            is OrienteeringCreatorAction.UpdatePunchingSystem -> updateState {
                copy(punchingSystem = action.punchingSystem)
            }

            is OrienteeringCreatorAction.UpdateControlTime -> updateState {
                copy(controlTimeMinutes = action.minutes)
            }

            is OrienteeringCreatorAction.UpdateOvertimePolicy -> updateState {
                if (action.forScoreCourses) {
                    copy(scoreOvertimePolicy = action.policy)
                } else {
                    copy(timeOvertimePolicy = action.policy.forTimeCourses())
                }
            }

            is OrienteeringCreatorAction.UpdateStartInterval -> updateState {
                copy(startIntervalSeconds = action.seconds)
            }

            is OrienteeringCreatorAction.EditDistanceDialog -> updateState {
                copy(isShowDistanceCreateDialog = true, editDistanceIndex = action.index)
            }

            is OrienteeringCreatorAction.EditGroupDialog -> updateState {
                copy(isShowGroupCreateDialog = true, editGroupIndex = action.index)
            }

            is OrienteeringCreatorAction.UpdateCoordinates -> updateState {
                copy(coordinates = Coordinates(action.latitude, action.longitude))
            }

            is OrienteeringCreatorAction.CoverImagePicked -> updateState {
                copy(pendingCoverCropUri = action.uri)
            }

            is OrienteeringCreatorAction.CancelCoverCrop -> updateState {
                copy(pendingCoverCropUri = null)
            }

            is OrienteeringCreatorAction.ConfirmCoverCrop -> confirmCoverCrop(action.cropRect)

            is OrienteeringCreatorAction.UploadCompetitionMap -> uploadFile(
                uri = action.uri,
                type = "competition_map",
                onSuccess = { url -> updateState { copy(mapUrl = url) } }
            )

            is OrienteeringCreatorAction.UpdateIsTest -> updateState {
                copy(isTest = action.isTest)
            }

            OrienteeringCreatorAction.FillWithTestData -> fillWithTestData()

            is OrienteeringCreatorAction.DeleteDistance -> deleteDistance(action.index)

            is OrienteeringCreatorAction.DeleteGroup -> deleteGroup(action.index)

            is OrienteeringCreatorAction.ImportCoursesXml -> importCoursesXml(action.uri)

            OrienteeringCreatorAction.ShowStandardGroupsDialog -> updateState {
                copy(isShowStandardGroupsDialog = true)
            }

            OrienteeringCreatorAction.HideStandardGroupsDialog -> updateState {
                copy(isShowStandardGroupsDialog = false)
            }

            is OrienteeringCreatorAction.AddStandardGroups ->
                addStandardGroups(action.titles, action.defaultDistanceId)

            OrienteeringCreatorAction.MessageShown -> updateState { copy(message = null) }
        }
    }

    /**
     * Удаляет дистанцию из мастера. Дистанцию, на которую ссылаются группы, не удаляем —
     * иначе группы остались бы без дистанции; организатор сначала меняет или удаляет группы.
     */
    private fun deleteDistance(index: Int) {
        val distance = stateValue.distances.getOrNull(index) ?: return
        val usedBy = stateValue.participantGroups.filter { it.distanceId == distance.id }
        if (usedBy.isNotEmpty()) {
            updateState {
                copy(
                    message = "Дистанция используется в группах ${usedBy.joinToString { it.title }} — " +
                    "сначала смените им дистанцию или удалите их"
                )
            }
            return
        }
        viewModelScope.launch {
            // Дистанция может быть назначена группам в заходах (сетка «группа × заход»).
            val competitionId = stateValue.competitionId
            val usedInRuns = competitionId != null &&
                orienteeringCompetitionInteractor.getRuns(competitionId).grid.any { it.distanceId == distance.id }
            if (usedInRuns) {
                updateState { copy(message = "Дистанция назначена в заходах — сначала уберите её из сетки «Заходы»") }
                return@launch
            }
            orienteeringCompetitionInteractor.deleteDistance(distance, silent = true)
                .onSuccess { updateState { copy(distances = distances.filterNot { it.id == distance.id }) } }
                .onFailure { handleFailure(it) }
        }
    }

    /** Удаляет группу из мастера. Группу с зарегистрированными участниками не удаляем. */
    private fun deleteGroup(index: Int) {
        val group = stateValue.participantGroups.getOrNull(index) ?: return
        viewModelScope.launch {
            val participantsCount = orienteeringCompetitionInteractor
                .getCompetitionWithDetails(group.competitionId).getOrNull()
                ?.groupsWithParticipants
                ?.firstOrNull { it.group.groupId == group.groupId }
                ?.participants?.count { !it.isDeleted } ?: 0
            if (participantsCount > 0) {
                updateState {
                    copy(
                        message = "В группе ${group.title} уже есть участники ($participantsCount) — её нельзя удалить"
                    )
                }
                return@launch
            }
            orienteeringCompetitionInteractor.deleteParticipantGroup(group, silent = true)
                .onSuccess {
                    updateState { copy(
                        participantGroups = participantGroups.filterNot { it.groupId == group.groupId }
                    ) }
                }
                .onFailure { handleFailure(it) }
        }
    }

    /**
     * Импортирует дистанции из IOF XML (Mapper). Файл разбирается локально ([IofCourseXmlParser]):
     * соревнования ещё нет на сервере, дистанции уйдут туда вместе с ним в конце мастера.
     * Дистанция с тем же названием обновляется, а не дублируется — можно поправить дистанции
     * в Mapper и импортировать файл повторно.
     */
    private fun importCoursesXml(uri: android.net.Uri) {
        val competitionId = stateValue.competitionId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            loadingRepository.emit(true)
            val parsed = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    IofCourseXmlParser.parse(
                        input = input,
                        competitionId = competitionId,
                        useStartStation = stateValue.startTimeMode == StartTimeMode.BY_START_STATION
                    )
                } ?: emptyList()
            }
            val courses = parsed.getOrElse { error ->
                Log.e("OrienteeringCreatorVM", "IOF XML parse failed", error)
                loadingRepository.emit(false)
                updateState { copy(message = "Не удалось прочитать файл — нужен IOF XML 3.0 с дистанциями из Mapper") }
                return@launch
            }
            if (courses.isEmpty()) {
                loadingRepository.emit(false)
                updateState { copy(message = "В файле не найдено ни одной дистанции (Course)") }
                return@launch
            }

            var added = 0
            var updated = 0
            courses.forEach { course ->
                val existing = course.name?.let { name -> stateValue.distances.firstOrNull { it.name == name } }
                if (existing == null) {
                    orienteeringCompetitionInteractor.saveDistance(course, silent = true)
                        .onSuccess { added++ }
                } else {
                    orienteeringCompetitionInteractor.updateDistanceAndRanks(
                        course.copy(
                            id = existing.id,
                            remoteId = existing.remoteId,
                            serverUpdatedAt = existing.serverUpdatedAt,
                            description = existing.description,
                            // Без стартового КП в XML (старт не по станции) сохраняем введённый вручную.
                            startControlPoint = course.startControlPoint ?: existing.startControlPoint
                        ),
                        silent = true
                    ).onSuccess { updated++ }
                }
            }
            val fresh = orienteeringCompetitionInteractor.getDistances(competitionId)
                .getOrDefault(stateValue.distances)
                .filterNot { it.isDeleted }
            loadingRepository.emit(false)
            analytics.trackEvent(AnalyticsEvent.CreateCompetitionCoursesImported(courses.size))
            updateState {
                copy(
                    distances = fresh,
                    message = listOfNotNull(
                        "добавлено: $added".takeIf { added > 0 },
                        "обновлено: $updated".takeIf { updated > 0 }
                    ).joinToString(prefix = "Дистанции из XML — ")
                )
            }
        }
    }

    /**
     * Добавляет выбранные стандартные группы. Пол и возраст берутся из названия
     * ([StandardGroups.parseTitle]), дистанция — по совпадению названий, иначе [defaultDistanceId].
     * Группы с уже существующими названиями пропускаются.
     */
    private fun addStandardGroups(titles: List<String>, defaultDistanceId: Long) {
        val competitionId = stateValue.competitionId ?: return
        val existingTitles = stateValue.participantGroups.map { it.title.trim().lowercase() }.toSet()
        val newGroups = titles
            .filterNot { it.lowercase() in existingTitles }
            .map { title ->
                val info = StandardGroups.parseTitle(title)
                ParticipantGroup(
                    groupId = 0L,
                    competitionId = competitionId,
                    title = title,
                    gender = info?.gender,
                    minAge = info?.minAge,
                    maxAge = info?.maxAge,
                    // В лабиринте дистанция задаётся по заходам (сетка «Заходы»), а не у группы.
                    distanceId = if (stateValue.isLabyrinth) NO_DISTANCE_ID
                        else StandardGroups.matchDistance(title, stateValue.distances)?.id ?: defaultDistanceId
                )
            }
        updateState { copy(isShowStandardGroupsDialog = false) }
        if (newGroups.isEmpty()) return
        viewModelScope.launch {
            orienteeringCompetitionInteractor.localSaveParticipantGroups(newGroups, silent = true)
            analytics.trackEvent(AnalyticsEvent.CreateCompetitionStandardGroupsAdded(newGroups.size))
            // Перечитываем из БД, чтобы получить реальные groupId (иначе finishCreation вставит группы повторно).
            orienteeringCompetitionInteractor.getCompetitionWithDetails(competitionId).getOrNull()
                ?.groupsWithParticipants
                ?.map { it.group }
                ?.filterNot { it.isDeleted }
                ?.let { fresh -> updateState { copy(participantGroups = fresh) } }
        }
    }

    /**
     * Debug-инструмент: заполняет форму преднабором тестовых данных и сразу создаёт
     * локально соревнование, две дистанции (с разными КП) и две группы — М21 и Ж21,
     * каждая на своей дистанции.
     *
     * Соревнование сохраняется немедленно (а не на шаге «Далее»), потому что дистанции
     * и группы ссылаются на него по FK и требуют присвоенных Room локальных id дистанций.
     * Все мутации `silent = true` — единственная синхронизация выполняется в конце мастера.
     */
    private fun fillWithTestData() {
        viewModelScope.launch(Dispatchers.IO) {
            if (user == null) {
                user = userRepository.retrieveUser().getOrNull()
            }

            // Собираем заполненный State ЛОКАЛЬНО. Нельзя полагаться на updateState→stateValue:
            // updateState применяется асинхронно (Main.immediate), и чтение stateValue сразу после
            // вернуло бы старое состояние — соревнование сохранилось бы под другим UUID, а дистанции
            // и группы повисли бы на несуществующем FK.
            val current = stateValue
            val wasNew = current.competitionId == null
            val compId = current.competitionId ?: java.util.UUID.randomUUID().toString()
            val filled = TestCompetitionFixtures.fill(current).copy(competitionId = compId)

            // 1. Сохраняем соревнование локально — нужно для FK дистанций и групп.
            val competition = filled.toOrienteeringCompetition(user?.id)
            val saved = if (wasNew) {
                orienteeringCompetitionInteractor.saveCompetitionNew(competition, silent = true)
            } else {
                orienteeringCompetitionInteractor.updateCompetitionNew(competition, silent = true)
            }
            saved.onFailure {
                handleFailure(it)
                return@launch
            }

            // 2. Сохраняем дистанции и запоминаем присвоенные Room локальные id (в порядке фикстуры).
            val distanceIds = TestCompetitionFixtures.distances(compId).map { distance ->
                orienteeringCompetitionInteractor.saveDistance(distance, silent = true).getOrNull() ?: 0L
            }

            // 3. Сохраняем группы М21/Ж21, привязав каждую к своей дистанции.
            orienteeringCompetitionInteractor.localSaveParticipantGroups(
                participantGroups = TestCompetitionFixtures.groups(compId, distanceIds),
                silent = true
            )

            // 4. Перечитываем дистанции и группы из БД (с реальными id) и одним апдейтом
            //    кладём всё заполненное состояние в форму.
            val freshDistances = orienteeringCompetitionInteractor.getDistances(compId)
                .getOrDefault(emptyList())
            val freshGroups = orienteeringCompetitionInteractor.getCompetitionWithDetails(compId)
                .getOrNull()?.groupsWithParticipants?.map { it.group } ?: emptyList()

            updateState { filled.copy(distances = freshDistances, participantGroups = freshGroups).withSavedForm() }
        }
    }

    /**
     * Инициализирует состояние данными существующего соревнования для редактирования.
     * Загружает детали соревнования, список дистанций и список групп.
     * 
     * @param competitionId Идентификатор соревнования.
     */
    fun initialize(competitionId: String?) {
        if (competitionId == null) return
        if (stateValue.competitionId == competitionId) return

        viewModelScope.launch {
            if (user == null) {
                user = userRepository.retrieveUser().getOrNull()
            }

            // Загрузка основных деталей соревнования
            val comp =
                orienteeringCompetitionInteractor.getCompetition(competitionId) ?: return@launch

            val loadedZone = runCatching { ZoneId.of(comp.competition.timeZoneId) }
                .getOrDefault(ZoneId.systemDefault())
            val loadedRegistrationEndMode = detectRegistrationEndMode(
                registrationEnd = comp.competition.registrationEnd,
                startDate = comp.competition.startDate
            )
            updateState {
                copy(
                    competitionId = competitionId,
                    title = comp.competition.title,
                    imageUrl = comp.competition.imageUrl,
                    imageCropRect = comp.competition.imageCropRect,
                    timeZoneId = comp.competition.timeZoneId,
                    startDate = comp.competition.startDate,
                    startTimeStr = DateTimeFormat.transformLongToTime(comp.competition.startDate, loadedZone),
                    endDate = comp.competition.endDate,
                    kindOfSport = comp.competition.kindOfSport,
                    description = comp.competition.description ?: "",
                    address = comp.competition.address ?: "",
                    coordinates = if (isCoordinatesSetByUser) coordinates
                                 else comp.competition.coordinates ?: coordinates,
                    registrationStart = comp.competition.registrationStart,
                    registrationStartTimeStr = DateTimeFormat.transformLongToTime(
                        comp.competition.registrationStart,
                        loadedZone
                    ).ifEmpty { "10:00" },
                    registrationStartOnCreate = comp.competition.registrationStart == null,
                    registrationEnd = comp.competition.registrationEnd,
                    registrationEndTimeStr = DateTimeFormat.transformLongToTime(
                        comp.competition.registrationEnd,
                        loadedZone
                    ).ifEmpty { "23:59" },
                    registrationEndMode = loadedRegistrationEndMode,
                    isRegistrationClosedByOrganizer =
                        loadedRegistrationEndMode == RegistrationEndMode.CLOSED_BY_ORGANIZER,
                    maxParticipants = comp.competition.maxParticipants,
                    isFeeEnabled = comp.competition.feeAmount != null,
                    feeAmount = comp.competition.feeAmount,
                    feeCurrency = comp.competition.feeCurrency ?: "RUB",
                    regulationUrl = comp.competition.regulationUrl ?: "",
                    mapUrl = comp.competition.mapUrl ?: "",
                    organizerName = comp.competition.organizerName.orEmpty(),
                    contactPhone = comp.competition.contactPhone?.ifEmpty { user?.phoneNumber ?: "" } ?: user?.phoneNumber ?: "",
                    contactEmail = comp.competition.contactEmail?.ifEmpty { user?.email ?: "" } ?: user?.email ?: "",
                    website = comp.competition.website ?: "",
                    competitionDirection = comp.direction,
                    punchingSystem = comp.punchingSystem,
                    startTimeMode = comp.startTimeMode,
                    countdownTimer = comp.countdownTimer,
                    startIntervalSeconds = comp.startIntervalSeconds,
                    controlTimeMinutes = comp.controlTimeMinutes,
                    timeOvertimePolicy = comp.timeOvertimePolicy,
                    scoreOvertimePolicy = comp.scoreOvertimePolicy,
                    byChoiceMode = comp.byChoiceMode,
                    teamScoring = comp.teamScoring,
                    isFinishRegistration = comp.isFinishRegistration,
                    discipline = comp.discipline,
                    chipReuse = comp.chipReuse,
                    mispunchPolicy = comp.mispunchPolicy,
                    mispunchPenaltySeconds = comp.mispunchPenaltySeconds,
                    isTest = comp.competition.isTest,
                    organizingClubId = comp.competition.organizingClubId,
                    loadedCompetition = comp,
                ).withSavedForm()
            }
            
            // Синхронизируем дистанции и группы с сервером только при первом входе в визард.
            // Если локальные дистанции уже есть — пользователь мог внести правки на предыдущем
            // шаге (saved silent=true без отправки на сервер). Повторный sync перезаписал бы их
            // серверными данными, уничтожив несохранённые изменения.
            // Соревнование подтверждено сервером (serverUpdatedAt != null) — подтягиваем дистанции/группы.
            if (comp.serverUpdatedAt != null) {
                val hasLocalDistances = orienteeringCompetitionInteractor
                    .getDistances(competitionId).getOrNull().orEmpty().isNotEmpty()
                if (!hasLocalDistances) {
                    orienteeringCompetitionInteractor.fetchAndSyncFromServer(competitionId)
                }
            }

            // Загрузка дистанций из локальной БД (уже актуальных после синхронизации)
            orienteeringCompetitionInteractor.getDistances(competitionId).onSuccess { list ->
                // Помеченные на удаление ждут выгрузки DELETE — в мастере их уже нет.
                updateState { copy(distances = list.filterNot { it.isDeleted }) }
            }

            // Загрузка групп из локальной БД (уже актуальных после синхронизации)
            orienteeringCompetitionInteractor.getCompetitionWithDetails(competitionId).onSuccess { details ->
                updateState {
                    copy(participantGroups = details.groupsWithParticipants.map { it.group }.filterNot { it.isDeleted })
                }
            }
        }
    }

    /**
     * Сохраняет данные первого шага (Общая информация) и переходит ко второму.
     */
    fun saveStepOne() {
        val isNew = stateValue.competitionId == null
        if (isNew) analytics.trackEvent(AnalyticsEvent.CreateCompetitionStarted(KIND_ORIENTEERING))
        viewModelScope.launch(Dispatchers.IO) {
            loadingRepository.emit(true)
            val form = stateValue
            val competition = form.toCompetition(CreatorFormStep.COMMON, storedCompetition(form))
            val result = if (isNew) {
                // Создание нового
                orienteeringCompetitionInteractor.saveCompetitionNew(competition, silent = true)
            } else {
                // Обновление существующего
                orienteeringCompetitionInteractor.updateCompetitionNew(competition, silent = true)
            }
            result.onSuccess {
                updateState {
                    copy(competitionId = it.competitionId, savedForm = form.withSavedForm().savedForm)
                }
                analytics.trackEvent(
                    AnalyticsEvent.CreateCompetitionStepCompleted(AnalyticsEvent.CreateCompetitionStep.COMMON)
                )
                viewModelScope.launch(Dispatchers.Main) {
                    navigation.navigate(
                        CenterNavigation.RegistrationCompetitionFieldRoute(
                            competitionId = it.competitionId
                        )
                    )
                }
            }
                .onFailure {
                    handleFailure(it)
                }
            loadingRepository.emit(false)
        }
    }

    /**
     * Сохраняет данные второго шага (Регистрация) и переходит к третьему.
     * Перед сохранением валидирует поля регистрации и вычисляет итоговые значения
     * в зависимости от состояния свитчей.
     */
    fun saveStepTwo() {
        if (!validateRegistrationStep()) return

        viewModelScope.launch(Dispatchers.IO) {
            val form = stateValue
            val competition = form.toCompetition(CreatorFormStep.REGISTRATION, storedCompetition(form))

            orienteeringCompetitionInteractor.localUpdate(
                competition,
                // Группы сохраняет шаг «Группы»; список этого шага мог устареть и вернул бы прежние.
                participantGroups = null,
                silent = true
            )
            updateState { copy(savedForm = form.withSavedForm().savedForm) }

            analytics.trackEvent(
                AnalyticsEvent.CreateCompetitionStepCompleted(AnalyticsEvent.CreateCompetitionStep.REGISTRATION)
            )
            viewModelScope.launch(Dispatchers.Main) {
                navigation.navigate(
                    CenterNavigation.OrganizatorCompetitionFieldRoute(
                        competitionId = stateValue.competitionId.orEmpty()
                    )
                )
            }
        }
    }

    /** Проверяет даты регистрации; ошибку показывает под полем. */
    private fun validateRegistrationStep(): Boolean {
        val start = stateValue.registrationStart
        val isEmpty = !stateValue.registrationStartOnCreate && start == null
        val isAfterCompetition =
            !stateValue.registrationStartOnCreate && start != null && start > stateValue.startDate
        if (isEmpty) updateState { copy(errors = errors.copy(isEmptyRegistrationStart = true)) }
        if (isAfterCompetition) updateState { copy(errors = errors.copy(isRegistrationStartAfterCompetition = true)) }
        return !isEmpty && !isAfterCompetition
    }

    /** Итоговые даты регистрации по выбранным переключателям «сразу после создания» и «окончание». */
    private fun OrienteeringCreatorState.withActualRegistrationPeriod(): OrienteeringCreatorState = copy(
        registrationStart = if (registrationStartOnCreate) null else registrationStart,
        registrationEnd = when (registrationEndMode) {
            RegistrationEndMode.DAY_BEFORE_START -> startDate - 24L * 60 * 60 * 1000
            RegistrationEndMode.AT_COMPETITION_START -> startDate
            // Досрочно завершённая регистрация: момент закрытия не зависит от даты старта
            RegistrationEndMode.CLOSED_BY_ORGANIZER -> registrationEnd
        }
    )

    /** Соревнование, уже записанное предыдущими проходами мастера; null — ещё не создано. */
    private suspend fun storedCompetition(form: OrienteeringCreatorState): OrienteeringCompetition? =
        form.competitionId?.let { orienteeringCompetitionInteractor.getCompetition(it) }

    /**
     * Соревнование для записи на шаге [step]. Введённое на следующих шагах берётся из уже сохранённого
     * [stored] ([withLaterStepsOf]): на шаг могли вернуться, а его форма о них не знает.
     */
    private fun OrienteeringCreatorState.toCompetition(
        step: CreatorFormStep,
        stored: OrienteeringCompetition?
    ): OrienteeringCompetition {
        val form = if (step == CreatorFormStep.REGISTRATION) withActualRegistrationPeriod() else this
        val edited = form.toOrienteeringCompetition(user?.id)
        return stored?.let { edited.withLaterStepsOf(it, step) } ?: edited
    }

    /**
     * Сохраняет данные третьего шага (Организатор) и переходит к четвертому.
     * Валидирует обязательное поле контактного телефона.
     */
    fun saveStepThree() {
        if (!validateOrganizerStep()) return

        viewModelScope.launch(Dispatchers.IO) {
            val form = stateValue
            val competition = form.toCompetition(CreatorFormStep.ORGANIZER, storedCompetition(form))
            orienteeringCompetitionInteractor.localUpdate(
                competition,
                // Как и на шаге «Регистрация»: группы здесь не меняются.
                participantGroups = null,
                silent = true
            )
            updateState { copy(savedForm = form.withSavedForm().savedForm) }

            analytics.trackEvent(
                AnalyticsEvent.CreateCompetitionStepCompleted(AnalyticsEvent.CreateCompetitionStep.ORGANIZATOR)
            )
            viewModelScope.launch(Dispatchers.Main) {
                navigation.navigate(
                    CenterNavigation.CreateDistanceRoute(
                        competitionId = stateValue.competitionId.orEmpty()
                    )
                )
            }
        }
    }

    /** Проверяет обязательный телефон организатора; ошибку показывает под полем. */
    private fun validateOrganizerStep(): Boolean {
        if (stateValue.contactPhone.isNotBlank()) return true
        updateState { copy(errors = errors.copy(isEmptyContactPhone = true)) }
        return false
    }

    /**
     * «Сохранить и выйти» в предупреждении о несохранённых правках: записывает поля шага [step] и
     * возвращает на предыдущий экран. Если поля заполнены неверно или записать не удалось, экран остаётся.
     */
    fun saveAndLeave(step: CreatorFormStep) {
        val form = stateValue
        if (form.competitionId == null) return
        val isValid = when (step) {
            CreatorFormStep.COMMON -> true
            CreatorFormStep.REGISTRATION -> validateRegistrationStep()
            CreatorFormStep.ORGANIZER -> validateOrganizerStep()
        }
        if (!isValid) return

        viewModelScope.launch(Dispatchers.IO) {
            loadingRepository.emit(true)
            val stored = storedCompetition(form)
            orienteeringCompetitionInteractor.updateCompetitionNew(
                form.toCompetition(step, stored),
                // Правку соревнования, которое уже есть на сервере, отправляем сразу: до «Завершить»
                // организатор может не дойти. Ещё не опубликованное ждёт конца мастера.
                silent = stored?.serverUpdatedAt == null
            )
                .onSuccess {
                    updateState { copy(savedForm = form.withSavedForm().savedForm) }
                    back()
                }
                .onFailure { handleFailure(it) }
            loadingRepository.emit(false)
        }
    }

    /**
     * Сохраняет данные четвертого шага (Дистанции) и переходит к пятому.
     */
    fun saveStepFour() {
        // Логика сохранения дистанций
        analytics.trackEvent(
            AnalyticsEvent.CreateCompetitionStepCompleted(AnalyticsEvent.CreateCompetitionStep.DISTANCE)
        )
        viewModelScope.launch(Dispatchers.Main) {
            navigation.navigate(
                CenterNavigation.CreateParticipantGroupRoute(
                    competitionId = stateValue.competitionId.orEmpty()
                )
            )
        }
    }

    /**
     * Финальное сохранение, публикация на сервере и выход из мастера.
     * Обновляет локальные данные, затем отправляет соревнование на сервер.
     * Навигация выполняется вне зависимости от результата серверного запроса —
     * данные уже сохранены локально.
     * Выполняет переход на главный экран раздела "Центр" с очисткой навигационного стека.
     */
    fun finishCreation() {
        // Без КВ штраф на дистанции «по выбору» по баллам не начислится — такие группы не пропускаем.
        val withoutControlTime = stateValue.groupsWithoutControlTime
        if (withoutControlTime.isNotEmpty()) {
            updateState {
                copy(message = "Задайте контрольное время ${if (withoutControlTime.size == 1) "группе" else "группам"} " +
                    withoutControlTime.joinToString { it.title } + " или соревнованию")
            }
            return
        }
        updateState { copy(isLoading = true) }
        viewModelScope.launch(Dispatchers.IO) {
            loadingRepository.emit(true)
            val competition = stateValue.toOrienteeringCompetition(user?.id)
            val groups = stateValue.participantGroups

            orienteeringCompetitionInteractor.localUpdate(
                competition,
                groups
            )

            // Перезагружаем группы из БД, чтобы получить актуальные локальные ID
            // (новые группы с groupId=0 получают реальный ID при вставке)
            val freshGroups = stateValue.competitionId?.let { id ->
                orienteeringCompetitionInteractor.getCompetitionWithDetails(id)
                    .getOrNull()?.groupsWithParticipants?.map { it.group }
            } ?: groups

            // Лабиринт без заходов: сразу создаём два зачётных захода с быстрым заполнением
            // «одна дистанция захода на все группы» — дальше организатор правит их на шаге «Заходы».
            val isLabyrinth = competition.discipline == CompetitionDiscipline.LABYRINTH
            var runs = orienteeringCompetitionInteractor.getRuns(competition.competitionId)
            if (isLabyrinth && !runs.hasRuns) {
                val distances = orienteeringCompetitionInteractor.getDistances(competition.competitionId)
                    .getOrDefault(emptyList()).filterNot { it.isDeleted }
                runs = defaultLabyrinthRuns(
                    competitionId = competition.competitionId,
                    groupIds = freshGroups.filterNot { it.isDeleted }.map { it.groupId },
                    distanceIds = distances.map { it.id }
                )
                orienteeringCompetitionInteractor.saveRuns(competition.competitionId, runs)
            }
            val runsCount = runs.runs.size

            analytics.trackEvent(
                AnalyticsEvent.CreateCompetitionStepCompleted(AnalyticsEvent.CreateCompetitionStep.GROUPS)
            )
            orienteeringCompetitionInteractor.publishCompetitionToServer(competition)
                .onSuccess { serverCompetition ->
                    analytics.trackEvent(
                        AnalyticsEvent.CreateCompetitionFinished(
                            competitionId = competition.competitionId,
                            kindOfSport = KIND_ORIENTEERING,
                            format = competition.analyticsFormat(),
                            teamScoring = competition.teamScoring.analyticsValue(),
                            isFinishRegistration = competition.isFinishRegistration,
                            mixedFormat = stateValue.isMixedFormat,
                            discipline = competition.discipline.name.lowercase(),
                            runsCount = runsCount,
                            chipReuse = competition.chipReuse,
                            mispunchPolicy = competition.mispunchPolicy.name.lowercase(),
                        )
                    )
                    // Загружаем дистанции из локальной БД и помечаем их unsynced —
                    // worker сам выгрузит их при готовности соревнования на сервере.
                    val distances = orienteeringCompetitionInteractor
                        .getDistances(competition.competitionId)
                        .getOrDefault(emptyList())
                    if (distances.isNotEmpty()) {
                        orienteeringCompetitionInteractor.publishDistancesToServer(
                            competitionId = competition.competitionId,
                            distances = distances
                        )
                    }

                    // Группы передаём с ЛОКАЛЬНЫМ distanceId — маппинг local→remote
                    // делает SyncOrchestrator.syncGroups перед отправкой. Если подменять
                    // distanceId здесь, worker не найдёт дистанцию по локальному PK и
                    // отфильтрует группу как «не готовую к синку» — запрос на сервер не уйдёт.
                    orienteeringCompetitionInteractor.publishGroupsToServer(competition.competitionId, freshGroups)
                }
                .onFailure { error ->
                    updateState { copy(error = error.message) }
                    handleFailure(error)
                }

            updateState { copy(isLoading = false) }
            loadingRepository.emit(false)

            viewModelScope.launch(Dispatchers.Main) {
                val destination = CenterNavigation.CenterRoute
                destination.navOptionsBuilder = {
                    popUpTo(CenterNavigation.CenterRoute) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
                navigation.navigate(destination)
                // Лабиринт: после групп — шаг «Заходы» (заходы и сетка «группа × заход → дистанция»).
                // «Центр» остаётся под ним в стеке, «Готово» просто возвращает туда.
                if (isLabyrinth) {
                    navigation.navigate(
                        CenterNavigation.CompetitionRunsRoute(competition.competitionId, fromWizard = true)
                    )
                }
            }
        }
    }

    fun back() {
        viewModelScope.launch(Dispatchers.Main) {
            navigation.back()
        }
    }

    private fun handleFailure(throwable: Throwable) {
        viewModelScope.launch {
            networkErrorRepository.emit(throwable.toNetworkErrorEvent())
        }
    }

    fun updateTitle(title: String) = updateState { copy(title = title) }
    fun updateAddress(address: String) = updateState { copy(address = address) }
    fun updateDescription(description: String) = updateState { copy(description = description) }
    fun updateCoordinates(lat: Double, lon: Double) = updateState {
        copy(coordinates = Coordinates(lat, lon), isCoordinatesSetByUser = true)
    }

    private fun confirmCoverCrop(cropRect: CropRect) {
        val uri = stateValue.pendingCoverCropUri ?: return
        updateState { copy(pendingCoverCropUri = null) }
        uploadFile(
            uri = uri,
            type = "competition_image",
            compressPreset = ImageCompressor.Preset.COMPETITION_COVER,
            onSuccess = { url -> updateState { copy(imageUrl = url, imageCropRect = cropRect) } }
        )
    }

    /**
     * Читает файл по [uri] и загружает его на сервер.
     * [compressPreset] задаётся только для изображений (например, обложки соревнования) —
     * файл карты соревнования выбирается через пикер с любым MIME-типом и может быть не изображением,
     * поэтому для него сжатие не применяется.
     */
    private fun uploadFile(
        uri: android.net.Uri,
        type: String,
        compressPreset: ImageCompressor.Preset? = null,
        onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            loadingRepository.emit(true)
            val bytes = if (compressPreset != null) {
                ImageCompressor.compress(context, uri, compressPreset.maxWidthPx, compressPreset.quality)
            } else {
                context.contentResolver.openInputStream(uri)?.readBytes()
            } ?: run {
                loadingRepository.emit(false)
                return@launch
            }
            val fileName = if (compressPreset != null) "image.jpg" else (uri.lastPathSegment ?: "file")
            uploadRepository.uploadFile(bytes, fileName, type)
                .onSuccess { url -> onSuccess(url) }
                .onFailure { handleFailure(it) }
            loadingRepository.emit(false)
        }
    }

    /** Открывает экран выбора координат на карте. */
    fun openMapPicker() {
        viewModelScope.launch(Dispatchers.Main) {
            navigation.navigate(
                CenterNavigation.MapPickerRoute(
                    initLatE6 = (stateValue.coordinates.latitude * 1_000_000).toLong(),
                    initLonE6 = (stateValue.coordinates.longitude * 1_000_000).toLong()
                )
            )
        }
    }
    
    fun updateStartDate(date: Long) {
        val updatedTimestamp = DateTimeFormat.updateTimeInTimestamp(date, stateValue.startTimeStr, competitionZone()) ?: date
        updateState { copy(startDate = updatedTimestamp) }
    }

    private fun competitionZone(): ZoneId =
        runCatching { ZoneId.of(stateValue.timeZoneId) }.getOrDefault(ZoneId.systemDefault())

    /**
     * Меняет часовой пояс соревнования и пересчитывает все timestamp'ы так,
     * чтобы локально-отображаемое время (HH:mm, выбранная дата) осталось тем же.
     * Поведение: пользователь видит «10:00 1 июня» — после смены на NSK тот же «10:00 1 июня»
     * по новосибирскому времени.
     */
    private fun handleTimeZoneChange(newZoneIdRaw: String) {
        val newZone = runCatching { ZoneId.of(newZoneIdRaw) }.getOrNull() ?: return
        val oldZone = competitionZone()
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun recompute(ts: Long?, timeStr: String): Long? {
            if (ts == null || ts == 0L) return ts
            val localDate = java.time.Instant.ofEpochMilli(ts).atZone(oldZone).toLocalDate()
            val localTime = runCatching { LocalTime.parse(timeStr, timeFormatter) }
                .getOrNull() ?: java.time.Instant.ofEpochMilli(ts).atZone(oldZone).toLocalTime()
            return localDate.atTime(localTime).atZone(newZone).toInstant().toEpochMilli()
        }

        updateState {
            copy(
                timeZoneId = newZoneIdRaw,
                startDate = recompute(startDate, startTimeStr) ?: startDate,
                registrationStart = recompute(registrationStart, registrationStartTimeStr),
                // Момент досрочного закрытия регистрации — абсолютный, от часового пояса не зависит
                registrationEnd = if (registrationEndMode == RegistrationEndMode.CLOSED_BY_ORGANIZER) {
                    registrationEnd
                } else {
                    recompute(registrationEnd, registrationEndTimeStr)
                }
            )
        }
    }

    /**
     * Восстанавливает режим окончания регистрации по сохранённому `registrationEnd`.
     * Если `registrationEnd` не совпадает ни с одним «расчётным» режимом и уже наступил —
     * регистрацию досрочно закрыл организатор ([RegistrationEndMode.CLOSED_BY_ORGANIZER]),
     * и этот момент нельзя затирать при сохранении, иначе регистрация откроется снова.
     */
    private fun detectRegistrationEndMode(registrationEnd: Long?, startDate: Long): RegistrationEndMode = when {
        registrationEnd == null || registrationEnd == startDate -> RegistrationEndMode.AT_COMPETITION_START
        registrationEnd == startDate - 24L * 60 * 60 * 1000 -> RegistrationEndMode.DAY_BEFORE_START
        registrationEnd <= System.currentTimeMillis() -> RegistrationEndMode.CLOSED_BY_ORGANIZER
        else -> RegistrationEndMode.AT_COMPETITION_START
    }

    fun updateEndDate(date: Long?) = updateState { copy(endDate = date) }

    fun updateRegistrationStart(date: Long?) = updateState { copy(registrationStart = date) }
    fun updateRegistrationEnd(date: Long?) = updateState { copy(registrationEnd = date) }
    fun updateMaxParticipants(max: String) =
        updateState { copy(maxParticipants = max.toIntOrNull()) }

    /**
     * Переключает возможность ввода взноса.
     * @param enabled true, если взнос включен.
     */
    fun updateFeeEnabled(enabled: Boolean) = updateState { copy(isFeeEnabled = enabled) }

    fun updateFeeAmount(amount: String) = updateState { copy(feeAmount = amount.toDoubleOrNull()) }
    fun updateRegulationUrl(url: String) = updateState { copy(regulationUrl = url) }

    fun updateMapUrl(url: String) = updateState { copy(mapUrl = url) }
    fun updateContactPhone(
        phone: String
    ) = updateState { copy(contactPhone = phone, errors = errors.copy(isEmptyContactPhone = false)) }
    fun updateContactEmail(email: String) = updateState { copy(contactEmail = email) }
    fun updateOrganizerName(name: String) = updateState { copy(organizerName = name) }
    fun updateFeeCurrency(currency: String) = updateState { copy(feeCurrency = currency) }
    fun updateWebsite(site: String) = updateState { copy(website = site) }

    private companion object {
        const val KIND_ORIENTEERING = "orienteering"
    }
}

/**
 * Приводит зависящие от формата настройки к допустимым: штраф очками есть только у дистанций с
 * баллами, а командный зачёт по времени недоступен, если хоть одна дистанция ранжируется по баллам.
 * Без этого при смене формата соревнования или дистанции в состоянии остался бы выбор, невидимый
 * в селекторе.
 */
private fun OrienteeringCreatorState.withValidOvertimePolicy(): OrienteeringCreatorState {
    val team = teamScoring?.let {
        if (hasScoreCourses && it.groupMethod == TeamScoringMethod.TIME) it.copy(
                groupMethod = TeamScoringMethod.POINTS
            ) else it
    }
    return copy(timeOvertimePolicy = timeOvertimePolicy.forTimeCourses(), teamScoring = team)
}

/** Командный зачёт для аналитики: none / groups / both (общие зачёты всегда строятся из зачётов в группах). */
private fun TeamScoring?.analyticsValue(): String = when {
    this == null -> "none"
    overallScopes.isEmpty() -> "groups"
    else -> "both"
}

/** Формат соревнования для аналитики: forward / marking / by_choice_score / by_choice_min_controls. */
private fun OrienteeringCompetition.analyticsFormat(): String =
    if (direction == OrienteeringDirection.BY_CHOICE) {
        "by_choice_" + byChoiceMode.name.lowercase()
    } else {
        direction.name.lowercase()
    }

package com.competra.remote.repository.events

import com.competra.domain.models.Coordinates
import com.competra.domain.models.CropRect
import com.competra.domain.models.cyclic_event.ClubMatch
import com.competra.domain.models.cyclic_event.CyclicEventDetails
import com.competra.domain.models.cyclic_event.EventParticipantGroup
import com.competra.domain.models.cyclic_event.RegistrationTeamOption
import com.competra.domain.models.cyclic_event.RegistrationTeamOptions
import com.competra.domain.models.events.EventStatus
import com.competra.domain.models.events.EventType
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.ranksByScore
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.remote.response.events.CompetitionDetailResponse
import com.competra.remote.response.events.ParticipantGroupDetailResponse
import com.competra.domain.models.orienteering.ResultsStatus
import com.competra.domain.repository.events.CyclicEventDetailsRepository
import com.competra.remote.datasource.events.CyclicEventDetailsRemoteDataSource
import com.competra.remote.request.events.RegisterEventRequest
import com.competra.remote.response.events.ParticipantPublicResponse

/**
 * Реализация репозитория для получения деталей соревнования.
 *
 * @param dataSource Источник данных для работы с API.
 */
class CyclicEventDetailsRepositoryImpl(
    private val dataSource: CyclicEventDetailsRemoteDataSource
) : CyclicEventDetailsRepository {

    override suspend fun getEventDetails(eventId: String, userId: String?): Result<CyclicEventDetails?> {
        return dataSource.getEventDetails(eventId, userId)
            .map { response ->
                response.result?.let { dto ->
                    CyclicEventDetails(
                        eventId = dto.id,
                        organizationId = dto.mainOrganizerId ?: "",
                        organizingClubId = dto.organizingClubId,
                        organizerFirstName = dto.organizerFirstName,
                        organizerLastName = dto.organizerLastName,
                        organizerMiddleName = dto.organizerMiddleName,
                        title = dto.title,
                        description = dto.description ?: "",
                        startDate = dto.startDate,
                        startTime = dto.startTime,
                        endDate = dto.endDate ?: dto.startDate,
                        registrationStartDate = dto.registrationStart ?: 0L,
                        endRegistrationDate = dto.registrationEnd ?: dto.startDate,
                        maxParticipants = dto.maxParticipants ?: 0,
                        city = dto.address ?: "",
                        coordinates = dto.coordinates?.let { Coordinates(it.latitude, it.longitude) },
                        feeAmount = dto.feeAmount,
                        feeCurrency = dto.feeCurrency,
                        regulationUrl = dto.regulationUrl,
                        mapUrl = dto.mapUrl,
                        resultsUrl = dto.resultsUrl,
                        contactPhone = dto.contactPhone,
                        contactEmail = dto.contactEmail,
                        website = dto.website,
                        timeZoneId = dto.timeZoneId,
                        participantGroups = dto.participantGroups.map { group ->
                            EventParticipantGroup(
                                groupId = group.groupId,
                                title = group.title,
                                description = null,
                                maxParticipant = group.maxParticipants ?: 0,
                                registeredParticipant = group.registeredCount,
                                distanceName = group.distanceName,
                                distanceLengthMeters = group.distanceLengthMeters,
                                distanceClimbMeters = group.distanceClimbMeters,
                                distanceControlsCount = group.distanceControlsCount,
                                distanceDescription = group.distanceDescription,
                                controlTimeMinutes = group.controlTimeMinutes,
                                overtimePolicy = groupOvertimePolicy(dto, group),
                                gender = group.gender,
                                minAge = group.minAge,
                                maxAge = group.maxAge
                            )
                        },
                        status = mapStatus(dto.status),
                        eventType = mapEventType(dto.kindOfSport),
                        resultsStatus = mapResultsStatus(dto.resultsStatus),
                        isUserRegistered = dto.isUserRegistered,
                        hasStarted = dto.status in STARTED_STATUSES,
                        viewerIsOrganizer = dto.viewerIsOrganizer,
                        imageUrl = dto.imageUrl,
                        imageCropRect = toCropRect(
                            dto.coverCropX,
                            dto.coverCropY,
                            dto.coverCropWidth,
                            dto.coverCropHeight
                        )
                    )
                }
            }
    }

    override suspend fun registerToEvent(
        eventId: String,
        groupId: String,
        firstName: String,
        lastName: String,
        commandName: String?,
        teamId: String?
    ): Result<Unit> {
        return dataSource.registerToEvent(
            RegisterEventRequest(
                competitionId = eventId,
                groupId = groupId,
                firstName = firstName,
                lastName = lastName,
                commandName = commandName,
                teamId = teamId
            )
        ).mapCatching { }
    }

    override suspend fun getRegistrationTeamOptions(eventId: String): Result<RegistrationTeamOptions> {
        return dataSource.getRegistrationTeamOptions(eventId)
            .map { response ->
                val dto = response.result ?: return@map RegistrationTeamOptions()
                RegistrationTeamOptions(
                    options = dto.options.orEmpty().map { option ->
                        RegistrationTeamOption(
                            teamId = option.teamId,
                            clubId = option.clubId,
                            clubName = option.clubName,
                            teamName = option.teamName,
                            label = option.label
                        )
                    },
                    protocolNames = dto.protocolNames.orEmpty(),
                    suggestedCommandName = dto.suggestedCommandName
                )
            }
    }

    override suspend fun matchClubs(commandName: String): Result<List<ClubMatch>> {
        return dataSource.matchClubs(commandName)
            .map { response ->
                response.result.orEmpty().map { ClubMatch(
                    id = it.id,
                    name = it.name,
                    allowJoinRequests = it.allowJoinRequests
                ) }
            }
    }

    override suspend fun cancelRegistration(eventId: String): Result<Unit> {
        return dataSource.cancelRegistration(eventId)
            .mapCatching { }
    }

    override suspend fun getParticipants(
        eventId: String,
        groupId: String
    ): Result<List<OrienteeringParticipant>> {
        return dataSource.getParticipantsByGroup(groupId)
            .map { response ->
                response.result?.map { it.toDomain() } ?: emptyList()
            }
    }

    private fun toCropRect(x: Double?, y: Double?, width: Double?, height: Double?): CropRect? {
        if (x == null || y == null || width == null || height == null) return null
        return CropRect(x, y, width, height)
    }

    private fun ParticipantPublicResponse.toDomain(): OrienteeringParticipant {
        return OrienteeringParticipant(
            id = id,
            userId = userId ?: "",
            firstName = firstName,
            lastName = lastName,
            groupId = 0L,
            groupName = groupName,
            competitionId = "",
            commandName = commandName ?: "",
            // 0 — номер ещё не назначен (самостоятельная регистрация до жеребьёвки)
            startNumber = startNumber.takeIf { it > 0 }?.toString().orEmpty(),
            startTime = startTime,
            chipNumber = chipNumber.toString(),
            comment = comment ?: "",
            isChipGiven = isChipGiven,
            isOutOfCompetition = isOutOfCompetition ?: false
        )
    }

    private companion object {
        /** Серверные статусы «соревнование уже стартовало» — как `STARTED_STATUSES` в eSport. */
        val STARTED_STATUSES = setOf("IN_PROGRESS", "FINISHED", "ARCHIVED")
    }

    private fun mapStatus(status: String): EventStatus = when (status) {
        "REGISTRATION_OPEN" -> EventStatus.REGISTRATION
        "REGISTRATION_CLOSED" -> EventStatus.REGISTRATION_CLOSED
        "IN_PROGRESS" -> EventStatus.STARTED
        "FINISHED" -> EventStatus.FINISHED
        "CANCELLED" -> EventStatus.CANCELLED
        else -> EventStatus.CREATED
    }

    private fun mapEventType(kindOfSport: String): EventType = when (kindOfSport) {
        "Orienteering" -> EventType.CyclicEvent.Orienteering
        "CrossCountrySki" -> EventType.CyclicEvent.CrossCountry
        "TrailRunning" -> EventType.CyclicEvent.TrailRunning
        else -> EventType.CyclicEvent.Orienteering
    }

    private fun mapResultsStatus(resultsStatus: String): ResultsStatus = try {
        ResultsStatus.valueOf(resultsStatus)
    } catch (e: IllegalArgumentException) {
        ResultsStatus.NOT_PUBLISHED
    }
}

/**
 * Политика КВ группы: у формата на дистанции она своя для дистанций по времени и по баллам. Старый
 * сервер (без эффективного формата группы и новых политик) — политика соревнования.
 */
private fun groupOvertimePolicy(dto: CompetitionDetailResponse, group: ParticipantGroupDetailResponse): String? {
    val direction = OrienteeringDirection.entries.firstOrNull { it.name == group.direction } ?: return dto.overtimePolicy
    val byScore = ranksByScore(direction, ByChoiceMode.fromString(group.byChoiceMode))
    return (if (byScore) dto.scoreOvertimePolicy else dto.timeOvertimePolicy) ?: dto.overtimePolicy
}

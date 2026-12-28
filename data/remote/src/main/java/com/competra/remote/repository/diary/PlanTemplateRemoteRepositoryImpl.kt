package com.competra.remote.repository.diary

import com.competra.domain.models.diary.PlanTemplate
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TargetIntensity
import com.competra.domain.models.diary.TemplateSession
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.typeName
import com.competra.domain.models.diary.value
import com.competra.domain.repository.diary.PlanTemplateRemoteRepository
import com.competra.remote.datasource.diary.PlanTemplateRemoteDataSource
import com.competra.remote.request.diary.PlanTemplateRequest
import com.competra.remote.request.diary.TemplateSessionDto
import com.competra.remote.response.diary.PlanTemplateResponse

/** Реализация [PlanTemplateRemoteRepository] на Retrofit. */
class PlanTemplateRemoteRepositoryImpl(
    private val dataSource: PlanTemplateRemoteDataSource
) : PlanTemplateRemoteRepository {

    override suspend fun saveTemplates(templates: List<PlanTemplate>): Result<List<PlanTemplate>> =
        dataSource.saveTemplates(templates.map { it.toRequest() }).mapCatching { response ->
            templates.zip(response.result!!) { local, server -> server.toDomain().copy(id = local.id) }
        }

    override suspend fun getTemplates(): Result<List<PlanTemplate>> =
        dataSource.getTemplates().mapCatching { it.result!!.map { template -> template.toDomain() } }

    override suspend fun deleteTemplate(remoteId: Long): Result<Unit> = dataSource.deleteTemplate(
        remoteId
    ).mapCatching { }

    private fun PlanTemplate.toRequest() = PlanTemplateRequest(
        planTemplateId = remoteId,
        title = title,
        sessions = sessions.map {
            TemplateSessionDto(
                it.dayOfWeek, it.sortOrder, it.sportType.name, it.workoutType.name, it.title, it.description,
                it.targetDurationSeconds, it.targetDistanceMeters, it.targetIntensity?.typeName, it.targetIntensity?.value
            )
        }
    )

    /** Плановые с незнакомым видом спорта пропускаются. */
    private fun PlanTemplateResponse.toDomain() = PlanTemplate(
        remoteId = id,
        title = title,
        sessions = sessions.orEmpty().mapNotNull { dto ->
            val sport = SportType.fromName(dto.sportType) ?: return@mapNotNull null
            TemplateSession(
                dayOfWeek = dto.dayOfWeek.coerceIn(1, 7),
                sortOrder = dto.sortOrder ?: 0,
                sportType = sport,
                workoutType = WorkoutType.fromName(dto.workoutType) ?: WorkoutType.OTHER,
                title = dto.title,
                description = dto.description,
                targetDurationSeconds = dto.targetDurationSeconds,
                targetDistanceMeters = dto.targetDistanceMeters,
                targetIntensity = TargetIntensity.of(dto.targetIntensityType, dto.targetIntensityValue)
            )
        },
        isSynced = true,
        isDeleted = isDeleted,
        serverUpdatedAt = updatedAt.takeIf { it > 0L }
    )
}

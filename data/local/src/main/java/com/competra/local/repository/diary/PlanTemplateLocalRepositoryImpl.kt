package com.competra.local.repository.diary

import com.competra.domain.models.diary.PlanTemplate
import com.competra.domain.repository.diary.PlanTemplateLocalRepository
import com.competra.local.dao.diary.PlanTemplateDao
import com.competra.local.mappers.toDomain
import com.competra.local.mappers.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Реализация [PlanTemplateLocalRepository] на Room. */
class PlanTemplateLocalRepositoryImpl(private val dao: PlanTemplateDao) : PlanTemplateLocalRepository {

    override suspend fun save(template: PlanTemplate, markUnsynced: Boolean): Result<PlanTemplate> = runCatching {
        val toSave = if (markUnsynced) template.copy(
                isSynced = false,
                lastModified = System.currentTimeMillis(),
                syncError = null
            ) else template
        val id = dao.insert(toSave.toEntity())
        dao.getById(id)?.toDomain() ?: error("Failed to fetch saved template $id")
    }

    override suspend fun getById(id: Long): PlanTemplate? = dao.getById(id)?.toDomain()

    override fun observeActive(): Flow<List<PlanTemplate>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    override suspend fun markDeleted(id: Long): Result<Unit> = runCatching<Unit> {
        val existing = dao.getById(id) ?: return@runCatching
        dao.insert(existing.copy(isDeleted = true, isSynced = false, lastModified = System.currentTimeMillis()))
    }

    override suspend fun getUnsynced(): List<PlanTemplate> = dao.getUnsynced().map { it.toDomain() }

    override suspend fun getAll(): List<PlanTemplate> = dao.getAll().map { it.toDomain() }

    override suspend fun purge(id: Long) = dao.delete(id)
}

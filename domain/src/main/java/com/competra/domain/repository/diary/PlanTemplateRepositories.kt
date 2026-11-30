package com.competra.domain.repository.diary

import com.competra.domain.models.diary.PlanTemplate
import kotlinx.coroutines.flow.Flow

/** Локальный репозиторий шаблонов недели (этап 3д). */
interface PlanTemplateLocalRepository {
    suspend fun save(template: PlanTemplate, markUnsynced: Boolean = true): Result<PlanTemplate>
    suspend fun getById(id: Long): PlanTemplate?

    /** Неудалённые шаблоны. */
    fun observeActive(): Flow<List<PlanTemplate>>
    suspend fun markDeleted(id: Long): Result<Unit>
    suspend fun getUnsynced(): List<PlanTemplate>
    suspend fun getAll(): List<PlanTemplate>
    suspend fun purge(id: Long)
}

/** Удалённый репозиторий шаблонов недели (eSport `/diary/plan-templates`). */
interface PlanTemplateRemoteRepository {
    suspend fun saveTemplates(templates: List<PlanTemplate>): Result<List<PlanTemplate>>
    suspend fun getTemplates(): Result<List<PlanTemplate>>
    suspend fun deleteTemplate(remoteId: Long): Result<Unit>
}

package com.competra.diary.data.interactors

import android.content.Context
import com.competra.core.sync.WorkoutSyncBootstrap
import com.competra.domain.models.diary.PlanTemplate
import com.competra.domain.repository.diary.PlanTemplateLocalRepository
import kotlinx.coroutines.flow.Flow

/** Шаблоны недели (этап 3д): правки — в Room, следом синк дневника. */
class PlanTemplateInteractor(
    private val localRepository: PlanTemplateLocalRepository,
    private val context: Context
) {
    fun observeActive(): Flow<List<PlanTemplate>> = localRepository.observeActive()
    suspend fun getById(id: Long): PlanTemplate? = localRepository.getById(id)

    suspend fun save(template: PlanTemplate): Result<PlanTemplate> =
        localRepository.save(template).onSuccess { WorkoutSyncBootstrap.enqueue(context) }

    suspend fun delete(id: Long): Result<Unit> =
        localRepository.markDeleted(id).onSuccess { WorkoutSyncBootstrap.enqueue(context) }
}

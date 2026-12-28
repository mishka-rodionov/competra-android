package com.competra.local.repository.diary

import com.competra.domain.models.diary.DeviceWorkout
import com.competra.domain.models.diary.DeviceWorkoutDraft
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutSourceLink
import com.competra.domain.repository.diary.DeviceWorkoutLocalRepository
import com.competra.local.dao.diary.DeviceSyncDao
import com.competra.local.entities.diary.DeviceWorkoutDraftEntity
import com.competra.local.entities.diary.DismissedDeviceRecordEntity
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Черновики тренировок с часов и надгробия удалённых записей (`watch-sync.md`, раздел 6) в Room. Черновик хранится JSON
 * (`DeviceWorkout`); не читающийся после обновления приложения — пропускается (запись придёт снова полным чтением).
 */
class DeviceWorkoutLocalRepositoryImpl(
    private val dao: DeviceSyncDao,
    private val gson: Gson = Gson()
) : DeviceWorkoutLocalRepository {

    override fun observeDrafts(): Flow<List<DeviceWorkoutDraft>> = dao.observeDrafts().map { list -> list.mapNotNull { it.toDomain() } }

    override suspend fun getDrafts(): List<DeviceWorkoutDraft> = dao.getDrafts().mapNotNull { it.toDomain() }

    override suspend fun saveDraft(draft: DeviceWorkoutDraft) {
        dao.insertDraft(
            DeviceWorkoutDraftEntity(
                source = draft.device.link.source.name,
                externalId = draft.device.link.externalId,
                duplicateOfWorkoutId = draft.duplicateOfWorkoutId,
                createdAt = draft.createdAt,
                payload = gson.toJson(draft.device)
            )
        )
    }

    override suspend fun deleteDraft(link: WorkoutSourceLink) = dao.deleteDraft(link.source.name, link.externalId)

    override suspend fun deleteDraftsFor(workoutId: Long) = dao.deleteDraftsFor(workoutId)

    override suspend fun getDismissedLinks(): Set<WorkoutSourceLink> =
        dao.getDismissed().mapNotNull { record -> WorkoutSource.fromName(
            record.source
        )?.let { WorkoutSourceLink(it, record.externalId) } }.toSet()

    override suspend fun rememberDismissed(links: Collection<WorkoutSourceLink>) {
        if (links.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.insertDismissed(
            links.map { DismissedDeviceRecordEntity(
                source = it.source.name,
                externalId = it.externalId,
                dismissedAt = now
            ) }
        )
    }

    private fun DeviceWorkoutDraftEntity.toDomain(): DeviceWorkoutDraft? {
        val device = runCatching { gson.fromJson(payload, DeviceWorkout::class.java) }.getOrNull() ?: return null
        // Gson не знает о non-null Kotlin: битый JSON даст null в обязательных полях.
        @Suppress("SENSELESS_COMPARISON")
        if (device.link == null || device.sportType == null || device.laps == null) return null
        return DeviceWorkoutDraft(device = device, duplicateOfWorkoutId = duplicateOfWorkoutId, createdAt = createdAt)
    }
}

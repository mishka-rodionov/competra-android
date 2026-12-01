package com.competra.remote.repository.diary

import com.competra.domain.models.diary.DeviceSyncError
import com.competra.domain.repository.diary.DeviceConnectionRemoteRepository
import com.competra.remote.datasource.diary.DeviceConnectionRemoteDataSource
import com.competra.remote.request.diary.HealthConnectStateRequest

/** Реализация [DeviceConnectionRemoteRepository] на Retrofit. */
class DeviceConnectionRemoteRepositoryImpl(
    private val dataSource: DeviceConnectionRemoteDataSource
) : DeviceConnectionRemoteRepository {

    override suspend fun giveConsent(): Result<Long?> = dataSource.giveConsent().mapCatching { it.result?.consentAt }

    override suspend fun revokeConsent(): Result<Unit> = dataSource.revokeConsent().map { }

    override suspend fun reportHealthConnect(
        isError: Boolean,
        lastSyncAt: Long?,
        lastError: DeviceSyncError?,
        deviceLabel: String,
        skippedCount: Int
    ): Result<Unit> = dataSource.reportHealthConnect(
        HealthConnectStateRequest(
            status = if (isError) "ERROR" else "ACTIVE",
            lastSyncAt = lastSyncAt,
            lastError = lastError?.name,
            deviceLabel = deviceLabel,
            skippedCount = skippedCount
        )
    ).map { }

    override suspend fun disconnectHealthConnect(): Result<Unit> = dataSource.disconnectHealthConnect().map { }
}

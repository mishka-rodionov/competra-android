package com.competra.remote.datasource.diary

import com.competra.remote.base.CommonModel
import com.competra.remote.request.diary.HealthConnectStateRequest
import com.competra.remote.response.diary.DeviceSyncConsentResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST
import retrofit2.http.PUT

/** «Часы и сервисы» на сервере (eSport `DeviceConnectionRouting.kt`, спека `watch-sync.md`, раздел 10.2). */
interface DeviceConnectionRemoteDataSource {

    @POST("user/device-sync-consent")
    suspend fun giveConsent(): Result<CommonModel<DeviceSyncConsentResponse>>

    @DELETE("user/device-sync-consent")
    suspend fun revokeConsent(): Result<CommonModel<DeviceSyncConsentResponse>>

    @PUT("diary/connections/health-connect")
    suspend fun reportHealthConnect(@Body request: HealthConnectStateRequest): Result<CommonModel<Any>>

    @DELETE("diary/connections/health-connect")
    suspend fun disconnectHealthConnect(): Result<CommonModel<Any>>
}

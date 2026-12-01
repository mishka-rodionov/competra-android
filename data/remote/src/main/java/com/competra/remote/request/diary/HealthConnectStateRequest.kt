package com.competra.remote.request.diary

import com.google.gson.annotations.SerializedName

/** Состояние Health Connect телефона для веба (`PUT /api/diary/connections/health-connect`). Без токенов и данных. */
data class HealthConnectStateRequest(
    @SerializedName("status") val status: String,
    @SerializedName("lastSyncAt") val lastSyncAt: Long?,
    @SerializedName("lastError") val lastError: String?,
    @SerializedName("deviceLabel") val deviceLabel: String,
    @SerializedName("skippedCount") val skippedCount: Int
)

package com.competra.remote.response.diary

import com.google.gson.annotations.SerializedName

/** Ответ `POST` / `DELETE /api/user/device-sync-consent`: время согласия, Unix ms; `null` — отозвано. */
data class DeviceSyncConsentResponse(
    @SerializedName("consentAt") val consentAt: Long? = null
)

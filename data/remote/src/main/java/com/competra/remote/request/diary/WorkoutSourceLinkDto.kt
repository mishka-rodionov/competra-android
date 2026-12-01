package com.competra.remote.request.diary

import com.google.gson.annotations.SerializedName

/**
 * Внешний id тренировки у источника (`sourceLinks`, eSport `docs/API.md`, раздел «Синхронизация с часов»). Телефон
 * шлёт только `HEALTH_CONNECT`, сервер возвращает все связи.
 */
data class WorkoutSourceLinkDto(
    @SerializedName("source") val source: String,
    @SerializedName("externalId") val externalId: String
)

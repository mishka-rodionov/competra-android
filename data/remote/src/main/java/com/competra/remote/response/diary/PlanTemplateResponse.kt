package com.competra.remote.response.diary

import com.competra.remote.request.diary.TemplateSessionDto
import com.google.gson.annotations.SerializedName

/** Шаблон недели с сервера; удалённые тоже приходят. */
data class PlanTemplateResponse(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String,
    @SerializedName("sessions") val sessions: List<TemplateSessionDto>?,
    @SerializedName("isDeleted") val isDeleted: Boolean,
    @SerializedName("updatedAt") val updatedAt: Long
)

package com.competra.remote.response.diary

import com.google.gson.annotations.SerializedName

/** Результат пользователя на соревновании Competra (`GET diary/race-results`). */
data class RaceResultResponse(
    @SerializedName("competitionId") val competitionId: String,
    @SerializedName("competitionTitle") val competitionTitle: String,
    @SerializedName("date") val date: String,
    @SerializedName("participantId") val participantId: String,
    @SerializedName("groupName") val groupName: String,
    @SerializedName("status") val status: String?,
    @SerializedName("rank") val rank: Int?,
    @SerializedName("rankedCount") val rankedCount: Int,
    @SerializedName("timeSeconds") val timeSeconds: Long?,
    @SerializedName("gapSeconds") val gapSeconds: Long?,
    @SerializedName("resultLine") val resultLine: String,
    @SerializedName("resultUrl") val resultUrl: String
)

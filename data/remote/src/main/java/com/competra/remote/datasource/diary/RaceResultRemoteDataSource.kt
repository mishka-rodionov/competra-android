package com.competra.remote.datasource.diary

import com.competra.remote.base.CommonModel
import com.competra.remote.response.diary.RaceResultResponse
import retrofit2.http.GET
import retrofit2.http.Query

/** Результаты пользователя по соревнованиям (eSport `DiaryRouting.kt`, `/diary/race-results`). */
interface RaceResultRemoteDataSource {

    @GET("diary/race-results")
    suspend fun getRaceResults(
        @Query("from") from: String?,
        @Query("to") to: String?
    ): Result<CommonModel<List<RaceResultResponse>>>
}

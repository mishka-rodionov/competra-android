package com.competra.remote.datasource.diary

import com.competra.remote.base.CommonModel
import com.competra.remote.request.diary.SeasonRequest
import com.competra.remote.request.diary.TrainingBlockRequest
import com.competra.remote.response.diary.SeasonResponse
import com.competra.remote.response.diary.TrainingBlockResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** Сезоны и блоки плана (eSport `DiaryRouting.kt`). */
interface SeasonRemoteDataSource {

    @POST("diary/seasons")
    suspend fun saveSeasons(@Body requests: List<SeasonRequest>): Result<CommonModel<List<SeasonResponse>>>

    @GET("diary/seasons")
    suspend fun getSeasons(): Result<CommonModel<List<SeasonResponse>>>

    @DELETE("diary/seasons/{id}")
    suspend fun deleteSeason(@Path("id") id: Long): Result<CommonModel<Any>>

    @POST("diary/training-blocks")
    suspend fun saveBlocks(@Body requests: List<TrainingBlockRequest>): Result<CommonModel<List<TrainingBlockResponse>>>

    @GET("diary/training-blocks")
    suspend fun getBlocks(): Result<CommonModel<List<TrainingBlockResponse>>>

    @DELETE("diary/training-blocks/{id}")
    suspend fun deleteBlock(@Path("id") id: Long): Result<CommonModel<Any>>
}

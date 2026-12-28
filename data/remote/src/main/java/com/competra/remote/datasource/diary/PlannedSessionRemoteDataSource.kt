package com.competra.remote.datasource.diary

import com.competra.remote.base.CommonModel
import com.competra.remote.request.diary.PlannedSessionRequest
import com.competra.remote.response.diary.PlannedSessionResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** Плановые тренировки дневника (eSport `DiaryRouting.kt`, `/diary/planned-sessions`). */
interface PlannedSessionRemoteDataSource {

    @POST("diary/planned-sessions")
    suspend fun saveSessions(
        @Body requests: List<PlannedSessionRequest>
    ): Result<CommonModel<List<PlannedSessionResponse>>>

    /** Все плановые пользователя, включая удалённые; `from` / `to` синк не передаёт. */
    @GET("diary/planned-sessions")
    suspend fun getSessions(): Result<CommonModel<List<PlannedSessionResponse>>>

    @DELETE("diary/planned-sessions/{id}")
    suspend fun deleteSession(@Path("id") id: Long): Result<CommonModel<Any>>
}

package com.competra.remote.datasource.diary

import com.competra.remote.base.CommonModel
import com.competra.remote.request.diary.PlanTemplateRequest
import com.competra.remote.response.diary.PlanTemplateResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** Шаблоны недели (eSport `DiaryRouting.kt`, `/diary/plan-templates`). */
interface PlanTemplateRemoteDataSource {

    @POST("diary/plan-templates")
    suspend fun saveTemplates(
        @Body requests: List<PlanTemplateRequest>
    ): Result<CommonModel<List<PlanTemplateResponse>>>

    @GET("diary/plan-templates")
    suspend fun getTemplates(): Result<CommonModel<List<PlanTemplateResponse>>>

    @DELETE("diary/plan-templates/{id}")
    suspend fun deleteTemplate(@Path("id") id: Long): Result<CommonModel<Any>>
}

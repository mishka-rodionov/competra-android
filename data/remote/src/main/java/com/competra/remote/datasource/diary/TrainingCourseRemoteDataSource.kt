package com.competra.remote.datasource.diary

import com.competra.remote.base.CommonModel
import com.competra.remote.request.diary.TrainingCourseRequest
import com.competra.remote.response.diary.TrainingCourseResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** Тренировочные дистанции азимутной тренировки (eSport `DiaryRouting.kt`). */
interface TrainingCourseRemoteDataSource {

    @POST("diary/training-courses")
    suspend fun saveCourses(
        @Body requests: List<TrainingCourseRequest>
    ): Result<CommonModel<List<TrainingCourseResponse>>>

    @GET("diary/training-courses")
    suspend fun getCourses(): Result<CommonModel<List<TrainingCourseResponse>>>

    @DELETE("diary/training-courses/{id}")
    suspend fun deleteCourse(@Path("id") id: Long): Result<CommonModel<Any>>
}

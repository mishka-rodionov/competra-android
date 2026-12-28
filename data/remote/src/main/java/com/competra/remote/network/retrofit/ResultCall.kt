package com.competra.remote.network.retrofit

import com.competra.domain.exception.ConflictException
import com.competra.domain.exception.NetworkException
import com.competra.remote.base.BaseError
import com.competra.remote.base.BaseModel
import com.google.gson.Gson
import com.google.gson.JsonParseException
import okhttp3.Request
import okio.Timeout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class ResultCall<T : BaseModel>(private val request: Call<T>) : Call<Result<T>> {

    final override fun enqueue(callback: Callback<Result<T>>) {
        request.enqueue(
            object : Callback<T> {
                override fun onResponse(call: Call<T>, response: Response<T>) {
                    if (response.isSuccessful) {
                        handleSuccessResponse(callback, call, response)
                    } else {
                        handleErrorResponse(callback, call, response)
                    }
                }

                override fun onFailure(call: Call<T>, throwable: Throwable) {
                    handleError(callback, call, throwable)
                }
            }
        )
    }

    final override fun isCanceled(): Boolean {
        return request.isCanceled
    }

    final override fun isExecuted(): Boolean {
        return request.isExecuted
    }

    final override fun request(): Request {
        return request.request()
    }

    final override fun timeout(): Timeout {
        return request.timeout()
    }

    final override fun cancel() {
        request.cancel()
    }

    fun handleSuccessResponse(callback: Callback<Result<T>>, call: Call<T>, response: Response<T>) {
        try {
            val body = response.body()!!
            if (body.status != 1) {
                callback.onResponse(
                    this@ResultCall,
                    Response.success(
                        response.code(),
                        Result.failure(getError(response))
                    )
                )
            } else {
                callback.onResponse(
                    this@ResultCall,
                    Response.success(
                        response.code(),
                        Result.success(body)
                    )
                )
            }
        } catch (exception: Throwable) {
            callback.onResponse(
                this@ResultCall,
                Response.success(
                    Result.failure(exception)
                )
            )
        }
    }

    fun handleErrorResponse(callback: Callback<Result<T>>, call: Call<T>, response: Response<T>) {
        val payload = response.errorBody()?.string()
        val serverError = parseError(payload)
        val error = if (response.code() == HTTP_CONFLICT) {
            ConflictException(
                httpCode = response.code(),
                serverPayload = payload,
                serverMessage = serverError?.message
            )
        } else {
            serverError.toException(httpCode = response.code())
        }
        callback.onResponse(
            this@ResultCall,
            Response.success(
                Result.failure(error)
            )
        )
    }

    fun handleError(callback: Callback<Result<T>>, call: Call<T>, throwable: Throwable) {
        callback.onResponse(
            this@ResultCall,
            Response.success(Result.failure(throwable))
        )
    }

    /** Ошибка из ответа 2xx со `status != 1`. */
    fun getError(response: Response<T>): Throwable =
        response.body()?.getFirstErrorMessage().toException(httpCode = response.code())

    /** Первая ошибка из тела ответа не 2xx; null — тело пустое, не JSON или без `errors`. */
    private fun parseError(payload: String?): BaseError? = try {
        gson.fromJson(payload, BaseModel::class.java)?.getFirstErrorMessage()
    } catch (_: JsonParseException) {
        // Не наш формат: страница ошибки прокси, обрезанный ответ. Хватит HTTP-кода.
        null
    }

    private fun BaseError?.toException(httpCode: Int): NetworkException =
        NetworkException(code = this?.code?.takeIf { it != 0 } ?: httpCode, serverMessage = this?.message)

    override fun execute(): Response<Result<T>> {
        return try {
            val response = request.execute()
            val body = response.body()
            if (body == null) {
                Response.success(Result.failure(NullPointerException(request.toString())))
            } else {
                Response.success(Result.success(body))
            }
        } catch (exception: Throwable) {
            Response.success(Result.failure(exception))
        }
    }

    override fun clone(): Call<Result<T>> {
        return ResultCall(request.clone())
    }

    companion object {
        private const val HTTP_CONFLICT = 409
        private val gson = Gson()
    }
}
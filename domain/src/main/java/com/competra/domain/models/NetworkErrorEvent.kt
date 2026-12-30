package com.competra.domain.models

import com.competra.domain.exception.ConflictException
import com.competra.domain.exception.NetworkException
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Событие сетевой ошибки для передачи из feature-модулей в MainActivity.
 *
 * Готового текста для пользователя здесь нет: [message] может быть пустым или техническим.
 * Что показать, решает `ResourceProvider.errorText` в `:core:ui`.
 *
 * @property code Код ошибки (null, если ошибка не от сервера).
 * @property message Текстовое сообщение об ошибке.
 * @property reason Из-за чего запрос не удался.
 */
data class NetworkErrorEvent(
    val code: Int?,
    val message: String?,
    val reason: Reason = Reason.OTHER
) {

    /** Сервер больше не принимает токен: поможет только новый вход. */
    val isSessionExpired: Boolean get() = code == HTTP_UNAUTHORIZED

    /** Причина ошибки. */
    enum class Reason {
        /** Нет связи с сервером. */
        NO_CONNECTION,

        /** Сервер не ответил вовремя. */
        TIMEOUT,

        /** Сервер ответил ошибкой, или сбой не связан с сетью. */
        OTHER
    }
}

private const val HTTP_UNAUTHORIZED = 401

/** Переводит ошибку запроса в событие для показа. Единственное место, где это делается. */
fun Throwable.toNetworkErrorEvent(): NetworkErrorEvent = when (this) {
    is NetworkException -> NetworkErrorEvent(code = code, message = serverMessage)
    is ConflictException -> NetworkErrorEvent(code = httpCode, message = serverMessage)
    // SocketTimeoutException и общий таймаут OkHttp.
    is InterruptedIOException ->
        NetworkErrorEvent(code = null, message = null, reason = NetworkErrorEvent.Reason.TIMEOUT)
    is IOException ->
        NetworkErrorEvent(code = null, message = null, reason = NetworkErrorEvent.Reason.NO_CONNECTION)
    else -> NetworkErrorEvent(code = null, message = message)
}

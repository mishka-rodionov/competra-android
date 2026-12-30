package com.competra.domain.exception

import java.io.IOException

/**
 * Запрос не удался временно: нет связи, сервер упал, перезапускается или просит подождать. Тот же
 * запрос позже может пройти, поэтому по такой ошибке нельзя судить о данных на сервере.
 */
val Throwable.isTemporaryFailure: Boolean
    get() = this is IOException || (this is NetworkException && code.isTemporaryHttpCode())

private fun Int.isTemporaryHttpCode(): Boolean =
    this == HTTP_REQUEST_TIMEOUT || this == HTTP_TOO_MANY_REQUESTS || this in HTTP_SERVER_ERROR..HTTP_LAST_SERVER_ERROR

private const val HTTP_REQUEST_TIMEOUT = 408
private const val HTTP_TOO_MANY_REQUESTS = 429
private const val HTTP_SERVER_ERROR = 500
private const val HTTP_LAST_SERVER_ERROR = 599

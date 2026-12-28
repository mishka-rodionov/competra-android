package com.competra.domain.exception

/**
 * Сервер ответил ошибкой (HTTP не 2xx или `status != 1`).
 *
 * Сбой связи — это не [NetworkException], а `IOException`: по типу синхронизация решает, повторять ли отправку.
 *
 * @property code Код ошибки из ответа сервера; если ответ не разобрался — HTTP-код.
 * @property serverMessage Текст ошибки из ответа сервера; null — в ответе его нет.
 */
class NetworkException(val code: Int, val serverMessage: String?) : Exception(serverMessage ?: "HTTP $code")

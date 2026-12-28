package com.competra.ui.labels

import androidx.annotation.StringRes
import com.competra.domain.models.NetworkErrorEvent
import com.competra.domain.models.toNetworkErrorEvent
import com.competra.resources.R
import com.competra.resources.ResourceProvider

/**
 * Текст ошибки для пользователя.
 *
 * Сообщения для людей сервер пишет по-русски, их показываем как есть. Английские («Unauthorized»,
 * «Not found», тексты исключений) — технические, вместо них — понятный текст по причине и коду.
 */
fun ResourceProvider.errorText(event: NetworkErrorEvent): String =
    event.message?.takeIf { event.code != HTTP_INTERNAL_ERROR && it.hasCyrillic() }
        ?: getString(event.fallbackRes())

/** Текст ошибки запроса для пользователя, когда она показывается прямо на экране. */
fun ResourceProvider.errorText(throwable: Throwable): String = errorText(throwable.toNetworkErrorEvent())

@StringRes
private fun NetworkErrorEvent.fallbackRes(): Int = when {
    reason == NetworkErrorEvent.Reason.NO_CONNECTION -> R.string.network_error_no_connection
    reason == NetworkErrorEvent.Reason.TIMEOUT -> R.string.network_error_timeout
    code == HTTP_UNAUTHORIZED -> R.string.network_error_unauthorized
    code == HTTP_CONFLICT -> R.string.network_error_conflict
    code in HTTP_INTERNAL_ERROR..HTTP_LAST_SERVER_ERROR -> R.string.network_error_server
    else -> R.string.network_error_unknown
}

private fun String.hasCyrillic(): Boolean = any { it in '\u0400'..'\u04FF' }

private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_CONFLICT = 409
private const val HTTP_INTERNAL_ERROR = 500
private const val HTTP_LAST_SERVER_ERROR = 599

package com.competra.profile.data

import com.competra.analytics.AnalyticsEvent.AuthFailureReason
import com.competra.domain.exception.NetworkException
import com.competra.domain.exception.isTemporaryFailure
import java.io.IOException

/** Причина неудачного входа для аналитики. */
internal fun Throwable.toAuthFailureReason(): AuthFailureReason = when {
    this is IOException -> AuthFailureReason.NETWORK
    isTemporaryFailure -> AuthFailureReason.SERVER
    this is NetworkException && code == INVALID_CODE_ERROR -> AuthFailureReason.INVALID_CODE
    else -> AuthFailureReason.UNKNOWN
}

/** Код ошибки eSport «Неверный или устаревший код» (`/user/verify_code`), приходит в ответе 200. */
private const val INVALID_CODE_ERROR = 1005

package com.competra.profile.data

import com.competra.analytics.AnalyticsEvent.AuthFailureReason
import com.competra.domain.exception.NetworkException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.UnknownHostException

/** Причина неудачного входа в событии `auth_login_failed`. */
class AuthFailureReasonsTest {

    @Test
    fun `неверный или устаревший код`() {
        assertEquals(AuthFailureReason.INVALID_CODE, NetworkException(1005, "Неверный код").toAuthFailureReason())
    }

    @Test
    fun `нет сети`() {
        assertEquals(AuthFailureReason.NETWORK, UnknownHostException().toAuthFailureReason())
    }

    @Test
    fun `сбой сервера`() {
        assertEquals(AuthFailureReason.SERVER, NetworkException(500, null).toAuthFailureReason())
        assertEquals(AuthFailureReason.SERVER, NetworkException(503, null).toAuthFailureReason())
    }

    @Test
    fun `остальное не выдаём за неверный код`() {
        assertEquals(AuthFailureReason.UNKNOWN, NetworkException(400, null).toAuthFailureReason())
        assertEquals(AuthFailureReason.UNKNOWN, IllegalStateException().toAuthFailureReason())
    }
}

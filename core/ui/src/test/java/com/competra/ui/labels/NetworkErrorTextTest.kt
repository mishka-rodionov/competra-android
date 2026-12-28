package com.competra.ui.labels

import com.competra.domain.exception.ConflictException
import com.competra.domain.exception.NetworkException
import com.competra.domain.models.NetworkErrorEvent
import com.competra.resources.R
import com.competra.resources.ResourceProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Что видит пользователь при ошибке запроса — [errorText]. */
class NetworkErrorTextTest {

    /** Вместо текста отдаёт id строки: так видно, какая выбрана. */
    private val resources = object : ResourceProvider {
        override fun getString(id: Int): String = "res:$id"
        override fun getString(id: Int, vararg args: Any): String = "res:$id"
        override fun coloredHtmlString(s: String?, color: String): String = s.orEmpty()
        override fun colorToHexCode(color: Int): String = ""
    }

    private fun assertFallback(expected: Int, error: Throwable) =
        assertEquals("res:$expected", resources.errorText(error))

    @Test
    fun `русский текст сервера показываем как есть`() {
        assertEquals("Заявка уже обработана", resources.errorText(NetworkException(422, "Заявка уже обработана")))
        assertEquals(
            "Регистрация завершена",
            resources.errorText(ConflictException(409, "{}", "Регистрация завершена"))
        )
        assertEquals("Повторите позже", resources.errorText(NetworkException(503, "Повторите позже")))
    }

    @Test
    fun `нет сети и таймаут`() {
        assertFallback(R.string.network_error_no_connection, UnknownHostException("Unable to resolve host"))
        assertFallback(R.string.network_error_timeout, SocketTimeoutException("timeout"))
    }

    @Test
    fun `401 — сессия истекла, а не пустота`() {
        assertFallback(R.string.network_error_unauthorized, NetworkException(401, null))
        assertFallback(R.string.network_error_unauthorized, NetworkException(401, "Unauthorized"))
    }

    @Test
    fun `конфликт без причины для пользователя`() {
        assertFallback(R.string.network_error_conflict, ConflictException(409, null))
        assertFallback(R.string.network_error_conflict, ConflictException(409, "{}", "Server record is newer"))
    }

    @Test
    fun `сбой сервера — без текста исключения, даже если в нём есть русские буквы`() {
        assertFallback(R.string.network_error_server, NetworkException(502, null))
        assertFallback(R.string.network_error_server, NetworkException(500, "duplicate key value (Иванов)"))
    }

    @Test
    fun `остальное — общий текст`() {
        assertFallback(R.string.network_error_unknown, NetworkException(404, "Not found"))
        assertFallback(R.string.network_error_unknown, IllegalStateException())
    }

    @Test
    fun `готовое сообщение экрана не меняется`() {
        val event = NetworkErrorEvent(code = null, message = "Без доступа к геолокации трек не записать")
        assertEquals("Без доступа к геолокации трек не записать", resources.errorText(event))
    }
}

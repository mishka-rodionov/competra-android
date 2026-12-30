package com.competra.core.sync

import com.competra.domain.exception.ConflictException
import com.competra.domain.exception.NetworkException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Когда локальную запись можно стирать после DELETE и какие ошибки дневник повторяет. */
class SyncErrorsTest {

    private fun outcomeOf(error: Throwable) = Result.failure<Unit>(error).deleteOutcome()

    private fun server(code: Int) = NetworkException(code, null)

    @Test
    fun `сервер подтвердил удаление`() {
        assertEquals(DeleteOutcome.PURGE, Result.success(Unit).deleteOutcome())
    }

    @Test
    fun `записи на сервере уже нет или он отказал окончательно`() {
        // 200 — ответ eSport «удалять нечего»: HTTP 200 со status = 0.
        listOf(200, 400, 403, 404, 410, 422).forEach {
            assertEquals("код $it", DeleteOutcome.PURGE, outcomeOf(server(it)))
        }
        assertEquals(DeleteOutcome.PURGE, outcomeOf(ConflictException(409, null)))
    }

    @Test
    fun `сбой связи, сбой сервера и истёкшая сессия — запись остаётся`() {
        assertEquals(DeleteOutcome.RETRY, outcomeOf(IOException("нет сети")))
        listOf(401, 408, 429, 500, 502, 503, 504).forEach {
            assertEquals("код $it", DeleteOutcome.RETRY, outcomeOf(server(it)))
        }
    }

    @Test
    fun `дневник повторяет временный сбой сервера`() {
        assertTrue(Result.failure<Unit>(server(503)).diaryErrorOrNull() is IOException)
    }

    @Test
    fun `дневник отличает окончательный отказ и успех`() {
        val rejected = server(422)
        assertSame(rejected, Result.failure<Unit>(rejected).diaryErrorOrNull())
        assertNull(Result.success(Unit).diaryErrorOrNull())
    }

    @Test
    fun `без входа дневник прерывает синхронизацию`() {
        assertThrows(SessionExpiredException::class.java) { Result.failure<Unit>(server(401)).diaryErrorOrNull() }
    }
}

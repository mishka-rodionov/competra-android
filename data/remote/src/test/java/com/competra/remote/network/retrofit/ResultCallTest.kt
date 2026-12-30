package com.competra.remote.network.retrofit

import com.competra.domain.exception.ConflictException
import com.competra.domain.exception.NetworkException
import com.competra.remote.base.CommonModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Во что [ResultCall] превращает ответы сервера и сбои связи. От типа исключения зависит синхронизация:
 * `IOException` — повторить позже, [ConflictException] — взять данные сервера, остальное — окончательный отказ.
 * Запрос идёт через настоящий Retrofit, ответ подставляет interceptor.
 */
class ResultCallTest {

    private interface Api {
        @GET("test")
        suspend fun load(): Result<CommonModel<String>>
    }

    /** Выполняет запрос в вызывающем потоке: ответ готов раньше, чем корутина приостановится. */
    private class SameThreadExecutor : AbstractExecutorService() {
        override fun execute(command: Runnable) = command.run()
        override fun shutdown() = Unit
        override fun shutdownNow(): List<Runnable> = emptyList()
        override fun isShutdown() = false
        override fun isTerminated() = false
        override fun awaitTermination(timeout: Long, unit: TimeUnit) = true
    }

    private fun request(
        context: CoroutineContext = EmptyCoroutineContext,
        isInstant: Boolean = false,
        reply: (Interceptor.Chain) -> Response
    ): Result<CommonModel<String>> {
        val client = OkHttpClient.Builder().addInterceptor(Interceptor { reply(it) })
        if (isInstant) client.dispatcher(Dispatcher(SameThreadExecutor()))
        val api = Retrofit.Builder()
            .baseUrl("http://localhost/")
            .client(client.build())
            .addConverterFactory(GsonConverterFactory.create())
            .addCallAdapterFactory(ResultCallAdapterFactory())
            .build()
            .createService(Api::class.java)
        return runBlocking { withContext(context) { api.load() } }
    }

    private fun respond(
        code: Int,
        body: String,
        context: CoroutineContext = EmptyCoroutineContext,
        isInstant: Boolean = false
    ) = request(context, isInstant) { chain ->
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("test")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }

    private fun Result<*>.networkException() = exceptionOrNull() as NetworkException

    @Test
    fun `успешный ответ`() {
        assertEquals("ok", respond(200, """{"status":1,"result":"ok"}""").getOrThrow().result)
    }

    @Test
    fun `JSON с ошибкой — код и текст сервера`() {
        val error = respond(422, """{"status":0,"errors":[{"code":422,"message":"Заявка уже обработана"}]}""")
            .networkException()

        assertEquals(422, error.code)
        assertEquals("Заявка уже обработана", error.serverMessage)
        assertEquals("Заявка уже обработана", error.message)
    }

    @Test
    fun `ошибка в ответе 200 — код и текст сервера`() {
        val error = respond(200, """{"status":0,"errors":[{"code":1005,"message":"Неверный или устаревший код"}]}""")
            .networkException()

        assertEquals(1005, error.code)
        assertEquals("Неверный или устаревший код", error.serverMessage)
    }

    @Test
    fun `не JSON — HTTP-код без текста страницы`() {
        val error = respond(502, "<html><body>502 Bad Gateway</body></html>").networkException()

        assertEquals(502, error.code)
        assertNull(error.serverMessage)
        assertEquals("HTTP 502", error.message)
    }

    @Test
    fun `JSON без ошибок и JSON другого формата — HTTP-код`() {
        listOf("""{"status":0}""", """{"error":"oops"}""", """{"status":"error"}""", "[]", "null").forEach { body ->
            val error = respond(400, body).networkException()
            assertEquals(body, 400, error.code)
            assertNull(body, error.serverMessage)
        }
    }

    @Test
    fun `пустое тело — HTTP-код`() {
        val error = respond(500, "").networkException()

        assertEquals(500, error.code)
        assertNull(error.serverMessage)
    }

    @Test
    fun `401 с телом и без него — код 401`() {
        val withBody = respond(401, """{"status":0,"errors":[{"code":401,"message":"Unauthorized"}]}""")
        val empty = respond(401, "")

        assertEquals(401, withBody.networkException().code)
        assertEquals(401, empty.networkException().code)
    }

    @Test
    fun `ошибка сервера — не IOException, синхронизация не считает её сбоем связи`() {
        listOf(400, 401, 404, 500, 503).forEach { code ->
            assertFalse("$code", (respond(code, "").exceptionOrNull() as Throwable) is IOException)
        }
    }

    @Test
    fun `409 — ConflictException с исходным телом`() {
        val body = """{"status":0,"result":{"id":7},"errors":[{"code":409,"message":"Регистрация завершена"}]}"""
        val error = respond(409, body).exceptionOrNull() as ConflictException

        assertEquals(409, error.httpCode)
        assertEquals(body, error.serverPayload)
        assertEquals("Регистрация завершена", error.serverMessage)
    }

    @Test
    fun `409 с пустым телом и не JSON — всё равно ConflictException`() {
        listOf("", "conflict").forEach { body ->
            val error = respond(409, body).exceptionOrNull() as ConflictException
            assertEquals(body, error.serverPayload)
            assertNull(error.serverMessage)
        }
    }

    @Test
    fun `нет сети — исходный IOException`() {
        val error = request { throw UnknownHostException("Unable to resolve host") }.exceptionOrNull()

        assertTrue(error is IOException)
        assertTrue(error is UnknownHostException)
    }

    @Test
    fun `таймаут — исходный IOException`() {
        assertTrue(request { throw SocketTimeoutException("timeout") }.exceptionOrNull() is SocketTimeoutException)
    }

    @Test
    fun `мгновенный ответ — ошибка не превращается в успех`() {
        listOf(EmptyCoroutineContext, Dispatchers.Default, Dispatchers.Unconfined).forEach { context ->
            val noNetwork = request(context, isInstant = true) { throw UnknownHostException("Unable to resolve host") }
            assertTrue("$context", noNetwork.exceptionOrNull() is UnknownHostException)

            val badRequest = respond(400, """{"status":0}""", context, isInstant = true)
            assertEquals("$context", 400, badRequest.networkException().code)

            val conflict = respond(409, "", context, isInstant = true)
            assertTrue("$context", conflict.exceptionOrNull() is ConflictException)
        }
    }

    @Test
    fun `мгновенный успешный ответ — значение доходит без обёртки`() {
        val result = respond(200, """{"status":1,"result":"ok"}""", isInstant = true)

        assertEquals("ok", result.getOrThrow().result)
    }
}

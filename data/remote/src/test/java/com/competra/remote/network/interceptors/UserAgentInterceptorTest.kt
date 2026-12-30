package com.competra.remote.network.interceptors

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

/** Версия приложения в `User-Agent`: по ней сервер отличает сборки, поэтому формат закреплён тестом. */
class UserAgentInterceptorTest {

    private fun sentUserAgents(userAgent: String, request: Request): List<String> {
        var sent = emptyList<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor(userAgent))
            .addInterceptor(
                Interceptor { chain ->
                    sent = chain.request().headers("User-Agent")
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("".toResponseBody())
                        .build()
                }
            )
            .build()
        client.newCall(request).execute().close()
        return sent
    }

    @Test
    fun `user agent carries version name, version code and application id`() {
        assertEquals(
            "Competra/1.0 (build 2; com.competra.debug; Android 14)",
            buildUserAgent("1.0", 2, "com.competra.debug", "14")
        )
    }

    @Test
    fun `every request gets exactly one user agent`() {
        val userAgent = buildUserAgent("1.0", 2, "com.competra", "14")
        val request = Request.Builder().url("http://localhost/").header("User-Agent", "other").build()

        assertEquals(listOf(userAgent), sentUserAgents(userAgent, request))
    }

    @Test
    fun `non ascii version name does not break requests`() {
        val userAgent = buildUserAgent("1.0-бета", 2, "com.competra", "14")

        assertEquals("Competra/1.0-???? (build 2; com.competra; Android 14)", userAgent)
        assertEquals(listOf(userAgent), sentUserAgents(userAgent, Request.Builder().url("http://localhost/").build()))
    }
}

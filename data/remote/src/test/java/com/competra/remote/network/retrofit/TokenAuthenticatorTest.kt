package com.competra.remote.network.retrofit

import com.competra.domain.exception.NetworkException
import com.competra.domain.repository.auth.TokenRepository
import com.competra.remote.base.CommonModel
import com.competra.remote.datasource.auth.AuthRemoteDataSource
import com.competra.remote.request.auth.RefreshRequest
import com.competra.remote.response.auth.AuthResponse
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.io.IOException
import java.lang.reflect.Proxy
import java.net.UnknownHostException

/** Истёкшую сессию нельзя путать со сбоем при обновлении токена: по ней приложение просит войти заново. */
class TokenAuthenticatorTest {

    private object ExpiredTokens : TokenRepository {
        override suspend fun saveTokens(access: String, refresh: String) = Unit
        override suspend fun getAccessToken() = "old"
        override suspend fun getRefreshToken() = "refresh"
        override suspend fun clear() = Unit
    }

    private class RefreshFails(private val error: Throwable) : AuthRemoteDataSource by unusedApi() {
        override suspend fun refreshToken(refreshRequest: RefreshRequest): Result<CommonModel<AuthResponse>> =
            Result.failure(error)
    }

    private fun authenticate(refreshError: Throwable): Request? {
        startKoin { modules(module { single<AuthRemoteDataSource> { RefreshFails(refreshError) } }) }
        val request = Request.Builder().url("http://localhost/").header("Authorization", "Bearer old").build()
        val unauthorized = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .build()
        return TokenAuthenticator(ExpiredTokens).authenticate(null, unauthorized)
    }

    @After
    fun tearDown() = stopKoin()

    @Test
    fun `сервер не принял refresh-токен - остаётся 401`() {
        assertNull(authenticate(NetworkException(401, "Refresh token expired")))
    }

    @Test
    fun `нет связи при обновлении токена - сбой связи, а не 401`() {
        assertThrows(IOException::class.java) { authenticate(UnknownHostException()) }
    }

    @Test
    fun `сервер упал при обновлении токена - тоже не 401`() {
        assertThrows(IOException::class.java) { authenticate(NetworkException(503, null)) }
    }

    private companion object {
        fun unusedApi(): AuthRemoteDataSource = Proxy.newProxyInstance(
            AuthRemoteDataSource::class.java.classLoader,
            arrayOf(AuthRemoteDataSource::class.java)
        ) { _, method, _ -> error("Неожиданный запрос: ${method.name}") } as AuthRemoteDataSource
    }
}

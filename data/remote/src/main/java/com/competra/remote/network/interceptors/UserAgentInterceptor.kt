package com.competra.remote.network.interceptors

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import okhttp3.Interceptor
import okhttp3.Response

private const val HEADER_USER_AGENT = "User-Agent"

/**
 * Подписывает каждый запрос версией приложения, чтобы сервер знал, с какой сборкой говорит.
 *
 * @property userAgent готовое значение заголовка, см. [buildUserAgent].
 */
class UserAgentInterceptor(private val userAgent: String) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(chain.request().newBuilder().header(HEADER_USER_AGENT, userAgent).build())
}

/**
 * Значение `User-Agent`: `Competra/<versionName> (build <versionCode>; <applicationId>; Android <версия>)`.
 *
 * Сервер сравнивает версии по числу после `build`, остальное — для чтения в логах. Символы вне ASCII
 * заменяются: OkHttp отклоняет заголовок с ними, и не ушёл бы ни один запрос.
 */
fun buildUserAgent(versionName: String, versionCode: Long, applicationId: String, androidVersion: String): String =
    "Competra/$versionName (build $versionCode; $applicationId; Android $androidVersion)"
        .replace(Regex("[^\\x20-\\x7E]"), "?")

/** [buildUserAgent] для установленного приложения: версия берётся из манифеста сборки. */
fun buildUserAgent(context: Context): String {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    return buildUserAgent(
        versionName = info.versionName.orEmpty(),
        versionCode = PackageInfoCompat.getLongVersionCode(info),
        applicationId = context.packageName,
        androidVersion = Build.VERSION.RELEASE
    )
}

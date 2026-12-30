package com.competra.core.sync

import com.competra.domain.exception.NetworkException
import com.competra.domain.exception.isTemporaryFailure
import java.io.IOException

/**
 * Синхронизацию нужно повторить, а локальную запись не трогать: сбой временный или сессия истекла (401).
 * В обоих случаях сервер ничего не сказал о самой записи — считать её удалённой или отклонённой нельзя.
 */
internal val Throwable.isRetryableSyncError: Boolean
    get() = isTemporaryFailure || (this is NetworkException && code == HTTP_UNAUTHORIZED)

/** Чем закончилось удаление записи на сервере. */
internal enum class DeleteOutcome {
    /** Записи на сервере больше нет, или сервер отказал окончательно — локальную копию можно стереть. */
    PURGE,

    /** Ответа по существу нет — запись остаётся помеченной на удаление, повторим позже. */
    RETRY
}

/**
 * Решает, стирать ли локальную запись после DELETE.
 *
 * eSport на удаление уже удалённой записи отвечает 200 со `status = 0`, а не 404. Окончательный отказ
 * (403 — нет прав, 422 — участник стартовавшего соревнования) тоже [DeleteOutcome.PURGE]: побеждает
 * сервер, его версия вернётся при следующей загрузке.
 */
internal fun Result<*>.deleteOutcome(): DeleteOutcome =
    if (exceptionOrNull()?.isRetryableSyncError == true) DeleteOutcome.RETRY else DeleteOutcome.PURGE

/**
 * Ошибка запроса дневника; временный сбой сервера приводится к [IOException], то есть «повторить позже».
 *
 * @throws SessionExpiredException сервер ответил 401.
 */
internal fun Result<*>.diaryErrorOrNull(): Throwable? {
    val error = exceptionOrNull() ?: return null
    if (error is NetworkException && error.code == HTTP_UNAUTHORIZED) throw SessionExpiredException()
    return if (error.isTemporaryFailure && error !is IOException) IOException(error.message, error) else error
}

/**
 * Дневник без входа не синхронизировать: остальные запросы тоже получат 401. Записи остаются
 * неотправленными. Повторять по таймеру незачем — дневником можно пользоваться и без аккаунта,
 * синхронизация запустится после входа.
 */
internal class SessionExpiredException : Exception("Diary sync requires login")

private const val HTTP_UNAUTHORIZED = 401

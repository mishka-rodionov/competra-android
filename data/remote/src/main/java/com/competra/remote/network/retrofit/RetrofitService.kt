package com.competra.remote.network.retrofit

import kotlinx.coroutines.Dispatchers
import retrofit2.Retrofit
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.intercepted
import kotlin.coroutines.resume

/**
 * Создаёт API с `suspend`-методами, которые возвращают [Result]. Использовать вместо [Retrofit.create].
 *
 * Если ответ пришёл раньше, чем корутина успела приостановиться, Retrofit возвращает [Result] сразу,
 * упакованным в объект. Вызывающий код ждёт его в таком виде только после приостановки, поэтому
 * принимает упакованный [Result] за успешное значение: `Success(Failure(…))` — ошибка теряется.
 * Здесь такой ответ всегда проходит через приостановку, как и обычный.
 */
@Suppress("SpreadOperator") // Method.invoke принимает аргументы только как vararg.
fun <T : Any> Retrofit.createService(service: Class<T>): T {
    val delegate = create(service)
    val proxy = Proxy.newProxyInstance(service.classLoader, arrayOf(service)) { _, method, args ->
        val arguments = args.orEmpty()
        val returned = try {
            method.invoke(delegate, *arguments)
        } catch (exception: InvocationTargetException) {
            throw exception.targetException
        }
        val continuation = arguments.lastOrNull() as? Continuation<*>
        if (returned is Result<*> && continuation != null) {
            @Suppress("UNCHECKED_CAST")
            (continuation as Continuation<Any?>).resumeAfterSuspension(returned)
            COROUTINE_SUSPENDED
        } else {
            returned
        }
    }
    return service.cast(proxy)!!
}

/** Возобновляет корутину из другого потока, как это делает сам Retrofit в `suspendAndThrow`. */
private fun Continuation<Any?>.resumeAfterSuspension(value: Any?) {
    Dispatchers.Default.dispatch(context) { intercepted().resume(value) }
}

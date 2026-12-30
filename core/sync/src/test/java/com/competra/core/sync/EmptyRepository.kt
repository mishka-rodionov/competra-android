package com.competra.core.sync

import java.lang.reflect.Proxy

/**
 * Репозиторий без данных: любой метод возвращает пустой список. Нужные тесту методы переопределяются
 * через делегирование: `object : Repository by emptyRepository() { … }`.
 */
internal inline fun <reified T : Any> emptyRepository(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, _, _ -> emptyList<Any>() } as T

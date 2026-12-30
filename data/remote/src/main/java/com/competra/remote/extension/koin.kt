package com.competra.remote.extension

import com.competra.remote.network.retrofit.createService
import org.koin.core.module.Module
import org.koin.core.scope.Scope
import retrofit2.Retrofit

fun Scope.getRetrofit(): Retrofit {
    return get<Retrofit>()
}

inline fun <reified T : Any> Scope.createRetrofitService(clazz: Class<T>): T {
    return getRetrofit().createService(clazz)
}

inline fun <reified T : Any> Module.singleRemoteDataSourceOf(clazz: Class<T>) {
    single { createRetrofitService(clazz) }
}
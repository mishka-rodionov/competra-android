package com.competra.healthconnect.di

import com.competra.domain.diary.healthconnect.HealthConnectImporter
import com.competra.domain.repository.diary.HealthConnectSource
import com.competra.domain.repository.diary.HealthConnectStateRepository
import com.competra.healthconnect.HealthConnectSourceImpl
import com.competra.healthconnect.HealthConnectStateRepositoryImpl
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/** Health Connect (`watch-sync.md`, И1). `HealthConnectConfig` регистрирует `:app` по флейвору. */
val healthConnectModule = module {
    single<HealthConnectSource> { HealthConnectSourceImpl(androidContext(), get()) }
    single<HealthConnectStateRepository> { HealthConnectStateRepositoryImpl(androidContext()) }
    single { HealthConnectImporter(get(), get(), get(), get()) }
}

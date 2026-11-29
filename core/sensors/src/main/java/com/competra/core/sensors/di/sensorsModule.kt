package com.competra.core.sensors.di

import com.competra.core.sensors.SensorHub
import com.competra.core.sensors.ble.BleSensorHub
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/** DI модуля внешних датчиков: один [SensorHub] на приложение. */
val sensorsModule = module {
    single<SensorHub> { BleSensorHub(androidContext()) }
}

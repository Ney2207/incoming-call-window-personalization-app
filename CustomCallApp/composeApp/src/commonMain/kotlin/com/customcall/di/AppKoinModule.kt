package com.customcall.di

import com.customcall.core.database.di.databaseModule
import com.customcall.core.media.di.mediaModule
import com.customcall.feature.customizer.di.customizerModule
import com.customcall.feature.interceptor.di.interceptorModule
import com.customcall.ui.dashboard.HomeDashboardViewModel
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

val appModule = module {
    viewModelOf(::HomeDashboardViewModel)
}

val allAppModules = listOf(
    databaseModule,
    mediaModule,
    customizerModule,
    interceptorModule,
    appModule,
)

fun initKoin(appDeclaration: KoinAppDeclaration = {}): KoinApplication =
    startKoin {
        appDeclaration()
        modules(allAppModules)
    }
package com.customcall

import android.app.Application
import com.customcall.di.initKoin
import com.customcall.feature.interceptor.coordinator.IncomingCallCoordinator
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.component.KoinComponent
import org.koin.core.logger.Level

class CustomCallApplication : Application(), KoinComponent {

    private val callCoordinator: IncomingCallCoordinator by inject()

    override fun onCreate() {
        super.onCreate()

        initKoin {
            androidLogger(Level.ERROR)
            androidContext(this@CustomCallApplication)
        }

        callCoordinator.start()
    }
}
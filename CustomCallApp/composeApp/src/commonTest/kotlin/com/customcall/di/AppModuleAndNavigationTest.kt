package com.customcall.di

import com.customcall.navigation.AppDestination
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin

class AppModuleAndNavigationTest {

    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun allAppModulesIncludesAllUpstreamBlocksAndAppModule() {
        assertEquals(5, allAppModules.size)
        assertTrue(allAppModules.contains(appModule))
    }

    @Test
    fun appModuleStartsCleanlyInIsolation() {
        val koinApp = startKoin {
            modules(appModule)
        }
        assertNotNull(koinApp.koin)
    }

    @Test
    fun appDestinationsSerializeAndDeserializeCleanly() {
        val routes = listOf(
            AppDestination.HomeDashboard,
            AppDestination.ThemeStudio,
            AppDestination.ContactRules,
            AppDestination.PermissionWizard,
        )

        routes.forEach { destination ->
            val encoded = Json.encodeToString<AppDestination>(destination)
            val decoded = Json.decodeFromString<AppDestination>(encoded)
            assertEquals(destination, decoded)
        }
    }
}
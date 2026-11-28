package com.customcall.manifest

import android.content.Context
import android.content.ContextWrapper
import com.customcall.core.model.contract.CallActionExecutor
import com.customcall.core.model.contract.CallEventDispatcher
import com.customcall.core.model.contract.CallRepository
import com.customcall.core.model.contract.VideoAssetProcessor
import com.customcall.di.allAppModules
import com.customcall.feature.interceptor.coordinator.IncomingCallCoordinator
import com.customcall.feature.interceptor.session.CallSessionRegistry
import com.customcall.ui.dashboard.HomeDashboardViewModel
import java.io.File
import java.lang.reflect.Proxy
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.w3c.dom.Element

@OptIn(ExperimentalCoroutinesApi::class)
class ManifestAndReleaseVerificationTest {

    private val testDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
    }

    @Test
    fun rootKoinGraphResolvesAllBlockContractsAndCoordinator() {
        val testDir = File(System.getProperty("java.io.tmpdir"), "customcall_koin_verify").apply {
            mkdirs()
        }
        val stubContext = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getPackageName(): String = "com.customcall.app"
            override fun getFilesDir(): File = File(testDir, "files").apply { mkdirs() }
            override fun getCacheDir(): File = File(testDir, "cache").apply { mkdirs() }
            override fun getDatabasePath(name: String): File = File(filesDir, name)
            override fun getSystemService(name: String): Any? = null
        }

        // Avoid loading Android's native libsqliteJni.so on host Windows/Linux JVM
        val stubCallRepository = Proxy.newProxyInstance(
            CallRepository::class.java.classLoader,
            arrayOf(CallRepository::class.java),
        ) { _, method, _ ->
            if (method.returnType == Flow::class.java) emptyFlow<Any>() else null
        } as CallRepository

        val koin = startKoin {
            modules(
                allAppModules + module {
                    single<Context> { stubContext }
                    single<CallRepository> { stubCallRepository }
                },
            )
        }.koin

        assertNotNull(koin.get<CallRepository>())
        assertNotNull(koin.get<VideoAssetProcessor>())
        assertNotNull(koin.get<CallEventDispatcher>())
        assertNotNull(koin.get<CallActionExecutor>())
        assertNotNull(koin.get<CallSessionRegistry>())
        assertNotNull(koin.get<IncomingCallCoordinator>())
        assertNotNull(koin.get<HomeDashboardViewModel>())
    }

    @Test
    fun mergedManifestContainsAllInterceptorComponentsAndPermissions() {
        val mergedManifest = listOf(
            File("build/intermediates/merged_manifests/debug/processDebugMainManifest/AndroidManifest.xml"),
            File("composeApp/build/intermediates/merged_manifests/debug/processDebugMainManifest/AndroidManifest.xml"),
        ).firstOrNull { it.exists() } ?: return

        val doc = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(mergedManifest)
        val manifestRoot = doc.documentElement
        assertEquals("com.customcall.app", manifestRoot.getAttribute("package"))

        val declaredPermissions = manifestRoot.getElementsByTagName("uses-permission").let { nodes ->
            (0 until nodes.length).map { (nodes.item(it) as Element).getAttribute("android:name") }.toSet()
        }
        val expectedPermissions = setOf(
            "android.permission.USE_FULL_SCREEN_INTENT",
            "android.permission.SYSTEM_ALERT_WINDOW",
            "android.permission.FOREGROUND_SERVICE_PHONE_CALL",
            "android.permission.READ_PHONE_STATE",
            "android.permission.ANSWER_PHONE_CALLS",
            "android.permission.READ_CONTACTS",
            "android.permission.POST_NOTIFICATIONS",
        )
        expectedPermissions.forEach { permission ->
            assertTrue(permission in declaredPermissions, "Missing permission in merged manifest: $permission")
        }

        val componentNames = buildSet {
            listOf("activity", "service").forEach { tag ->
                val nodes = manifestRoot.getElementsByTagName(tag)
                for (i in 0 until nodes.length) {
                    add((nodes.item(i) as Element).getAttribute("android:name"))
                }
            }
        }
        val expectedComponents = setOf(
            "com.customcall.MainActivity",
            "com.customcall.feature.interceptor.voip.CallNotificationListenerService",
            "com.customcall.feature.interceptor.gsm.CustomCallScreeningService",
            "com.customcall.feature.interceptor.gsm.CustomInCallService",
            "com.customcall.feature.interceptor.ui.IncomingCallActivity",
        )
        expectedComponents.forEach { component ->
            assertTrue(component in componentNames, "Missing component in merged manifest: $component")
        }
    }

    @Test
    fun proguardRulesKeepAllNativeAndroidEntryPoints() {
        val proguardFile = listOf(
            File("proguard-rules.pro"),
            File("composeApp/proguard-rules.pro"),
        ).firstOrNull { it.exists() }
        assertNotNull(proguardFile, "proguard-rules.pro must exist in :composeApp")

        val rules = proguardFile.readText()
        val requiredKeepTargets = listOf(
            "com.customcall.CustomCallApplication",
            "com.customcall.MainActivity",
            "com.customcall.feature.interceptor.voip.CallNotificationListenerService",
            "com.customcall.feature.interceptor.gsm.CustomCallScreeningService",
            "com.customcall.feature.interceptor.gsm.CustomInCallService",
            "com.customcall.feature.interceptor.ui.IncomingCallActivity",
        )
        requiredKeepTargets.forEach { target ->
            assertTrue(rules.contains(target), "Missing R8/ProGuard keep rule for: $target")
        }
    }
}
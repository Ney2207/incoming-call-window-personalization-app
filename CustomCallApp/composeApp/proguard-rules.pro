# ==============================================================================
# CustomCallApp Release R8 / ProGuard Rules (:composeApp)
# ==============================================================================

# ------------------------------------------------------------------------------
# 1. Android Entry Points & System-Bound Call Interception Components
#    Retained so Android Telecom, NotificationManager, and FullScreenIntent
#    system reflection remain intact under release minification.
# ------------------------------------------------------------------------------
-keep class com.customcall.CustomCallApplication { *; }
-keep class com.customcall.MainActivity { *; }
-keep class com.customcall.feature.interceptor.voip.CallNotificationListenerService { *; }
-keep class com.customcall.feature.interceptor.gsm.CustomCallScreeningService { *; }
-keep class com.customcall.feature.interceptor.gsm.CustomInCallService { *; }
-keep class com.customcall.feature.interceptor.ui.IncomingCallActivity { *; }

# Keep Android Service, Activity, and BroadcastReceiver subclasses declared in manifest
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.service.notification.NotificationListenerService
-keep public class * extends android.telecom.CallScreeningService
-keep public class * extends android.telecom.InCallService

# ------------------------------------------------------------------------------
# 2. Frozen Domain Models & Type-Safe Navigation (@Serializable)
# ------------------------------------------------------------------------------
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.customcall.core.model.**$$serializer { *; }
-keepclassmembers class com.customcall.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.customcall.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.customcall.navigation.**$$serializer { *; }
-keepclassmembers class com.customcall.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.customcall.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ------------------------------------------------------------------------------
# 3. Room Multiplatform & Bundled SQLite (:core:database)
# ------------------------------------------------------------------------------
-keep class com.customcall.core.database.AppDatabase { *; }
-keep class com.customcall.core.database.AppDatabase_Impl { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *
-dontwarn androidx.room.paging.**

# Native JNI bindings for BundledSQLiteDriver
-keep class androidx.sqlite.driver.bundled.** { *; }

# ------------------------------------------------------------------------------
# 4. Koin Multiplatform DI & Lifecycle ViewModels
# ------------------------------------------------------------------------------
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class org.koin.** { *; }
-dontwarn org.koin.**

# ------------------------------------------------------------------------------
# 5. Kotlin Coroutines & AndroidX Media3
# ------------------------------------------------------------------------------
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

-dontwarn androidx.media3.**
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.transformer.** { *; }

# ------------------------------------------------------------------------------
# 6. Stack Trace Line Numbers for Release Crash Diagnostics
# ------------------------------------------------------------------------------
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
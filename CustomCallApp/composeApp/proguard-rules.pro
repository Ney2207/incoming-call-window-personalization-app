# ==============================================================================
# CustomCallApp Release R8 / ProGuard Rules (:composeApp)
# ==============================================================================

# ------------------------------------------------------------------------------
# 1. Android Entry Points & System-Bound Call Interception Components
# ------------------------------------------------------------------------------
-keep class com.customcall.CustomCallApplication { *; }
-keep class com.customcall.MainActivity { *; }
-keep class com.customcall.feature.interceptor.voip.CallNotificationListenerService { *; }
-keep class com.customcall.feature.interceptor.cellular.CustomCallScreeningService { *; }
-keep class com.customcall.feature.interceptor.cellular.CustomInCallService { *; }
-keep class com.customcall.feature.interceptor.cellular.GsmCallStateReceiver { *; }
-keep class com.customcall.feature.interceptor.ui.IncomingCallActivity { *; }

-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.service.notification.NotificationListenerService
-keep public class * extends android.telecom.CallScreeningService
-keep public class * extends android.telecom.InCallService

# ------------------------------------------------------------------------------
# 2. Frozen Domain Models, Enums & Type-Safe Navigation (@Serializable)
# ------------------------------------------------------------------------------
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep @Serializable classes, Companion objects, generated $$serializer, and Enums
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keep class <1>$$serializer { *; }

-keepclassmembers enum com.customcall.core.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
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
-keep class com.customcall.core.database.**_Impl { *; }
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
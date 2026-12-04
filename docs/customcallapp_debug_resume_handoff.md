# Context Handoff & Debug Resume: CustomCallApp

## 1. Project & Architecture Snapshot

* **Application:** `CustomCallApp` (`applicationId = "com.customcall.app"`, `namespace = "com.customcall"`) — Kotlin Multiplatform (KMP) + Compose Multiplatform incoming call screen personalization app that intercepts GSM/SIM, WhatsApp, WhatsApp Business, Telegram, and custom VoIP calls to render hardware-accelerated looping video call screens (`ExoPlayer` + `SurfaceView`).
* **Module Graph:** `:core:model` → `:core:database`, `:core:media` → `:feature:call-screen`, `:feature:customizer`, `:feature:interceptor` → `:composeApp`.
* **Build & Stack:** Kotlin 2.x, Compose Multiplatform, Material 3, Koin DI, Room Multiplatform (`BundledSQLiteDriver`), AndroidX Media3 (`1.5.0`), `kotlinx.serialization`, Java 17 target, Gradle 8.10.2 with configuration cache enabled.
* **Release Build Mode:** `:composeApp` release builds run with `isMinifyEnabled = true` and `isShrinkResources = true`.

---

## 2. Host, Build & Physical Test Device Environment

* **Host Machine:** Windows (16 CPU threads, ~13.8 GB usable RAM), PowerShell terminal.
* **Android SDK Path:** `$env:LOCALAPPDATA\Android\Sdk` (not permanently in system `PATH`; append `platform-tools` per PowerShell session).
* **Physical Test Device:** Xiaomi phone running HyperOS (`rodin` / `2412DPC0AG`, Android 16 / SDK 36), ADB serial `QW9PNFB669UOCIFE`.
* **ADB Device Targeting:** Always pass `-d` (`adb -d ...`) because an offline `emulator-5562` instance intermittently appears in `adb devices`.
* **Device Setup & Conflicts:**
  * **USB Debugging** and **Install via USB** are enabled in Developer Options.
  * A conflicting third-party call-screen app (`com.video.phonedialer.callerscreen...`) was previously enabled under Notification Access and had to be disabled so it would not race with `CallNotificationListenerService`.
  * HyperOS requires explicit user toggles in **App info → Other permissions** (*Display pop-up windows while running in the background* and *Show on Lock screen*), **Autostart**, and **Battery saver → No restrictions**.

---

## 3. Chronological Log of Resolved Issues (Blocks 7 & 8)

| Issue | Root Cause | Fix Applied & File Location |
| :--- | :--- | :--- |
| **Windows Commit-Charge OOM Crash (`arena.cpp:168`)** | 16 parallel Gradle workers + uncapped 4 GB daemons exhausted Windows virtual memory during R8 minification. | Capped `org.gradle.jvmargs=-Xmx3072m`, `kotlin.daemon.jvmargs=-Xmx2048m`, and `org.gradle.workers.max=6` in `gradle.properties`. |
| **Unsigned Release APK** | `release` build type enabled R8 minification without a `signingConfig`. | Temporarily wired `signingConfig = signingConfigs.getByName("debug")` in `composeApp/build.gradle.kts`. |
| **R8 `Color(ULong)` Out-of-Bounds Crash** | `Color(ULong)` indexed `54` into Compose's 18-element `ColorSpacesArray`. | Patched `HomeDashboardScreen.kt` (line 223) to `Color(it.accentColorHex.toInt())` and audited all modules (`color_audit.txt`). |
| **R8 Keep Rules & Package Mismatch** | `proguard-rules.pro` referenced `.interceptor.gsm.*` instead of `.interceptor.cellular.*` and lacked explicit rules for `@Serializable` enums and Room `**_Impl` DAOs. | Updated `composeApp/proguard-rules.pro` with `.cellular.*` classes, `GsmCallStateReceiver`, `@Serializable` enum/serializer rules, and `com.customcall.core.database.**_Impl`. |
| **WhatsApp & WhatsApp Business Not Detected** | `VoipNotificationParser.isCallNotification()` only checked `CATEGORY_CALL` and `CallStyle`; WhatsApp/W4B on HyperOS/Android 16 can post call alerts via `fullScreenIntent` or `"call"`/`"voip"` channels without `CATEGORY_CALL`. | Expanded `isCallNotification()` and `extractCallActions()` fallbacks in `feature/interceptor/.../voip/VoipNotificationParser.kt`, added `CustomCallVoIP` diagnostics, and forced immediate `observeAppSettings().first()` loading in `CallNotificationListenerService.kt`. |
| **Locked-Screen VoIP Falls Back to Telegram UI** | `IncomingCallCoordinator` only posted a `FullScreenIntent` when locked (which loses the race if Telegram wakes the screen first), and `CallWindowManager` lacked lock-screen window flags. | Added `FLAG_SHOW_WHEN_LOCKED` and `FLAG_TURN_SCREEN_ON` to `CallWindowManager.kt` and added brief wake-lock + direct overlay presentation when locked in `IncomingCallCoordinator.kt`. |
| **VoIP/System Ringtone Clashes With Video Audio** | `ExoPlayer` played video audio on `STREAM_MUSIC` while `STREAM_RING` / `STREAM_NOTIFICATION` played simultaneously. | Created `feature/interceptor/.../audio/CallRingtoneSilencer.kt` and wired it into `IncomingCallCoordinator.kt` to mute ring/notification streams when `!resolvedTheme.isMuted` and restore volumes on dismissal. |
| **GSM / SIM Interception Stops Over Time** | `CellularCallStateMonitor.start()` only ran once in `Application.onCreate()` (before `READ_PHONE_STATE` was granted) and had no manifest receiver to wake a killed process. | Created `feature/interceptor/.../cellular/GsmCallStateReceiver.kt` (`PHONE_STATE` broadcast receiver), declared it in `feature/interceptor/src/androidMain/AndroidManifest.xml`, and re-triggered `incomingCallCoordinator.start()` in `MainActivity.onResume()`. |

---

## 4. Immediate Verification Checklist (Current Build)

The current release APK contains all Block 8 fixes (`VoipNotificationParser`, `CallNotificationListenerService`, `CallRingtoneSilencer`, `CallWindowManager`, `IncomingCallCoordinator`, `GsmCallStateReceiver`, `AndroidManifest.xml`, `proguard-rules.pro`, and `MainActivity.kt`). Run through these checks on the Xiaomi test device in order:

1. **WhatsApp & WhatsApp Business Interception:**
   * Place incoming calls from both standard **WhatsApp** (`com.whatsapp`) and **WhatsApp Business** (`com.whatsapp.w4b`).
   * If either still fails to trigger, inspect `adb -d logcat -s CustomCallVoIP` to see the exact `pkg`, `cat`, `channel`, `hasFSI`, `actions`, and `hasAnswer` values logged by `VoipNotificationParser`.
   * *Note on Xiaomi Dual Apps:* If WhatsApp or WhatsApp Business runs inside Xiaomi **Dual Apps** (cloned app under user profile `999`), `NotificationListenerService` under primary user `0` may not receive cross-profile notifications unless handled separately.
2. **Locked-Screen Interception (Telegram, WhatsApp, GSM):**
   * Lock the screen, wait 5 seconds for deep sleep, and place an incoming Telegram and WhatsApp call.
   * Confirm `CallWindowManager` wakes the screen and renders `IncomingCallScreen` on top of the native VoIP lock-screen UI.
3. **Video Audio Override vs. Muted Theme:**
   * Test a theme with **Video audio ON** (`isMuted = false`) and verify the video's audio plays cleanly while the source app's ringtone is silenced, and confirm ringtone volume is restored after the call ends.
   * *Watch out for DND `SecurityException`:* On Android 14–16 / HyperOS, `AudioManager.adjustStreamVolume(STREAM_RING, ADJUST_MUTE)` can throw a `SecurityException` if the app lacks Do Not Disturb policy access (`NotificationManager.isNotificationPolicyAccessGranted`). If the original ringtone still plays alongside video audio, either add a DND policy access check/prompt in the Permission Wizard or silence the ringtone via `RingtoneManager` / `AudioFocus` ducking.
4. **Answer & Decline Execution + Surface Cleanup:**
   * Tap/swipe **Answer** and **Decline** on WhatsApp, WhatsApp Business, Telegram, and GSM calls to verify `PlatformCallActionExecutor` invokes the captured `PendingIntent` / Telecom call controls and releases `ExoPlayer` cleanly without decoder leaks.
5. **GSM / SIM Persistence Across Force-Stop:**
   * Force-stop **Custom Call Screen** in Android Settings, place an incoming GSM call, and confirm `GsmCallStateReceiver` wakes the process and presents the custom call screen.

---

## 5. Diagnostic & Build Commands Reference

```powershell
# 1. Build minified release APK & install on physical Xiaomi device
./gradlew :composeApp:assembleRelease
$env:PATH += ";$env:LOCALAPPDATA\Android\Sdk\platform-tools"
adb -d install -r composeApp\build\outputs\apk\release\composeApp-release.apk

# 2. Stream VoIP parser diagnostics only
adb -d logcat -c
adb -d logcat -s CustomCallVoIP

# 3. Stream logs scoped strictly to the running app PID
adb -d logcat -c
$appPid = (adb -d shell pidof com.customcall.app).Trim()
adb -d logcat --pid=$appPid *:V

# 4. Deobfuscate any release stack trace copied to clipboard
$retrace = Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk" -Recurse -Filter "retrace.bat" | Select-Object -First 1 -ExpandProperty FullName
Get-Clipboard | & $retrace composeApp\build\outputs\mapping\release\mapping.txt
```

---

## 6. Remaining Final Release Configuration

Once all items in Section 4 pass on-device verification:

1. **Production Release Keystore (`composeApp/build.gradle.kts`):**
   * Generate a dedicated release keystore (`keytool -genkeypair ...`) stored outside version control (add `*.keystore`, `*.jks`, and `keystore.properties` to `CustomCallApp/.gitignore`).
   * Replace `signingConfig = signingConfigs.getByName("debug")` in `composeApp/build.gradle.kts` with a `release` `signingConfig` loaded from `keystore.properties`.
2. **Final Release Artifact Verification:**
   * Run `./gradlew :composeApp:assembleRelease` (and `:composeApp:bundleRelease` if targeting Google Play) and verify clean installation and smoke testing on the production-signed build.